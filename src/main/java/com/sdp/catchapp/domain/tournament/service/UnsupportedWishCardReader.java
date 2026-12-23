package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * TODO: wish 도메인에 위시카드가 구현되면 이 클래스를 지우고 wish 쪽에서 {@link WishCardReader} 를 구현한다.
 * 그 전까지는 위시카드 후보가 포함된 생성 요청을 503 으로 거절하고, 후보 목록은 빈 목록으로 돌려준다
 * (화면에서는 「위시카드가 부족해요」 안내가 뜨고 스크린샷 후보로 만들 수 있다).
 */
@Component
class UnsupportedWishCardReader implements WishCardReader {

	@Override
	public List<WishCardSnapshot> findAllByIdsForUpdate(Collection<Long> wishCardIds) {
		throw new BusinessException(CommonErrorCode.FEATURE_UNAVAILABLE);
	}

	@Override
	public List<SelectableWishCard> findSelectableByOwner(Long memberId) {
		return List.of();
	}
}
