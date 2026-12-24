package com.sdp.catchapp.domain.auth.service;

import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.INVALID_SESSION;

import com.sdp.catchapp.domain.auth.dto.response.AuthResDTO;
import com.sdp.catchapp.domain.auth.entity.AuthSession;
import com.sdp.catchapp.domain.auth.repository.AuthSessionRepository;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.infra.kakao.KakaoClient;
import com.sdp.catchapp.infra.kakao.KakaoProfile;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
	private static final Pattern GRAPHEME = Pattern.compile("\\X");

	private final KakaoClient kakaoClient;
	private final AuthSessionRepository sessions;

	public AuthResDTO.Login loginWithKakao(String code) {
		KakaoProfile profile = kakaoClient.getProfile(code);
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		AuthSession session = sessions.create(hash(token), profile.id(),
				suggestNickname(profile.nickname()), profile.imageUrl());
		return AuthResDTO.Login.of(token, session);
	}

	public Optional<AuthSession> authenticate(String token) {
		if (!TOKEN.matcher(token).matches()) {
			return Optional.empty();
		}
		return sessions.renew(hash(token));
	}

	public void logout(AuthSession session) {
		if (!sessions.delete(session.id())) {
			throw new BusinessException(INVALID_SESSION);
		}
	}

	@Scheduled(fixedDelayString = "PT1H")
	public void removeExpiredSessions() {
		sessions.deleteExpired();
	}

	private static String hash(String token) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	// 복합 이모지의 결합 문자나 피부색이 남지 않도록 글자 단위로 제거한다.
	static @Nullable String suggestNickname(@Nullable String nickname) {
		if (nickname == null) {
			return null;
		}
		StringBuilder value = new StringBuilder();
		var matcher = GRAPHEME.matcher(nickname);
		while (matcher.find()) {
			String part = matcher.group();
			if (part.codePoints().noneMatch(c -> (c > 127 && Character.isEmoji(c)) || c == 0x20E3)) {
				value.append(part);
			}
		}
		String result = value.toString().strip();
		if (result.isEmpty()) {
			return null;
		}
		return result.codePointCount(0, result.length()) > 20
				? result.substring(0, result.offsetByCodePoints(0, 20)).stripTrailing() : result;
	}
}
