package com.sdp.catchapp.domain.tournament;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdp.catchapp.domain.tournament.enums.CandidateWishCardStatus;
import com.sdp.catchapp.domain.tournament.service.SelectableWishCard;
import com.sdp.catchapp.domain.wish.enums.WishCategory;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class TournamentCandidateWishCardsApiTest extends TournamentApiTestSupport {

	private static final String CANDIDATES_URL = URL + "/candidate-wish-cards";

	private static SelectableWishCard selectable(long id, CandidateWishCardStatus status) {
		return new SelectableWishCard(id, "위시 " + id, 189_000, WishCategory.FASHION,
				"https://cdn.example.com/wish/" + id + "_thumb.jpg", null, status);
	}

	private ResultActions getCandidates(long memberId) throws Exception {
		return mockMvc.perform(get(CANDIDATES_URL).with(authentication(member(memberId))));
	}

	@Test
	void returnsSelectableWishCardsInReaderOrder() throws Exception {
		given(wishCardReader.findSelectableByOwner(MEMBER_ID)).willReturn(List.of(
				new SelectableWishCard(302L, "숏패딩 아이보리", 149_000, null,
						"https://cdn.example.com/wish/302_thumb.jpg", null, CandidateWishCardStatus.UNDECIDED),
				new SelectableWishCard(301L, "롱패딩 블랙", 189_000, WishCategory.FASHION,
						"https://cdn.example.com/wish/301_thumb.jpg", "올겨울 출근용으로 필요해요",
						CandidateWishCardStatus.COOLING)));

		String response = getCandidates(MEMBER_ID)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.isSuccess").value(true))
				.andExpect(jsonPath("$.result.maxSelectableCount").value(8))
				.andExpect(jsonPath("$.result.wishCards[*].wishCardId").value(contains(302, 301)))
				.andExpect(jsonPath("$.result.wishCards[0].category").value("ETC"))
				.andExpect(jsonPath("$.result.wishCards[0].status").value("UNDECIDED"))
				.andExpect(jsonPath("$.result.wishCards[1].productName").value("롱패딩 블랙"))
				.andExpect(jsonPath("$.result.wishCards[1].price").value(189000))
				.andExpect(jsonPath("$.result.wishCards[1].thumbnailUrl").value("https://cdn.example.com/wish/301_thumb.jpg"))
				.andExpect(jsonPath("$.result.wishCards[1].reasonToBuy").value("올겨울 출근용으로 필요해요"))
				.andExpect(jsonPath("$.result.wishCards[1].status").value("COOLING"))
				.andReturn().getResponse().getContentAsString();
		assertThat(response).contains("\"reasonToBuy\":null");
	}

	@Test
	void excludesWishCardsInInProgressTournamentButNotEndedOrDeletedOnes() throws Exception {
		given(wishCardReader.findSelectableByOwner(MEMBER_ID)).willReturn(List.of(
				selectable(301L, CandidateWishCardStatus.COOLING),
				selectable(302L, CandidateWishCardStatus.COOLING),
				selectable(305L, CandidateWishCardStatus.UNDECIDED)));

		// 301: 진행 중 토너먼트 후보 → 제외
		create(UUID.randomUUID(), body("\"진행 중\"", "[301]", SCREENSHOT)).andExpect(status().isCreated());
		// 302: 기간이 끝난 토너먼트 후보 → 다시 고를 수 있음
		long ended = createdTournamentId(body("\"끝남\"", "[302]", SCREENSHOT));
		jdbcTemplate.update("update tournament set created_at = created_at - interval '6 days', "
				+ "end_at = end_at - interval '6 days' where id = ?", ended);

		getCandidates(MEMBER_ID)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result.wishCards[*].wishCardId").value(contains(302, 305)));
	}

	@Test
	void returnsEmptyListWhenNothingSelectable() throws Exception {
		getCandidates(OTHER_MEMBER_ID)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result.wishCards").isEmpty())
				.andExpect(jsonPath("$.result.maxSelectableCount").value(8));
	}

	@Test
	void rejectsAnonymousRequest() throws Exception {
		mockMvc.perform(get(CANDIDATES_URL)).andExpect(status().isUnauthorized());
	}
}
