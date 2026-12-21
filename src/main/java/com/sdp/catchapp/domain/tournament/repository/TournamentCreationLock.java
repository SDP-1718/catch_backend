package com.sdp.catchapp.domain.tournament.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 같은 회원의 토너먼트 생성을 한 번에 하나씩 처리하도록 PostgreSQL 트랜잭션 advisory lock 을 건다.
 * 버튼 연타처럼 같은 Idempotency-Key 가 동시에 들어오거나, 같은 위시카드로 토너먼트 두 개를 동시에 만드는 경쟁을 막는다.
 * 잠금은 트랜잭션이 끝나면 자동으로 풀린다.
 */
@Component
@RequiredArgsConstructor
public class TournamentCreationLock {

	private static final String LOCK_KEY_PREFIX = "tournament:create:member:";

	private final JdbcTemplate jdbcTemplate;

	@Transactional(propagation = Propagation.MANDATORY)
	public void lockFor(Long memberId) {
		jdbcTemplate.query("select pg_advisory_xact_lock(hashtext(?))",
				resultSet -> null, LOCK_KEY_PREFIX + memberId);
	}
}
