package com.sdp.catchapp.domain.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.sdp.catchapp.domain.auth.entity.AuthSession;
import com.sdp.catchapp.domain.auth.enums.AuthStatus;
import org.jspecify.annotations.Nullable;

public final class AuthResDTO {

	private AuthResDTO() {
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Login(
			String token,
			@JsonProperty("isNewMember") boolean isNewMember,
			AuthStatus status,
			@Nullable Long memberId,
			@Nullable String suggestedNickname,
			@Nullable String profileImageUrl
	) {
		public static Login of(String token, AuthSession session) {
			return new Login(token, session.status() == AuthStatus.ONBOARDING, session.status(),
					session.memberId(), session.suggestedNickname(), session.profileImageUrl());
		}

		@Override
		public String toString() {
			return "Login[status=" + status + "]";
		}
	}

	@JsonInclude(JsonInclude.Include.ALWAYS)
	public record Session(
			AuthStatus status,
			@Nullable Long memberId,
			@Nullable String suggestedNickname,
			@Nullable String profileImageUrl
	) {
		public static Session from(AuthSession session) {
			return new Session(session.status(), session.memberId(), session.suggestedNickname(), session.profileImageUrl());
		}
	}
}
