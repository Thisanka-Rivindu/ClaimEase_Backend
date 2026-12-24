package lk.acpt.clamEase_Backend.util;

public final class PiiMasker {

    private static final int VISIBLE = 4;

    private PiiMasker() {
    }

    /** Hides all but the last 4 characters: 199012345678 becomes ********5678. */
    public static String mask(String value) {
        if (value == null) {
            return null;
        }
        int hidden = Math.max(0, value.length() - VISIBLE);
        return "*".repeat(hidden) + value.substring(hidden);
    }
}
