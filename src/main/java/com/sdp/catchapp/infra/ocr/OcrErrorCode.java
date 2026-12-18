package com.sdp.catchapp.infra.ocr;

import com.sdp.catchapp.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum OcrErrorCode implements ErrorCode {

	OCR_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "이미지 문자 인식 시간이 초과되었습니다."),
	OCR_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "일시적으로 이미지 문자 인식을 이용할 수 없습니다."),
	OCR_FAILED(HttpStatus.BAD_GATEWAY, "이미지에서 문자를 읽지 못했습니다.");

	private final HttpStatus httpStatus;
	private final String message;

	@Override
	public String getCode() {
		return name();
	}
}
