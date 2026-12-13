package com.travelmate.util;

import java.security.SecureRandom;

public final class ReferenceGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private ReferenceGenerator() {
    }

    public static String bookingReference() {
        return "TM-" + random(8);
    }

    public static String token() {
        return random(40);
    }

    private static String random(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
