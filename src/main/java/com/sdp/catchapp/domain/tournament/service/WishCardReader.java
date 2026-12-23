package com.sdp.catchapp.domain.tournament.service;

import java.util.Collection;
import java.util.List;

/**
 * 토너먼트 생성에 필요한 위시카드 조회 포트. wish 도메인이 구현한다.
 *
 * <p>구현 시 주의: 토너먼트 생성 트랜잭션 안에서 호출되므로, 조회한 위시카드 행을 잠가야 한다
 * (예: {@code SELECT ... FOR UPDATE}). 그래야 생성 도중 위시카드가 결정·삭제되는 경쟁을 막을 수 있다.
 */
public interface WishCardReader {

	/**
	 * 주어진 ID 의 위시카드를 잠그고 조회한다. 존재하지 않는(완전히 삭제된) ID 는 결과에서 빠진다.
	 * 소프트 삭제된 위시카드는 {@link WishCardSnapshot#selectable()} 가 false 인 채로 포함한다.
	 */
	List<WishCardSnapshot> findAllByIdsForUpdate(Collection<Long> wishCardIds);

	/**
	 * 회원의 위시카드 중 쿨링 중이거나 미정인(결정·삭제되지 않은) 위시카드를 화면에 보여줄 순서대로 돌려준다.
	 * 진행 중인 토너먼트에 들어가 있는지는 토너먼트 쪽에서 거른다.
	 */
	List<SelectableWishCard> findSelectableByOwner(Long memberId);
}
