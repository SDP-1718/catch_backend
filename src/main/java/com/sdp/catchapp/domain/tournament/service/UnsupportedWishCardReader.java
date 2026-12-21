package com.sdp.catchapp.domain.tournament.service;

import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * TODO: wish 도메인에 위시카드가 구현되면 이 클래스를 지우고 wish 쪽에서 {@link WishCardReader} 를 구현한다.
 * 그 전까지는 위시카드 후보가 포함된 요청을 503 으로 거절한다. 스크린샷 후보만으로는 생성할 수 있다.
 */
@Component
class UnsupportedWishCardReader implements WishCardReader {

	@Override
	public List<WishCardSnapshot> findAllByIdsForUpdate(Collection<Long> wishCardIds) {
		throw new BusinessException(CommonErrorCode.FEATURE_UNAVAILABLE);
	}
}
