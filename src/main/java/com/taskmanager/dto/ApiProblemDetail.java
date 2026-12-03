package com.taskmanager.dto;

import java.net.URI;
import java.util.List;

public record ApiProblemDetail(
        URI type,
        String title,
        int status,
        String detail,
        URI instance,
        List<FieldError> fieldErrors) {

    public record FieldError(
            String field,
            String message) {}
}
