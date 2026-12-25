package dev.pparedes.coopacreports.api;

import dev.pparedes.coopacreports.application.InvalidPeriodException;
import dev.pparedes.coopacreports.application.PeriodNotFoundException;
import dev.pparedes.coopacreports.application.RunInProgressException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

/** Maps application errors to RFC 7807 problem details. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidPeriodException.class)
    ProblemDetail invalidPeriod(InvalidPeriodException e) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-period", "Invalid period", e.getMessage());
    }

    @ExceptionHandler(PeriodNotFoundException.class)
    ProblemDetail notFound(PeriodNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Not found", e.getMessage());
    }

    @ExceptionHandler(RunInProgressException.class)
    ProblemDetail inProgress(RunInProgressException e) {
        return problem(HttpStatus.CONFLICT, "run-in-progress", "Run in progress", e.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    ProblemDetail unexpected(RuntimeException e) {
        log.error("Unexpected error", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Internal error",
                "The run could not be completed; previous results for the period are unchanged.");
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://coopac-reports.dev/problems/" + type));
        problem.setTitle(title);
        return problem;
    }
}
