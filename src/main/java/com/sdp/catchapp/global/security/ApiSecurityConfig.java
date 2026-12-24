package com.sdp.catchapp.global.security;

import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.INVALID_SESSION;
import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.MEMBER_REQUIRED;
import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.withDefaults;

import com.sdp.catchapp.domain.auth.service.AuthService;
import com.sdp.catchapp.global.exception.BusinessException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ApiSecurityConfig {

	@Bean
	@Order(1)
	SecurityFilterChain apiSecurity(HttpSecurity http, AuthService authService,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
		RequestMatcher publicEndpoints = new OrRequestMatcher(
				withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/kakao"),
				withDefaults().matcher(HttpMethod.GET, "/api/v1/policies"),
				withDefaults().matcher(HttpMethod.GET, "/api/v1/policies/{policyType}"));
		var filter = new SessionAuthenticationFilter(authService, publicEndpoints, resolver);

		return http
				.securityMatcher("/api/**")
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(AbstractHttpConfigurer::disable)
				.csrf(AbstractHttpConfigurer::disable)
				.addFilterBefore(filter, AnonymousAuthenticationFilter.class)
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(publicEndpoints).permitAll()
						.requestMatchers(HttpMethod.GET, "/api/v1/auth/session").authenticated()
						.requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated()
						.anyRequest().hasRole("MEMBER"))
				.exceptionHandling(errors -> errors
						.authenticationEntryPoint((request, response, ex) -> resolver.resolveException(
								request, response, null, new BusinessException(INVALID_SESSION)))
						.accessDeniedHandler((request, response, ex) -> resolver.resolveException(
								request, response, null, new BusinessException(MEMBER_REQUIRED))))
				.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain fallbackSecurity(HttpSecurity http) throws Exception {
		return http
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(EndpointRequest.to(HealthEndpoint.class).withHttpMethod(HttpMethod.GET)).permitAll()
						.anyRequest().denyAll())
				.build();
	}
}
