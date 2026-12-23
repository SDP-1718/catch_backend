package com.sdp.catchapp.domain.tournament.repository;

import com.sdp.catchapp.domain.tournament.enums.TournamentMode;
import java.time.Instant;

public record TournamentSummary(
		Long id,
		String title,
		TournamentMode mode,
		Instant endAt,
		long candidateCount
) {
}
