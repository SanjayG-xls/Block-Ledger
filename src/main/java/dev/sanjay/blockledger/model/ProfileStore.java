package dev.sanjay.blockledger.model;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;

public final class ProfileStore {
    private static final Gson JSON = new Gson();
    private final Path file;
    private final Path backup;

    public ProfileStore(Path file) {
        this.file = file;
        backup = file.resolveSibling(file.getFileName() + ".bak");
    }

    private Profile read(Path path) {
        try {
            Profile value = JSON.fromJson(Files.readString(path), Profile.class);
            if (value == null || value.version != 1) return null;
            java.util.Objects.requireNonNull(value.date);
            java.util.Objects.requireNonNull(value.pinned);
            java.util.Objects.requireNonNull(value.equipped);
            java.util.List.copyOf(value.daily);
            java.util.Set.copyOf(value.favorites);
            java.util.Set.copyOf(value.earned);
            java.util.Set.copyOf(value.completedToday);
            validate(value.dailyPrevious);
            validate(value.localCounters);
            java.util.Set.copyOf(value.discoveredBiomes);
            validate(value.dailyProgress);
            value.history.forEach((day, counters) -> {
                java.time.LocalDate.parse(day);
                validate(counters);
            });
            if (!value.date.isEmpty()) java.time.LocalDate.parse(value.date);
            return value;
        } catch (IOException | RuntimeException malformed) {
            return null;
        }
    }

    private static void validate(java.util.Map<String, Long> counters) {
        java.util.Map.copyOf(counters).values().forEach(value -> {
            if (value < 0) throw new IllegalArgumentException("Negative counter");
        });
    }

    public Profile load() {
        Profile value = read(file);
        if (value == null) value = read(backup);
        return value == null ? new Profile() : value;
    }

    public void save(Profile profile) throws IOException {
        Files.createDirectories(file.getParent());
        if (read(file) != null) write(backup, Files.readString(file));
        write(file, JSON.toJson(profile));
    }

    private static void write(Path path, String data) throws IOException {
        Path temporary = Files.createTempFile(path.getParent(), "ledger-", ".tmp");
        try {
            Files.writeString(temporary, data);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}