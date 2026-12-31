package com.bossestrait;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class TraitCommand {
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bosstrait")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("add").then(mobArgument()
                        .then(traitArgument().executes(c -> change(c, true)))))
                .then(Commands.literal("remove").then(mobArgument()
                        .then(traitArgument().executes(c -> change(c, false)))))
                .then(Commands.literal("clear").then(mobArgument().executes(TraitCommand::clear)))
                .then(Commands.literal("list").executes(TraitCommand::list))
                .then(Commands.literal("traits").executes(c ->
                        say(c, "Traits: " + String.join(", ", TraitConfig.all().keySet()))))
                .then(Commands.literal("reload").executes(c -> {
                    if (!TraitConfig.load()) return fail(c, "traits-v3.json has an error, see the log. Old traits kept.");
                    if (!TraitData.get().load()) return fail(c, "bosses.json has an error, see the log. Old list kept.");
                    refreshLoaded(c);
                    return say(c, "Reloaded " + TraitConfig.all().size() + " traits");
                })));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> mobArgument() {
        return Commands.argument("mob", ResourceLocationArgument.id()).suggests((c, builder) ->
                SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), builder));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> traitArgument() {
        return Commands.argument("trait", StringArgumentType.word()).suggests((c, builder) ->
                SharedSuggestionProvider.suggest(TraitConfig.all().keySet(), builder));
    }

    private static int change(CommandContext<CommandSourceStack> c, boolean add) {
        ResourceLocation mob = ResourceLocationArgument.getId(c, "mob");
        String trait = StringArgumentType.getString(c, "trait");
        if (!TraitData.get().readable()) return fail(c, "Fix bosses.json first, then /bosstrait reload");
        if (add && !BuiltInRegistries.ENTITY_TYPE.containsKey(mob)) return fail(c, "No mob with id " + mob);
        if (add && !TraitConfig.all().containsKey(trait)) return fail(c, "No trait named " + trait);

        TraitData data = TraitData.get();
        Set<String> set = data.mobs.computeIfAbsent(mob.toString(), k -> new LinkedHashSet<>());
        boolean changed = add ? set.add(trait) : set.remove(trait);
        if (set.isEmpty()) data.mobs.remove(mob.toString());
        if (!changed) return fail(c, mob + (add ? " already has " : " does not have ") + trait);
        if (!data.save()) fail(c, "Could not write bosses.json, see the log");
        refreshLoaded(c);
        if (add) {
            for (String id : TraitConfig.all().get(trait).effectIds()) {
                ResourceLocation key = ResourceLocation.tryParse(String.valueOf(id));
                if (key == null || !BuiltInRegistries.MOB_EFFECT.containsKey(key)) {
                    fail(c, "Warning: effect not found (is its mod installed?): " + id);
                }
            }
        }
        return say(c, (add ? "Added " : "Removed ") + trait + (add ? " to " : " from ") + mob);
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        ResourceLocation mob = ResourceLocationArgument.getId(c, "mob");
        TraitData data = TraitData.get();
        if (!data.readable()) return fail(c, "Fix bosses.json first, then /bosstrait reload");
        if (data.mobs.remove(mob.toString()) == null) return fail(c, mob + " has no traits");
        if (!data.save()) fail(c, "Could not write bosses.json, see the log");
        refreshLoaded(c);
        return say(c, "Cleared traits of " + mob);
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        TraitData data = TraitData.get();
        if (data.mobs.isEmpty()) return say(c, "No mobs have traits yet");
        data.mobs.forEach((mob, set) -> say(c, mob + ": " + String.join(", ", set)));
        return 1;
    }

    /** Updates bosses that are already in the world. */
    private static void refreshLoaded(CommandContext<CommandSourceStack> c) {
        for (ServerLevel level : c.getSource().getServer().getAllLevels()) {
            List<LivingEntity> mobs = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living) mobs.add(living);
            }
            mobs.forEach(TraitHandler::refresh);
        }
    }

    private static int say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
