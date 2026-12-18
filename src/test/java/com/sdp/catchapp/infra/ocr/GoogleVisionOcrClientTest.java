package com.sdp.catchapp.infra.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.google.api.gax.rpc.ApiException;
import com.google.api.gax.rpc.StatusCode;
import com.google.cloud.vision.v1.AnnotateImageRequest;
import com.google.cloud.vision.v1.AnnotateImageResponse;
import com.google.cloud.vision.v1.BatchAnnotateImagesResponse;
import com.google.cloud.vision.v1.Block;
import com.google.cloud.vision.v1.BoundingPoly;
import com.google.cloud.vision.v1.Feature;
import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.cloud.vision.v1.Page;
import com.google.cloud.vision.v1.Paragraph;
import com.google.cloud.vision.v1.Symbol;
import com.google.cloud.vision.v1.TextAnnotation;
import com.google.cloud.vision.v1.Vertex;
import com.google.cloud.vision.v1.Word;
import com.google.rpc.Status;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import com.sdp.catchapp.global.exception.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class GoogleVisionOcrClientTest {

	private static final byte[] JPEG = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0};
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
	private static final byte[] WEBP = {'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P'};

	private final ImageAnnotatorClient googleClient = mock(ImageAnnotatorClient.class);
	private final GoogleVisionOcrClient client = new GoogleVisionOcrClient(googleClient,
			properties(10 * 1024 * 1024));

	@Test
	void requestsOnlyTextDetectionForOneOriginalImageWithConfidenceEnabled() {
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(emptyTextResponse());

		client.detectText(JPEG);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<AnnotateImageRequest>> captor = ArgumentCaptor.forClass(List.class);
		verify(googleClient).batchAnnotateImages(captor.capture());
		assertThat(captor.getValue()).hasSize(1);
		AnnotateImageRequest request = captor.getValue().getFirst();
		assertThat(request.getImage().getContent().toByteArray()).containsExactly(JPEG);
		assertThat(request.getImage().hasSource()).isFalse();
		assertThat(request.getFeaturesList()).extracting(Feature::getType)
				.containsExactly(Feature.Type.TEXT_DETECTION);
		assertThat(request.getImageContext().getTextDetectionParams()
				.getEnableTextDetectionConfidenceScore()).isTrue();
	}

	@Test
	void preservesFullTextWordOrderConfidenceAndZeroCoordinates() {
		Word product = Word.newBuilder()
				.addSymbols(Symbol.newBuilder().setText("셔"))
				.addSymbols(Symbol.newBuilder().setText("츠"))
				.setConfidence(0.98f)
				.setBoundingBox(BoundingPoly.newBuilder()
						.addVertices(Vertex.newBuilder().setX(0).setY(0))
						.addVertices(Vertex.newBuilder().setX(80).setY(0))
						.addVertices(Vertex.newBuilder().setX(80).setY(30))
						.addVertices(Vertex.newBuilder().setX(0).setY(30)))
				.build();
		Word price = Word.newBuilder()
				.addSymbols(Symbol.newBuilder().setText("29,900원"))
				.setConfidence(0.9f)
				.setBoundingBox(BoundingPoly.newBuilder()
						.addVertices(Vertex.newBuilder().setX(10).setY(40))
						.addVertices(Vertex.newBuilder().setX(110).setY(40))
						.addVertices(Vertex.newBuilder().setX(110).setY(80))
						.addVertices(Vertex.newBuilder().setX(10).setY(80)))
				.build();
		TextAnnotation annotation = TextAnnotation.newBuilder().setText("셔츠\n29,900원\n")
				.addPages(Page.newBuilder().addBlocks(Block.newBuilder()
						.addParagraphs(Paragraph.newBuilder().addWords(product).addWords(price))))
				.build();
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(response(
				AnnotateImageResponse.newBuilder().setFullTextAnnotation(annotation).build()));

		OcrResult result = client.detectText(JPEG);

		assertThat(result.text()).isEqualTo("셔츠\n29,900원\n");
		assertThat(result.words()).containsExactly(
				new OcrResult.Word("셔츠", 0.98f, List.of(
						new OcrResult.Vertex(0, 0), new OcrResult.Vertex(80, 0),
						new OcrResult.Vertex(80, 30), new OcrResult.Vertex(0, 30))),
				new OcrResult.Word("29,900원", 0.9f, List.of(
						new OcrResult.Vertex(10, 40), new OcrResult.Vertex(110, 40),
						new OcrResult.Vertex(110, 80), new OcrResult.Vertex(10, 80))));
	}

	@Test
	void treatsSuccessfulImageWithoutRecognizedTextAsAnEmptyResult() {
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(emptyTextResponse());

		OcrResult result = client.detectText(JPEG);

		assertThat(result.text()).isEmpty();
		assertThat(result.words()).isEmpty();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("supportedImages")
	void sendsSupportedImageHeadersToTheProvider(String format, byte[] image) {
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(emptyTextResponse());

		client.detectText(image);

		verify(googleClient).batchAnnotateImages(anyList());
	}

	static Stream<Arguments> supportedImages() {
		return Stream.of(Arguments.of("JPEG", JPEG), Arguments.of("PNG", PNG), Arguments.of("WebP", WEBP));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidImages")
	void rejectsInvalidInputBeforeCallingGoogle(String description, byte[] image, ErrorCode errorCode) {
		assertFailure(() -> client.detectText(image), errorCode);

		verifyNoInteractions(googleClient);
	}

	static Stream<Arguments> invalidImages() {
		return Stream.of(
				Arguments.of("null 이미지", null, CommonErrorCode.VALIDATION_ERROR),
				Arguments.of("빈 이미지", new byte[0], CommonErrorCode.VALIDATION_ERROR),
				Arguments.of("지원하지 않는 형식", new byte[] {1, 2, 3}, CommonErrorCode.UNSUPPORTED_MEDIA_TYPE),
				Arguments.of("불완전한 PNG 헤더", new byte[] {(byte) 0x89, 'P', 'N', 'G'},
						CommonErrorCode.UNSUPPORTED_MEDIA_TYPE),
				Arguments.of("WebP가 아닌 RIFF 파일", new byte[] {'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'A', 'V', 'E'},
						CommonErrorCode.UNSUPPORTED_MEDIA_TYPE));
	}

	@Test
	void rejectsImagesExceedingConfiguredSizeBeforeCallingGoogle() {
		GoogleVisionOcrClient limitedClient = new GoogleVisionOcrClient(googleClient, properties(4));

		assertFailure(() -> limitedClient.detectText(PNG), CommonErrorCode.PAYLOAD_TOO_LARGE);

		verifyNoInteractions(googleClient);
	}

	@Test
	void acceptsAnImageExactlyAtTheConfiguredSizeLimit() {
		GoogleVisionOcrClient limitedClient = new GoogleVisionOcrClient(googleClient, properties(JPEG.length));
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(emptyTextResponse());

		limitedClient.detectText(JPEG);

		verify(googleClient).batchAnnotateImages(anyList());
	}

	@ParameterizedTest
	@MethodSource("unexpectedResponseCounts")
	void rejectsMissingOrExtraImageResponses(BatchAnnotateImagesResponse response) {
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(response);

		assertFailure(() -> client.detectText(JPEG), OcrErrorCode.OCR_FAILED);
	}

	static Stream<BatchAnnotateImagesResponse> unexpectedResponseCounts() {
		return Stream.of(BatchAnnotateImagesResponse.getDefaultInstance(),
				BatchAnnotateImagesResponse.newBuilder()
						.addResponses(AnnotateImageResponse.getDefaultInstance())
						.addResponses(AnnotateImageResponse.getDefaultInstance()).build());
	}

	@ParameterizedTest(name = "provider status {0} maps to {1}")
	@MethodSource("imageErrors")
	void mapsImageLevelFailuresWithoutExposingProviderMessage(int statusCode, ErrorCode expected) {
		when(googleClient.batchAnnotateImages(anyList())).thenReturn(response(
				AnnotateImageResponse.newBuilder().setError(Status.newBuilder()
						.setCode(statusCode).setMessage("provider diagnostic details")).build()));

		assertFailure(() -> client.detectText(JPEG), expected);
	}

	static Stream<Arguments> imageErrors() {
		return Stream.of(
				Arguments.of(4, OcrErrorCode.OCR_TIMEOUT),
				Arguments.of(14, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(8, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(16, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(7, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(3, OcrErrorCode.OCR_FAILED),
				Arguments.of(13, OcrErrorCode.OCR_FAILED));
	}

	@ParameterizedTest(name = "RPC status {0} maps to {1}")
	@MethodSource("rpcErrors")
	void mapsRpcFailuresToOcrErrorCodes(StatusCode.Code code, ErrorCode expected) {
		ApiException failure = mock(ApiException.class);
		StatusCode statusCode = mock(StatusCode.class);
		when(statusCode.getCode()).thenReturn(code);
		when(failure.getStatusCode()).thenReturn(statusCode);
		when(googleClient.batchAnnotateImages(anyList())).thenThrow(failure);

		assertFailure(() -> client.detectText(JPEG), expected);
		verify(googleClient).batchAnnotateImages(anyList());
	}

	static Stream<Arguments> rpcErrors() {
		return Stream.of(
				Arguments.of(StatusCode.Code.DEADLINE_EXCEEDED, OcrErrorCode.OCR_TIMEOUT),
				Arguments.of(StatusCode.Code.UNAVAILABLE, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(StatusCode.Code.RESOURCE_EXHAUSTED, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(StatusCode.Code.UNAUTHENTICATED, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(StatusCode.Code.PERMISSION_DENIED, OcrErrorCode.OCR_UNAVAILABLE),
				Arguments.of(StatusCode.Code.INTERNAL, OcrErrorCode.OCR_FAILED));
	}

	private static OcrProperties properties(long maxImageBytes) {
		return new OcrProperties(true, "test-project", Duration.ofSeconds(8), maxImageBytes);
	}

	private static BatchAnnotateImagesResponse emptyTextResponse() {
		return response(AnnotateImageResponse.getDefaultInstance());
	}

	private static BatchAnnotateImagesResponse response(AnnotateImageResponse response) {
		return BatchAnnotateImagesResponse.newBuilder().addResponses(response).build();
	}

	private static void assertFailure(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class, exception -> {
			assertThat(exception.getErrorCode()).isEqualTo(expected);
			assertThat(exception.getMessage()).isEqualTo(expected.getMessage());
		});
	}
}
