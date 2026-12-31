package com.bossestrait;

import java.util.List;

/** One entry of traits.json. Missing fields stay empty. */
public class Trait {
    List<AttributeBonus> attributes;
    List<Effect> passive_effects;
    List<Effect> on_hit_effects;
    List<Effect> low_health_effects;
    double armor_per_hit;
    double armor_max;
    Burst burst;
    boolean totem;
    int decay_after_seconds = 30;
    int decay_interval_seconds = 2;
    double disarm_chance;
    double guard_chance;
    double guard_damage = 40;
    double guard_health_fraction = 0.1;
    Transform transform;
    double lifesteal, reflect, adapt_step, adapt_max, mana_drain, mana_heal_fraction;
    double last_stand_below, last_stand_weakness = 1, frenzy_step, pull_radius = 30, shockwave_radius = 6;
    int last_stand_seconds = 5, frenzy_max = 10, frenzy_reset_seconds = 8, pull_seconds;
    int shockwave_hits, shockwave_window_seconds = 3;
    Summon summon;
    double execute_below = 0.3, execute_multiplier, range_free_blocks = 5, range_reduction_per_block;
    double range_reduction_max = 0.6, growth_per_minute, growth_max = 1, blink_chance, steal_chance;
    double pack_radius, night_damage_multiplier, night_reduction, meteor_power = 3;
    int meteor_seconds, cleanse_seconds;
    double arrow_damage_reduction;
    List<Effect> while_low_effects;
    List<RandomEffect> random_effects;
    double armor_wear_multiplier = 1;

    static <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    List<String> effectIds() {
        List<String> ids = new java.util.ArrayList<>();
        for (List<Effect> list : List.of(safe(passive_effects), safe(on_hit_effects), safe(low_health_effects))) {
            list.forEach(e -> ids.add(e.id));
        }
        safe(while_low_effects).forEach(e -> ids.add(e.id));
        safe(random_effects).forEach(e -> ids.add(e.id));
        if (burst != null && burst.then != null) ids.add(burst.then.id);
        if (transform != null && transform.charge != null) ids.add(transform.charge.id);
        if (transform != null && transform.buff != null) ids.add(transform.buff.id);
        return ids;
    }

    static class AttributeBonus {
        String id;
        double amount;
        String operation;
    }

    static class Effect {
        String id;
        int level = 1;
        int seconds = 10;
        double below = 0.5;
        double chance = 1;
    }

    static class RandomEffect extends Effect {
        double radius = 30;
        String target = "players";
        int min_wait = 20;
        int max_wait = 40;
    }

    static class Summon {
        String mob;
        int count = 3;
        List<Double> below;
    }

    static class Transform {
        double below = 0.4;
        int delay_seconds = 15;
        Effect charge;
        double health_bonus;
        double damage_multiplier = 1;
        Effect buff;
    }

    static class Burst {
        double below = 0.5;
        double damage_multiplier = 1;
        int seconds = 10;
        Effect then;
    }
}
