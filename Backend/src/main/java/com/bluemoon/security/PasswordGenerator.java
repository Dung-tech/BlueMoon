package com.bluemoon.security;

import java.security.SecureRandom;

/** Sinh mật khẩu tạm ngẫu nhiên, dễ đọc (bỏ ký tự dễ nhầm) / random, readable temporary passwords. */
public final class PasswordGenerator {
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGIT = "23456789";
    private static final String ALL = UPPER + LOWER + DIGIT;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator() {
    }

    /** 12 ký tự, luôn có chữ hoa, chữ thường và số / 12 chars with upper, lower and digit. */
    public static String temporary() {
        char[] c = new char[12];
        c[0] = pick(UPPER);
        c[1] = pick(LOWER);
        c[2] = pick(DIGIT);
        for (int i = 3; i < c.length; i++) {
            c[i] = pick(ALL);
        }
        for (int i = c.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char t = c[i];
            c[i] = c[j];
            c[j] = t;
        }
        return new String(c);
    }

    private static char pick(String s) {
        return s.charAt(RANDOM.nextInt(s.length()));
    }
}
