package com.sdp.catchapp.domain.tournament.entity;

import com.sdp.catchapp.domain.tournament.dto.request.TournamentReqDTO;
import com.sdp.catchapp.domain.tournament.enums.TournamentCandidateSource;
import com.sdp.catchapp.domain.tournament.exception.TournamentErrorCode;
import com.sdp.catchapp.domain.tournament.service.WishCardSnapshot;
import com.sdp.catchapp.global.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * 토너먼트 후보. 생성 시점의 상품 정보를 복사해 두므로, 원본 위시카드가 바뀌거나 삭제돼도 바뀌지 않는다.
 */
@Entity
@Table(name = "tournament_candidate")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TournamentCandidate {

	public static final String DEFAULT_CATEGORY = "ETC";
	private static final int MAX_PRODUCT_NAME_LENGTH = 40;
	private static final int MIN_PRICE = 1;
	private static final int MAX_PRICE = 99_999_999;
	private static final int MAX_REASON_LENGTH = 50;
	private static final int MAX_IMAGE_KEY_LENGTH = 512;
	private static final Pattern CATEGORY_PATTERN = Pattern.compile("[A-Z][A-Z_]{0,29}");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tournament_id", nullable = false)
	private Tournament tournament;

	@Column(nullable = false)
	private int displayOrder;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TournamentCandidateSource source;

	/** 위시카드 후보일 때만 값이 있다. 원본이 삭제돼도 남겨 두는 참조값이라 FK 를 걸지 않는다. */
	private @Nullable Long wishCardId;

	@Column(nullable = false, length = MAX_PRODUCT_NAME_LENGTH)
	private String productName;

	@Column(nullable = false)
	private int price;

	@Column(nullable = false, length = MAX_IMAGE_KEY_LENGTH)
	private String imageKey;

	@Column(name = "crop_x")
	private @Nullable Double cropX;

	@Column(name = "crop_y")
	private @Nullable Double cropY;

	private @Nullable Double cropScale;

	@Column(nullable = false, length = 30)
	private String category;

	@Column(length = MAX_REASON_LENGTH)
	private @Nullable String reasonToBuy;

	@Column(length = MAX_REASON_LENGTH)
	private @Nullable String reasonToReconsider;

	public static TournamentCandidate fromWishCard(WishCardSnapshot wishCard) {
		TournamentCandidate candidate = new TournamentCandidate();
		candidate.source = TournamentCandidateSource.WISH_CARD;
		candidate.wishCardId = wishCard.id();
		candidate.productName = wishCard.productName();
		candidate.price = wishCard.price();
		candidate.imageKey = wishCard.imageKey();
		candidate.category = wishCard.category() == null ? DEFAULT_CATEGORY : wishCard.category();
		candidate.reasonToBuy = wishCard.reasonToBuy();
		candidate.reasonToReconsider = wishCard.reasonToReconsider();
		return candidate;
	}

	public static TournamentCandidate fromScreenshot(TournamentReqDTO.ScreenshotCandidate request) {
		TournamentCandidate candidate = new TournamentCandidate();
		candidate.source = TournamentCandidateSource.SCREENSHOT;
		candidate.imageKey = requireImageKey(request.imageKey());
		candidate.productName = requireProductName(request.productName());
		candidate.price = requirePrice(request.price());
		candidate.category = normalizeCategory(request.category());
		candidate.reasonToBuy = normalizeReason(request.reasonToBuy());
		candidate.reasonToReconsider = normalizeReason(request.reasonToReconsider());

		TournamentReqDTO.Crop crop = request.crop();
		if (crop != null) {
			candidate.cropX = requireInRange(crop.x(), 0, 1);
			candidate.cropY = requireInRange(crop.y(), 0, 1);
			candidate.cropScale = requireInRange(crop.scale(), 1, 3);
		}
		return candidate;
	}

	public boolean isScreenshot() {
		return source == TournamentCandidateSource.SCREENSHOT;
	}

	void attachTo(Tournament tournament, int displayOrder) {
		this.tournament = tournament;
		this.displayOrder = displayOrder;
	}

	private static String requireImageKey(@Nullable String imageKey) {
		if (imageKey == null || imageKey.isBlank() || imageKey.length() > MAX_IMAGE_KEY_LENGTH) {
			throw invalidInfo();
		}
		return imageKey;
	}

	private static String requireProductName(@Nullable String productName) {
		String normalized = productName == null ? "" : productName.strip();
		int length = codePointLength(normalized);
		if (length < 1 || length > MAX_PRODUCT_NAME_LENGTH) {
			throw invalidInfo();
		}
		return normalized;
	}

	private static int requirePrice(@Nullable Integer price) {
		if (price == null || price < MIN_PRICE || price > MAX_PRICE) {
			throw invalidInfo();
		}
		return price;
	}

	private static String normalizeCategory(@Nullable String category) {
		if (category == null || category.isBlank()) {
			return DEFAULT_CATEGORY;
		}
		if (!CATEGORY_PATTERN.matcher(category).matches()) {
			throw invalidInfo();
		}
		return category;
	}

	private static @Nullable String normalizeReason(@Nullable String reason) {
		if (reason == null || reason.isBlank()) {
			return null;
		}
		String normalized = reason.strip();
		if (codePointLength(normalized) > MAX_REASON_LENGTH) {
			throw invalidInfo();
		}
		return normalized;
	}

	private static double requireInRange(@Nullable Double value, double min, double max) {
		if (value == null || value.isNaN() || value < min || value > max) {
			throw invalidInfo();
		}
		return value;
	}

	private static int codePointLength(String value) {
		return value.codePointCount(0, value.length());
	}

	private static BusinessException invalidInfo() {
		return new BusinessException(TournamentErrorCode.TOURNAMENT_INVALID_CANDIDATE_INFO);
	}
}
