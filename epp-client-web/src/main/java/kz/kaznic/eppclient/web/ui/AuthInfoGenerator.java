package kz.kaznic.eppclient.web.ui;

import java.security.SecureRandom;

/** Random authInfo for domain and contact forms; distinct from an EPP account password. */
final class AuthInfoGenerator {
    private static final String CHARACTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!#$%&*+-=?";
    private static final int LENGTH = 20;
    private static final SecureRandom RANDOM = new SecureRandom();

    private AuthInfoGenerator() {}

    static String generate() {
        StringBuilder value = new StringBuilder(LENGTH);
        for (int index = 0; index < LENGTH; index++) {
            value.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
        }
        return value.toString();
    }
}
