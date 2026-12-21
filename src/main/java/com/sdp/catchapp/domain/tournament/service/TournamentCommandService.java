package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.dto.request.TournamentReqDTO;
import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.domain.tournament.entity.Tournament;
import com.sdp.catchapp.domain.tournament.entity.TournamentCandidate;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.tournament.exception.TournamentCandidateUnavailableException;
import com.sdp.catchapp.domain.tournament.repository.TournamentCandidateRepository;
import com.sdp.catchapp.domain.tournament.repository.TournamentCreationLock;
import com.sdp.catchapp.domain.tournament.repository.TournamentRepository;
import com.sdp.catchapp.domain.wish.exception.WishErrorCode;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TournamentCommandService {

	private final TournamentRepository tournamentRepository;
	private final TournamentCandidateRepository tournamentCandidateRepository;
	private final TournamentCreationLock tournamentCreationLock;
	private final WishCardReader wishCardReader;
	private final ShareTokenGenerator shareTokenGenerator;
	private final TournamentProperties tournamentProperties;
	private final Clock clock;

	@Transactional
	public TournamentResDTO.Create create(Long memberId, UUID idempotencyKey, TournamentReqDTO.Create request) {
		tournamentCreationLock.lockFor(memberId);

		// 같은 키의 재요청이면, 그 사이 위시카드 상태가 바뀌었더라도 처음 만든 토너먼트를 그대로 돌려준다.
		var existing = tournamentRepository.findByMemberIdAndIdempotencyKey(memberId, idempotencyKey);
		if (existing.isPresent()) {
			return toResponse(existing.get());
		}

		String title = Tournament.normalizeTitle(request.title());
		List<Long> wishCardIds = request.wishCardIdsOrEmpty();
		List<TournamentReqDTO.ScreenshotCandidate> screenshots = request.screenshotCandidatesOrEmpty();
		if (new HashSet<>(wishCardIds).size() != wishCardIds.size()) {
			throw new BusinessException(CommonErrorCode.VALIDATION_ERROR);
		}
		Tournament.validateCandidateCount(wishCardIds.size() + screenshots.size());

		List<TournamentCandidate> candidates = new ArrayList<>();
		screenshots.stream().map(TournamentCandidate::fromScreenshot).forEach(candidates::add);

		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		if (!wishCardIds.isEmpty()) {
			candidates.addAll(0, wishCardCandidates(memberId, wishCardIds, now));
		}

		Tournament tournament = Tournament.create(memberId, title, request.mode(), idempotencyKey,
				shareTokenGenerator.generate(), now, candidates);
		return toResponse(tournamentRepository.save(tournament));
	}

	private List<TournamentCandidate> wishCardCandidates(Long memberId, List<Long> wishCardIds, Instant now) {
		Map<Long, WishCardSnapshot> wishCards = wishCardReader.findAllByIdsForUpdate(wishCardIds).stream()
				.collect(Collectors.toMap(WishCardSnapshot::id, Function.identity()));

		if (wishCards.values().stream().anyMatch(wishCard -> !wishCard.ownerId().equals(memberId))) {
			throw new BusinessException(WishErrorCode.WISH_CARD_FORBIDDEN);
		}

		Set<Long> inProgress = new HashSet<>(tournamentCandidateRepository.findWishCardIdsInProgress(
				wishCardIds, TournamentStatus.IN_PROGRESS, now));
		List<Long> unavailable = wishCardIds.stream()
				.filter(id -> !wishCards.containsKey(id) || !wishCards.get(id).selectable() || inProgress.contains(id))
				.toList();
		if (!unavailable.isEmpty()) {
			throw new TournamentCandidateUnavailableException(unavailable);
		}

		return wishCardIds.stream()
				.map(wishCards::get)
				.map(TournamentCandidate::fromWishCard)
				.toList();
	}

	private TournamentResDTO.Create toResponse(Tournament tournament) {
		return new TournamentResDTO.Create(
				tournament.getId(),
				tournament.getStatus(),
				tournament.getShareToken(),
				tournamentProperties.shareUrlPrefix() + tournament.getShareToken(),
				tournament.getCandidateCount(),
				tournament.getCreatedAt().atZone(clock.getZone()).toOffsetDateTime(),
				tournament.getEndAt().atZone(clock.getZone()).toOffsetDateTime()
		);
	}
}
