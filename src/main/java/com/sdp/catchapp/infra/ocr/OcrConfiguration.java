package com.sdp.catchapp.infra.ocr;

import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.cloud.vision.v1.ImageAnnotatorSettings;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.io.IOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OcrProperties.class)
public class OcrConfiguration {

	@Bean
	@ConditionalOnProperty(name = "app.ocr.enabled", havingValue = "false", matchIfMissing = true)
	OcrClient disabledOcrClient() {
		return image -> {
			throw new BusinessException(CommonErrorCode.FEATURE_UNAVAILABLE);
		};
	}

	@Bean
	@ConditionalOnProperty(name = "app.ocr.enabled", havingValue = "true")
	ImageAnnotatorSettings googleVisionSettings(OcrProperties properties) throws IOException {
		GoogleCredentials credentials = GoogleCredentials.getApplicationDefault()
				.createScoped(ImageAnnotatorSettings.getDefaultServiceScopes())
				.createWithQuotaProject(properties.googleProjectId());
		return createSettings(properties, credentials);
	}

	static ImageAnnotatorSettings createSettings(OcrProperties properties, GoogleCredentials credentials)
			throws IOException {
		ImageAnnotatorSettings.Builder builder = ImageAnnotatorSettings.newBuilder()
				.setCredentialsProvider(FixedCredentialsProvider.create(credentials));
		builder.batchAnnotateImagesSettings().setSimpleTimeoutNoRetriesDuration(properties.timeout());
		return builder.build();
	}

	@Bean(destroyMethod = "close")
	@ConditionalOnProperty(name = "app.ocr.enabled", havingValue = "true")
	ImageAnnotatorClient googleVisionClient(ImageAnnotatorSettings settings) throws IOException {
		return ImageAnnotatorClient.create(settings);
	}

	@Bean
	@ConditionalOnProperty(name = "app.ocr.enabled", havingValue = "true")
	OcrClient googleVisionOcrClient(ImageAnnotatorClient client, OcrProperties properties) {
		return new GoogleVisionOcrClient(client, properties);
	}
}
