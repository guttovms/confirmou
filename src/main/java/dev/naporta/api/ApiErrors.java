package dev.naporta.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.naporta.order.ContentConflictException;
import dev.naporta.order.OrderNotFoundException;
import dev.naporta.order.TransitionDeniedException;

@RestControllerAdvice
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

}
