package com.sdp.catchapp.domain.tournament.service;

import java.util.Collection;
import java.util.Map;

/**
 * 토너먼트별 참여자 수와 1위 후보. 참여·순위 기능이 구현되면 그 저장소로 구현한다.
 */
public interface TournamentResultReader {

	/**
	 * @return 토너먼트 ID 별 결과. 참여 기록이 없는 토너먼트는 빠질 수 있다.
	 */
	Map<Long, TournamentResult> findResults(Collection<Long> tournamentIds);
}
