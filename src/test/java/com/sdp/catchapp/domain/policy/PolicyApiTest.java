package com.sdp.catchapp.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class PolicyApiTest {

	private static final String BASE = "/api/v1/policies";
	private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void listsOnlyCurrentMetadataInSignupOrderWithoutAuthentication() throws Exception {
		insert("PRIVACY_POLICY", "개인정보 처리방침", "1.0", today.minusDays(8), "MY 본문");
		insert("PRIVACY_CONSENT", "개인정보 수집·이용 동의", "2.0", today.minusDays(1), "가입 본문");
		insert("TERMS", "서비스 이용약관", "10.0", today, "현재 전문");
		insert("TERMS", "이전 약관", "9.0", today.minusDays(1), "이전 전문");
		insert("TERMS", "다음 약관", "11.0", today.plusDays(1), "미래 전문");

		mvc.perform(get(BASE))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{
						  "isSuccess":true, "code":"LIST_POLICIES_SUCCESS", "message":"약관 및 정책 목록 조회에 성공했습니다.",
						  "result":{"items":[
						    {"policyType":"TERMS","title":"서비스 이용약관","version":"10.0",
						     "effectiveDate":"%s","requiredForSignup":true},
						    {"policyType":"PRIVACY_CONSENT","title":"개인정보 수집·이용 동의","version":"2.0",
						     "effectiveDate":"%s","requiredForSignup":true},
						    {"policyType":"PRIVACY_POLICY","title":"개인정보 처리방침","version":"1.0",
						     "effectiveDate":"%s","requiredForSignup":false}
						  ]}
						}
						""".formatted(today, today.minusDays(1), today.minusDays(8)), JsonCompareMode.STRICT));
	}

	@Test
	void detailIncludesUnabridgedTextAndSelectsByEffectiveDate() throws Exception {
		insert("TERMS", "서비스 이용약관", "1.1", today, "첫 번째 조항\n\n두 번째 조항");
		insert("TERMS", "구버전", "9.9", today.minusDays(2), "구버전 본문");
		insert("TERMS", "미시행", "1.2", today.plusDays(1), "미시행 본문");

		mvc.perform(get(BASE + "/TERMS").header(HttpHeaders.AUTHORIZATION, "Bearer expired"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{
						  "isSuccess":true, "code":"GET_POLICY_SUCCESS", "message":"약관 및 정책 상세 조회에 성공했습니다.",
						  "result":{"policyType":"TERMS","title":"서비스 이용약관","version":"1.1",
						            "effectiveDate":"%s","requiredForSignup":true,"content":"첫 번째 조항\\n\\n두 번째 조항"}
						}
						""".formatted(today), JsonCompareMode.STRICT));
	}

	@Test
	void readsSignupConsentAndPrivacyPolicySeparatelyWithoutWriting() throws Exception {
		insert("PRIVACY_POLICY", "개인정보 처리방침", "v1", today, "MY 본문");
		insert("PRIVACY_CONSENT", "개인정보 수집·이용 동의", "v1", today, "가입 본문");
		for (int i = 0; i < 2; i++) {
			mvc.perform(get(BASE + "/PRIVACY_CONSENT"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.result.content").value("가입 본문"))
					.andExpect(jsonPath("$.result.requiredForSignup").value(true));
			mvc.perform(get(BASE + "/PRIVACY_POLICY"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.result.content").value("MY 본문"))
					.andExpect(jsonPath("$.result.requiredForSignup").value(false));
		}
		assertThat(jdbc.queryForObject("select count(*) from policy_document", Integer.class)).isEqualTo(2);
		assertThat(jdbc.queryForObject("select count(*) from auth_session", Integer.class)).isZero();
	}

	@Test
	void excludesFutureDocumentsAndDoesNotReplaceMissingConsentWithPrivacyPolicy() throws Exception {
		insert("PRIVACY_CONSENT", "동의서", "v2", today.plusDays(1), "미시행");
		mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$.result.items").isEmpty());
		insert("PRIVACY_POLICY", "처리방침", "v1", today, "MY 본문");
		mvc.perform(get(BASE + "/PRIVACY_CONSENT")).andExpect(status().isNotFound())
				.andExpect(content().json("""
						{"isSuccess":false,"code":"POLICY_NOT_FOUND","message":"시행 중인 문서가 없습니다.","result":null}
						""", JsonCompareMode.STRICT));
		mvc.perform(get(BASE + "/TERMS")).andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@ValueSource(strings = {"AGE_CONFIRMATION", "terms", "MARKETING", "1"})
	void rejectsUnknownDocumentTypes(String type) throws Exception {
		mvc.perform(get(BASE + "/{type}", type))
				.andExpect(status().isBadRequest())
				.andExpect(content().json("""
						{"isSuccess":false,"code":"INVALID_POLICY_TYPE","message":"지원하지 않는 문서 종류입니다.","result":null}
						""", JsonCompareMode.STRICT));
	}

	@Test
	void exposesOnlyTheTwoReadRoutes() throws Exception {
		mvc.perform(post(BASE)).andExpect(status().isUnauthorized());
		mvc.perform(get(BASE + "/TERMS/private")).andExpect(status().isUnauthorized());
	}

	private void insert(String type, String title, String version, LocalDate date, String content) {
		jdbc.update("""
				insert into policy_document (policy_type, title, version, effective_date, content)
				values (?, ?, ?, ?, ?)
				""", type, title, version, date, content);
	}
}
