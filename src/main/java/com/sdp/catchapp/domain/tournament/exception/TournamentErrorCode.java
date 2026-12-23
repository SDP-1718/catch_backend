package com.sdp.catchapp.domain.tournament.exception;

import com.sdp.catchapp.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum TournamentErrorCode implements ErrorCode {

	TOURNAMENT_INVALID_TITLE(HttpStatus.BAD_REQUEST, "토너먼트 제목은 1자 이상 20자 이하로 입력해 주세요."),
	TOURNAMENT_INVALID_CANDIDATE_COUNT(HttpStatus.BAD_REQUEST, "토너먼트 후보는 2개 이상 8개 이하로 골라 주세요."),
	TOURNAMENT_INVALID_CANDIDATE_INFO(HttpStatus.BAD_REQUEST, "후보 정보가 올바르지 않습니다."),
	TOURNAMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "토너먼트에 접근할 권한이 없습니다."),
	TOURNAMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "토너먼트를 찾을 수 없습니다."),
	TOURNAMENT_CANDIDATE_UNAVAILABLE(HttpStatus.CONFLICT, "선택한 위시카드 중 후보로 쓸 수 없는 위시카드가 있습니다.");

	private final HttpStatus httpStatus;
	private final String message;

	@Override
	public String getCode() {
		return name();
	}
}
