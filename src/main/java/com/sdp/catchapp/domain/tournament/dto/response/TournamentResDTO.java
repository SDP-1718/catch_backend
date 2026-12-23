package com.sdp.catchapp.domain.tournament.dto.response;

import com.sdp.catchapp.domain.tournament.enums.CandidateWishCardStatus;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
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
			String category,
			String thumbnailUrl,
			@Nullable String reasonToBuy,
			CandidateWishCardStatus status
	) {
	}
}
