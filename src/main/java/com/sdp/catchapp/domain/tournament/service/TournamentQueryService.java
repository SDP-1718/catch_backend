package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.domain.tournament.entity.Tournament;
import com.sdp.catchapp.domain.tournament.entity.TournamentCandidate;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.tournament.repository.TournamentCandidateRepository;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TournamentQueryService {

	private final WishCardReader wishCardReader;
	private final TournamentCandidateRepository tournamentCandidateRepository;
	private final Clock clock;

	/**
	 * 후보로 고를 수 있는 내 위시카드. 조회 뒤 상태가 바뀔 수 있어 생성 API 에서 다시 검증한다.
	 */
	public TournamentResDTO.CandidateWishCards getCandidateWishCards(Long memberId) {
		List<SelectableWishCard> wishCards = wishCardReader.findSelectableByOwner(memberId);
		Set<Long> inProgress = wishCards.isEmpty() ? Set.of() : new HashSet<>(
				tournamentCandidateRepository.findWishCardIdsInProgress(
						wishCards.stream().map(SelectableWishCard::id).toList(),
						TournamentStatus.IN_PROGRESS, clock.instant()));

		List<TournamentResDTO.CandidateWishCard> candidates = wishCards.stream()
				.filter(wishCard -> !inProgress.contains(wishCard.id()))
				.map(TournamentQueryService::toResponse)
				.toList();
		return new TournamentResDTO.CandidateWishCards(candidates, Tournament.MAX_CANDIDATE_COUNT);
	}

	private static TournamentResDTO.CandidateWishCard toResponse(SelectableWishCard wishCard) {
		return new TournamentResDTO.CandidateWishCard(
				wishCard.id(),
				wishCard.productName(),
				wishCard.price(),
				wishCard.category() == null ? TournamentCandidate.DEFAULT_CATEGORY : wishCard.category(),
				wishCard.thumbnailUrl(),
				wishCard.reasonToBuy(),
				wishCard.status()
		);
	}
}
