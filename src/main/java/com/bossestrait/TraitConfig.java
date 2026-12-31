package com.bossestrait;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.neoforged.fml.loading.FMLPaths;

import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Loads config/bossestrait/traits-v3.json, creating it from the built-in copy on first run. */
public class TraitConfig {
    private static Map<String, Trait> traits = new LinkedHashMap<>();

    static Map<String, Trait> all() {
        return traits;
    }

    static boolean load() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("bossestrait").resolve("traits-v3.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                try (InputStream in = TraitConfig.class.getResourceAsStream("/bossestrait/traits.json")) {
                    Files.copy(in, file);
                }
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                Map<String, Trait> loaded = new Gson().fromJson(reader,
                        new TypeToken<LinkedHashMap<String, Trait>>() {}.getType());
                if (loaded == null) return false;
                loaded.values().removeIf(t -> t == null);
                traits = loaded;
            }
            return true;
        } catch (Exception e) {
            BossesTrait.LOGGER.error("Could not load {}", file, e);
            return false;
        }
    }
}
