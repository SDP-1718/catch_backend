package com.sdp.catchapp.domain.tournament.repository;

import com.sdp.catchapp.domain.tournament.entity.Tournament;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {

	Optional<Tournament> findByMemberIdAndIdempotencyKey(Long memberId, UUID idempotencyKey);
}
