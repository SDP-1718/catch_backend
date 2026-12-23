package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.tournament.enums.CandidateWishCardStatus;
import org.jspecify.annotations.Nullable;

/**
 * 토너먼트 생성 화면에 보여줄, 후보로 고를 수 있는 위시카드.
 */
public record SelectableWishCard(
		Long id,
		String productName,
		int price,
		@Nullable String category,
		String thumbnailUrl,
		@Nullable String reasonToBuy,
		CandidateWishCardStatus status
) {
}
