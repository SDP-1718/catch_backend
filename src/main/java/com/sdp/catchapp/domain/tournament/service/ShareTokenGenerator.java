package com.sdp.catchapp.domain.tournament.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class ShareTokenGenerator {

	private static final char[] ALPHABET =
			"0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();
	private static final int LENGTH = 12;

	private final SecureRandom random = new SecureRandom();

	public String generate() {
		char[] token = new char[LENGTH];
		for (int i = 0; i < LENGTH; i++) {
			token[i] = ALPHABET[random.nextInt(ALPHABET.length)];
		}
		return new String(token);
	}
}
