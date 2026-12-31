package com.bossestrait;

import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Which traits each mob id has. Kept in config/bossestrait/bosses.json, shared by all worlds. */
public class TraitData {
    private static final TraitData INSTANCE = new TraitData();
    final Map<String, Set<String>> mobs = new LinkedHashMap<>();
    /** False while bosses.json is unreadable, so a typo never gets the file overwritten. */
    private boolean readable = true;

    static TraitData get() {
        return INSTANCE;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("bossestrait").resolve("bosses.json");
    }

    boolean load() {
        Path file = file();
        if (Files.notExists(file)) {
            mobs.clear();
            readable = true;
            return true;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, Set<String>> loaded = new GsonBuilder().create().fromJson(reader,
                    new TypeToken<LinkedHashMap<String, LinkedHashSet<String>>>() {}.getType());
            mobs.clear();
            if (loaded != null) {
                loaded.values().removeIf(v -> v == null);
                mobs.putAll(loaded);
            }
            readable = true;
        } catch (Exception e) {
            BossesTrait.LOGGER.error("Could not load {}", file, e);
            readable = false;
        }
        return readable;
    }

    boolean save() {
        if (!readable) return false;
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(mobs),
                    StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            BossesTrait.LOGGER.error("Could not save {}", file(), e);
            return false;
        }
    }

    boolean readable() {
        return readable;
    }

    /** Loads the config, then moves over anything an older version stored inside this world. */
    void start(MinecraftServer server) {
        if (!load()) return;
        Legacy old = server.overworld().getDataStorage().get(
                new SavedData.Factory<>(Legacy::new, Legacy::load), "bossestrait");
        if (old == null || old.mobs.isEmpty()) return;
        old.mobs.forEach((mob, set) -> mobs.computeIfAbsent(mob, k -> new LinkedHashSet<>()).addAll(set));
        if (save()) {
            old.mobs.clear();
            old.setDirty();
        }
    }

    /** The per-world storage used up to version 1.3. Only read for the move above. */
    static class Legacy extends SavedData {
        final Map<String, Set<String>> mobs = new LinkedHashMap<>();

        static Legacy load(CompoundTag tag, HolderLookup.Provider provider) {
            Legacy data = new Legacy();
            for (String mob : tag.getAllKeys()) {
                Set<String> set = new LinkedHashSet<>();
                ListTag list = tag.getList(mob, Tag.TAG_STRING);
                for (int i = 0; i < list.size(); i++) set.add(list.getString(i));
                data.mobs.put(mob, set);
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
            return tag; // emptied after the move
        }
    }
}
