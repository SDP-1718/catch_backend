package com.sdp.catchapp.domain.policy.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PolicyType {

	TERMS(true),
	PRIVACY_CONSENT(true),
	PRIVACY_POLICY(false);

	private final boolean requiredForSignup;
}
