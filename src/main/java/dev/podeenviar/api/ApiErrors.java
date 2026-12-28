package dev.podeenviar.api;

import java.util.Comparator;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.podeenviar.order.ContentConflictException;
import dev.podeenviar.order.OrderNotFoundException;
import dev.podeenviar.order.TransitionDeniedException;

@RestControllerAdvice(basePackageClasses = ApiErrors.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class ApiErrors {

	@ExceptionHandler
	ProblemDetail notFound(OrderNotFoundException exception) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Pedido não encontrado.");
	}

	@ExceptionHandler
	ProblemDetail contentConflict(ContentConflictException exception) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"Já existe um pedido com este número e outro conteúdo.");
	}

	@ExceptionHandler
	ProblemDetail denied(TransitionDeniedException exception) {
		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"A situação atual do pedido não permite esta mudança.");
		problem.setProperty("orderStatus", exception.current());
		return problem;
	}

	@ExceptionHandler
	ProblemDetail invalid(MethodArgumentNotValidException exception) {
		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Há campos inválidos.");
		problem.setProperty("errors", exception.getFieldErrors()
			.stream()
			.map(error -> new InvalidField(error.getField(), error.getDefaultMessage()))
			.sorted(Comparator.comparing(InvalidField::field))
			.toList());
		return problem;
	}

	record InvalidField(String field, String message) {

	}

}
