package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.eq;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

final class PresetHeaderTest {

    /** The start of a real 6.1.4 preset: magic, meta block, then application_version_name = "6.1.4". */
    static byte[] header(String version) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes("BtWg0003000200c60000174e000000000000000000".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(new byte[] { 0, 0, 0, 4, 0, 0, 0, 4 });
        out.writeBytes("meta".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(new byte[] { 0, 0, 0, 1, 0, 0, 0, 0x18 });
        out.writeBytes("application_version_name".getBytes(StandardCharsets.US_ASCII));
        byte[] v = version.getBytes(StandardCharsets.UTF_8);
        out.writeBytes(new byte[] { 8, 0, 0, 0, (byte) v.length });
        out.writeBytes(v);
        out.writeBytes(new byte[] { 0, 0, 0, 1, 0, 0, 0, 6 });
        out.writeBytes("branch".getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    static void testReadsTheVersion() {
        eq(Optional.of("6.1.4"), PresetHeader.applicationVersion(header("6.1.4")));
        eq(Optional.of("6.2 Beta 1"), PresetHeader.applicationVersion(header("6.2 Beta 1")));
    }

    static void testNotAPresetGivesEmpty() {
        eq(Optional.empty(), PresetHeader.applicationVersion(new byte[0]));
        eq(Optional.empty(), PresetHeader.applicationVersion("hello application_version_name".getBytes(StandardCharsets.US_ASCII)));
        byte[] truncated = java.util.Arrays.copyOf(header("6.1.4"), header("6.1.4").length - 16); // cuts into the version string
        eq(Optional.empty(), PresetHeader.applicationVersion(truncated));
    }

    static void testPlatformName() {
        String os = System.getProperty("os.name").toLowerCase();
        eq(os.contains("mac") ? "macos" : os.contains("win") ? "windows" : "linux", PresetHeader.platform());
    }
}
