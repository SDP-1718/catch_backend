package com.sdp.catchapp.domain.tournament;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdp.catchapp.domain.tournament.service.WishCardReader;
import com.sdp.catchapp.domain.tournament.service.WishCardSnapshot;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class TournamentCreateApiTest {

	private static final String URL = "/api/v1/tournaments";
	private static final long MEMBER_ID = 1L;
	private static final long OTHER_MEMBER_ID = 2L;
	private static final Instant NOW = Instant.parse("2026-12-18T09:10:00.123Z");

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
			.withDatabaseName("catch_test");

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		@Primary
		Clock fixedClock() {
			return Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
		}
	}

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@MockitoBean
	WishCardReader wishCardReader;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("delete from tournament_candidate");
		jdbcTemplate.update("delete from tournament");
		given(wishCardReader.findAllByIdsForUpdate(anyCollection())).willAnswer(invocation -> {
			java.util.Collection<Long> ids = invocation.getArgument(0);
			return ids.stream().filter(WISH_CARDS::containsKey).map(WISH_CARDS::get).toList();
		});
	}

	private static final Map<Long, WishCardSnapshot> WISH_CARDS = Map.of(
			301L, wishCard(301L, MEMBER_ID, true),
			302L, wishCard(302L, MEMBER_ID, true),
			303L, wishCard(303L, MEMBER_ID, false),
			305L, wishCard(305L, MEMBER_ID, true),
			900L, wishCard(900L, OTHER_MEMBER_ID, true)
	);

	private static WishCardSnapshot wishCard(Long id, Long ownerId, boolean selectable) {
		return new WishCardSnapshot(id, ownerId, selectable, "위시 " + id, 120_000,
				"wish/" + id + ".png", "FASHION", "따뜻해요", null);
	}

	private static final String SCREENSHOT = """
			{
			  "imageKey": "tournament/screenshot/2026/12/18/a1b2c3.png",
			  "crop": {"x": 0.12, "y": 0.30, "scale": 1.5},
			  "productName": "경량 패딩 조끼",
			  "price": 59000,
			  "category": "FASHION",
			  "reasonToBuy": "이너로 입기 좋아요",
			  "reasonToReconsider": "비슷한 조끼가 이미 있어요"
			}
			""";

	private ResultActions create(UUID key, String body) throws Exception {
		return create(MEMBER_ID, key, body);
	}

	private ResultActions create(long memberId, UUID key, String body) throws Exception {
		return mockMvc.perform(post(URL)
				.with(csrf())
				.with(authentication(new UsernamePasswordAuthenticationToken(memberId, null, List.of())))
				.header("Idempotency-Key", key.toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	private static String body(String title, String wishCardIds, String... screenshots) {
		return """
				{"title": %s, "mode": "BEST", "wishCardIds": %s, "screenshotCandidates": [%s]}
				""".formatted(title, wishCardIds, String.join(",", screenshots));
	}

	@Test
	void createsTournamentWithWishCardAndScreenshotCandidates() throws Exception {
		create(UUID.randomUUID(), body("\"  겨울 패딩 뭐 살까  \"", "[301, 302, 305]", SCREENSHOT))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.isSuccess").value(true))
				.andExpect(jsonPath("$.code").value("CREATED"))
				.andExpect(jsonPath("$.result.tournamentId").isNumber())
				.andExpect(jsonPath("$.result.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.result.shareToken").value(org.hamcrest.Matchers.matchesPattern("[0-9A-Za-z]{12}")))
				.andExpect(jsonPath("$.result.shareUrl").value(org.hamcrest.Matchers.startsWith("https://example.com/t/")))
				.andExpect(jsonPath("$.result.candidateCount").value(4))
				.andExpect(jsonPath("$.result.createdAt").value("2026-12-18T18:10:00+09:00"))
				.andExpect(jsonPath("$.result.endAt").value("2026-12-23T18:10:00+09:00"));

		assertThat(jdbcTemplate.queryForObject("select title from tournament", String.class))
				.isEqualTo("겨울 패딩 뭐 살까");
		assertThat(jdbcTemplate.queryForList(
				"select coalesce(wish_card_id, -1) from tournament_candidate order by display_order", Long.class))
				.containsExactly(301L, 302L, 305L, -1L);
		Map<String, Object> screenshot = jdbcTemplate.queryForMap(
				"select * from tournament_candidate where source = 'SCREENSHOT'");
		assertThat(screenshot).containsEntry("product_name", "경량 패딩 조끼")
				.containsEntry("price", 59000)
				.containsEntry("crop_scale", 1.5);
	}

	@Test
	void screenshotOnlyTournamentDoesNotTouchWishCards() throws Exception {
		create(UUID.randomUUID(), """
				{"title": "캡처만", "mode": "WORST", "screenshotCandidates": [%s, {"imageKey": "k.png", "productName": "머그컵", "price": 12000}]}
				""".formatted(SCREENSHOT))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.result.candidateCount").value(2));

		verify(wishCardReader, never()).findAllByIdsForUpdate(anyCollection());
		assertThat(jdbcTemplate.queryForList(
				"select category from tournament_candidate order by display_order", String.class))
				.containsExactly("FASHION", "ETC");
	}

	@Test
	void sameIdempotencyKeyReturnsFirstTournament() throws Exception {
		UUID key = UUID.randomUUID();
		String first = create(key, body("\"겨울 패딩\"", "[301]", SCREENSHOT))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		// 첫 요청에서 301 이 이 토너먼트에 들어갔지만, 같은 키의 재전송은 409 가 아니라 같은 결과여야 한다.
		String second = create(key, body("\"겨울 패딩\"", "[301]", SCREENSHOT))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		assertThat(second).isEqualTo(first);
		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isEqualTo(1);
	}

	@Test
	void rejectsWishCardAlreadyInAnotherInProgressTournament() throws Exception {
		create(UUID.randomUUID(), body("\"첫 번째\"", "[301, 302]")).andExpect(status().isCreated());

		create(UUID.randomUUID(), body("\"두 번째\"", "[305, 302, 303, 404]"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.isSuccess").value(false))
				.andExpect(jsonPath("$.code").value("TOURNAMENT_CANDIDATE_UNAVAILABLE"))
				.andExpect(jsonPath("$.result.unavailableWishCardIds").value(org.hamcrest.Matchers.contains(302, 303, 404)));

		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isEqualTo(1);
	}

	@Test
	void wishCardInEndedTournamentCanBeUsedAgain() throws Exception {
		create(UUID.randomUUID(), body("\"첫 번째\"", "[301, 302]")).andExpect(status().isCreated());
		jdbcTemplate.update("update tournament set created_at = created_at - interval '6 days', end_at = end_at - interval '6 days'");

		create(UUID.randomUUID(), body("\"두 번째\"", "[301, 302]")).andExpect(status().isCreated());
	}

	@Test
	void rejectsOtherMembersWishCard() throws Exception {
		create(UUID.randomUUID(), body("\"남의 것\"", "[301, 900]"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("WISH_CARD_FORBIDDEN"));
	}

	@Test
	void rejectsInvalidTitle() throws Exception {
		for (String title : List.of("null", "\"   \"", "\"" + "가".repeat(21) + "\"")) {
			create(UUID.randomUUID(), body(title, "[301, 302]"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("TOURNAMENT_INVALID_TITLE"));
		}
		create(UUID.randomUUID(), body("\"" + "가".repeat(19) + "😀\"", "[301, 302]"))
				.andExpect(status().isCreated());
	}

	@Test
	void rejectsInvalidCandidateCount() throws Exception {
		create(UUID.randomUUID(), body("\"하나\"", "[301]"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOURNAMENT_INVALID_CANDIDATE_COUNT"));
		String nine = String.join(",", java.util.Collections.nCopies(7, SCREENSHOT));
		create(UUID.randomUUID(), body("\"아홉\"", "[301, 302]", nine))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOURNAMENT_INVALID_CANDIDATE_COUNT"));
	}

	@Test
	void rejectsInvalidScreenshotInfo() throws Exception {
		List<String> invalid = List.of(
				"{\"imageKey\": \"k.png\", \"productName\": \"  \", \"price\": 1000}",
				"{\"imageKey\": \"k.png\", \"productName\": \"" + "가".repeat(41) + "\", \"price\": 1000}",
				"{\"imageKey\": \"k.png\", \"productName\": \"컵\", \"price\": 0}",
				"{\"imageKey\": \"k.png\", \"productName\": \"컵\", \"price\": 100000000}",
				"{\"imageKey\": \"k.png\", \"productName\": \"컵\", \"price\": 1000, \"reasonToBuy\": \"" + "가".repeat(51) + "\"}",
				"{\"imageKey\": \"k.png\", \"productName\": \"컵\", \"price\": 1000, \"crop\": {\"x\": 1.2, \"y\": 0, \"scale\": 1}}",
				"{\"imageKey\": \"k.png\", \"productName\": \"컵\", \"price\": 1000, \"crop\": {\"x\": 0, \"y\": 0, \"scale\": 3.5}}",
				"{\"imageKey\": \"  \", \"productName\": \"컵\", \"price\": 1000}");
		for (String screenshot : invalid) {
			create(UUID.randomUUID(), body("\"잘못된 후보\"", "[301]", screenshot))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("TOURNAMENT_INVALID_CANDIDATE_INFO"));
		}
		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isZero();
	}

	@Test
	void rejectsMalformedRequests() throws Exception {
		create(UUID.randomUUID(), body("\"중복\"", "[301, 301]"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		create(UUID.randomUUID(), "{\"title\": \"모드 없음\", \"wishCardIds\": [301, 302]}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(post(URL)
						.with(csrf())
						.with(authentication(new UsernamePasswordAuthenticationToken(MEMBER_ID, null, List.of())))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body("\"키 없음\"", "[301, 302]")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void rejectsAnonymousRequest() throws Exception {
		mockMvc.perform(post(URL)
						.with(csrf())
						.header("Idempotency-Key", UUID.randomUUID().toString())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body("\"익명\"", "[301, 302]")))
				.andExpect(status().isUnauthorized());
	}
}
