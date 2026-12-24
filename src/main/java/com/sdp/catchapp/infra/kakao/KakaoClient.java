package com.sdp.catchapp.infra.kakao;

import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.INVALID_KAKAO_CODE;
import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.KAKAO_UNAVAILABLE;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.sdp.catchapp.global.exception.BusinessException;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class KakaoClient {

	private final RestClient client;
	private final Settings settings;

	KakaoClient(RestClient client, Settings settings) {
		this.client = client;
		this.settings = settings;
	}

	public KakaoProfile getProfile(String code) {
		if (!StringUtils.hasText(settings.clientId()) || !StringUtils.hasText(settings.redirectUri())) {
			throw new BusinessException(KAKAO_UNAVAILABLE);
		}
		try {
			String accessToken = exchangeCode(code);
			User user = client.get()
					.uri("https://kapi.kakao.com/v2/user/me?secure_resource=true&property_keys={keys}",
							"[\"kakao_account.profile\"]")
					.headers(headers -> headers.setBearerAuth(accessToken))
					.accept(MediaType.APPLICATION_JSON)
					.retrieve()
					.body(User.class);
			if (user == null || user.id() == null || user.id() <= 0) {
				throw new BusinessException(KAKAO_UNAVAILABLE);
			}
			Profile profile = user.account() == null ? null : user.account().profile();
			return new KakaoProfile(user.id(), profile == null ? null : profile.nickname(),
					profile == null || profile.defaultImage() ? null : profile.imageUrl());
		} catch (RestClientException ex) {
			// 카카오 오류 본문에 인가 코드가 포함될 수 있어 원본 예외를 로그로 전달하지 않는다.
			throw new BusinessException(KAKAO_UNAVAILABLE);
		}
	}

	private String exchangeCode(String code) {
		var form = new LinkedMultiValueMap<String, String>();
		form.add("grant_type", "authorization_code");
		form.add("client_id", settings.clientId());
		form.add("redirect_uri", settings.redirectUri());
		form.add("code", code);
		if (StringUtils.hasText(settings.clientSecret())) {
			form.add("client_secret", settings.clientSecret());
		}

		try {
			Token token = client.post()
					.uri("https://kauth.kakao.com/oauth/token")
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.accept(MediaType.APPLICATION_JSON)
					.body(form)
					.retrieve()
					.body(Token.class);
			if (token == null || !StringUtils.hasText(token.value())) {
				throw new BusinessException(KAKAO_UNAVAILABLE);
			}
			return token.value();
		} catch (HttpClientErrorException.BadRequest ex) {
			KakaoError error = ex.getResponseBodyAs(KakaoError.class);
			if (error != null && ("KOE320".equals(error.code())
					|| (error.code() == null && "invalid_grant".equals(error.error())))) {
				throw new BusinessException(INVALID_KAKAO_CODE);
			}
			throw new BusinessException(KAKAO_UNAVAILABLE);
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Token(@JsonProperty("access_token") String value) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record KakaoError(@JsonProperty("error_code") String code, String error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record User(Long id, @JsonProperty("kakao_account") Account account) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Account(Profile profile) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Profile(String nickname, @JsonProperty("profile_image_url") String imageUrl,
			@JsonProperty("is_default_image") boolean defaultImage) {
	}

	@ConfigurationProperties("catch.auth.kakao")
	record Settings(String clientId, String clientSecret, String redirectUri) {
		@Override
		public String toString() {
			return "KakaoSettings[redacted]";
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(Settings.class)
	static class Config {

		@Bean
		KakaoClient kakaoClient(Settings settings) {
			HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(1500)).build();
			var factory = new JdkClientHttpRequestFactory(http);
			factory.setReadTimeout(Duration.ofSeconds(3));
			return new KakaoClient(RestClient.builder().requestFactory(factory).build(), settings);
		}
	}
}
