package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.domain.wish.enums.WishCategory;
import org.jspecify.annotations.Nullable;

/**
 * 토너먼트 후보로 복사할 위시카드의 현재 값.
 *
 * @param selectable 결정되지 않았고 삭제되지 않아 후보로 쓸 수 있는지 여부
 */
public record WishCardSnapshot(
		Long id,
		Long ownerId,
		boolean selectable,
		String productName,
		int price,
		String imageKey,
		@Nullable WishCategory category,
		@Nullable String reasonToBuy,
		@Nullable String reasonToReconsider
) {
}
