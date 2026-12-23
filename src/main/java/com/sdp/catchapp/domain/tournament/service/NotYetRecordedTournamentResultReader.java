package com.sdp.catchapp.domain.tournament.service;

import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * TODO: 참여·순위 기능이 구현되면 이 클래스를 지우고 실제 저장소로 {@link TournamentResultReader} 를 구현한다.
 * 그 전까지는 참여 기록이 없는 것으로 본다. 그래서 끝난 토너먼트는 모두 결과 없음(NO_RESULT)으로 보인다.
 */
@Component
class NotYetRecordedTournamentResultReader implements TournamentResultReader {

	@Override
	public Map<Long, TournamentResult> findResults(Collection<Long> tournamentIds) {
		return Map.of();
	}
}
