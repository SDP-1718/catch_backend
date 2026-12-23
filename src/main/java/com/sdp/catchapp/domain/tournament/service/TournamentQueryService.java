package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.domain.tournament.entity.Tournament;
import com.sdp.catchapp.domain.tournament.entity.TournamentCandidate;
import com.sdp.catchapp.domain.tournament.enums.MyTournamentStatus;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.tournament.repository.TournamentCandidateRepository;
import com.sdp.catchapp.domain.tournament.repository.TournamentRepository;
import com.sdp.catchapp.domain.tournament.repository.TournamentSummary;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TournamentQueryService {

	private static final Duration CLOSING_SOON = Duration.ofHours(12);

	/**
	 * 결정 필요 → 진행 중(종료 빠른 순) → 결정 완료·결과 없음(종료 최근 순). 결정 필요 안에서는 최근 종료 순.
	 */
	private static final Comparator<TournamentResDTO.MyTournament> MY_TOURNAMENT_ORDER =
			Comparator.comparingInt(MyTournamentQueryOrder::group)
					.thenComparing(MyTournamentQueryOrder::endAtKey)
					.thenComparing(TournamentResDTO.MyTournament::tournamentId, Comparator.reverseOrder());

	private final WishCardReader wishCardReader;
	private final TournamentRepository tournamentRepository;
	private final TournamentCandidateRepository tournamentCandidateRepository;
	private final TournamentResultReader tournamentResultReader;
	private final TournamentDecisionReader tournamentDecisionReader;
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

	public TournamentResDTO.MyTournaments getMyTournaments(Long memberId) {
		List<TournamentSummary> summaries = tournamentRepository.findSummariesByMemberId(memberId);
		if (summaries.isEmpty()) {
			return new TournamentResDTO.MyTournaments(List.of());
		}

		List<Long> ids = summaries.stream().map(TournamentSummary::id).toList();
		Map<Long, TournamentResult> results = tournamentResultReader.findResults(ids);
		Map<Long, TournamentDecision> decisions = tournamentDecisionReader.findDecisions(ids);
		Instant now = clock.instant();

		List<TournamentResDTO.MyTournament> tournaments = summaries.stream()
				.map(summary -> toMyTournament(summary,
						results.getOrDefault(summary.id(), TournamentResult.EMPTY),
						decisions.get(summary.id()), now))
				.sorted(MY_TOURNAMENT_ORDER)
				.toList();
		return new TournamentResDTO.MyTournaments(tournaments);
	}

	private TournamentResDTO.MyTournament toMyTournament(
			TournamentSummary summary,
			TournamentResult result,
			@Nullable TournamentDecision decision,
			Instant now
	) {
		boolean ended = !now.isBefore(summary.endAt());
		TournamentResult.TopCandidate top = result.topCandidate();
		MyTournamentStatus status = MyTournamentStatus.of(ended, top != null, decision != null);
		boolean closingSoon = !ended && Duration.between(now, summary.endAt()).compareTo(CLOSING_SOON) <= 0;

		// 진행 중에는 중간 1위를 보여주지 않는다.
		TournamentResDTO.TopCandidate topCandidate = ended && top != null
				? new TournamentResDTO.TopCandidate(top.candidateId(), top.productName(), top.isTie())
				: null;
		TournamentResDTO.Decision decisionResponse = status == MyTournamentStatus.DECIDED
				? new TournamentResDTO.Decision(decision.decision(), toOffsetDateTime(decision.decidedAt()))
				: null;

		return new TournamentResDTO.MyTournament(
				summary.id(),
				summary.title(),
				summary.mode(),
				status,
				closingSoon,
				Math.toIntExact(summary.candidateCount()),
				result.participantCount(),
				toOffsetDateTime(summary.endAt()),
				topCandidate,
				decisionResponse
		);
	}

	private OffsetDateTime toOffsetDateTime(Instant instant) {
		return instant.atZone(clock.getZone()).toOffsetDateTime();
	}

	private static final class MyTournamentQueryOrder {

		private MyTournamentQueryOrder() {
		}

		static int group(TournamentResDTO.MyTournament tournament) {
			return switch (tournament.status()) {
				case DECISION_REQUIRED -> 0;
				case IN_PROGRESS -> 1;
				case DECIDED, NO_RESULT -> 2;
			};
		}

		/** 진행 중은 종료가 빠른 순, 나머지는 최근에 끝난 순이 되도록 정렬 키를 만든다. */
		static long endAtKey(TournamentResDTO.MyTournament tournament) {
			long epochSecond = tournament.endAt().toEpochSecond();
			return tournament.status() == MyTournamentStatus.IN_PROGRESS ? epochSecond : -epochSecond;
		}
	}
}
