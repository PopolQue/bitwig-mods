package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.check;
import static patchbaymods.gridblueprints.TestRunner.eq;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import patchbaymods.gridblueprints.BlueprintLibrary.Entry;

final class BlueprintLibraryTest {

    private static Path tempDir() throws IOException {
        Path dir = Files.createTempDirectory("gridbp-test");
        dir.toFile().deleteOnExit();
        return dir;
    }

    private static void wipe(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }

    static void testSaveThenListThenLoad() throws IOException {
        Path dir = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            Entry e = lib.save(BlueprintTest.sample());
            check(e.file().getFileName().toString().endsWith(".gridbp"), "file extension: " + e.file());
            check(e.file().getParent().equals(dir), "saved inside the library folder");
            List<Entry> all = lib.scan();
            eq(1, all.size());
            eq("Wobble Bass", all.get(0).blueprint().name());
            if (dir.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                eq("rw-r--r--", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(e.file())));
            }
            eq(List.of(), lib.problems());
        } finally {
            wipe(dir);
        }
    }

    static void testSuggestedNamesMakeReadableFileNames() {
        eq("2x LFO + ADSR + Union", BlueprintLibrary.fileBase("2\u00d7 LFO + ADSR + Union"));
        eq("Noise Transient - Noise - AD - HP", BlueprintLibrary.fileBase("Noise Transient: Noise \u2192 AD \u2192 HP"));
        eq("Quantized S-H Melody", BlueprintLibrary.fileBase("Quantized S/H Melody"));
    }

    static void testFileNamesAreSafeAndUnique() throws IOException {
        Path dir = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            Blueprint nasty = BlueprintTest.sample().withName("../../etc/pass:wd *?\\\"<>|");
            Entry a = lib.save(nasty);
            Entry b = lib.save(nasty);
            check(a.file().getParent().equals(dir) && b.file().getParent().equals(dir), "both inside the folder");
            check(!a.file().equals(b.file()), "unique names: " + a.file() + " " + b.file());
            String name = a.file().getFileName().toString();
            check(name.matches("[A-Za-z0-9 ._()+-]+\\.gridbp"), "safe name: " + name);
        } finally {
            wipe(dir);
        }
    }

    static void testUpdateRewritesInPlaceAtomically() throws IOException {
        Path dir = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            Entry e = lib.save(BlueprintTest.sample());
            Entry renamed = lib.update(e, e.blueprint().withName("Better Name").withTags(List.of("x")));
            eq(e.file(), renamed.file());
            eq("Better Name", lib.scan().get(0).blueprint().name());
            try (Stream<Path> s = Files.list(dir)) {
                eq(1L, s.count()); // no temp file left behind
            }
        } finally {
            wipe(dir);
        }
    }

    static void testDeleteOnlyInsideTheFolder() throws IOException {
        Path dir = tempDir();
        Path outside = Files.createTempFile("not-in-library", ".gridbp");
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            Entry e = lib.save(BlueprintTest.sample());
            Entry foreign = new Entry(outside, BlueprintTest.sample(), Instant.now());
            try {
                lib.delete(foreign);
                throw new AssertionError("deleted a file outside the library");
            } catch (IllegalArgumentException expected) {
                check(Files.exists(outside), "outside file untouched");
            }
            Entry sneaky = new Entry(dir.resolve("../" + outside.getFileName()), BlueprintTest.sample(), Instant.now());
            try {
                lib.delete(sneaky);
                throw new AssertionError("followed .. out of the library");
            } catch (IllegalArgumentException expected) {
                check(Files.exists(outside), "outside file untouched");
            }
            lib.delete(e);
            eq(0, lib.scan().size());
        } finally {
            Files.deleteIfExists(outside);
            wipe(dir);
        }
    }

    static void testBrokenFilesAreReportedNotFatal() throws IOException {
        Path dir = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            lib.save(BlueprintTest.sample());
            Files.writeString(dir.resolve("broken.gridbp"), "{ not json", StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("other.txt"), "ignored", StandardCharsets.UTF_8);
            eq(1, lib.scan().size());
            eq(1, lib.problems().size());
            check(lib.problems().get(0).contains("broken.gridbp"), "problem names the file: " + lib.problems());
        } finally {
            wipe(dir);
        }
    }

    static void testMissingFolderIsCreatedOnSave() throws IOException {
        Path parent = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(parent.resolve("Blueprints"));
            eq(0, lib.scan().size());
            lib.save(BlueprintTest.sample());
            eq(1, lib.scan().size());
        } finally {
            wipe(parent);
        }
    }

    static void testScanOfAThousandBlueprintsIsFast() throws IOException {
        Path dir = tempDir();
        try {
            BlueprintLibrary lib = new BlueprintLibrary(dir);
            String json = BlueprintTest.sample().toJson();
            for (int i = 0; i < 1000; i++) Files.writeString(dir.resolve("bp" + i + ".gridbp"), json, StandardCharsets.UTF_8);
            lib.scan(); // warm up
            long t0 = System.nanoTime();
            eq(1000, lib.scan().size());
            long ms = (System.nanoTime() - t0) / 1_000_000;
            System.out.println("  perf: scan(1000 blueprints) = " + ms + " ms");
            check(ms < 200, "scan took " + ms + " ms (NFR-3 target 200 ms)");
        } finally {
            wipe(dir);
        }
    }
}
