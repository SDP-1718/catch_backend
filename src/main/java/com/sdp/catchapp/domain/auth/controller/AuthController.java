package com.sdp.catchapp.domain.auth.controller;

import com.sdp.catchapp.domain.auth.dto.request.AuthReqDTO;
import com.sdp.catchapp.domain.auth.dto.response.AuthResDTO;
import com.sdp.catchapp.domain.auth.entity.AuthSession;
import com.sdp.catchapp.domain.auth.exception.AuthErrorCode;
import com.sdp.catchapp.domain.auth.service.AuthService;
import com.sdp.catchapp.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.CurrentSecurityContext;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;

	@PostMapping("/kakao")
	public ResponseEntity<ApiResponse<AuthResDTO.Login>> loginWithKakao(
			@Valid @RequestBody AuthReqDTO.KakaoLogin request
	) {
		return ResponseEntity.ok(ApiResponse.of("LOGIN_WITH_KAKAO_SUCCESS", "카카오 로그인에 성공했습니다.",
				authService.loginWithKakao(request.code())));
	}

	@GetMapping("/session")
	public ResponseEntity<ApiResponse<AuthResDTO.Session>> getAuthSession(
			@CurrentSecurityContext(expression = "authentication.details") AuthSession session
	) {
		return ResponseEntity.ok(ApiResponse.of("GET_AUTH_SESSION_SUCCESS", "로그인 상태 조회에 성공했습니다.",
				AuthResDTO.Session.from(session)));
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@CurrentSecurityContext(expression = "authentication.details") AuthSession session
	) {
		authService.logout(session);
		return ResponseEntity.noContent().build();
	}

	@ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
	public ResponseEntity<ApiResponse<Void>> invalidRequest() {
		return ResponseEntity.badRequest().body(ApiResponse.failure(AuthErrorCode.INVALID_REQUEST));
	}
}
