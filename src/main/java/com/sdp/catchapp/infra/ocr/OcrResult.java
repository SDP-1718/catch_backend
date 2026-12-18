package com.sdp.catchapp.infra.ocr;

import java.util.List;

public record OcrResult(String text, List<Word> words) {

	public OcrResult {
		words = List.copyOf(words);
	}

	public record Word(String text, float confidence, List<Vertex> vertices) {

		public Word {
			vertices = List.copyOf(vertices);
		}
	}

	public record Vertex(int x, int y) {
	}
}
