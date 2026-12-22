package com.antcolonies.entity.body;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.antcolonies.ColonyFrameworkMod;

import net.neoforged.fml.ModList;

/**
 * Reads a mod's clip files, block moves and spot tables once on a spare thread while the game starts (2026-12-22). They
 * were read the first time an animal of the kind was met, on the server's thread: a lion's clip file is 12 to 16 MB, so
 * the first lion, monitor, buffalo ... of a session each stopped the world 70 to 110 ms (55 such stops in the user's
 * logs, the worst with several kinds met at once). Nothing is kept that was not kept before: the same tables, made
 * early ({@link Clips#of}, {@link BlockMoves#of}, {@link Spots#of}); an animal met before its file's turn reads it
 * itself, as it always did.
 * <p>
 * The files are found by looking in the mod's own folders, so a new animal's are read with no list to keep.
 */
public final class ReadAhead {
    private ReadAhead() {
    }

    /**
     * Starts reading; returns at once.
     *
     * @param owner  a class of the mod (its jar is where the files are read from)
     * @param wanted which files, by the file's name without its ending
     */
    public static void start(Class<?> owner, String modId, Predicate<String> wanted) {
        Path assets = ModList.get().getModFileById(modId).getFile().findResource("assets", modId);
        Thread thread = new Thread(() -> read(owner, modId, assets, wanted), "Clip files read ahead (" + modId + ")");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    /** Reads them all, here and now; how many were read. */
    static int read(Class<?> owner, String modId, Path assets, Predicate<String> wanted) {
        long start = System.nanoTime();
        int files = each(assets.resolve("spots"), ".json", wanted, name -> Spots.of(owner, modId, name))
                + each(assets.resolve("block_moves"), ".json", wanted, name -> BlockMoves.of(owner, modId, name))
                + each(assets.resolve("animations").resolve("entity"), ".animation.json", wanted, name -> Clips.of(owner, modId, name));
        ColonyFrameworkMod.LOGGER.info("[read ahead] {} clip, move and spot files of {} read in {} ms, on a spare thread",
                files, modId, (System.nanoTime() - start) / 1_000_000L);
        return files;
    }

    private static int each(Path folder, String ending, Predicate<String> wanted, Consumer<String> reader) {
        List<String> names;
        try (Stream<Path> files = Files.list(folder)) {
            names = files.map(file -> file.getFileName().toString()).filter(file -> file.endsWith(ending))
                    .map(file -> file.substring(0, file.length() - ending.length())).filter(wanted).sorted().toList();
        } catch (Exception e) {
            ColonyFrameworkMod.LOGGER.warn("[read ahead] cannot look in {}: its files are read when first needed", folder, e);
            return 0;
        }
        int read = 0;
        for (String name : names) {
            try {
                reader.accept(name);
                read++;
            } catch (RuntimeException e) {
                // (said again, louder, by the animal that needs it)
                ColonyFrameworkMod.LOGGER.warn("[read ahead] {} in {} cannot be read", name, folder, e);
            }
        }
        return read;
    }
}
