package com.minamod;

import com.minamod.entity.AmigoFalso;
import com.minamod.entity.Monstruo;
import com.minamod.entity.NpcMina;
import com.minamod.entity.Vagoneta;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class Reg {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MinaMod.ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MinaMod.ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MinaMod.ID);

    public static final RegistryObject<Item> TALADRO = ITEMS.register("taladro",
            () -> new ModItems.Taladro(new Item.Properties().durability(250)));
    public static final RegistryObject<Item> DINAMITA = ITEMS.register("dinamita",
            () -> new ModItems.Dinamita(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> PISTOLA = ITEMS.register("pistola",
            () -> new ModItems.Pistola(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MUNICION = ITEMS.register("municion",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BILLETE = ITEMS.register("billete",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TOTEM = ITEMS.register("totem_revivir",
            () -> new ModItems.Totem(new Item.Properties().stacksTo(8)));

    public static final RegistryObject<EntityType<Vagoneta>> VAGONETA = ENTITIES.register("vagoneta",
            () -> EntityType.Builder.<Vagoneta>of(Vagoneta::new, MobCategory.MISC)
                    .sized(1.2f, 0.8f).clientTrackingRange(10).updateInterval(1).build("vagoneta"));
    public static final RegistryObject<EntityType<NpcMina>> NPC = ENTITIES.register("npc",
            () -> EntityType.Builder.<NpcMina>of(NpcMina::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("npc"));
    public static final RegistryObject<EntityType<AmigoFalso>> AMIGO = ENTITIES.register("amigo_falso",
            () -> EntityType.Builder.<AmigoFalso>of(AmigoFalso::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("amigo_falso"));
    public static final RegistryObject<EntityType<Monstruo>> MONSTRUO = ENTITIES.register("monstruo",
            () -> EntityType.Builder.<Monstruo>of(Monstruo::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("monstruo"));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("mina",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.minamod"))
                    .icon(() -> new ItemStack(TALADRO.get()))
                    .displayItems((params, out) -> {
                        out.accept(TALADRO.get());
                        out.accept(DINAMITA.get());
                        out.accept(PISTOLA.get());
                        out.accept(MUNICION.get());
                        out.accept(TOTEM.get());
                        out.accept(Economy.bill(1000));
                    })
                    .build());
}
