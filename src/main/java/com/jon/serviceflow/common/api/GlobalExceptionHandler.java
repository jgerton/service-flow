package com.jon.serviceflow.common.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String TYPE_BASE = "https://serviceflow.example/problems/";
    private static final String GENERIC_BAD_REQUEST_DETAIL = "The request is malformed or invalid.";
    private static final String GENERIC_INTERNAL_DETAIL = "An unexpected error occurred.";

    private final TraceIdResolver traceIdResolver;

    public GlobalExceptionHandler(TraceIdResolver traceIdResolver) {
        this.traceIdResolver = traceIdResolver;
    }

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApiException(ApiException exception, HttpServletRequest request) {
        ProblemDetail problem = problem(exception.errorCode(), exception.getMessage(), request, null);
        exception.properties().forEach(problem::setProperty);
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiViolation(error.getField(), message(error.getDefaultMessage())))
                .sorted(violationOrder())
                .toList();
        return validationProblem(request, violations);
    }

    @ExceptionHandler(BindException.class)
    public ProblemDetail handleBind(BindException exception, HttpServletRequest request) {
        List<ApiViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiViolation(error.getField(), message(error.getDefaultMessage())))
                .sorted(violationOrder())
                .toList();
        return validationProblem(request, violations);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        List<ApiViolation> violations = exception.getConstraintViolations().stream()
                .map(violation -> new ApiViolation(
                        violation.getPropertyPath().toString(), message(violation.getMessage())))
                .sorted(violationOrder())
                .toList();
        return validationProblem(request, violations);
    }

    @ExceptionHandler(InvalidPageRequestException.class)
    public ProblemDetail handleInvalidPageRequest(
            InvalidPageRequestException exception, HttpServletRequest request) {
        return validationProblem(request, List.of(new ApiViolation(exception.field(), exception.getMessage())));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return validationProblem(
                request, List.of(new ApiViolation(exception.getName(), "has an invalid value")));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        return validationProblem(
                request, List.of(new ApiViolation(exception.getParameterName(), "is required")));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableMessage(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return validationProblem(request, List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFound(NoResourceFoundException exception, HttpServletRequest request) {
        return problem(ErrorCode.RESOURCE_NOT_FOUND, "The requested resource was not found.", request, null);
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            org.springframework.security.access.AccessDeniedException exception,
            HttpServletRequest request) {
        return problem(
                ErrorCode.ACCESS_DENIED,
                "You do not have permission to perform this operation.",
                request,
                null);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        String traceId = traceIdResolver.resolve(request);
        LOGGER.error(
                "Unexpected request failure; traceId={}, exceptionType={}",
                traceId,
                exception.getClass().getName());
        return problem(ErrorCode.INTERNAL_ERROR, GENERIC_INTERNAL_DETAIL, request, null, traceId);
    }

    private ProblemDetail validationProblem(HttpServletRequest request, List<ApiViolation> violations) {
        return problem(ErrorCode.VALIDATION_FAILED, GENERIC_BAD_REQUEST_DETAIL, request, violations);
    }

    private ProblemDetail problem(
            ErrorCode code,
            String detail,
            HttpServletRequest request,
            List<ApiViolation> violations) {
        return problem(code, detail, request, violations, traceIdResolver.resolve(request));
    }

    private ProblemDetail problem(
            ErrorCode code,
            String detail,
            HttpServletRequest request,
            List<ApiViolation> violations,
            String traceId) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setType(URI.create(TYPE_BASE + code.typeSlug()));
        problem.setTitle(code.title());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code.name());
        problem.setProperty("traceId", traceId);
        if (violations != null) {
            problem.setProperty("violations", List.copyOf(violations));
        }
        return problem;
    }

    private static Comparator<ApiViolation> violationOrder() {
        return Comparator.comparing(ApiViolation::field).thenComparing(ApiViolation::message);
    }

    private static String message(String message) {
        return message == null || message.isBlank() ? "is invalid" : message;
    }
}
