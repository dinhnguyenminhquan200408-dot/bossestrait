package com.bossestrait;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;

/** Executioner, anti-ranged, sleeping giant, blink, meteor, cleanser, thief, pack leader and blood moon. */
public class Extras2 {
    private static final String P = "bossestrait_y_";

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        boolean night = victim.level().isNight();
        float amount = event.getAmount();

        for (Trait trait : TraitHandler.traitsOf(victim)) {
            if (trait.range_reduction_per_block > 0 && event.getSource().getEntity() != null) {
                double blocks = victim.distanceTo(event.getSource().getEntity()) - trait.range_free_blocks;
                double less = Math.min(trait.range_reduction_max, Math.max(0, blocks) * trait.range_reduction_per_block);
                amount *= (float) (1 - less);
            }
            if (night && trait.night_reduction > 0) amount *= (float) (1 - trait.night_reduction);
        }

        if (event.getSource().getEntity() instanceof LivingEntity boss && boss != victim) {
            CompoundTag data = boss.getPersistentData();
            for (Trait trait : TraitHandler.traitsOf(boss)) {
                if (trait.execute_multiplier > 0
                        && victim.getHealth() < victim.getMaxHealth() * trait.execute_below) {
                    amount *= (float) trait.execute_multiplier;
                }
                if (night && trait.night_damage_multiplier > 0) amount *= (float) trait.night_damage_multiplier;
                if (trait.growth_per_minute > 0 && data.contains(P + "fight_start")) {
                    long minutes = (boss.level().getGameTime() - data.getLong(P + "fight_start")) / 1200;
                    amount *= (float) (1 + Math.min(trait.growth_max, minutes * trait.growth_per_minute));
                }
            }
        }
        event.setAmount(amount);
    }

    @SubscribeEvent
    public void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getNewDamage() <= 0) return;
        long now = level.getGameTime();

        if (event.getSource().getEntity() instanceof LivingEntity boss && boss != victim && boss.isAlive()) {
            for (Trait trait : TraitHandler.traitsOf(boss)) {
                if (trait.steal_chance > 0 && boss.getRandom().nextDouble() < trait.steal_chance) steal(boss, victim);
            }
        }

        CompoundTag data = victim.getPersistentData();
        for (Trait trait : TraitHandler.traitsOf(victim)) {
            if (trait.growth_per_minute > 0) {
                // A minute without damage counts as a new fight.
                if (now - data.getLong(P + "fight_last") > 1200) data.putLong(P + "fight_start", now);
                data.putLong(P + "fight_last", now);
            }
            if (trait.blink_chance > 0 && victim.isAlive() && now >= data.getLong(P + "blink")
                    && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim
                    && victim.distanceToSqr(attacker) < 256
                    && victim.getRandom().nextDouble() < trait.blink_chance) {
                Vec3 look = attacker.getLookAngle().multiply(1, 0, 1).normalize();
                Vec3 behind = attacker.position().subtract(look.scale(2.5));
                if (victim.randomTeleport(behind.x, behind.y, behind.z, true)) {
                    data.putLong(P + "blink", now + 100);
                    level.playSound(null, victim.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                            SoundSource.HOSTILE, 1f, 1f);
                }
            }
        }
    }

    /** Moves one good effect from the victim to the boss. */
    private static void steal(LivingEntity boss, LivingEntity victim) {
        for (MobEffectInstance e : List.copyOf(victim.getActiveEffects())) {
            if (e.getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL) continue;
            victim.removeEffect(e.getEffect());
            boss.addEffect(new MobEffectInstance(e.getEffect(), e.getDuration(), e.getAmplifier()));
            return;
        }
    }

    @SubscribeEvent
    public void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity mob) || !(mob.level() instanceof ServerLevel level)
                || !mob.isAlive() || mob.tickCount % 10 != 0) return;
        CompoundTag data = mob.getPersistentData();
        long now = level.getGameTime();

        for (Trait trait : TraitHandler.traitsOf(mob)) {
            if (trait.meteor_seconds > 0) meteor(level, mob, trait, data, now);

            if (trait.cleanse_seconds > 0 && now >= data.getLong(P + "cleanse")) {
                data.putLong(P + "cleanse", now + trait.cleanse_seconds * 20L);
                for (MobEffectInstance e : List.copyOf(mob.getActiveEffects())) {
                    // Slowness and weakness can be a boss trait's own drawback, so those stay.
                    if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                            && !e.is(MobEffects.MOVEMENT_SLOWDOWN) && !e.is(MobEffects.WEAKNESS)) {
                        mob.removeEffect(e.getEffect());
                    }
                }
            }

            if (trait.pack_radius > 0) {
                for (Mob ally : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(trait.pack_radius),
                        m -> m != mob && m instanceof Enemy)) {
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 1));
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0));
                }
            }
        }
    }

    /** Marks a player's position, then explodes there 2 seconds later. Blocks are not broken. */
    private static void meteor(ServerLevel level, LivingEntity mob, Trait trait, CompoundTag data, long now) {
        if (data.contains(P + "meteor_at")) {
            double x = data.getDouble(P + "mx");
            double y = data.getDouble(P + "my");
            double z = data.getDouble(P + "mz");
            if (now < data.getLong(P + "meteor_at")) {
                level.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 30, 1.2, 0.1, 1.2, 0.01);
                return;
            }
            data.remove(P + "meteor_at");
            level.explode(mob, x, y, z, (float) trait.meteor_power, Level.ExplosionInteraction.NONE);
            return;
        }
        if (now < data.getLong(P + "meteor_next")) return;
        List<ServerPlayer> near = level.players().stream()
                .filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(mob) <= 900)
                .toList();
        if (near.isEmpty()) return;
        ServerPlayer target = near.get(mob.getRandom().nextInt(near.size()));
        data.putDouble(P + "mx", target.getX());
        data.putDouble(P + "my", target.getY());
        data.putDouble(P + "mz", target.getZ());
        data.putLong(P + "meteor_at", now + 40);
        data.putLong(P + "meteor_next", now + trait.meteor_seconds * 20L);
    }
}
