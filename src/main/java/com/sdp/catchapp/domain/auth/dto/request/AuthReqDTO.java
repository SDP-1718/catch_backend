package com.sdp.catchapp.domain.auth.dto.request;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthReqDTO {

	private AuthReqDTO() {
	}

	public record KakaoLogin(@NotBlank @Size(max = 2048) String code) {

		// Jackson의 숫자·불리언 → 문자열 자동 변환을 인가 코드에는 허용하지 않는다.
		@JsonCreator
		public static KakaoLogin from(@JsonProperty("code") Object code) {
			return new KakaoLogin(code instanceof String value ? value : null);
		}

		@Override
		public String toString() {
			return "KakaoLogin[code=***]";
		}
	}
}
