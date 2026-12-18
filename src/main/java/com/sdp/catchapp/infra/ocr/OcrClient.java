package com.sdp.catchapp.infra.ocr;

public interface OcrClient {

	OcrResult detectText(byte[] image);
}
