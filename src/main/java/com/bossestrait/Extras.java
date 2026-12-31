package com.bossestrait;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;

/** Vampire, thorns, adaptive, summoner, grappler, shockwave, mana eater, last stand and frenzy. */
public class Extras {
    private static final String P = "bossestrait_x_";

    private static List<ServerPlayer> players(LivingEntity mob, double radius) {
        if (!(mob.level() instanceof ServerLevel level)) return List.of();
        return level.players().stream()
                .filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                        && p.distanceToSqr(mob) <= radius * radius)
                .toList();
    }

    private static String type(DamageSource source) {
        return source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("unknown");
    }

    private static void push(ServerPlayer player, Vec3 motion) {
        player.setDeltaMovement(motion);
        player.hurtMarked = true; // sends the new motion to the client
    }

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        long now = victim.level().getGameTime();
        CompoundTag data = victim.getPersistentData();

        for (Trait trait : TraitHandler.traitsOf(victim)) {
            if (trait.last_stand_below > 0 && data.getBoolean(P + "stand_used")) {
                if (now < data.getLong(P + "stand_end")) {
                    event.setCanceled(true);
                    return;
                }
                event.setAmount((float) (event.getAmount() * trait.last_stand_weakness));
            }
            if (trait.adapt_step > 0 && type(source).equals(data.getString(P + "adapt_type"))) {
                double less = Math.min(trait.adapt_max, data.getInt(P + "adapt_count") * trait.adapt_step);
                event.setAmount((float) (event.getAmount() * (1 - less)));
            }
        }

        if (source.getEntity() instanceof LivingEntity boss && boss != victim) {
            for (Trait trait : TraitHandler.traitsOf(boss)) {
                if (trait.frenzy_step > 0) {
                    int stacks = boss.getPersistentData().getInt(P + "frenzy");
                    event.setAmount((float) (event.getAmount() * (1 + stacks * trait.frenzy_step)));
                }
            }
        }
    }

    @SubscribeEvent
    public void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || event.getNewDamage() <= 0 || source.is(DamageTypes.THORNS)) return;
        long now = victim.level().getGameTime();
        Entity attacker = source.getEntity();

        // The attacker's traits.
        if (attacker instanceof LivingEntity boss && boss != victim && boss.isAlive()) {
            CompoundTag data = boss.getPersistentData();
            for (Trait trait : TraitHandler.traitsOf(boss)) {
                if (trait.lifesteal > 0) boss.heal((float) (event.getNewDamage() * trait.lifesteal));
                if (trait.frenzy_step > 0) {
                    data.putInt(P + "frenzy", Math.min(trait.frenzy_max, data.getInt(P + "frenzy") + 1));
                    data.putLong(P + "frenzy_end", now + trait.frenzy_reset_seconds * 20L);
                }
                if (trait.mana_drain > 0 && victim instanceof ServerPlayer player
                        && drainMana(player, (float) trait.mana_drain)) {
                    boss.heal((float) (boss.getMaxHealth() * trait.mana_heal_fraction));
                }
            }
        }

        // The victim's traits.
        CompoundTag data = victim.getPersistentData();
        for (Trait trait : TraitHandler.traitsOf(victim)) {
            if (trait.adapt_step > 0) {
                String type = type(source);
                int count = type.equals(data.getString(P + "adapt_type")) ? data.getInt(P + "adapt_count") : 0;
                data.putString(P + "adapt_type", type);
                data.putInt(P + "adapt_count", count + 1);
            }
            if (trait.reflect > 0 && attacker instanceof LivingEntity hitter && hitter != victim
                    && source.getDirectEntity() == hitter) {
                hitter.hurt(victim.damageSources().thorns(victim), (float) (event.getNewDamage() * trait.reflect));
            }
            if (trait.shockwave_hits > 0) {
                if (now > data.getLong(P + "shock_end")) {
                    data.putInt(P + "shock", 0);
                    data.putLong(P + "shock_end", now + trait.shockwave_window_seconds * 20L);
                }
                data.putInt(P + "shock", data.getInt(P + "shock") + 1);
                if (data.getInt(P + "shock") >= trait.shockwave_hits) {
                    data.putInt(P + "shock", 0);
                    for (ServerPlayer player : players(victim, trait.shockwave_radius)) {
                        Vec3 away = player.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
                        push(player, new Vec3(away.x * 1.5, 0.5, away.z * 1.5));
                    }
                }
            }
            if (trait.last_stand_below > 0 && !data.getBoolean(P + "stand_used") && victim.isAlive()
                    && victim.getHealth() <= victim.getMaxHealth() * trait.last_stand_below) {
                data.putBoolean(P + "stand_used", true);
                data.putLong(P + "stand_end", now + trait.last_stand_seconds * 20L);
            }
        }
    }

    @SubscribeEvent
    public void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity mob) || !(mob.level() instanceof ServerLevel level)
                || !mob.isAlive() || mob.tickCount % 10 != 0) return;
        CompoundTag data = mob.getPersistentData();
        long now = level.getGameTime();
        for (Trait trait : TraitHandler.traitsOf(mob)) {
            if (trait.frenzy_step > 0) {
                if (now >= data.getLong(P + "frenzy_end")) data.putInt(P + "frenzy", 0);
                AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) {
                    speed.addOrUpdateTransientModifier(new AttributeModifier(
                            ResourceLocation.fromNamespaceAndPath(BossesTrait.ID, "frenzy"),
                            data.getInt(P + "frenzy") * trait.frenzy_step,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
            if (trait.summon != null) summon(level, mob, trait.summon);
            if (trait.pull_seconds > 0 && now >= data.getLong(P + "pull")) {
                players(mob, trait.pull_radius).stream()
                        .filter(p -> p.distanceToSqr(mob) > 64)
                        .max((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)))
                        .ifPresent(player -> {
                            Vec3 toward = mob.position().subtract(player.position());
                            Vec3 motion = toward.normalize().scale(Math.min(2.5, toward.length() * 0.15));
                            push(player, motion.add(0, 0.4, 0));
                            data.putLong(P + "pull", now + trait.pull_seconds * 20L);
                        });
            }
        }
    }

    /** Calls minions once at each health line, while a player is nearby. */
    private static void summon(ServerLevel level, LivingEntity mob, Trait.Summon summon) {
        List<ServerPlayer> near = players(mob, 30);
        if (near.isEmpty()) return;
        CompoundTag data = mob.getPersistentData();
        for (double line : Trait.safe(summon.below)) {
            String key = P + "summoned_" + line;
            if (mob.getHealth() >= mob.getMaxHealth() * line || data.getBoolean(key)) continue;
            data.putBoolean(key, true);
            ResourceLocation id = ResourceLocation.tryParse(String.valueOf(summon.mob));
            EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
            if (type == null) {
                BossesTrait.LOGGER.warn("Unknown minion id: {}", summon.mob);
                continue;
            }
            for (int i = 0; i < summon.count; i++) {
                if (type.spawn(level, mob.blockPosition().above(), MobSpawnType.MOB_SUMMONED) instanceof Mob minion) {
                    minion.setTarget(near.get(0));
                }
            }
        }
    }

    /** Uses Iron's Spells by name, so the mod still loads without it. */
    private static boolean drainMana(ServerPlayer player, float amount) {
        try {
            Class<?> magic = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");
            Object data = magic.getMethod("getPlayerMagicData", LivingEntity.class).invoke(null, player);
            float mana = (float) magic.getMethod("getMana").invoke(data);
            if (mana <= 0) return false;
            magic.getMethod("setMana", float.class).invoke(data, Math.max(0, mana - amount));
            return true;
        } catch (ReflectiveOperationException | ClassCastException e) {
            BossesTrait.LOGGER.warn("Mana Eater could not reach Iron's Spells: {}", e.toString());
            return false;
        }
    }
}
