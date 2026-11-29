package com.taskmanager.dto;

import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.exception.InvalidTaskQueryException;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record TaskQuery(String search, TaskStatus status, TaskPriority priority, Pageable pageable) {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;
    public static final int MAX_SEARCH_LENGTH = 100;
    private static final long MAX_DATABASE_OFFSET = Integer.MAX_VALUE;

    public static TaskQuery from(
            String search,
            String status,
            String priority,
            String sortBy,
            String direction,
            String page,
            String size) {
        String normalizedSearch = normalizeSearch(search);
        TaskStatus parsedStatus = parseEnum("status", status, TaskStatus.class);
        TaskPriority parsedPriority = parseEnum("priority", priority, TaskPriority.class);
        int parsedPage = parseInteger("page", page, DEFAULT_PAGE);
        int parsedSize = parseInteger("size", size, DEFAULT_SIZE);

        if (parsedPage < 0) {
            throw invalid("page", "Page must be zero or greater.");
        }
        if (parsedSize < 1 || parsedSize > MAX_SIZE) {
            throw invalid("size", "Page size must be between 1 and " + MAX_SIZE + ".");
        }
        if ((long) parsedPage * parsedSize > MAX_DATABASE_OFFSET) {
            throw invalid("page", "Requested page offset is too large.");
        }

        String sortProperty = parseSortProperty(sortBy);
        Sort.Direction sortDirection = parseDirection(direction);
        Sort.Order primaryOrder = new Sort.Order(sortDirection, sortProperty);
        if ("dueDate".equals(sortProperty)) {
            primaryOrder = primaryOrder.nullsLast();
        }
        Sort.Order idTieBreaker = new Sort.Order(sortDirection, "id");
        Pageable pageable = PageRequest.of(parsedPage, parsedSize, Sort.by(primaryOrder, idTieBreaker));
        return new TaskQuery(normalizedSearch, parsedStatus, parsedPriority, pageable);
    }

    private static String normalizeSearch(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        String normalized = search.strip();
        if (normalized.codePointCount(0, normalized.length()) > MAX_SEARCH_LENGTH) {
            throw invalid("search", "Search must not exceed " + MAX_SEARCH_LENGTH + " characters.");
        }
        return normalized;
    }

    private static <T extends Enum<T>> T parseEnum(String field, String value, Class<T> enumType) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(enumType, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalid(field, "Invalid " + field + " value.");
        }
    }

    private static int parseInteger(String field, String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException exception) {
            throw invalid(field, "Must be a valid integer.");
        }
    }

    private static String parseSortProperty(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "createdAt";
        }
        return switch (sortBy.strip().toLowerCase(Locale.ROOT)) {
            case "title" -> "title";
            case "createdat" -> "createdAt";
            case "duedate" -> "dueDate";
            default -> throw invalid("sortBy", "Sort field must be title, createdAt, or dueDate.");
        };
    }

    private static Sort.Direction parseDirection(String direction) {
        if (direction == null || direction.isBlank()) {
            return Sort.Direction.DESC;
        }
        return switch (direction.strip().toLowerCase(Locale.ROOT)) {
            case "asc" -> Sort.Direction.ASC;
            case "desc" -> Sort.Direction.DESC;
            default -> throw invalid("direction", "Sort direction must be asc or desc.");
        };
    }

    private static InvalidTaskQueryException invalid(String field, String message) {
        return new InvalidTaskQueryException(field, message);
    }
}
