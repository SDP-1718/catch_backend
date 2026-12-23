package com.sdp.catchapp.domain.tournament.dto.request;

import com.sdp.catchapp.domain.tournament.enums.TournamentMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class TournamentReqDTO {

	private TournamentReqDTO() {
	}

	/**
	 * 제목·후보 수·후보 정보 규칙은 전용 에러 코드를 내려야 하므로 서비스에서 검증한다.
	 * 여기서는 형식 자체가 깨진 요청(모드 누락, 목록 안의 null)만 막는다.
	 */
	public record Create(
			@Nullable String title,
			@NotNull TournamentMode mode,
			@Nullable List<@NotNull Long> wishCardIds,
			@Nullable List<@NotNull @Valid ScreenshotCandidate> screenshotCandidates
	) {

		public List<Long> wishCardIdsOrEmpty() {
			return wishCardIds == null ? List.of() : wishCardIds;
		}

		public List<ScreenshotCandidate> screenshotCandidatesOrEmpty() {
			return screenshotCandidates == null ? List.of() : screenshotCandidates;
		}
	}

	public record ScreenshotCandidate(
			@Nullable String imageKey,
			@Nullable Crop crop,
			@Nullable String productName,
			@Nullable Integer price,
			@Nullable String category,
			@Nullable String reasonToBuy,
			@Nullable String reasonToReconsider
	) {
	}

	public record Crop(
			@Nullable Double x,
			@Nullable Double y,
			@Nullable Double scale
	) {
	}
}
