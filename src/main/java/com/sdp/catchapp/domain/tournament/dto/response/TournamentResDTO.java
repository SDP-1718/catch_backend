package com.sdp.catchapp.domain.tournament.dto.response;

import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import java.time.OffsetDateTime;
import java.util.List;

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
}
