package com.bossestrait;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(BossesTrait.ID)
public class BossesTrait {
    public static final String ID = "bossestrait";
    static final Logger LOGGER = LoggerFactory.getLogger(ID);

    public BossesTrait(IEventBus modBus) {
        TraitConfig.load();
        modBus.addListener(BossesTrait::setup);
        NeoForge.EVENT_BUS.register(new TraitHandler());
        NeoForge.EVENT_BUS.register(new Extras());
        NeoForge.EVENT_BUS.register(new Extras2());
        NeoForge.EVENT_BUS.addListener(TraitCommand::register);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> TraitData.get().start(e.getServer()));
    }

    /** Vanilla caps armor at 30, which would cut Iron Will short. */
    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (Attributes.ARMOR.value() instanceof RangedAttribute armor) {
                armor.maxValue = Math.max(armor.maxValue, 1024);
            }
        });
    }
}
