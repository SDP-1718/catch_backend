package com.sdp.catchapp.domain.tournament.controller;

import com.sdp.catchapp.domain.tournament.dto.request.TournamentReqDTO;
import com.sdp.catchapp.domain.tournament.dto.response.TournamentResDTO;
import com.sdp.catchapp.domain.tournament.service.TournamentCommandService;
import com.sdp.catchapp.domain.tournament.service.TournamentQueryService;
import com.sdp.catchapp.global.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tournaments")
@RequiredArgsConstructor
public class TournamentController {

	private final TournamentCommandService tournamentCommandService;
	private final TournamentQueryService tournamentQueryService;

	@GetMapping("/me")
	public ApiResponse<TournamentResDTO.MyTournaments> getMyTournaments(
			@AuthenticationPrincipal Long memberId
	) {
		return ApiResponse.success(tournamentQueryService.getMyTournaments(memberId));
	}

	@GetMapping("/candidate-wish-cards")
	public ApiResponse<TournamentResDTO.CandidateWishCards> getTournamentCandidateWishCards(
			@AuthenticationPrincipal Long memberId
	) {
		return ApiResponse.success(tournamentQueryService.getCandidateWishCards(memberId));
	}

	/**
	 * TODO: 인증 구현 후 회원 ID 를 받는 방식(@AuthenticationPrincipal Long)을 팀 공통 방식으로 바꾼다.
	 */
	@PostMapping
	public ResponseEntity<ApiResponse<TournamentResDTO.Create>> createTournament(
			@AuthenticationPrincipal Long memberId,
			@RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@Valid @RequestBody TournamentReqDTO.Create request
	) {
		TournamentResDTO.Create result = tournamentCommandService.create(memberId, idempotencyKey, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(result));
	}

	@DeleteMapping("/{tournamentId}")
	public ResponseEntity<Void> deleteTournament(
			@AuthenticationPrincipal Long memberId,
			@PathVariable Long tournamentId
	) {
		tournamentCommandService.delete(memberId, tournamentId);
		return ResponseEntity.noContent().build();
	}
}
