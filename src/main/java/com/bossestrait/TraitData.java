package com.bossestrait;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Which traits each mob id has. Saved with the world. */
public class TraitData extends SavedData {
    final Map<String, Set<String>> mobs = new LinkedHashMap<>();

    static TraitData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TraitData::new, TraitData::load), "bossestrait");
    }

    static TraitData load(CompoundTag tag, HolderLookup.Provider provider) {
        TraitData data = new TraitData();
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
        mobs.forEach((mob, set) -> {
            ListTag list = new ListTag();
            set.forEach(t -> list.add(StringTag.valueOf(t)));
            tag.put(mob, list);
        });
        return tag;
    }
}
