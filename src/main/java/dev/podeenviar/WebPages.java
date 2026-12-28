package dev.podeenviar;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class WebPages implements WebMvcConfigurer {

	@Override
	public void addViewControllers(ViewControllerRegistry registry) {
		registry.addRedirectViewController("/", "/panel/orders");
		registry.addRedirectViewController("/panel", "/panel/orders");
		registry.addViewController("/panel/login").setViewName("panel/login");
	}

}
