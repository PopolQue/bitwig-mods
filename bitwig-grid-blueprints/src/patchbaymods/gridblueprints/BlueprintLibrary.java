package patchbaymods.gridblueprints;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The folder of {@code .gridbp} files. Writes are atomic (temp file in the same folder, then an atomic move:
 * NFR-7); writes and deletes never leave the folder (NFR-2). Broken files are listed in {@link #problems()}
 * instead of failing the scan. No Bitwig dependency.
 */
public final class BlueprintLibrary {
    public static final String EXTENSION = ".gridbp";

    /** A blueprint file and what it holds. */
    public record Entry(Path file, Blueprint blueprint, Instant modified) {}

    private final Path folder;
    private volatile List<String> problems = List.of();

    public BlueprintLibrary(Path folder) {
        this.folder = folder.toAbsolutePath().normalize();
    }

    public Path folder() {
        return folder;
    }

    /** Reads every blueprint in the folder (not its subfolders). A missing folder is an empty library. */
    public List<Entry> scan() throws IOException {
        List<Entry> entries = new ArrayList<>();
        List<String> found = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + EXTENSION)) {
                for (Path file : files) {
                    if (!Files.isRegularFile(file)) continue;
                    try {
                        Blueprint b = Blueprint.fromJson(Files.readString(file, StandardCharsets.UTF_8));
                        entries.add(new Entry(file, b, Files.getLastModifiedTime(file).toInstant()));
                    } catch (Blueprint.InvalidBlueprintException | IOException e) {
                        found.add(file.getFileName() + ": " + e.getMessage());
                    }
                }
            }
        }
        problems = List.copyOf(found);
        return entries;
    }

    /** Files the last scan couldn't read, as "file: reason". */
    public List<String> problems() {
        return problems;
    }

    /** Saves a new blueprint under a file name made from its name, unique in the folder. */
    public Entry save(Blueprint blueprint) throws IOException {
        Files.createDirectories(folder);
        String base = fileBase(blueprint.name());
        Path file = folder.resolve(base + EXTENSION);
        for (int n = 2; Files.exists(file); n++) file = folder.resolve(base + " (" + n + ")" + EXTENSION);
        write(file, blueprint);
        return new Entry(file, blueprint, Files.getLastModifiedTime(file).toInstant());
    }

    /** Replaces an existing blueprint's file with an edited blueprint (rename, tags, notes). */
    public Entry update(Entry entry, Blueprint edited) throws IOException {
        Path file = inside(entry.file());
        write(file, edited);
        return new Entry(file, edited, Files.getLastModifiedTime(file).toInstant());
    }

    /** Deletes a blueprint's file; refuses any path outside the folder. */
    public void delete(Entry entry) throws IOException {
        Files.deleteIfExists(inside(entry.file()));
    }

    private void write(Path file, Blueprint blueprint) throws IOException {
        Path temp = Files.createTempFile(folder, ".gridbp-", ".tmp");
        try {
            Files.writeString(temp, blueprint.toJson(), StandardCharsets.UTF_8);
            readableByOthers(temp);
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Temp files start private (rw-------); a blueprint is meant to be shared, so make it rw-r--r-- where POSIX applies. */
    private static void readableByOthers(Path file) throws IOException {
        try {
            Files.setPosixFilePermissions(file, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
        } catch (UnsupportedOperationException notPosix) {
            // Windows: no POSIX permissions; the file is already readable
        }
    }

    /** The path itself, if it is a blueprint file directly in the folder; else an IllegalArgumentException. */
    private Path inside(Path file) {
        Path p = file.toAbsolutePath().normalize();
        if (!folder.equals(p.getParent()) || !p.getFileName().toString().endsWith(EXTENSION)) {
            throw new IllegalArgumentException("not a blueprint in the library: " + file);
        }
        return p;
    }

    /**
     * A file name from a blueprint name: letters, digits, space and . _ ( ) - + only, at most 80 characters. Arrows,
     * slashes and colons become dashes and the multiplication sign an x, so names stay readable.
     */
    static String fileBase(String name) {
        String cleaned = name.replace('\u00d7', 'x').replace('\u2192', '-').replace('/', '-').replace(":", " -")
                .replaceAll("\\s+", " ").replaceAll("[^A-Za-z0-9 ._()+-]", "_").replaceAll("^[ .]+", "").strip();
        if (cleaned.length() > 80) cleaned = cleaned.substring(0, 80).strip();
        return cleaned.isEmpty() ? "Blueprint" : cleaned;
    }
}
