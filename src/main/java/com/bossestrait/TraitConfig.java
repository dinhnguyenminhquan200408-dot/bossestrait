package com.bossestrait;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.neoforged.fml.loading.FMLPaths;

import java.io.InputStream;
import java.io.InputStreamReader;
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
            JsonObject builtIn;
            try (InputStream in = TraitConfig.class.getResourceAsStream("/bossestrait/traits.json")) {
                builtIn = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            JsonObject user = new JsonObject();
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    user = JsonParser.parseReader(reader).getAsJsonObject();
                }
            }
            boolean added = false;
            if (!user.has("armoring") && user.has("disarm")) {
                JsonObject disarm = user.getAsJsonObject("disarm");
                if (disarm.has("disarm_chance") && disarm.get("disarm_chance").getAsDouble() == 0.15) {
                    disarm.addProperty("disarm_chance", 0.3);
                }
            }
            for (var entry : builtIn.entrySet()) {
                if (!user.has(entry.getKey())) {
                    user.add(entry.getKey(), entry.getValue());
                    added = true;
                }
            }
            Map<String, Trait> loaded = gson.fromJson(user,
                    new TypeToken<LinkedHashMap<String, Trait>>() {}.getType());
            loaded.values().removeIf(t -> t == null);
            if (added) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, gson.toJson(user), StandardCharsets.UTF_8);
            }
            traits = loaded;
            return true;
        } catch (Exception e) {
            BossesTrait.LOGGER.error("Could not load {}", file, e);
            return false;
        }
    }
}
