package com.sdp.catchapp.domain.policy.exception;

import com.sdp.catchapp.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PolicyErrorCode implements ErrorCode {

	INVALID_POLICY_TYPE(HttpStatus.BAD_REQUEST, "지원하지 않는 문서 종류입니다."),
	POLICY_NOT_FOUND(HttpStatus.NOT_FOUND, "시행 중인 문서가 없습니다.");

	private final HttpStatus httpStatus;
	private final String message;

	@Override
	public String getCode() {
		return name();
	}
}
