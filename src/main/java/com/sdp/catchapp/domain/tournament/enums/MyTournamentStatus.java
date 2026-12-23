package com.sdp.catchapp.domain.tournament.enums;

/**
 * 내 토너먼트 목록에 보여주는 상태. 저장된 상태가 아니라 조회 시점에 종료 시각·결과·결정 기록으로 계산한다.
 * 목록 정렬 그룹 순서도 이 선언 순서를 따른다(결정 완료와 결과 없음은 같은 그룹).
 */
public enum MyTournamentStatus {

	/** 종료됐고 참여자가 1명 이상이지만 아직 결정하지 않음 */
	DECISION_REQUIRED,
	/** 종료 시각 전 */
	IN_PROGRESS,
	/** 종료됐고 결정 기록이 있음 */
	DECIDED,
	/** 종료됐지만 참여자가 없어 결과가 없음 */
	NO_RESULT;

	public static MyTournamentStatus of(boolean ended, boolean hasParticipants, boolean decided) {
		if (!ended) {
			return IN_PROGRESS;
		}
		if (decided) {
			return DECIDED;
		}
		return hasParticipants ? DECISION_REQUIRED : NO_RESULT;
	}
}
