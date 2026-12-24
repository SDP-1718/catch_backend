package com.sdp.catchapp.global.security;

import com.sdp.catchapp.domain.auth.entity.AuthSession;
import com.sdp.catchapp.domain.auth.enums.AuthStatus;
import com.sdp.catchapp.domain.auth.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@RequiredArgsConstructor
final class SessionAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER = "Bearer ";

	private final AuthService authService;
	private final RequestMatcher publicEndpoints;
	private final HandlerExceptionResolver resolver;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return publicEndpoints.matches(request);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		var headers = request.getHeaders(HttpHeaders.AUTHORIZATION);
		if (headers.hasMoreElements()) {
			String header = headers.nextElement();
			if (!headers.hasMoreElements() && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
				try {
					authService.authenticate(header.substring(BEARER.length())).ifPresent(this::setAuthentication);
				} catch (DataAccessException ex) {
					resolver.resolveException(request, response, null, ex);
					return;
				}
			}
		}
		chain.doFilter(request, response);
	}

	private void setAuthentication(AuthSession session) {
		// 회원 전용 API는 @AuthenticationPrincipal Long으로 회원 ID를 받는다.
		Object principal = session.memberId() != null ? session.memberId() : AuthStatus.ONBOARDING;
		var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null,
				AuthorityUtils.createAuthorityList("ROLE_" + session.status().name()));
		authentication.setDetails(session);
		var context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
	}
}
