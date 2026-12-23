package com.sdp.catchapp.domain.tournament.repository;

public record CandidateProductName(
		Long candidateId,
		Long tournamentId,
		String productName
) {
}
