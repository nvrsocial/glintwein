package com.nvrsocial.glintwein.task.repository;

import com.nvrsocial.glintwein.task.entity.Task;
import com.nvrsocial.glintwein.task.enums.TaskPriority;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import com.nvrsocial.glintwein.workspace.entity.WorkspaceMember;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TaskSpecifications {
    private TaskSpecifications() {}

    public static Specification<Task> inProject(Long projectId) {
        return (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Task> hasPriority(TaskPriority priority) {
        return (root, query, cb) -> cb.equal(root.get("priority"), priority);
    }

    public static Specification<Task> hasAssignee(Long assigneeId) {
        return (root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId);
    }

    public static Specification<Task> containsText(String text) {
        String pattern = "%" + escapeLike(text.toLowerCase(Locale.ROOT)) + "%";

        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }

    public static Specification<Task> dueOnOrBefore(LocalDate date) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("dueDate"), date);
    }

    public static Specification<Task> dueOnOrAfter(LocalDate date) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dueDate"), date);
    }

    public static Specification<Task> overdue(LocalDate today) {
        return (root, query, cb) -> cb.and(
                cb.lessThan(root.get("dueDate"), today),
                cb.notEqual(root.get("status"), TaskStatus.DONE));
    }

    public static Specification<Task> inWorkspacesOfMember(Long userId) {
        return (root, query, cb) -> {
            Subquery<Long> workspaceIds = query.subquery(Long.class);
            Root<WorkspaceMember> member = workspaceIds.from(WorkspaceMember.class);
            workspaceIds.select(member.get("workspace").get("id"))
                    .where(cb.equal(member.get("user").get("id"), userId));

            return root.get("project").get("workspace").get("id").in(workspaceIds);
        };
    }

    public static Specification<Task> orderedBy(Sort sort) {
        return (root, query, cb) -> {
            if (!Long.class.equals(query.getResultType())) {
                List<Order> orders = new ArrayList<>();

                for (Sort.Order order : sort) {
                    Expression<?> expression = "priority".equals(order.getProperty()) ? priorityRank(root, cb) : root.get(order.getProperty());
                    orders.add(order.isAscending() ? cb.asc(expression) : cb.desc(expression));
                }

                orders.add(cb.asc(root.get("id")));
                query.orderBy(orders);
            }

            return cb.conjunction();
        };
    }

    private static Expression<Integer> priorityRank(Root<Task> root, CriteriaBuilder cb) {
        return cb.<Integer>selectCase()
                .when(cb.equal(root.get("priority"), TaskPriority.LOW), 0)
                .when(cb.equal(root.get("priority"), TaskPriority.MEDIUM), 1)
                .otherwise(2);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
