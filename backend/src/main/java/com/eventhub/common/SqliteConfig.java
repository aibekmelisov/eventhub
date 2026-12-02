package com.eventhub.common;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.sqlite.Function;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Источник данных SQLite с параметрами из раздела 9 технического дизайна.
 * Параметры одинаковы во всех профилях; меняется только путь к файлу базы ({@code spring.datasource.url}).
 */
@Configuration
public class SqliteConfig {

	private static final String URL_PREFIX = "jdbc:sqlite:";

	/** Имя SQL-функции регистронезависимого сравнения, см. {@link #registerCasefold(Connection)}. */
	public static final String CASEFOLD = "casefold";

	@Bean
	DataSource dataSource(@Value("${spring.datasource.url}") String url) throws IOException {
		createDatabaseDirectory(url);

		// Драйвер выполняет эти PRAGMA при открытии каждого соединения.
		SQLiteConfig config = new SQLiteConfig();
		config.enforceForeignKeys(true);                                   // PRAGMA foreign_keys = ON
		config.setJournalMode(SQLiteConfig.JournalMode.WAL);              // чтение не блокируется записью
		config.setBusyTimeout(5000);                                       // ждать занятую базу до 5 с
		config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE); // BEGIN IMMEDIATE

		SQLiteDataSource sqlite = new SQLiteDataSource(config) {
			@Override
			public SQLiteConnection getConnection(String username, String password) throws SQLException {
				SQLiteConnection connection = super.getConnection(username, password);
				registerCasefold(connection);
				return connection;
			}

			// Пул (Hikari) берёт соединения через этот метод.
			@Override
			public Connection getConnection() throws SQLException {
				return withSafeBegin(getConnection(null, null));
			}
		};
		sqlite.setUrl(url);

		// Пул соединений поверх SQLite, чтобы не открывать файл на каждый запрос.
		HikariDataSource pool = new HikariDataSource();
		pool.setPoolName("eventhub-sqlite");
		pool.setDataSource(sqlite);
		return pool;
	}

	/**
	 * SQL-функция {@code casefold(x)}: текст в нижнем регистре на любом алфавите.
	 * Встроенные {@code lower()} и {@code LIKE} в SQLite меняют регистр только у латиницы,
	 * и «бишкек» не нашёл бы «Бишкек». В JPQL функция доступна через {@link EventHubSQLiteDialect}.
	 */
	static void registerCasefold(Connection connection) throws SQLException {
		Function.create(connection, CASEFOLD, new Function() {
			@Override
			protected void xFunc() throws SQLException {
				String value = value_text(0);
				if (value == null) {
					result();
				}
				else {
					result(casefold(value));
				}
			}
		}, 1, Function.FLAG_DETERMINISTIC);
	}

	/**
	 * Соединение, которое не остаётся «полуоткрытым» после неудачного {@code BEGIN IMMEDIATE}.
	 * <p>
	 * Драйвер sqlite-jdbc в {@code setAutoCommit(false)} сначала запоминает «автокоммит выключен», а потом выполняет
	 * {@code BEGIN IMMEDIATE}. Если база занята дольше busy_timeout, BEGIN падает, но драйвер уже считает,
	 * что транзакция идёт. Такое соединение возвращается в пул, и следующая транзакция на нём не выполнит
	 * {@code BEGIN IMMEDIATE} (Hibernate видит, что автокоммит уже выключен): бронь пойдёт без блокировки записи,
	 * а откат упадёт с «no transaction is active». Обёртка возвращает драйверу прежнее состояние.
	 */
	static Connection withSafeBegin(SQLiteConnection connection) {
		InvocationHandler handler = (proxy, method, args) -> {
			try {
				return method.invoke(connection, args);
			}
			catch (InvocationTargetException e) {
				boolean failedBegin = method.getName().equals("setAutoCommit") && Boolean.FALSE.equals(args[0]);
				if (failedBegin && !connection.getConnectionConfig().isAutoCommit()) {
					connection.getConnectionConfig().setAutoCommit(true);
				}
				throw e.getCause();
			}
		};
		return (Connection) Proxy.newProxyInstance(SqliteConfig.class.getClassLoader(), new Class<?>[] {Connection.class},
				handler);
	}

	/** То же приведение регистра в Java: им готовят строку поиска перед сравнением с {@code casefold(...)} в SQL. */
	public static String casefold(String text) {
		return text.toLowerCase(Locale.ROOT);
	}

	/** SQLite создаёт файл базы, но не папку для него, поэтому папку создаём сами. */
	static void createDatabaseDirectory(String url) throws IOException {
		if (!url.startsWith(URL_PREFIX)) {
			throw new IllegalStateException("Ожидается адрес SQLite вида jdbc:sqlite:<путь>, получено: " + url);
		}
		String path = url.substring(URL_PREFIX.length());
		int query = path.indexOf('?');
		if (query >= 0) {
			path = path.substring(0, query);
		}
		if (path.isEmpty() || path.startsWith(":memory:") || path.startsWith("file:")) {
			return;
		}
		Path parent = Path.of(path).toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
	}

}
