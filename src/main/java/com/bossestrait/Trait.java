package com.bossestrait;

import java.util.List;

/** One entry of traits.json. Missing fields stay empty. */
public class Trait {
    List<AttributeBonus> attributes;
    List<Effect> passive_effects;
    List<Effect> on_hit_effects;
    List<Effect> low_health_effects;
    List<Scaling> low_health_attributes;
    double armor_wear_multiplier = 1;

    static <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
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
    }

    static class Scaling {
        String id;
        double max;
        double full_below = 0.4;
    }
}
