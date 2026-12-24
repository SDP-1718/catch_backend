package com.sdp.catchapp.domain.auth.entity;

import com.sdp.catchapp.domain.auth.enums.AuthStatus;
import org.jspecify.annotations.Nullable;

/** 인증에 필요한 세션 정보만 조회한다. 원본 토큰과 카카오 식별자는 요청에 전달하지 않는다. */
public record AuthSession(
		long id,
		@Nullable Long memberId,
		@Nullable String suggestedNickname,
		@Nullable String profileImageUrl
) {
	public AuthStatus status() {
		return memberId == null ? AuthStatus.ONBOARDING : AuthStatus.MEMBER;
	}

	@Override
	public String toString() {
		return "AuthSession[status=" + status() + "]";
	}
}
