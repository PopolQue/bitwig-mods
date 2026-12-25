package patchbaymods.gridblueprints;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/** Reads the Bitwig version from a native preset's header (the "application_version_name" meta field). */
final class PresetHeader {
    private static final byte[] KEY = "application_version_name".getBytes(StandardCharsets.US_ASCII);
    private static final int SEARCH_LIMIT = 4096;
    private static final byte STRING_TYPE = 8;

    private PresetHeader() {}

    static Optional<String> applicationVersion(byte[] preset) {
        if (preset.length < 4 || preset[0] != 'B' || preset[1] != 't' || preset[2] != 'W' || preset[3] != 'g') return Optional.empty();
        int limit = Math.min(preset.length, SEARCH_LIMIT) - KEY.length;
        for (int i = 4; i <= limit; i++) {
            if (!matchesAt(preset, i)) continue;
            int p = i + KEY.length;
            if (p + 5 > preset.length || preset[p] != STRING_TYPE) return Optional.empty();
            int len = ((preset[p + 1] & 0xff) << 24) | ((preset[p + 2] & 0xff) << 16) | ((preset[p + 3] & 0xff) << 8) | (preset[p + 4] & 0xff);
            if (len <= 0 || len > 64 || p + 5 + len > preset.length) return Optional.empty();
            return Optional.of(new String(preset, p + 5, len, StandardCharsets.UTF_8));
        }
        return Optional.empty();
    }

    private static boolean matchesAt(byte[] data, int at) {
        for (int k = 0; k < KEY.length; k++) if (data[at + k] != KEY[k]) return false;
        return true;
    }

    /** The platform name blueprints record: macos, windows or linux. */
    static String platform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("mac") ? "macos" : os.contains("win") ? "windows" : "linux";
    }
}
