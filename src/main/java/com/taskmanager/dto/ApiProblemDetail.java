package com.taskmanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.util.List;

@Schema(
        name = "ApiProblemDetail",
        description = "Problem Details response returned for application errors. fieldErrors is an application "
                + "extension and is always present, including as an empty array when there are no field errors.")
public record ApiProblemDetail(
        @Schema(description = "Problem type URI.", example = "about:blank") URI type,
        @Schema(description = "Short, human-readable summary.") String title,
        @Schema(description = "HTTP status code.", example = "400") int status,
        @Schema(description = "Human-readable explanation of the error.") String detail,
        @Schema(description = "Request URI associated with the error.", nullable = true) URI instance,
        @Schema(description = "Field-specific validation or query errors.") List<FieldError> fieldErrors) {

    @Schema(name = "ApiFieldError", description = "A single field-specific error.")
    public record FieldError(
            @Schema(description = "Request field or parameter.", example = "title") String field,
            @Schema(description = "Safe validation message.", example = "Title must not be blank.") String message) {}
}
