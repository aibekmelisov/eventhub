package com.eventhub.common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.sqlite.SQLiteConfig;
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

	@Bean
	DataSource dataSource(@Value("${spring.datasource.url}") String url) throws IOException {
		createDatabaseDirectory(url);

		// Драйвер выполняет эти PRAGMA при открытии каждого соединения.
		SQLiteConfig config = new SQLiteConfig();
		config.enforceForeignKeys(true);                                   // PRAGMA foreign_keys = ON
		config.setJournalMode(SQLiteConfig.JournalMode.WAL);              // чтение не блокируется записью
		config.setBusyTimeout(5000);                                       // ждать занятую базу до 5 с
		config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE); // BEGIN IMMEDIATE

		SQLiteDataSource sqlite = new SQLiteDataSource(config);
		sqlite.setUrl(url);

		// Пул соединений поверх SQLite, чтобы не открывать файл на каждый запрос.
		HikariDataSource pool = new HikariDataSource();
		pool.setPoolName("eventhub-sqlite");
		pool.setDataSource(sqlite);
		return pool;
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
