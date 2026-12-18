package com.sdp.catchapp.infra.ocr;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.ocr")
public record OcrProperties(
		@DefaultValue("false") boolean enabled,
		String googleProjectId,
		@DefaultValue("8s") Duration timeout,
		@DefaultValue("10485760") @Min(1) @Max(10485760) long maxImageBytes
) {

	@AssertTrue(message = "OCR을 활성화하려면 OCR_GOOGLE_PROJECT_ID가 필요합니다.")
	public boolean isProjectConfigured() {
		return !enabled || (googleProjectId != null && !googleProjectId.isBlank());
	}

	@AssertTrue(message = "OCR_TIMEOUT은 1ms 이상, 10초 미만이어야 합니다.")
	public boolean isTimeoutWithinBudget() {
		return timeout != null && timeout.compareTo(Duration.ofMillis(1)) >= 0
				&& timeout.compareTo(Duration.ofSeconds(10)) < 0;
	}
}
