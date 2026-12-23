package com.sdp.catchapp.domain.tournament.repository;

import com.sdp.catchapp.domain.tournament.entity.Tournament;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {

	Optional<Tournament> findByMemberIdAndIdempotencyKey(Long memberId, UUID idempotencyKey);

	/**
	 * 토너먼트 행을 잠그고 조회한다. 삭제와 참여 기록 저장처럼 같은 토너먼트를 바꾸는 작업을 순서대로 처리하기 위해 쓴다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from Tournament t where t.id = :id")
	Optional<Tournament> findByIdForUpdate(@Param("id") Long id);

	@Query("""
			select new com.sdp.catchapp.domain.tournament.repository.TournamentSummary(
			    t.id, t.title, t.mode, t.endAt, count(c))
			from Tournament t
			left join t.candidates c
			where t.memberId = :memberId
			group by t.id, t.title, t.mode, t.endAt
			""")
	List<TournamentSummary> findSummariesByMemberId(@Param("memberId") Long memberId);
}
