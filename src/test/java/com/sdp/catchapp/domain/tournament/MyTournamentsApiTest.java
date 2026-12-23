package com.sdp.catchapp.domain.tournament;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdp.catchapp.domain.tournament.enums.TournamentDecisionType;
import com.sdp.catchapp.domain.tournament.service.TournamentDecision;
import com.sdp.catchapp.domain.tournament.service.TournamentResult;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class MyTournamentsApiTest extends TournamentApiTestSupport {

	private static final String MY_URL = URL + "/me";
	private static final Instant NOW_SECONDS = NOW.truncatedTo(ChronoUnit.SECONDS);

	private ResultActions getMyTournaments(long memberId) throws Exception {
		return mockMvc.perform(get(MY_URL).with(authentication(member(memberId))));
	}

	private long tournamentEndingAt(String title, Duration fromNow) throws Exception {
		long id = createdTournamentId(body("\"" + title + "\"", "[]", SCREENSHOT, SCREENSHOT, SCREENSHOT));
		Instant endAt = NOW_SECONDS.plus(fromNow);
		jdbcTemplate.update("update tournament set end_at = ?, created_at = ? where id = ?",
				Timestamp.from(endAt), Timestamp.from(endAt.minus(Duration.ofDays(5))), id);
		return id;
	}

	private static TournamentResult result(int participants, long candidateId, String productName) {
		return new TournamentResult(participants, new TournamentResult.TopCandidate(candidateId, productName, false));
	}

	@Test
	void returnsMyTournamentsWithComputedStatusInListOrder() throws Exception {
		long inProgress = tournamentEndingAt("진행 중", Duration.ofDays(5));
		long closingSoon = tournamentEndingAt("곧 끝남", Duration.ofHours(12));
		long decisionRequired = tournamentEndingAt("결정 필요", Duration.ofDays(-1));
		long endedJustNow = tournamentEndingAt("방금 끝남", Duration.ZERO);
		long decided = tournamentEndingAt("결정 완료", Duration.ofDays(-2));
		long oldDecided = tournamentEndingAt("오래된 결정", Duration.ofDays(-5));
		long noResult = tournamentEndingAt("결과 없음", Duration.ofHours(-3));
		long othersTournament = createdTournamentId(body("\"남의 것\"", "[]", SCREENSHOT, SCREENSHOT));
		jdbcTemplate.update("update tournament set member_id = ? where id = ?", OTHER_MEMBER_ID, othersTournament);

		given(tournamentResultReader.findResults(anyCollection())).willReturn(Map.of(
				inProgress, result(3, 1L, "중간 1위"),
				decisionRequired, new TournamentResult(6,
						new TournamentResult.TopCandidate(101L, "롱패딩 블랙", true)),
				endedJustNow, result(2, 2L, "방금 1위"),
				decided, result(5, 88L, "무선 이어폰 화이트"),
				oldDecided, result(4, 3L, "오래된 1위")));
		given(tournamentDecisionReader.findDecisions(anyCollection())).willReturn(Map.of(
				decided, new TournamentDecision(TournamentDecisionType.NOT_PURCHASED,
						Instant.parse("2026-12-17T01:12:00Z")),
				oldDecided, new TournamentDecision(TournamentDecisionType.PURCHASED,
						Instant.parse("2026-12-14T01:00:00Z"))));

		getMyTournaments(MEMBER_ID)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.isSuccess").value(true))
				.andExpect(jsonPath("$.result.tournaments[*].tournamentId").value(contains(
						(int) endedJustNow, (int) decisionRequired,
						(int) closingSoon, (int) inProgress,
						(int) noResult, (int) decided, (int) oldDecided)))
				.andExpect(jsonPath("$.result.tournaments[*].status").value(contains(
						"DECISION_REQUIRED", "DECISION_REQUIRED", "IN_PROGRESS", "IN_PROGRESS",
						"NO_RESULT", "DECIDED", "DECIDED")))
				.andExpect(jsonPath("$.result.tournaments[*].isClosingSoon").value(contains(
						false, false, true, false, false, false, false)))
				// 결정 필요
				.andExpect(jsonPath("$.result.tournaments[1].title").value("결정 필요"))
				.andExpect(jsonPath("$.result.tournaments[1].mode").value("BEST"))
				.andExpect(jsonPath("$.result.tournaments[1].candidateCount").value(3))
				.andExpect(jsonPath("$.result.tournaments[1].participantCount").value(6))
				.andExpect(jsonPath("$.result.tournaments[1].endAt").value("2026-12-17T18:10:00+09:00"))
				.andExpect(jsonPath("$.result.tournaments[1].topCandidate.candidateId").value(101))
				.andExpect(jsonPath("$.result.tournaments[1].topCandidate.productName").value("롱패딩 블랙"))
				.andExpect(jsonPath("$.result.tournaments[1].topCandidate.isTie").value(true))
				.andExpect(jsonPath("$.result.tournaments[1].decision").value(nullValue()))
				// 진행 중에는 참여자 수만 보이고 중간 1위는 숨긴다.
				.andExpect(jsonPath("$.result.tournaments[3].participantCount").value(3))
				.andExpect(jsonPath("$.result.tournaments[3].topCandidate").value(nullValue()))
				// 결과 없음
				.andExpect(jsonPath("$.result.tournaments[4].participantCount").value(0))
				.andExpect(jsonPath("$.result.tournaments[4].topCandidate").value(nullValue()))
				// 결정 완료
				.andExpect(jsonPath("$.result.tournaments[5].topCandidate.productName").value("무선 이어폰 화이트"))
				.andExpect(jsonPath("$.result.tournaments[5].decision.decision").value("NOT_PURCHASED"))
				.andExpect(jsonPath("$.result.tournaments[5].decision.decidedAt").value("2026-12-17T10:12:00+09:00"))
				.andExpect(jsonPath("$.result.tournaments[6].decision.decision").value("PURCHASED"));
	}

	@Test
	void returnsEmptyListWhenNoTournaments() throws Exception {
		getMyTournaments(MEMBER_ID)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result.tournaments").isArray())
				.andExpect(jsonPath("$.result.tournaments").isEmpty());
	}

	@Test
	void rejectsAnonymousRequest() throws Exception {
		mockMvc.perform(get(MY_URL)).andExpect(status().isUnauthorized());
	}
}
