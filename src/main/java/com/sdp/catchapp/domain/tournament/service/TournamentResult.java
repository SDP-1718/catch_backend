package com.sdp.catchapp.domain.tournament.service;

import org.jspecify.annotations.Nullable;

/**
 * 토너먼트 참여·순위 집계 결과.
 *
 * @param topCandidate 1위 후보. 참여자가 없으면 null
 */
public record TournamentResult(
		int participantCount,
		@Nullable TopCandidate topCandidate
) {

	public static final TournamentResult EMPTY = new TournamentResult(0, null);

	public record TopCandidate(
			Long candidateId,
			String productName,
			boolean isTie
	) {
	}
}
