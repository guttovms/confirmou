package dev.podeenviar.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import dev.podeenviar.api.ResultRequest.Result;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

@Constraint(validatedBy = ReasonMatchesResult.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@interface ReasonMatchesResult {

	String message() default "informe o motivo apenas quando o pedido foi devolvido";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<ReasonMatchesResult, ResultRequest> {

		@Override
		public boolean isValid(ResultRequest request, ConstraintValidatorContext context) {
			if (request.result() == null || (request.result() == Result.DEVOLVIDO) == (request.reason() != null)) {
				return true;
			}
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
				.addPropertyNode("reason")
				.addConstraintViolation();
			return false;
		}

	}

}
