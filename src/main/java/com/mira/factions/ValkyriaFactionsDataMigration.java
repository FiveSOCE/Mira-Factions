package com.mira.factions;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

/**
 * Non-destructive first-start migration from plugins/MiraFactions.
 * The old directory is never deleted; existing ValkyriaFactions files win.
 */
final class ValkyriaFactionsDataMigration {
    private ValkyriaFactionsDataMigration() { }

    static void migrate(JavaPlugin plugin) {
        Path destination = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        Path parent = destination.getParent();
        if (parent == null) return;
        Path legacy = parent.resolve("MiraFactions");
        if (!Files.isDirectory(legacy)) return;

        try (Stream<Path> walk = Files.walk(legacy)) {
            List<Path> oldFiles = walk.filter(Files::isRegularFile).toList();
            for (Path source : oldFiles) {
                Path relative = legacy.relativize(source);
                Path target = destination.resolve(relative).normalize();
                if (!target.startsWith(destination)) throw new IOException("Unsafe migration path: " + relative);
                Files.createDirectories(target.getParent());
                if (Files.notExists(target)) {
                    Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
                    if (relative.toString().equals("config.yml")) {
                        migratePrefix(target);
                    }
                }
            }
            plugin.getLogger().info("MiraFactions data migration checked. Legacy folder retained for rollback.");
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Could not safely migrate MiraFactions data. Aborting plugin enable to protect faction state.", ex);
        }
    }

    private static void migratePrefix(Path target) throws IOException {
        String old = Files.readString(target, StandardCharsets.UTF_8);
        String changed = old.replace("prefix: \"&5&lMira ", "prefix: \"&5&lValkyria ");
        if (!changed.equals(old)) Files.writeString(target, changed, StandardCharsets.UTF_8);
    }
}
