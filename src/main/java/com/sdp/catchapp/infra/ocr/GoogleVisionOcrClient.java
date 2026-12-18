package com.sdp.catchapp.infra.ocr;

import com.google.api.gax.rpc.ApiException;
import com.google.cloud.vision.v1.AnnotateImageRequest;
import com.google.cloud.vision.v1.AnnotateImageResponse;
import com.google.cloud.vision.v1.BatchAnnotateImagesResponse;
import com.google.cloud.vision.v1.Feature;
import com.google.cloud.vision.v1.Image;
import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.cloud.vision.v1.ImageContext;
import com.google.cloud.vision.v1.TextDetectionParams;
import com.google.cloud.vision.v1.Word;
import com.google.protobuf.ByteString;
import com.google.rpc.Code;
import com.sdp.catchapp.global.exception.BusinessException;
import com.sdp.catchapp.global.exception.CommonErrorCode;
import java.util.List;
import java.util.stream.Collectors;

public class GoogleVisionOcrClient implements OcrClient {

	private final ImageAnnotatorClient client;
	private final OcrProperties properties;

	GoogleVisionOcrClient(ImageAnnotatorClient client, OcrProperties properties) {
		this.client = client;
		this.properties = properties;
	}

	@Override
	public OcrResult detectText(byte[] image) {
		validateImage(image);
		AnnotateImageRequest request = AnnotateImageRequest.newBuilder()
				.setImage(Image.newBuilder().setContent(ByteString.copyFrom(image)))
				.addFeatures(Feature.newBuilder().setType(Feature.Type.TEXT_DETECTION))
				.setImageContext(ImageContext.newBuilder().setTextDetectionParams(
						TextDetectionParams.newBuilder().setEnableTextDetectionConfidenceScore(true)))
				.build();
		BatchAnnotateImagesResponse batch;
		try {
			batch = client.batchAnnotateImages(List.of(request));
		} catch (ApiException exception) {
			throw providerFailure(exception.getStatusCode().getCode().name());
		}
		if (batch.getResponsesCount() != 1) {
			throw new BusinessException(OcrErrorCode.OCR_FAILED);
		}
		AnnotateImageResponse response = batch.getResponses(0);
		if (response.hasError() && response.getError().getCode() != 0) {
			Code code = Code.forNumber(response.getError().getCode());
			throw providerFailure(code == null ? "UNKNOWN" : code.name());
		}
		List<OcrResult.Word> words = response.getFullTextAnnotation().getPagesList().stream()
				.flatMap(page -> page.getBlocksList().stream())
				.flatMap(block -> block.getParagraphsList().stream())
				.flatMap(paragraph -> paragraph.getWordsList().stream())
				.map(this::toWord)
				.toList();
		return new OcrResult(response.getFullTextAnnotation().getText(), words);
	}

	private OcrResult.Word toWord(Word word) {
		String text = word.getSymbolsList().stream()
				.map(symbol -> symbol.getText())
				.collect(Collectors.joining());
		List<OcrResult.Vertex> vertices = word.getBoundingBox().getVerticesList().stream()
				.map(vertex -> new OcrResult.Vertex(vertex.getX(), vertex.getY()))
				.toList();
		return new OcrResult.Word(text, word.getConfidence(), vertices);
	}

	private void validateImage(byte[] image) {
		if (image == null || image.length == 0) {
			throw new BusinessException(CommonErrorCode.VALIDATION_ERROR);
		}
		if (image.length > properties.maxImageBytes()) {
			throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
		}
		boolean jpeg = matches(image, 0, 0xff, 0xd8, 0xff);
		boolean png = matches(image, 0, 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a);
		boolean webp = matches(image, 0, 'R', 'I', 'F', 'F') && matches(image, 8, 'W', 'E', 'B', 'P');
		if (!jpeg && !png && !webp) {
			throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
		}
	}

	private boolean matches(byte[] image, int offset, int... signature) {
		if (image.length < offset + signature.length) {
			return false;
		}
		for (int i = 0; i < signature.length; i++) {
			if (Byte.toUnsignedInt(image[offset + i]) != signature[i]) {
				return false;
			}
		}
		return true;
	}

	private BusinessException providerFailure(String code) {
		OcrErrorCode errorCode = switch (code) {
			case "DEADLINE_EXCEEDED" -> OcrErrorCode.OCR_TIMEOUT;
			case "UNAVAILABLE", "RESOURCE_EXHAUSTED", "UNAUTHENTICATED", "PERMISSION_DENIED", "CANCELLED"
					-> OcrErrorCode.OCR_UNAVAILABLE;
			default -> OcrErrorCode.OCR_FAILED;
		};
		return new BusinessException(errorCode);
	}
}
