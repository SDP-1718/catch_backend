package com.sdp.catchapp.domain.tournament.service;

import java.util.List;

/**
 * 토너먼트가 삭제됐을 때 발행한다. 리스너는 {@code @TransactionalEventListener(phase = AFTER_COMMIT)} 로 받아,
 * 삭제가 실제로 커밋된 뒤에만 정리 작업을 해야 한다.
 *
 * <p>TODO: 스토리지 연동 후 {@code screenshotImageKeys} 의 이미지를 지우는 리스너를 추가한다.
 *
 * @param screenshotImageKeys 지워야 할 스크린샷 후보 이미지. 위시카드 이미지는 포함하지 않는다.
 */
public record TournamentDeletedEvent(
		Long tournamentId,
		Long memberId,
		List<String> screenshotImageKeys
) {
}
