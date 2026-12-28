package dev.podeenviar;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration(proxyBeanMethods = false)
class WebSecurity {

	private static final String ONLY_THIS_SITE = "default-src 'self'; form-action 'self'; base-uri 'none'; object-src 'none'; frame-ancestors 'none'";

	@Bean
	@Order(0)
	@Profile("demo")
	SecurityFilterChain demo(HttpSecurity http) throws Exception {
		var tokens = new CookieCsrfTokenRepository();
		tokens.setCookiePath("/demo");
		return http.securityMatcher("/demo/**")
			.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
			.csrf(csrf -> csrf.csrfTokenRepository(tokens))
			.headers(WebSecurity::protect)
			.build();
	}

	@Bean
	@Order(1)
	SecurityFilterChain panel(HttpSecurity http) throws Exception {
		return http.securityMatcher("/panel/**")
			.authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
			.formLogin(login -> login.loginPage("/panel/login").defaultSuccessUrl("/panel/orders").permitAll())
			.logout(logout -> logout.logoutUrl("/panel/logout").logoutSuccessUrl("/panel/login?logout").permitAll())
			.headers(WebSecurity::protect)
			.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain open(HttpSecurity http) throws Exception {
		return http
			.authorizeHttpRequests(requests -> requests.requestMatchers("/", "/api/**", "/c/**", "/assets/**", "/error")
				.permitAll()
				.anyRequest()
				.denyAll())
			.csrf(AbstractHttpConfigurer::disable)
			.requestCache(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.headers(WebSecurity::protect)
			.build();
	}

	@Bean
	UserDetailsService shop(PanelProperties panel) {
		var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
		return new InMemoryUserDetailsManager(
				User.withUsername(panel.username()).password(encoder.encode(panel.password())).roles("LOJA").build());
	}

	private static void protect(HeadersConfigurer<HttpSecurity> headers) {
		headers.contentSecurityPolicy(policy -> policy.policyDirectives(ONLY_THIS_SITE))
			.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
			.addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex, nofollow"));
	}

}
