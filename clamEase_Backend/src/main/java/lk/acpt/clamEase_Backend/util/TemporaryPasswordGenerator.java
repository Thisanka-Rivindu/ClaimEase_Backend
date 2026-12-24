package lk.acpt.clamEase_Backend.util;

import java.security.SecureRandom;
import java.util.stream.Collectors;

public final class TemporaryPasswordGenerator {

    /** Without characters that look alike, such as 0 and O, because people read these out. */
    private static final String CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final int LENGTH = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private TemporaryPasswordGenerator() {
    }

    public static String generate() {
        return RANDOM.ints(LENGTH, 0, CHARACTERS.length())
                .mapToObj(i -> String.valueOf(CHARACTERS.charAt(i)))
                .collect(Collectors.joining());
    }
}
