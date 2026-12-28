package dev.podeenviar;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver;

import jakarta.servlet.http.HttpServletRequest;

@Component
class PageErrors extends DefaultHandlerExceptionResolver {

	PageErrors() {
		setOrder(HIGHEST_PRECEDENCE);
		setWarnLogCategory("");
	}

	@Override
	protected boolean shouldApplyTo(HttpServletRequest request, Object handler) {
		return !request.getRequestURI().startsWith("/api/");
	}

}
