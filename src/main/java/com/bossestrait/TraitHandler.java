package com.bossestrait;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TraitHandler {
    private static final String PASSIVE_KEY = "bossestrait_passive";
    private static final String LOW_KEY = "bossestrait_low_";
    private static final String HITS_KEY = "bossestrait_hits_";
    private static final String BURST_END_KEY = "bossestrait_burst_end_";
    private static final String BURST_USED_KEY = "bossestrait_burst_used_";
    private static final String TOTEM_KEY = "bossestrait_totem_used";
    private static final Set<String> WARNED = new HashSet<>();
    /** The effect we are adding right now, so bosses that ignore it (undead vs regen) still get it. */
    private static MobEffectInstance forcing;

    private static List<String> traitNames(LivingEntity mob) {
        if (!(mob.level() instanceof ServerLevel level)) return List.of();
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        Set<String> names = TraitData.get(level.getServer()).mobs.get(id);
        return names == null ? List.of() : new ArrayList<>(names);
    }

    private static List<Trait> traitsOf(LivingEntity mob) {
        List<Trait> result = new ArrayList<>();
        for (String name : traitNames(mob)) {
            Trait trait = TraitConfig.all().get(name);
            if (trait != null) result.add(trait);
        }
        return result;
    }

    private static void warn(String message) {
        if (WARNED.add(message)) BossesTrait.LOGGER.warn(message);
    }

    private static Holder<MobEffect> effect(String id) {
        ResourceLocation key = ResourceLocation.tryParse(String.valueOf(id));
        var holder = key == null ? null : BuiltInRegistries.MOB_EFFECT.getHolder(key).orElse(null);
        if (holder == null) warn("Unknown effect (is the mod installed?): " + id);
        return holder;
    }

    private static AttributeInstance attribute(LivingEntity mob, String id) {
        ResourceLocation key = ResourceLocation.tryParse(String.valueOf(id));
        Holder<Attribute> holder = key == null ? null : BuiltInRegistries.ATTRIBUTE.getHolder(key).orElse(null);
        AttributeInstance instance = holder == null ? null : mob.getAttribute(holder);
        if (instance == null) warn("Attribute missing on mob (is the mod installed?): " + id);
        return instance;
    }

    private static AttributeModifier.Operation operation(String name) {
        for (AttributeModifier.Operation op : AttributeModifier.Operation.values()) {
            if (op.getSerializedName().equals(name)) return op;
        }
        return AttributeModifier.Operation.ADD_VALUE;
    }

    private static void removeOurModifiers(LivingEntity mob) {
        for (var holder : BuiltInRegistries.ATTRIBUTE.holders().toList()) {
            AttributeInstance instance = mob.getAttribute(holder);
            if (instance == null) continue;
            for (AttributeModifier modifier : List.copyOf(instance.getModifiers())) {
                if (modifier.id().getNamespace().equals(BossesTrait.ID)) instance.removeModifier(modifier.id());
            }
        }
    }

    private static void addEffect(LivingEntity mob, Holder<MobEffect> holder, int ticks, int level) {
        MobEffectInstance instance = new MobEffectInstance(holder, ticks, Math.max(0, level - 1));
        forcing = instance;
        try {
            mob.addEffect(instance);
        } finally {
            forcing = null;
        }
    }

    /** Removes what we added before, then applies the mob's current traits. */
    static void refresh(LivingEntity mob) {
        removeOurModifiers(mob);
        CompoundTag data = mob.getPersistentData();
        ListTag old = data.getList(PASSIVE_KEY, Tag.TAG_STRING);
        for (int i = 0; i < old.size(); i++) {
            Holder<MobEffect> holder = effect(old.getString(i));
            if (holder != null) mob.removeEffect(holder);
        }
        data.remove(PASSIVE_KEY);

        ListTag passive = new ListTag();
        for (String name : traitNames(mob)) {
            Trait trait = TraitConfig.all().get(name);
            if (trait == null) continue;
            int index = 0;
            for (Trait.AttributeBonus bonus : Trait.safe(trait.attributes)) {
                AttributeInstance instance = attribute(mob, bonus.id);
                if (instance != null) {
                    instance.addOrUpdateTransientModifier(new AttributeModifier(
                            modifierId(name, index), bonus.amount, operation(bonus.operation)));
                }
                index++;
            }
            for (Trait.Effect e : Trait.safe(trait.passive_effects)) {
                Holder<MobEffect> holder = effect(e.id);
                if (holder == null) continue;
                addEffect(mob, holder, MobEffectInstance.INFINITE_DURATION, e.level);
                passive.add(StringTag.valueOf(e.id));
            }
        }
        if (!passive.isEmpty()) data.put(PASSIVE_KEY, passive);
    }

    private static ResourceLocation modifierId(String trait, int index) {
        String clean = trait.toLowerCase().replaceAll("[^a-z0-9_.-]", "_");
        return ResourceLocation.fromNamespaceAndPath(BossesTrait.ID, clean + "/" + index);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity mob)) return;
        mob.getPersistentData().putBoolean("bossestrait_refresh", true);
    }

    @SubscribeEvent
    public void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity mob) || mob.level().isClientSide() || !mob.isAlive()) return;
        CompoundTag data = mob.getPersistentData();
        // Applied on the first tick, after the boss has finished its own spawn setup.
        if (data.getBoolean("bossestrait_refresh")) {
            data.remove("bossestrait_refresh");
            refresh(mob);
        }
        if (mob.tickCount % 10 != 0) return;

        double health = mob.getHealth() / mob.getMaxHealth();
        for (String name : traitNames(mob)) {
            Trait trait = TraitConfig.all().get(name);
            if (trait == null) continue;

            // Fires once each time health drops under the line; re-arms after healing above it.
            int index = 0;
            for (Trait.Effect e : Trait.safe(trait.low_health_effects)) {
                String key = LOW_KEY + name + index++;
                if (health >= e.below) {
                    data.remove(key);
                } else if (!data.getBoolean(key)) {
                    Holder<MobEffect> holder = effect(e.id);
                    if (holder != null) addEffect(mob, holder, e.seconds * 20, e.level);
                    data.putBoolean(key, true);
                }
            }

            applyHitArmor(mob, name, trait);
            tickBurst(mob, name, trait, health);
        }
    }

    /** Iron Will: armor built up from the hits taken so far. */
    private static void applyHitArmor(LivingEntity mob, String name, Trait trait) {
        if (trait.armor_per_hit <= 0) return;
        AttributeInstance armor = attribute(mob, "minecraft:generic.armor");
        if (armor == null) return;
        int hits = mob.getPersistentData().getInt(HITS_KEY + name);
        double amount = Math.min(trait.armor_max, hits * trait.armor_per_hit);
        armor.addOrUpdateTransientModifier(new AttributeModifier(
                modifierId(name, 100), amount, AttributeModifier.Operation.ADD_VALUE));
    }

    /** One Hit Wonder: a damage window under half health, followed by an effect on the boss. */
    private static void tickBurst(LivingEntity mob, String name, Trait trait, double health) {
        Trait.Burst burst = trait.burst;
        if (burst == null) return;
        CompoundTag data = mob.getPersistentData();
        String end = BURST_END_KEY + name;
        String used = BURST_USED_KEY + name;
        long now = mob.level().getGameTime();
        if (data.contains(end)) {
            if (now >= data.getLong(end)) {
                data.remove(end);
                Holder<MobEffect> holder = burst.then == null ? null : effect(burst.then.id);
                if (holder != null) addEffect(mob, holder, burst.then.seconds * 20, burst.then.level);
            }
        } else if (health >= burst.below) {
            data.remove(used);
        } else if (!data.getBoolean(used)) {
            data.putBoolean(used, true);
            data.putLong(end, now + burst.seconds * 20L);
        }
    }

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity boss) || boss.level().isClientSide()
                || event.getEntity() == boss) return;
        CompoundTag data = boss.getPersistentData();
        for (String name : traitNames(boss)) {
            Trait trait = TraitConfig.all().get(name);
            if (trait != null && trait.burst != null
                    && boss.level().getGameTime() < data.getLong(BURST_END_KEY + name)) {
                event.setAmount((float) (event.getAmount() * trait.burst.damage_multiplier));
            }
        }
    }

    /** Counts hits a traited boss takes. */
    @SubscribeEvent
    public void onHurt(LivingDamageEvent.Post event) {
        LivingEntity mob = event.getEntity();
        if (mob.level().isClientSide() || event.getNewDamage() <= 0) return;
        for (String name : traitNames(mob)) {
            Trait trait = TraitConfig.all().get(name);
            if (trait == null || trait.armor_per_hit <= 0) continue;
            CompoundTag data = mob.getPersistentData();
            data.putInt(HITS_KEY + name, data.getInt(HITS_KEY + name) + 1);
            applyHitArmor(mob, name, trait);
        }
    }

    /** Totem: once per boss, cancel death and restore full health. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        LivingEntity mob = event.getEntity();
        if (mob.level().isClientSide() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        CompoundTag data = mob.getPersistentData();
        if (data.getBoolean(TOTEM_KEY) || traitsOf(mob).stream().noneMatch(t -> t.totem)) return;
        data.putBoolean(TOTEM_KEY, true);
        event.setCanceled(true);
        mob.setHealth(mob.getMaxHealth());
        addEffect(mob, MobEffects.REGENERATION, 900, 2);
        addEffect(mob, MobEffects.ABSORPTION, 100, 2);
        addEffect(mob, MobEffects.FIRE_RESISTANCE, 800, 1);
        mob.level().broadcastEntityEvent(mob, (byte) 35); // totem particles and sound
    }

    @SubscribeEvent
    public void onApplicable(MobEffectEvent.Applicable event) {
        if (forcing != null && event.getEffectInstance() == forcing) {
            event.setResult(MobEffectEvent.Applicable.Result.APPLY);
        }
    }

    /** A traited boss damaged something (melee, projectile or spell it owns). */
    @SubscribeEvent
    public void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity boss) || boss.level().isClientSide()) return;
        LivingEntity victim = event.getEntity();
        if (victim == boss || event.getNewDamage() <= 0) return;

        double wear = 1;
        for (Trait trait : traitsOf(boss)) {
            for (Trait.Effect e : Trait.safe(trait.on_hit_effects)) {
                Holder<MobEffect> holder = effect(e.id);
                if (holder != null && boss.getRandom().nextDouble() < e.chance) {
                    victim.addEffect(new MobEffectInstance(holder, e.seconds * 20, Math.max(0, e.level - 1)), boss);
                }
            }
            wear = Math.max(wear, trait.armor_wear_multiplier);
        }

        if (wear > 1 && victim instanceof ServerPlayer player
                && !event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            // Vanilla already wore the armor once, so add only the extra.
            int vanilla = (int) Math.max(1, event.getOriginalDamage() / 4);
            int extra = (int) Math.round(vanilla * (wear - 1));
            for (EquipmentSlot slot : new EquipmentSlot[]{
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = player.getItemBySlot(slot);
                if (stack.getItem() instanceof ArmorItem) stack.hurtAndBreak(extra, player, slot);
            }
        }
    }
}
