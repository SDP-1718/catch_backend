package com.sdp.catchapp.domain.tournament.service;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param shareUrlPrefix 참여 링크 앞부분. 뒤에 공유 토큰을 그대로 붙인다. 예: {@code https://example.com/t/}
 */
@Validated
@ConfigurationProperties("catch.tournament")
public record TournamentProperties(
		@NotBlank String shareUrlPrefix
) {
}
