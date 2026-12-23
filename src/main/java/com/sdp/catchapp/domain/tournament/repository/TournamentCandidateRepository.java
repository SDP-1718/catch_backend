package com.sdp.catchapp.domain.tournament.repository;

import com.sdp.catchapp.domain.tournament.entity.TournamentCandidate;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TournamentCandidateRepository extends JpaRepository<TournamentCandidate, Long> {

	/**
	 * 주어진 위시카드 중, 아직 끝나지 않은 진행 중 토너먼트의 후보로 들어가 있는 위시카드 ID.
	 */
	@Query("""
			select distinct c.wishCardId
			from TournamentCandidate c
			join c.tournament t
			where c.wishCardId in :wishCardIds
			  and t.status = :status
			  and t.endAt > :now
			""")
	List<Long> findWishCardIdsInProgress(
			@Param("wishCardIds") Collection<Long> wishCardIds,
			@Param("status") TournamentStatus status,
			@Param("now") Instant now
	);

	@Query("""
			select new com.sdp.catchapp.domain.tournament.repository.CandidateProductName(
			    c.id, c.tournament.id, c.productName)
			from TournamentCandidate c
			where c.id in :candidateIds
			""")
	List<CandidateProductName> findProductNames(@Param("candidateIds") Collection<Long> candidateIds);
}
