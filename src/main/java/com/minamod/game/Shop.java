package com.minamod.game;

import com.minamod.Economy;
import com.minamod.ModItems;
import com.minamod.Reg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Shop {
    /** Precios y limites de compra por turno: editalos aqui. */
    private record Entry(String key, String name, int price, int limit, Item icon, ItemStack... give) {
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private static ItemStack s(Item i, int n) {
        return new ItemStack(i, n);
    }

    static {
        ENTRIES.add(new Entry("cuero", "Armadura de cuero", 100, 1, Items.LEATHER_CHESTPLATE,
                s(Items.LEATHER_HELMET, 1), s(Items.LEATHER_CHESTPLATE, 1), s(Items.LEATHER_LEGGINGS, 1), s(Items.LEATHER_BOOTS, 1)));
        ENTRIES.add(new Entry("hierro", "Armadura de hierro", 400, 1, Items.IRON_CHESTPLATE,
                s(Items.IRON_HELMET, 1), s(Items.IRON_CHESTPLATE, 1), s(Items.IRON_LEGGINGS, 1), s(Items.IRON_BOOTS, 1)));
        ENTRIES.add(new Entry("diamante", "Armadura de diamante", 1500, 1, Items.DIAMOND_CHESTPLATE,
                s(Items.DIAMOND_HELMET, 1), s(Items.DIAMOND_CHESTPLATE, 1), s(Items.DIAMOND_LEGGINGS, 1), s(Items.DIAMOND_BOOTS, 1)));
        ENTRIES.add(new Entry("pistola", "Pistola", 600, 1, null, new ItemStack(Reg.PISTOLA.get())));
        ENTRIES.add(new Entry("municion", "Municion x12", 50, 6, null, new ItemStack(Reg.MUNICION.get(), 12)));
        ENTRIES.add(new Entry("hacha", "Hacha de hierro", 200, 2, Items.IRON_AXE, s(Items.IRON_AXE, 1)));
        ENTRIES.add(new Entry("pico_piedra", "Pico de piedra", 150, 3, Items.STONE_PICKAXE, s(Items.STONE_PICKAXE, 1)));
        ENTRIES.add(new Entry("pico_hierro", "Pico de hierro", 500, 2, Items.IRON_PICKAXE, s(Items.IRON_PICKAXE, 1)));
        ENTRIES.add(new Entry("pico_diamante", "Pico de diamante", 1500, 1, Items.DIAMOND_PICKAXE, s(Items.DIAMOND_PICKAXE, 1)));
        ENTRIES.add(new Entry("taladro", "Taladro", 800, 3, null, new ItemStack(Reg.TALADRO.get())));
        ENTRIES.add(new Entry("dinamita", "Dinamita x1", 120, 12, null, new ItemStack(Reg.DINAMITA.get())));
        ENTRIES.add(new Entry("totem", "Totem de reanimacion", 1500, 3, null, new ItemStack(Reg.TOTEM.get())));
        ENTRIES.add(new Entry("antorchas", "Antorchas x16", 40, 4, Items.TORCH, s(Items.TORCH, 16)));
        ENTRIES.add(new Entry("pan", "Pan x8", 30, 4, Items.BREAD, s(Items.BREAD, 8)));
    }

    private static ItemStack display(Entry e, ServerPlayer p) {
        ItemStack st = e.icon() != null ? new ItemStack(e.icon()) : e.give()[0].copy();
        int have = MinaGame.bought.getOrDefault(p.getUUID(), new HashMap<>()).getOrDefault(e.key(), 0);
        ModItems.named(st, e.name(), have >= e.limit() ? ChatFormatting.RED : ChatFormatting.YELLOW);
        ModItems.lore(st, "Precio: $" + e.price(), "Comprados: " + have + "/" + e.limit() + " (este turno)",
                "Clic para comprar");
        return st;
    }

    private static ItemStack moneyInfo(ServerPlayer p) {
        ItemStack st = new ItemStack(Items.EMERALD);
        ModItems.named(st, "Tu dinero: $" + Economy.balance(p), ChatFormatting.GREEN);
        ModItems.lore(st, "Los billetes de tu inventario se usan para pagar.");
        return st;
    }

    private static void fill(Container c, ServerPlayer p) {
        for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, ItemStack.EMPTY);
        for (int i = 0; i < ENTRIES.size(); i++) c.setItem(i, display(ENTRIES.get(i), p));
        c.setItem(26, moneyInfo(p));
    }

    public static void open(ServerPlayer p) {
        SimpleContainer c = new SimpleContainer(27);
        fill(c, p);
        ActionMenu.open(p, "Tienda de la Mina", 3, c, Shop::click);
    }

    private static void click(ServerPlayer p, int slot) {
        if (slot >= ENTRIES.size()) return;
        Entry e = ENTRIES.get(slot);
        Map<String, Integer> b = MinaGame.bought.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        int have = b.getOrDefault(e.key(), 0);
        if (have >= e.limit()) {
            p.displayClientMessage(Component.literal("§cYa llegaste al limite de " + e.name() + " este turno."), true);
            return;
        }
        if (!Economy.charge(p, e.price())) {
            p.displayClientMessage(Component.literal("§cTe falta dinero. Cuesta $" + e.price()), true);
            return;
        }
        for (ItemStack g : e.give()) {
            ItemStack c = g.copy();
            if (!p.getInventory().add(c)) p.drop(c, false);
        }
        b.put(e.key(), have + 1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 1f);
        p.displayClientMessage(Component.literal("§aComprado: " + e.name()), true);
        if (p.containerMenu instanceof ActionMenu m) fill(m.getContainer(), p);
    }
}
