package com.sdp.catchapp.infra.kakao;

import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.INVALID_KAKAO_CODE;
import static com.sdp.catchapp.domain.auth.exception.AuthErrorCode.KAKAO_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sdp.catchapp.global.exception.BusinessException;
import java.net.http.HttpTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class KakaoClientTest {

	private static final String TOKEN = "https://kauth.kakao.com/oauth/token";
	private static final String USER = "https://kapi.kakao.com/v2/user/me";

	private MockRestServiceServer server;
	private KakaoClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new KakaoClient(builder.build(), new KakaoClient.Settings("test-id", "test-secret",
				"https://example.com/callback"));
	}

	@Test
	void exchangesCodeOnceAndRequestsOnlyProfile() {
		server.expect(requestTo(TOKEN))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
				.andExpect(content().string(containsString("grant_type=authorization_code")))
				.andExpect(content().string(containsString("client_id=test-id")))
				.andExpect(content().string(containsString("client_secret=test-secret")))
				.andExpect(content().string(containsString("redirect_uri=https%3A%2F%2Fexample.com%2Fcallback")))
				.andExpect(content().string(containsString("code=one%2Buse%26only")))
				.andRespond(withSuccess("{\"access_token\":\"test-access\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
		server.expect(requestTo(startsWith(USER + "?secure_resource=true")))
				.andExpect(requestTo(containsString("kakao_account.profile")))
				.andExpect(requestTo(not(containsString("email"))))
				.andExpect(header("Authorization", "Bearer test-access"))
				.andRespond(withSuccess("""
						{"id": 3456789012, "kakao_account": {"profile": {
						  "nickname":"재미", "profile_image_url":"https://example.com/profile", "is_default_image":false
						}}}
						""", MediaType.APPLICATION_JSON));

		assertThat(client.getProfile("one+use&only"))
				.isEqualTo(new KakaoProfile(3456789012L, "재미", "https://example.com/profile"));
		server.verify();
	}

	@Test
	void ignoresKakaoDefaultImage() {
		profileResponse("""
				{"id":12,"kakao_account":{"profile":{"is_default_image":true,"profile_image_url":"default"}}}
				""");
		assertThat(client.getProfile("code")).isEqualTo(new KakaoProfile(12, null, null));
	}

	@Test
	void rejectsConsumedCodeWithoutPropagatingResponseBody() {
		server.expect(requestTo(TOKEN)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
				.body("{\"error\":\"invalid_grant\",\"error_code\":\"KOE320\",\"error_description\":\"sensitive\"}"));

		assertThatThrownBy(() -> client.getProfile("used"))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(INVALID_KAKAO_CODE))
				.hasNoCause().hasMessageNotContaining("sensitive");
		server.verify();
	}

	@Test
	void distinguishesMisconfigurationFromExpiredCodes() {
		server.expect(requestTo(TOKEN)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
				.body("{\"error\":\"invalid_grant\",\"error_code\":\"KOE303\"}"));
		assertUnavailable();
	}

	@Test
	void invalidErrorBodyDoesNotExposeKakaoResponse() {
		server.expect(requestTo(TOKEN)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
				.body("not-json"));
		assertUnavailable();
	}

	@Test
	void neverRetriesWhenExchangeTimesOut() {
		server.expect(requestTo(TOKEN)).andRespond(withException(new HttpTimeoutException("timeout")));
		assertUnavailable();
	}

	@ParameterizedTest
	@ValueSource(strings = {"{}", "{\"id\":-1}", "not-json", ""})
	void invalidProfileIsNotAnIdentity(String body) {
		profileResponse(body);
		assertUnavailable();
	}

	private void profileResponse(String body) {
		server.expect(requestTo(TOKEN)).andRespond(withSuccess("{\"access_token\":\"test\"}", MediaType.APPLICATION_JSON));
		server.expect(requestTo(startsWith(USER))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
	}

	private void assertUnavailable() {
		assertThatThrownBy(() -> client.getProfile("code"))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(KAKAO_UNAVAILABLE))
				.hasNoCause();
		server.verify();
	}
}
