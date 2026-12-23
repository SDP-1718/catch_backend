package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.enums.TournamentDecisionType;
import java.time.Instant;

/**
 * 토너먼트 결과로 기록한 최종 결정. 「24시간 더 생각할래요」는 결정이 아니므로 여기 오지 않는다.
 *
 * @param candidateId 결정한 후보. 공동 1위면 사용자가 고른 후보라 순위상 1위 후보와 다를 수 있다.
 */
public record TournamentDecision(
		Long candidateId,
		TournamentDecisionType decision,
		Instant decidedAt
) {
}
