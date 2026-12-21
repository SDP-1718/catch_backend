package com.sdp.catchapp.domain.tournament;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdp.catchapp.domain.tournament.service.TournamentDeletedEvent;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.ResultActions;

@RecordApplicationEvents
class TournamentDeleteApiTest extends TournamentApiTestSupport {

	@Autowired
	ApplicationEvents events;

	private ResultActions deleteTournament(long memberId, long tournamentId) throws Exception {
		return mockMvc.perform(delete(URL + "/{tournamentId}", tournamentId)
				.with(csrf())
				.with(authentication(member(memberId))));
	}

	@Test
	void deletesTournamentAndCandidatesThenFreesWishCards() throws Exception {
		long tournamentId = createdTournamentId(body("\"지울 토너먼트\"", "[301, 302]", SCREENSHOT));

		deleteTournament(MEMBER_ID, tournamentId)
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));

		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isZero();
		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament_candidate", Integer.class)).isZero();
		// 후보였던 위시카드는 바로 다른 토너먼트에 쓸 수 있다.
		create(UUID.randomUUID(), body("\"다시 만들기\"", "[301, 302]")).andExpect(status().isCreated());
	}

	@Test
	void publishesEventWithOnlyScreenshotImageKeys() throws Exception {
		long tournamentId = createdTournamentId(body("\"이미지\"", "[301]", SCREENSHOT));

		deleteTournament(MEMBER_ID, tournamentId).andExpect(status().isNoContent());

		assertThat(events.stream(TournamentDeletedEvent.class)).singleElement().satisfies(event -> {
			assertThat(event.tournamentId()).isEqualTo(tournamentId);
			assertThat(event.memberId()).isEqualTo(MEMBER_ID);
			assertThat(event.screenshotImageKeys())
					.containsExactly("tournament/screenshot/2026/12/18/a1b2c3.png");
		});
	}

	@Test
	void rejectsNonOwner() throws Exception {
		long tournamentId = createdTournamentId(body("\"내 거\"", "[301, 302]"));

		deleteTournament(OTHER_MEMBER_ID, tournamentId)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("TOURNAMENT_FORBIDDEN"))
				.andExpect(jsonPath("$.message").value("토너먼트에 접근할 권한이 없습니다."))
				.andExpect(jsonPath("$.result").isEmpty());

		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isOne();
		assertThat(events.stream(TournamentDeletedEvent.class)).isEmpty();
	}

	@Test
	void returnsNotFoundWhenAlreadyDeleted() throws Exception {
		long tournamentId = createdTournamentId(body("\"두 번 삭제\"", "[301, 302]"));
		deleteTournament(MEMBER_ID, tournamentId).andExpect(status().isNoContent());

		deleteTournament(MEMBER_ID, tournamentId)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TOURNAMENT_NOT_FOUND"));
	}

	@Test
	void deletesEndedTournamentToo() throws Exception {
		long tournamentId = createdTournamentId(body("\"끝난 거\"", "[301, 302]"));
		jdbcTemplate.update("update tournament set created_at = created_at - interval '6 days', end_at = end_at - interval '6 days'");

		deleteTournament(MEMBER_ID, tournamentId).andExpect(status().isNoContent());
	}

	@Test
	void rejectsAnonymousRequest() throws Exception {
		long tournamentId = createdTournamentId(body("\"익명\"", "[301, 302]"));

		mockMvc.perform(delete(URL + "/{tournamentId}", tournamentId).with(csrf()))
				.andExpect(status().isUnauthorized());
		assertThat(jdbcTemplate.queryForObject("select count(*) from tournament", Integer.class)).isOne();
	}
}
