package com.sdp.catchapp.domain.auth.exception;

import com.sdp.catchapp.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {

	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이나 필수 값이 올바르지 않습니다."),
	INVALID_KAKAO_CODE(HttpStatus.UNAUTHORIZED, "인가 코드가 만료되었거나 이미 사용되었습니다."),
	KAKAO_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "카카오 인증 서버에 연결하지 못했습니다."),
	INVALID_SESSION(HttpStatus.UNAUTHORIZED, "로그인 정보가 없거나 만료되었습니다."),
	MEMBER_REQUIRED(HttpStatus.FORBIDDEN, "가입을 완료한 회원만 이용할 수 있습니다.");

	private final HttpStatus httpStatus;
	private final String message;

	@Override
	public String getCode() {
		return name();
	}
}
