package com.tasknexus.shared.web;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.tasknexus.shared.domain.ConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.ForbiddenException;
import com.tasknexus.shared.domain.NotFoundException;
import com.tasknexus.shared.security.AuthenticationFailedException;

/**
 * Traduce las excepciones a respuestas {@link ProblemDetail} (RFC 9457). Todas llevan la propiedad
 * {@code code}, estable, que el frontend usa para decidir qué mostrar.
 *
 * <table>
 * <tr><td>{@link NotFoundException}</td><td>404</td></tr>
 * <tr><td>{@link ForbiddenException}</td><td>403</td></tr>
 * <tr><td>{@link ConflictException}, bloqueo optimista, dato único duplicado</td><td>409</td></tr>
 * <tr><td>otra {@link DomainException} (regla de negocio)</td><td>422</td></tr>
 * <tr><td>{@link AuthenticationFailedException}</td><td>401</td></tr>
 * <tr><td>validación de la petición (Bean Validation)</td><td>400</td></tr>
 * </table>
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(NotFoundException.class)
	ProblemDetail notFound(NotFoundException ex) {
		return problem(HttpStatus.NOT_FOUND, ex.code(), ex.getMessage());
	}

	@ExceptionHandler(ForbiddenException.class)
	ProblemDetail forbidden(ForbiddenException ex) {
		return problem(HttpStatus.FORBIDDEN, ex.code(), ex.getMessage());
	}

	@ExceptionHandler(ConflictException.class)
	ProblemDetail conflict(ConflictException ex) {
		return problem(HttpStatus.CONFLICT, ex.code(), ex.getMessage());
	}

	@ExceptionHandler(DomainException.class)
	ProblemDetail businessRule(DomainException ex) {
		return problem(HttpStatus.UNPROCESSABLE_CONTENT, ex.code(), ex.getMessage());
	}

	@ExceptionHandler(AuthenticationFailedException.class)
	ProblemDetail authenticationFailed(AuthenticationFailedException ex) {
		return problem(HttpStatus.UNAUTHORIZED, ex.code(), ex.getMessage());
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	ProblemDetail optimisticLock(OptimisticLockingFailureException ex) {
		return problem(HttpStatus.CONFLICT, "concurrency.conflict",
				"Otra persona modificó estos datos a la vez. Recarga e inténtalo de nuevo.");
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail dataIntegrity(DataIntegrityViolationException ex) {
		// Normalmente una carrera entre dos peticiones que crean el mismo dato único.
		log.warn("Violación de integridad de datos: {}", ex.getMostSpecificCause().getMessage());
		return problem(HttpStatus.CONFLICT, "data.conflict", "Los datos entran en conflicto con otros ya existentes.");
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "validation.failed", "La petición tiene datos no válidos.");
		List<Map<String, String>> errors = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(GlobalExceptionHandler::fieldError)
			.toList();
		body.setProperty("errors", errors);
		return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
	}

	/** Errores que genera Spring MVC (JSON mal formado, parámetro de tipo incorrecto…): también llevan {@code code}. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		// Algunos manejadores pasan body = null y el ProblemDetail lo crea super: se completa después.
		ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
		if (response != null && response.getBody() instanceof ProblemDetail problem
				&& (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
			problem.setProperty("code", defaultCode(statusCode));
		}
		return response;
	}

	private static String defaultCode(HttpStatusCode status) {
		if (status.value() == HttpStatus.NOT_FOUND.value()) {
			return "resource.not-found";
		}
		return status.is4xxClientError() ? "request.invalid" : "server.error";
	}

	private static Map<String, String> fieldError(FieldError error) {
		String message = error.getDefaultMessage() == null ? "Valor no válido" : error.getDefaultMessage();
		return Map.of("field", error.getField(), "message", message);
	}

	private static ProblemDetail problem(HttpStatus status, String code, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setProperty("code", code);
		return problem;
	}

}
