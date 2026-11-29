package com.taskmanager.repository;

import com.taskmanager.dto.TaskQuery;
import com.taskmanager.entity.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;

public final class TaskSpecification {

    private static final char LIKE_ESCAPE = '\\';

    private TaskSpecification() {
    }

    public static Specification<Task> forUser(Long userId, TaskQuery taskQuery) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("user").get("id"), userId));

            if (taskQuery.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), taskQuery.status()));
            }
            if (taskQuery.priority() != null) {
                predicates.add(criteriaBuilder.equal(root.get("priority"), taskQuery.priority()));
            }
            if (taskQuery.search() != null) {
                String searchPattern = "%" + escapeLike(taskQuery.search()).toLowerCase(Locale.ROOT) + "%";
                Predicate titleMatches = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("title")), searchPattern, LIKE_ESCAPE);
                Predicate descriptionMatches = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("description")), searchPattern, LIKE_ESCAPE);
                predicates.add(criteriaBuilder.or(titleMatches, descriptionMatches));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
