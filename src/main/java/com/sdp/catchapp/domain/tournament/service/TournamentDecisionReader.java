package com.sdp.catchapp.domain.tournament.service;

import java.util.Collection;
import java.util.Map;

/**
 * 토너먼트 결과로 기록한 결정(구매/안 사기). 결정 기능이 구현되면 그 저장소로 구현한다.
 */
public interface TournamentDecisionReader {

	/**
	 * @return 토너먼트 ID 별 결정. 결정하지 않은 토너먼트는 빠진다.
	 */
	Map<Long, TournamentDecision> findDecisions(Collection<Long> tournamentIds);
}
