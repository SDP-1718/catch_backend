package com.sdp.catchapp.domain.wish.enums;

import java.util.Arrays;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * 위시카드·토너먼트 후보 공통 카테고리. 고르지 않으면 {@link #ETC}.
 */
public enum WishCategory {

	/** 패션·잡화 */
	FASHION,
	/** 전자기기 */
	ELECTRONICS,
	/** 뷰티 */
	BEAUTY,
	/** 식품·간식 */
	FOOD,
	/** 생활·인테리어 */
	LIVING,
	/** 기타 */
	ETC;

	public static WishCategory orDefault(@Nullable WishCategory category) {
		return category == null ? ETC : category;
	}

	/**
	 * 요청 값으로 카테고리를 찾는다. 비어 있으면 {@link #ETC}, 목록에 없는 값이면 빈 값.
	 */
	public static Optional<WishCategory> parse(@Nullable String value) {
		if (value == null || value.isBlank()) {
			return Optional.of(ETC);
		}
		return Arrays.stream(values()).filter(category -> category.name().equals(value)).findFirst();
	}
}
