package com.sdp.catchapp.domain.tournament;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TournamentCreateApiTest extends TournamentApiTestSupport {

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
	void rejectsCategoryOutsideFixedList() throws Exception {
		for (String category : List.of("SHOES", "fashion")) {
			create(UUID.randomUUID(), body("\"카테고리\"", "[301]", """
					{"imageKey": "k.png", "productName": "컵", "price": 1000, "category": "%s"}
					""".formatted(category)))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("TOURNAMENT_INVALID_CANDIDATE_INFO"));
		}
		for (String category : List.of("FASHION", "ELECTRONICS", "BEAUTY", "FOOD", "LIVING", "ETC")) {
			create(UUID.randomUUID(), body("\"" + category + "\"", "[]", """
					{"imageKey": "k.png", "productName": "컵", "price": 1000, "category": "%s"}
					""".formatted(category), SCREENSHOT))
					.andExpect(status().isCreated());
		}
	}

	@Test
	void allowsEndingRightAfterCreation() throws Exception {
		long id = createdTournamentId(body("\"바로 끝내기\"", "[]", SCREENSHOT, SCREENSHOT));

		// 조기 종료는 종료 시각을 지금으로 바꾼다. 생성과 같은 초여도 DB 제약에 걸리지 않아야 한다.
		jdbcTemplate.update("update tournament set end_at = created_at where id = ?", id);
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
						.with(authentication(member(MEMBER_ID)))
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
