package com.minamod;

import com.minamod.entity.AmigoFalso;
import com.minamod.entity.Monstruo;
import com.minamod.entity.NpcMina;
import com.mojang.logging.LogUtils;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(MinaMod.ID)
public class MinaMod {
    public static final String ID = "minamod";
    public static final Logger LOG = LogUtils.getLogger();

    public MinaMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Reg.ITEMS.register(bus);
        Reg.ENTITIES.register(bus);
        Reg.TABS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(MinaMod::attributes);
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(Net::init);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(Reg.NPC.get(), NpcMina.createAttributes().build());
        e.put(Reg.AMIGO.get(), AmigoFalso.createAttributes().build());
        e.put(Reg.MONSTRUO.get(), Monstruo.createAttrs().build());
    }
}
