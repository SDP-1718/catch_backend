package com.sdp.catchapp.domain.wish.exception;

import com.sdp.catchapp.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum WishErrorCode implements ErrorCode {

	WISH_CARD_FORBIDDEN(HttpStatus.FORBIDDEN, "본인의 위시카드가 아닙니다.");

	private final HttpStatus httpStatus;
	private final String message;

	@Override
	public String getCode() {
		return name();
	}
}
