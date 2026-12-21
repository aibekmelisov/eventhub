package com.eventhub.catalog;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.eventhub.performances.Performance;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

/**
 * Запросы каталога. Условие собирается из готовых фрагментов JPQL, а значения идут только параметрами.
 * <p>
 * Время: «сейчас», {@code from} и {@code to} передаются как {@link Instant} и сравниваются с {@code timestamptz} —
 * это моменты времени, часовой пояс сервера и базы на результат не влияет.
 * <p>
 * Регистр: {@code LIKE} в PostgreSQL его различает, а {@code lower()} зависит от локали базы — при локали {@code C}
 * «бишкек» не нашёл бы «Бишкек». Поэтому правило сортировки ICU задано явно, и локаль базы не важна.
 */
@Repository
public class EventSearch {

	private static final String FROM = " from Performance p join p.event e join p.venue v where ";

	private static final String FROM_FETCHING = " from Performance p join fetch p.event e join fetch p.venue v where ";

	@PersistenceContext
	private EntityManager entityManager;

	/** Сколько событий подходит под фильтры. */
	public long countEvents(EventFilter filter, Instant now) {
		Condition condition = condition(filter, now);
		TypedQuery<Long> query = entityManager.createQuery("select count(distinct e.id)" + FROM + condition.jpql(), Long.class);
		condition.parameters().forEach(query::setParameter);
		return query.getSingleResult();
	}

	/** id событий одной страницы, по ближайшему подходящему показу. */
	public List<UUID> findEventIds(EventFilter filter, Instant now, int offset, int limit) {
		Condition condition = condition(filter, now);
		TypedQuery<UUID> query = entityManager.createQuery(
				"select e.id" + FROM + condition.jpql() + " group by e.id order by min(p.startsAt), e.id", UUID.class);
		condition.parameters().forEach(query::setParameter);
		return query.setFirstResult(offset).setMaxResults(limit).getResultList();
	}

	/** Подходящие показы этих событий вместе с событием и залом, по времени. */
	public List<Performance> findPerformances(EventFilter filter, Instant now, Collection<UUID> eventIds) {
		Condition condition = condition(filter, now);
		TypedQuery<Performance> query = entityManager.createQuery(
				"select p" + FROM_FETCHING + condition.jpql() + " and e.id in :eventIds order by p.startsAt", Performance.class);
		condition.parameters().forEach(query::setParameter);
		return query.setParameter("eventIds", eventIds).getResultList();
	}

	/** Города, в которых есть доступные события (раздел 5). */
	public List<String> findCities(Instant now) {
		Condition condition = condition(EventFilter.of(null, null, null, null, null), now);
		TypedQuery<String> query = entityManager.createQuery(
				"select distinct v.city" + FROM + condition.jpql() + " order by v.city", String.class);
		condition.parameters().forEach(query::setParameter);
		return query.getResultList();
	}

	private record Condition(String jpql, Map<String, Object> parameters) {
	}

	/** Выдача каталога: опубликовано, не скрыто, показ в будущем (раздел 6), плюс фильтры пользователя. */
	private static Condition condition(EventFilter filter, Instant now) {
		StringBuilder jpql = new StringBuilder("e.published = true and e.hiddenByAdmin = false and p.startsAt > :now");
		Map<String, Object> parameters = new HashMap<>();
		parameters.put("now", now);
		if (filter.q() != null) {
			jpql.append(" and " + lower("e.title") + " like :q escape '\\'");
			parameters.put("q", "%" + escapeLike(filter.q().toLowerCase(Locale.ROOT)) + "%");
		}
		if (filter.city() != null) {
			jpql.append(" and " + lower("v.city") + " = :city");
			parameters.put("city", filter.city().toLowerCase(Locale.ROOT));
		}
		if (filter.category() != null) {
			jpql.append(" and e.category = :category");
			parameters.put("category", filter.category());
		}
		if (filter.from() != null) {
			jpql.append(" and p.startsAt >= :from");
			parameters.put("from", filter.from());
		}
		if (filter.to() != null) {
			jpql.append(" and p.startsAt <= :to");
			parameters.put("to", filter.to());
		}
		return new Condition(jpql.toString(), parameters);
	}

	/** Поле в нижнем регистре на любом алфавите, независимо от локали базы. */
	private static String lower(String field) {
		return "lower(collate(" + field + " as `und-x-icu`))";
	}

	/** Символы {@code %} и {@code _} в запросе пользователя ищутся как обычные, а не как шаблон LIKE. */
	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
