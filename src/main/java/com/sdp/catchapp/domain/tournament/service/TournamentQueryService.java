package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.domain.tournament.entity.Tournament;
import com.sdp.catchapp.domain.tournament.enums.MyTournamentStatus;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.tournament.repository.CandidateProductName;
import com.sdp.catchapp.domain.tournament.repository.TournamentCandidateRepository;
import com.sdp.catchapp.domain.tournament.repository.TournamentRepository;
import com.sdp.catchapp.domain.tournament.repository.TournamentSummary;
import com.sdp.catchapp.domain.wish.enums.WishCategory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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
				WishCategory.orDefault(wishCard.category()),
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
		Map<Long, CandidateProductName> decidedCandidates = decisions.isEmpty() ? Map.of()
				: tournamentCandidateRepository.findProductNames(
								decisions.values().stream().map(TournamentDecision::candidateId).toList()).stream()
						.collect(Collectors.toMap(CandidateProductName::candidateId, Function.identity()));
		Instant now = clock.instant();

		List<TournamentResDTO.MyTournament> tournaments = summaries.stream()
				.map(summary -> {
					TournamentDecision decision = decisions.get(summary.id());
					CandidateProductName decided = decision == null ? null
							: decidedCandidates.get(decision.candidateId());
					if (decided != null && !decided.tournamentId().equals(summary.id())) {
						decided = null;
					}
					return toMyTournament(summary, results.getOrDefault(summary.id(), TournamentResult.EMPTY),
							decision, decided, now);
				})
				.sorted(MY_TOURNAMENT_ORDER)
				.toList();
		return new TournamentResDTO.MyTournaments(tournaments);
	}

	private TournamentResDTO.MyTournament toMyTournament(
			TournamentSummary summary,
			TournamentResult result,
			@Nullable TournamentDecision decision,
			@Nullable CandidateProductName decidedCandidate,
			Instant now
	) {
		boolean ended = !now.isBefore(summary.endAt());
		MyTournamentStatus status = MyTournamentStatus.of(ended, result.participantCount() > 0, decision != null);
		boolean closingSoon = !ended && Duration.between(now, summary.endAt()).compareTo(CLOSING_SOON) <= 0;

		TournamentResDTO.TopCandidate topCandidate = topCandidate(status, result.topCandidate(), decidedCandidate);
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

	/**
	 * 진행 중에는 중간 1위를 숨긴다. 결정 완료면 실제로 결정한 후보를 보여준다(공동 1위 중 사용자가 고른 후보).
	 */
	private static TournamentResDTO.@Nullable TopCandidate topCandidate(
			MyTournamentStatus status,
			TournamentResult.@Nullable TopCandidate top,
			@Nullable CandidateProductName decidedCandidate
	) {
		if (status == MyTournamentStatus.IN_PROGRESS) {
			return null;
		}
		boolean isTie = top != null && top.isTie();
		if (status == MyTournamentStatus.DECIDED && decidedCandidate != null) {
			return new TournamentResDTO.TopCandidate(
					decidedCandidate.candidateId(), decidedCandidate.productName(), isTie);
		}
		return top == null ? null : new TournamentResDTO.TopCandidate(top.candidateId(), top.productName(), isTie);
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
