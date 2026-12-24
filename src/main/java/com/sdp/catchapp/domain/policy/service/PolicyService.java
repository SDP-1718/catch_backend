package com.sdp.catchapp.domain.policy.service;

import static com.sdp.catchapp.domain.policy.exception.PolicyErrorCode.INVALID_POLICY_TYPE;
import static com.sdp.catchapp.domain.policy.exception.PolicyErrorCode.POLICY_NOT_FOUND;

import com.sdp.catchapp.domain.policy.dto.response.PolicyResDTO;
import com.sdp.catchapp.domain.policy.enums.PolicyType;
import com.sdp.catchapp.domain.policy.repository.PolicyRepository;
import com.sdp.catchapp.global.exception.BusinessException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PolicyService {

	private static final ZoneId POLICY_ZONE = ZoneId.of("Asia/Seoul");

	private final PolicyRepository repository;

	public PolicyResDTO.Policies listPolicies() {
		var items = repository.findCurrentDocuments(LocalDate.now(POLICY_ZONE)).stream()
				.map(PolicyResDTO.Summary::from)
				.sorted(Comparator.comparing(PolicyResDTO.Summary::policyType))
				.toList();
		return new PolicyResDTO.Policies(items);
	}

	public PolicyResDTO.Detail getPolicy(String policyType) {
		PolicyType type;
		try {
			type = PolicyType.valueOf(policyType);
		} catch (IllegalArgumentException ex) {
			throw new BusinessException(INVALID_POLICY_TYPE);
		}
		return repository.findFirstByPolicyTypeAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
						type, LocalDate.now(POLICY_ZONE))
				.map(PolicyResDTO.Detail::from)
				.orElseThrow(() -> new BusinessException(POLICY_NOT_FOUND));
	}
}
