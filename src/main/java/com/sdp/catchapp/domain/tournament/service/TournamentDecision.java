package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.enums.TournamentDecisionType;
import java.time.Instant;

public record TournamentDecision(
		TournamentDecisionType decision,
		Instant decidedAt
) {
}
