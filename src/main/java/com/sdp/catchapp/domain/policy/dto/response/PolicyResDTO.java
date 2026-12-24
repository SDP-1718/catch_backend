package com.sdp.catchapp.domain.policy.dto.response;

import com.sdp.catchapp.domain.policy.entity.PolicyDocument;
import com.sdp.catchapp.domain.policy.enums.PolicyType;
import com.sdp.catchapp.domain.policy.repository.PolicyRepository;
import java.time.LocalDate;
import java.util.List;

public final class PolicyResDTO {

	private PolicyResDTO() {
	}

	public record Policies(List<Summary> items) {
	}

	public record Summary(
			PolicyType policyType, String title, String version, LocalDate effectiveDate, boolean requiredForSignup
	) {
		public static Summary from(PolicyRepository.Metadata document) {
			PolicyType type = document.getPolicyType();
			return new Summary(type, document.getTitle(), document.getVersion(), document.getEffectiveDate(),
					type.isRequiredForSignup());
		}
	}

	public record Detail(
			PolicyType policyType, String title, String version, LocalDate effectiveDate, boolean requiredForSignup,
			String content
	) {
		public static Detail from(PolicyDocument document) {
			PolicyType type = document.getPolicyType();
			return new Detail(type, document.getTitle(), document.getVersion(), document.getEffectiveDate(),
					type.isRequiredForSignup(), document.getContent());
		}
	}
}
