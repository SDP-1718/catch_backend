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

import com.sdp.catchapp.domain.tournament.service.TournamentDecisionReader;
import com.sdp.catchapp.domain.tournament.service.TournamentResultReader;
import com.sdp.catchapp.domain.tournament.service.WishCardReader;
import com.sdp.catchapp.domain.tournament.service.WishCardSnapshot;
import com.sdp.catchapp.domain.wish.enums.WishCategory;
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
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class TournamentApiTestSupport {

	static final String URL = "/api/v1/tournaments";
	static final long MEMBER_ID = 1L;
	static final long OTHER_MEMBER_ID = 2L;
	static final Instant NOW = Instant.parse("2026-12-18T09:10:00.123Z");

	// 하위 테스트 클래스가 같은 컨텍스트를 재사용하므로, 컨테이너 수명은 JUnit 이 아니라 Spring 컨텍스트에 맡긴다.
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

	@MockitoBean
	TournamentResultReader tournamentResultReader;

	@MockitoBean
	TournamentDecisionReader tournamentDecisionReader;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("delete from tournament_candidate");
		jdbcTemplate.update("delete from tournament");
		given(wishCardReader.findAllByIdsForUpdate(anyCollection())).willAnswer(invocation -> {
			java.util.Collection<Long> ids = invocation.getArgument(0);
			return ids.stream().filter(WISH_CARDS::containsKey).map(WISH_CARDS::get).toList();
		});
	}

	static final Map<Long, WishCardSnapshot> WISH_CARDS = Map.of(
			301L, wishCard(301L, MEMBER_ID, true),
			302L, wishCard(302L, MEMBER_ID, true),
			303L, wishCard(303L, MEMBER_ID, false),
			305L, wishCard(305L, MEMBER_ID, true),
			900L, wishCard(900L, OTHER_MEMBER_ID, true)
	);

	private static WishCardSnapshot wishCard(Long id, Long ownerId, boolean selectable) {
		return new WishCardSnapshot(id, ownerId, selectable, "위시 " + id, 120_000,
				"wish/" + id + ".png", WishCategory.FASHION, "따뜻해요", null);
	}

	static final String SCREENSHOT = """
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

	ResultActions create(UUID key, String body) throws Exception {
		return create(MEMBER_ID, key, body);
	}

	ResultActions create(long memberId, UUID key, String body) throws Exception {
		return mockMvc.perform(post(URL)
				.with(csrf())
				.with(authentication(new UsernamePasswordAuthenticationToken(memberId, null, List.of())))
				.header("Idempotency-Key", key.toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	static String body(String title, String wishCardIds, String... screenshots) {
		return """
				{"title": %s, "mode": "BEST", "wishCardIds": %s, "screenshotCandidates": [%s]}
				""".formatted(title, wishCardIds, String.join(",", screenshots));
	}

	static UsernamePasswordAuthenticationToken member(long memberId) {
		return new UsernamePasswordAuthenticationToken(memberId, null, List.of());
	}

	long candidateId(long tournamentId, int displayOrder) {
		return jdbcTemplate.queryForObject(
				"select id from tournament_candidate where tournament_id = ? and display_order = ?",
				Long.class, tournamentId, displayOrder);
	}

	static String screenshot(String productName) {
		return """
				{"imageKey": "tournament/screenshot/%s.png", "productName": "%s", "price": 10000}
				""".formatted(productName.hashCode(), productName);
	}

	long createdTournamentId(String body) throws Exception {
		create(UUID.randomUUID(), body).andExpect(status().isCreated());
		return jdbcTemplate.queryForObject("select max(id) from tournament", Long.class);
	}
}
