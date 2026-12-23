package com.sdp.catchapp.domain.tournament.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sdp.catchapp.domain.tournament.enums.CandidateWishCardStatus;
import com.sdp.catchapp.domain.tournament.enums.MyTournamentStatus;
import com.sdp.catchapp.domain.tournament.enums.TournamentDecisionType;
import com.sdp.catchapp.domain.tournament.enums.TournamentMode;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.wish.enums.WishCategory;
import java.time.OffsetDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class TournamentResDTO {

	private TournamentResDTO() {
	}

	public record Create(
			Long tournamentId,
			TournamentStatus status,
			String shareToken,
			String shareUrl,
			int candidateCount,
			OffsetDateTime createdAt,
			OffsetDateTime endAt
	) {
	}

	public record UnavailableWishCards(
			List<Long> unavailableWishCardIds
	) {
	}

	public record CandidateWishCards(
			List<CandidateWishCard> wishCards,
			int maxSelectableCount
	) {
	}

	public record CandidateWishCard(
			Long wishCardId,
			String productName,
			int price,
			WishCategory category,
			String thumbnailUrl,
			@Nullable String reasonToBuy,
			CandidateWishCardStatus status
	) {
	}

	public record MyTournaments(
			List<MyTournament> tournaments
	) {
	}

	public record MyTournament(
			Long tournamentId,
			String title,
			TournamentMode mode,
			MyTournamentStatus status,
			@JsonProperty("isClosingSoon") boolean isClosingSoon,
			int candidateCount,
			int participantCount,
			OffsetDateTime endAt,
			@Nullable TopCandidate topCandidate,
			@Nullable Decision decision
	) {
	}

	public record TopCandidate(
			Long candidateId,
			String productName,
			@JsonProperty("isTie") boolean isTie
	) {
	}

	public record Decision(
			TournamentDecisionType decision,
			OffsetDateTime decidedAt
	) {
	}
}
