package com.tasknexus.work.infrastructure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.stereotype.Repository;

import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.application.TaskSearch;
import com.tasknexus.work.domain.task.Task;

/** Adaptador JPA de {@link TaskSearch} con Criteria API: filtros opcionales y orden configurable. */
@Repository
class JpaTaskSearch implements TaskSearch {

	/** {@code 42}, {@code #42} o {@code TN-42}: se busca también por número de tarea. */
	private static final Pattern TASK_NUMBER = Pattern.compile("^(?:[A-Za-z][A-Za-z0-9]{1,9}-|#)?([1-9][0-9]{0,8})$");

	private final EntityManager entityManager;

	JpaTaskSearch(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Override
	public List<Task> board(ProjectId projectId) {
		return entityManager
			.createQuery("select t from Task t where t.projectId = :projectId order by t.status, t.position, t.id",
					Task.class)
			.setParameter("projectId", projectId.value())
			.getResultList();
	}

	@Override
	public PageResult<Task> search(Filter filter, Sort sort, int page, int size) {
		CriteriaBuilder cb = entityManager.getCriteriaBuilder();

		CriteriaQuery<Task> query = cb.createQuery(Task.class);
		Root<Task> task = query.from(Task.class);
		query.select(task).where(predicates(cb, task, filter)).orderBy(order(cb, task, sort));
		List<Task> items = entityManager.createQuery(query)
			.setFirstResult(page * size)
			.setMaxResults(size)
			.getResultList();

		CriteriaQuery<Long> count = cb.createQuery(Long.class);
		Root<Task> counted = count.from(Task.class);
		count.select(cb.count(counted)).where(predicates(cb, counted, filter));
		long total = entityManager.createQuery(count).getSingleResult();

		return new PageResult<>(items, page, size, total);
	}

	private static Predicate[] predicates(CriteriaBuilder cb, Root<Task> task, Filter filter) {
		List<Predicate> predicates = new ArrayList<>();
		predicates.add(cb.equal(task.get("projectId"), filter.projectId().value()));
		if (!filter.statuses().isEmpty()) {
			predicates.add(task.get("status").in(filter.statuses()));
		}
		if (!filter.priorities().isEmpty()) {
			predicates.add(task.get("priority").in(filter.priorities()));
		}
		if (filter.unassigned()) {
			predicates.add(cb.isNull(task.get("assigneeId")));
		}
		else if (filter.assignee() != null) {
			predicates.add(cb.equal(task.get("assigneeId"), filter.assignee().value()));
		}
		if (filter.text() != null) {
			String pattern = "%" + escapeLike(filter.text().toLowerCase(Locale.ROOT)) + "%";
			Predicate inTitle = cb.like(cb.lower(task.get("title")), pattern, '\\');
			Matcher number = TASK_NUMBER.matcher(filter.text());
			predicates.add(number.matches()
					? cb.or(inTitle, cb.equal(task.get("number"), Integer.parseInt(number.group(1)))) : inTitle);
		}
		return predicates.toArray(Predicate[]::new);
	}

	/** Siempre termina por número para que la paginación sea estable. */
	private static List<Order> order(CriteriaBuilder cb, Root<Task> task, Sort sort) {
		List<Order> orders = new ArrayList<>();
		switch (sort.field()) {
			case CREATED_AT -> orders.add(direction(cb, task.get("createdAt"), sort.ascending()));
			case UPDATED_AT -> orders.add(direction(cb, task.get("updatedAt"), sort.ascending()));
			case TITLE -> orders.add(direction(cb, cb.lower(task.get("title")), sort.ascending()));
			case NUMBER -> {
				// el desempate final ya ordena por número
			}
			case PRIORITY -> orders.add(direction(cb, priorityRank(cb, task), sort.ascending()));
			case DUE_DATE -> {
				// Las tareas sin fecha límite van siempre al final.
				orders.add(cb.asc(cb.selectCase().when(cb.isNull(task.get("dueDate")), 1).otherwise(0)));
				orders.add(direction(cb, task.get("dueDate"), sort.ascending()));
			}
		}
		boolean numberAscending = sort.field() == Field.NUMBER ? sort.ascending() : false;
		orders.add(direction(cb, task.get("number"), numberAscending));
		return orders;
	}

	/** LOW=1 … CRITICAL=4, para ordenar por importancia y no alfabéticamente. */
	private static Expression<Integer> priorityRank(CriteriaBuilder cb, Root<Task> task) {
		CriteriaBuilder.SimpleCase<TaskPriority, Integer> rank = cb.selectCase(task.get("priority"));
		for (TaskPriority priority : TaskPriority.values()) {
			rank = rank.when(priority, priority.ordinal() + 1);
		}
		return rank.otherwise(0);
	}

	private static Order direction(CriteriaBuilder cb, Expression<?> expression, boolean ascending) {
		return ascending ? cb.asc(expression) : cb.desc(expression);
	}

	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
