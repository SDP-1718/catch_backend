package com.sdp.catchapp.infra.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.cloud.vision.v1.ImageAnnotatorSettings;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

class OcrConfigurationTest {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
			.withUserConfiguration(OcrConfiguration.class);

	@Test
	void startsWithoutGoogleCredentialsWhenOcrIsDisabledByDefault() {
		contextRunner.run(context -> {
			assertThat(context).hasNotFailed()
					.hasSingleBean(OcrClient.class)
					.doesNotHaveBean(ImageAnnotatorClient.class)
					.doesNotHaveBean(ImageAnnotatorSettings.class)
					.doesNotHaveBean(GoogleCredentials.class);
			OcrProperties properties = context.getBean(OcrProperties.class);
			assertThat(properties.enabled()).isFalse();
			assertThat(properties.googleProjectId()).isNull();
			assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(8));
			assertThat(properties.maxImageBytes()).isEqualTo(10 * 1024 * 1024);
			assertThatThrownBy(() -> context.getBean(OcrClient.class).detectText(new byte[] {1}))
					.isInstanceOfSatisfying(BusinessException.class, exception ->
							assertThat(exception.getErrorCode()).isEqualTo(CommonErrorCode.FEATURE_UNAVAILABLE));
		});
	}

	@Test
	void startsEnabledWithApplicationDefaultCredentialsAndClosesGoogleClient() {
		GoogleCredentials credentials = GoogleCredentials.create(new AccessToken(
				"test", Date.from(Instant.now().plusSeconds(3600))));
		AtomicReference<ImageAnnotatorClient> createdClient = new AtomicReference<>();

		try (MockedStatic<GoogleCredentials> mockedCredentials =
				mockStatic(GoogleCredentials.class, invocation -> {
					if (invocation.getMethod().getName().equals("getApplicationDefault")) {
						return credentials;
					}
					return invocation.callRealMethod();
				})) {
			contextRunner.withPropertyValues(
					"app.ocr.enabled=true",
					"app.ocr.google-project-id=test-project"
			).run(context -> {
				assertThat(context).hasNotFailed()
						.hasSingleBean(OcrClient.class)
						.hasSingleBean(ImageAnnotatorClient.class)
						.hasSingleBean(ImageAnnotatorSettings.class)
						.doesNotHaveBean("disabledOcrClient");
				assertThat(context.getBean(OcrClient.class)).isInstanceOf(GoogleVisionOcrClient.class);
				ImageAnnotatorClient client = context.getBean(ImageAnnotatorClient.class);
				createdClient.set(client);
				assertThat(client.isShutdown()).isFalse();
				GoogleCredentials configuredCredentials = (GoogleCredentials) context
						.getBean(ImageAnnotatorSettings.class).getCredentialsProvider().getCredentials();
				assertThat(configuredCredentials.getQuotaProjectId()).isEqualTo("test-project");
			});

			mockedCredentials.verify(GoogleCredentials::getApplicationDefault);
		}

		assertThat(createdClient.get()).isNotNull();
		assertThat(createdClient.get().isShutdown()).isTrue();
	}

	@Test
	void rejectsEnabledOcrWithoutAProjectBeforeCreatingGoogleClient() {
		contextRunner.withPropertyValues("app.ocr.enabled=true").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure())
					.hasRootCauseInstanceOf(BindValidationException.class)
					.hasStackTraceContaining("OCR을 활성화하려면 OCR_GOOGLE_PROJECT_ID가 필요합니다.");
		});
	}

	@Test
	void rejectsEnabledOcrWithABlankProject() {
		contextRunner.withPropertyValues("app.ocr.enabled=true", "app.ocr.google-project-id=")
				.run(context -> {
					assertThat(context).hasFailed();
					assertThat(context.getStartupFailure())
							.hasRootCauseInstanceOf(BindValidationException.class)
							.hasStackTraceContaining("OCR을 활성화하려면 OCR_GOOGLE_PROJECT_ID가 필요합니다.");
				});
	}

	@ParameterizedTest
	@ValueSource(strings = {"-1ms", "0ms", "10s", "11s"})
	void rejectsTimeoutsOutsideTheTenSecondBudget(String timeout) {
		contextRunner.withPropertyValues("app.ocr.timeout=" + timeout).run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure())
					.hasRootCauseInstanceOf(BindValidationException.class)
					.hasStackTraceContaining("OCR_TIMEOUT은 1ms 이상, 10초 미만이어야 합니다.");
		});
	}

	@ParameterizedTest
	@ValueSource(longs = {1, 9999})
	void bindsValidTimeoutBoundariesAndCustomImageLimit(long timeoutMillis) {
		contextRunner.withPropertyValues(
				"app.ocr.enabled=false",
				"app.ocr.timeout=" + timeoutMillis + "ms",
				"app.ocr.max-image-bytes=1024"
		).run(context -> {
			assertThat(context).hasNotFailed();
			OcrProperties properties = context.getBean(OcrProperties.class);
			assertThat(properties.timeout()).isEqualTo(Duration.ofMillis(timeoutMillis));
			assertThat(properties.maxImageBytes()).isEqualTo(1024);
		});
	}

	@ParameterizedTest
	@ValueSource(longs = {0, 10485761})
	void rejectsImageSizeLimitsOutsideTheSupportedRange(long maxImageBytes) {
		contextRunner.withPropertyValues("app.ocr.max-image-bytes=" + maxImageBytes).run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(BindValidationException.class);
		});
	}

	@Test
	void configuresAnEightSecondSingleAttemptWithoutUsingApplicationDefaultCredentials() throws Exception {
		OcrProperties properties = new OcrProperties(true, "test-project", Duration.ofSeconds(8),
				10 * 1024 * 1024);
		GoogleCredentials credentials = GoogleCredentials.create(new AccessToken(
				"test", Date.from(Instant.now().plusSeconds(3600))));

		ImageAnnotatorSettings settings = OcrConfiguration.createSettings(properties, credentials);

		var callSettings = settings.batchAnnotateImagesSettings();
		assertThat(callSettings.getRetryableCodes()).isEmpty();
		assertThat(callSettings.getRetrySettings().getMaxAttempts()).isEqualTo(1);
		assertThat(callSettings.getRetrySettings().getTotalTimeoutDuration()).isEqualTo(Duration.ofSeconds(8));
		assertThat(callSettings.getRetrySettings().getInitialRpcTimeoutDuration()).isEqualTo(Duration.ofSeconds(8));
		assertThat(callSettings.getRetrySettings().getMaxRpcTimeoutDuration()).isEqualTo(Duration.ofSeconds(8));
		assertThat(settings.getCredentialsProvider().getCredentials()).isSameAs(credentials);
		assertThat(settings.getEndpoint()).isEqualTo("vision.googleapis.com:443");
	}
}
