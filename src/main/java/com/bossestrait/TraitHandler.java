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
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TraitHandler {
    private static final String PASSIVE_KEY = "bossestrait_passive";
    private static final String LOW_KEY = "bossestrait_low_";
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

            // Grows as health falls; reaches max at full_below.
            int slot = 0;
            for (Trait.Scaling s : Trait.safe(trait.low_health_attributes)) {
                ResourceLocation id = modifierId(name, 100 + slot++);
                AttributeInstance instance = attribute(mob, s.id);
                if (instance == null) continue;
                double range = Math.max(0.01, 1 - s.full_below);
                double amount = s.max * Math.min(1, Math.max(0, (1 - health) / range));
                instance.addOrUpdateTransientModifier(
                        new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
            }
        }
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
                if (holder != null) {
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
