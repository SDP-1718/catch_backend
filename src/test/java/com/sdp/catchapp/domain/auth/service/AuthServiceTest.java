package com.sdp.catchapp.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AuthServiceTest {

	@Test
	void removesCompositeEmojiWithoutRemovingOrdinaryNumbersOrSpecialCharacters() {
		assertThat(AuthService.suggestNickname("  👩🏻‍💻애옹1#*🇰🇷1️⃣❤️  ")).isEqualTo("애옹1#*");
		assertThat(AuthService.suggestNickname("🐱 ")).isNull();
		assertThat(AuthService.suggestNickname(null)).isNull();
	}

	@Test
	void trimsThenLimitsToTwentyUnicodeCharacters() {
		String name = "가".repeat(19) + "𠀀";
		assertThat(AuthService.suggestNickname(" 😄 " + name + "나")).isEqualTo(name);
	}
}
