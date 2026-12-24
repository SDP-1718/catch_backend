package com.sdp.catchapp.domain.policy.controller;

import com.sdp.catchapp.domain.policy.dto.response.PolicyResDTO;
import com.sdp.catchapp.domain.policy.service.PolicyService;
import com.sdp.catchapp.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/policies")
@RequiredArgsConstructor
public class PolicyController {

	private final PolicyService policyService;

	@GetMapping
	public ResponseEntity<ApiResponse<PolicyResDTO.Policies>> listPolicies() {
		return ResponseEntity.ok(ApiResponse.of("LIST_POLICIES_SUCCESS", "약관 및 정책 목록 조회에 성공했습니다.",
				policyService.listPolicies()));
	}

	@GetMapping("/{policyType}")
	public ResponseEntity<ApiResponse<PolicyResDTO.Detail>> getPolicy(@PathVariable String policyType) {
		return ResponseEntity.ok(ApiResponse.of("GET_POLICY_SUCCESS", "약관 및 정책 상세 조회에 성공했습니다.",
				policyService.getPolicy(policyType)));
	}
}
