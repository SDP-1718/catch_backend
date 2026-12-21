package com.sdp.catchapp.domain.tournament.entity;

import com.sdp.catchapp.domain.tournament.enums.TournamentMode;
import com.sdp.catchapp.domain.tournament.enums.TournamentStatus;
import com.sdp.catchapp.domain.tournament.exception.TournamentErrorCode;
import com.sdp.catchapp.global.exception.BusinessException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "tournament")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tournament {

	public static final Duration PERIOD = Duration.ofDays(5);
	public static final int MAX_TITLE_LENGTH = 20;
	public static final int MIN_CANDIDATE_COUNT = 2;
	public static final int MAX_CANDIDATE_COUNT = 8;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long memberId;

	@Column(nullable = false, length = MAX_TITLE_LENGTH)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private TournamentMode mode;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TournamentStatus status;

	@Column(nullable = false, unique = true, length = 32)
	private String shareToken;

	@Column(nullable = false)
	private UUID idempotencyKey;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant endAt;

	@OneToMany(mappedBy = "tournament", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("displayOrder ASC")
	private List<TournamentCandidate> candidates = new ArrayList<>();

	public static Tournament create(
			Long memberId,
			String title,
			TournamentMode mode,
			UUID idempotencyKey,
			String shareToken,
			Instant createdAt,
			List<TournamentCandidate> candidates
	) {
		validateCandidateCount(candidates.size());

		Tournament tournament = new Tournament();
		tournament.memberId = memberId;
		tournament.title = normalizeTitle(title);
		tournament.mode = mode;
		tournament.status = TournamentStatus.IN_PROGRESS;
		tournament.idempotencyKey = idempotencyKey;
		tournament.shareToken = shareToken;
		tournament.createdAt = createdAt;
		tournament.endAt = createdAt.plus(PERIOD);
		for (int order = 0; order < candidates.size(); order++) {
			candidates.get(order).attachTo(tournament, order);
			tournament.candidates.add(candidates.get(order));
		}
		return tournament;
	}

	/**
	 * 앞뒤 공백을 지운 제목을 돌려준다. 공백만 있으면 빈 값으로 보고, 글자 수는 이모지도 1자로 센다.
	 */
	public static String normalizeTitle(@Nullable String title) {
		String normalized = title == null ? "" : title.strip();
		int length = normalized.codePointCount(0, normalized.length());
		if (length < 1 || length > MAX_TITLE_LENGTH) {
			throw new BusinessException(TournamentErrorCode.TOURNAMENT_INVALID_TITLE);
		}
		return normalized;
	}

	public static void validateCandidateCount(int count) {
		if (count < MIN_CANDIDATE_COUNT || count > MAX_CANDIDATE_COUNT) {
			throw new BusinessException(TournamentErrorCode.TOURNAMENT_INVALID_CANDIDATE_COUNT);
		}
	}

	public boolean isOwnedBy(Long memberId) {
		return this.memberId.equals(memberId);
	}

	/**
	 * 스크린샷 후보의 이미지 키. 위시카드 후보의 이미지는 위시카드 소유라 포함하지 않는다.
	 */
	public List<String> getScreenshotImageKeys() {
		return candidates.stream()
				.filter(TournamentCandidate::isScreenshot)
				.map(TournamentCandidate::getImageKey)
				.toList();
	}

	public int getCandidateCount() {
		return candidates.size();
	}
}
