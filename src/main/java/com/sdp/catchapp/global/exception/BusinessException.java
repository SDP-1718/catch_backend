package com.sdp.catchapp.global.exception;

import java.util.Objects;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;

	/**
	 * 실패 응답의 result 에 그대로 담기는 값. 클라이언트가 후속 처리에 필요한 정보가 있을 때만 사용한다.
	 */
	private final @Nullable Object result;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, null, null);
	}

	public BusinessException(ErrorCode errorCode, Throwable cause) {
		this(errorCode, null, cause);
	}

	protected BusinessException(ErrorCode errorCode, @Nullable Object result, @Nullable Throwable cause) {
		super(Objects.requireNonNull(errorCode, "errorCode must not be null").getMessage(), cause);
		this.errorCode = errorCode;
		this.result = result;
	}
}
