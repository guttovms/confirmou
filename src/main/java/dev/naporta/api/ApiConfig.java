package dev.naporta.api;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ApiConfig {

	@Bean
	FilterRegistrationBean<ApiKeyFilter> apiKeyFilter(NaportaProperties properties) {
		var registration = new FilterRegistrationBean<>(new ApiKeyFilter(properties.apiKey()));
		registration.addUrlPatterns("/api/*");
		return registration;
	}

}
