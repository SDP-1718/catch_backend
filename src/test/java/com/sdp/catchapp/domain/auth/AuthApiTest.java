package com.sdp.catchapp.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sdp.catchapp.domain.auth.exception.AuthErrorCode;
import com.sdp.catchapp.domain.auth.service.AuthService;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.infra.kakao.KakaoClient;
import com.sdp.catchapp.infra.kakao.KakaoProfile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = "catch.auth.session-ttl=2h")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Import(AuthApiTest.MemberOnlyController.class)
class AuthApiTest {

	private static final String LOGIN = "/api/v1/auth/kakao";
	private static final String SESSION = "/api/v1/auth/session";
	private static final String LOGOUT = "/api/v1/auth/logout";
	private static final String MEMBER_ONLY = "/api/v1/test/member-id";

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	AuthService service;

	@MockitoBean
	KakaoClient kakao;

	@BeforeEach
	void reset() {
		jdbc.update("delete from auth_session");
		jdbc.update("delete from member");
	}

	@Test
	void newLoginStoresOnlyHashedTokenAndNeverCreatesMember() throws Exception {
		when(kakao.getProfile("one")).thenReturn(new KakaoProfile(123L, " 👩‍💻재미😀 ", "https://example.com/p.png"));
		String token = token(login("one")
				.andExpect(jsonPath("$.result.isNewMember").value(true))
				.andExpect(jsonPath("$.result.status").value("ONBOARDING"))
				.andExpect(jsonPath("$.result.memberId").value(nullValue()))
				.andExpect(jsonPath("$.result.suggestedNickname").value("재미"))
				.andExpect(jsonPath("$.result.profileImageUrl").value("https://example.com/p.png")));
		assertThat(jdbc.queryForObject("select token_hash from auth_session", String.class))
				.matches("[0-9a-f]{64}").isNotEqualTo(token);

		jdbc.update("update auth_session set expires_at = now() + interval '1 minute'");
		session(token).andExpect(status().isOk()).andExpect(content().json("""
				{
				  "isSuccess":true, "code":"GET_AUTH_SESSION_SUCCESS", "message":"로그인 상태 조회에 성공했습니다.",
				  "result":{"status":"ONBOARDING","memberId":null,"suggestedNickname":"재미",
				            "profileImageUrl":"https://example.com/p.png"}
				}
				""", JsonCompareMode.STRICT));
		assertThat(jdbc.queryForObject(
				"select extract(epoch from expires_at - now())::int from auth_session", Integer.class))
				.isBetween(7100, 7200);
		mvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MEMBER_REQUIRED"));

		logout(token).andExpect(status().isNoContent()).andExpect(content().string(""));
		assertThat(jdbc.queryForObject("select count(*) from member", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from auth_session", Integer.class)).isZero();
	}

	@Test
	void existingMemberUsesLocalIdAndWithdrawalRevokesAllSessions() throws Exception {
		jdbc.update("insert into member(id, kakao_id, nickname) values (42, 123, '기존회원')");
		when(kakao.getProfile("one")).thenReturn(new KakaoProfile(123L, "초기값", "https://example.com/img"));
		String token = token(login("one")
				.andExpect(jsonPath("$.result.isNewMember").value(false))
				.andExpect(jsonPath("$.result.status").value("MEMBER"))
				.andExpect(jsonPath("$.result.memberId").value(42)));
		session(token).andExpect(status().isOk()).andExpect(content().json("""
				{
				  "isSuccess":true, "code":"GET_AUTH_SESSION_SUCCESS", "message":"로그인 상태 조회에 성공했습니다.",
				  "result":{"status":"MEMBER","memberId":42,"suggestedNickname":null,"profileImageUrl":null}
				}
				""", JsonCompareMode.STRICT));
		mvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk()).andExpect(content().string("42"));

		String second = loginForSameAccount("two");
		jdbc.update("delete from member where id = 42");
		assertInvalid(session(token));
		assertInvalid(session(second));
		loginForSameAccount("three");
		assertThat(jdbc.queryForObject("select member_id from auth_session", Long.class)).isNull();
	}

	@Test
	void logoutOnlyInvalidatesThePresentedToken() throws Exception {
		String browser = loginForSameAccount("browser");
		String app = loginForSameAccount("app");
		assertThat(browser).isNotEqualTo(app);
		logout(browser).andExpect(status().isNoContent()).andExpect(content().string(""));
		assertInvalid(logout(browser));
		assertInvalid(session(browser));
		session(app).andExpect(status().isOk());
	}

	@Test
	void onlyOneConcurrentLogoutSucceeds() throws Exception {
		String token = loginForSameAccount("one");
		Callable<Integer> logoutRequest = () -> logout(token).andReturn().getResponse().getStatus();
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var results = executor.invokeAll(List.of(logoutRequest, logoutRequest));
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(204, 401);
		}
		assertInvalid(session(token));
	}

	@Test
	void expiredSessionCannotBeRenewedAndCleanupLeavesOtherSessionsIntact() throws Exception {
		String expired = loginForSameAccount("expired");
		jdbc.update("update auth_session set expires_at = now()");
		String valid = loginForSameAccount("valid");
		assertInvalid(session(expired));
		assertInvalid(logout(expired));
		service.removeExpiredSessions();
		assertThat(jdbc.queryForObject("select count(*) from auth_session", Integer.class)).isOne();
		session(valid).andExpect(status().isOk());
	}

	@Test
	void keepsHealthPublicAndUnrelatedRoutesProtected() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
		mvc.perform(get("/outside-api")).andExpect(status().isForbidden());
		assertInvalid(mvc.perform(get(MEMBER_ONLY)));
	}

	@Test
	void missingUnknownMalformedOrDuplicateTokensAreRejected() throws Exception {
		assertInvalid(mvc.perform(get(SESSION)));
		assertInvalid(mvc.perform(post(LOGOUT)));
		assertInvalid(session("x".repeat(43)));
		assertInvalid(session("bad"));
		String token = loginForSameAccount("one");
		assertInvalid(mvc.perform(get(SESSION).header(HttpHeaders.AUTHORIZATION, "Basic " + token)));
		assertInvalid(mvc.perform(get(SESSION).header(HttpHeaders.AUTHORIZATION, "Bearer " + token, "Bearer " + token)));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "{", "{}", "{\"code\":null}", "{\"code\":\"  \"}",
			"{\"code\":12}", "{\"code\":true}", "{\"code\":[]}"})
	void invalidInputDoesNotCallKakao(String body) throws Exception {
		mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
		verifyNoInteractions(kakao);
	}

	@Test
	void kakaoErrorsDoNotCreateSessions() throws Exception {
		when(kakao.getProfile("used")).thenThrow(new BusinessException(AuthErrorCode.INVALID_KAKAO_CODE));
		when(kakao.getProfile("down")).thenThrow(new BusinessException(AuthErrorCode.KAKAO_UNAVAILABLE));
		login("used").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_KAKAO_CODE"));
		login("down").andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("KAKAO_UNAVAILABLE"));
		assertThat(jdbc.queryForObject("select count(*) from auth_session", Integer.class)).isZero();
	}

	private String loginForSameAccount(String code) throws Exception {
		when(kakao.getProfile(code)).thenReturn(new KakaoProfile(123L, null, null));
		return token(login(code));
	}

	private ResultActions login(String code) throws Exception {
		return mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"" + code + "\"}"));
	}

	private String token(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk())
				.andExpect(header().doesNotExist("Set-Cookie"))
				.andExpect(jsonPath("$.code").value("LOGIN_WITH_KAKAO_SUCCESS"))
				.andExpect(jsonPath("$.result.token", matchesPattern("[0-9A-Za-z_-]{43}")))
				.andExpect(jsonPath("$.result.kakaoId").doesNotExist())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(body, "$.result.token");
	}

	private ResultActions session(String token) throws Exception {
		return mvc.perform(get(SESSION).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private ResultActions logout(String token) throws Exception {
		return mvc.perform(post(LOGOUT).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private void assertInvalid(ResultActions actions) throws Exception {
		actions.andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"))
				.andExpect(content().json("""
						{"isSuccess":false,"code":"INVALID_SESSION","message":"로그인 정보가 없거나 만료되었습니다.","result":null}
						""", JsonCompareMode.STRICT));
	}

	@RestController
	static class MemberOnlyController {

		@GetMapping(MEMBER_ONLY)
		Long getMemberId(@AuthenticationPrincipal Long memberId) {
			return memberId;
		}
	}
}
