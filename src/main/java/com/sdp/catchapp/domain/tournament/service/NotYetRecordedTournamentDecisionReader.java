package com.sdp.catchapp.domain.tournament.service;

import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * TODO: 결정 기능이 구현되면 이 클래스를 지우고 실제 저장소로 {@link TournamentDecisionReader} 를 구현한다.
 * 그 전까지는 결정 기록이 없는 것으로 본다.
 */
@Component
class NotYetRecordedTournamentDecisionReader implements TournamentDecisionReader {

	@Override
	public Map<Long, TournamentDecision> findDecisions(Collection<Long> tournamentIds) {
		return Map.of();
	}
}
