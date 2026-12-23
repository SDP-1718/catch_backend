package com.sdp.catchapp.domain.tournament.exception;

import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.global.exception.BusinessException;
import java.util.List;

public class TournamentCandidateUnavailableException extends BusinessException {

	public TournamentCandidateUnavailableException(List<Long> unavailableWishCardIds) {
		super(TournamentErrorCode.TOURNAMENT_CANDIDATE_UNAVAILABLE,
				new TournamentResDTO.UnavailableWishCards(List.copyOf(unavailableWishCardIds)), null);
	}
}
