package com.minamod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;

public class Economy {
    /** Precio por UNIDAD = precio de 6 unidades / 6. */
    private static final Map<Item, Double> UNIT = Map.of(
            Items.RAW_COPPER, 50.0 / 6.0,
            Items.RAW_IRON, 159.0 / 6.0,
            Items.RAW_GOLD, 300.0 / 6.0,
            Items.REDSTONE, 30.0 / 6.0,
            Items.LAPIS_LAZULI, 36.0 / 6.0,
            Items.DIAMOND, 880.0 / 6.0,
            Items.OBSIDIAN, 1000.0 / 6.0);

    public static double unitPrice(Item item) {
        return UNIT.getOrDefault(item, 0.0);
    }

    public static int value(ItemStack s) {
        return s.hasTag() ? s.getTag().getInt("valor") : 0;
    }

    public static ItemStack bill(int amount) {
        ItemStack s = new ItemStack(Reg.BILLETE.get());
        s.getOrCreateTag().putInt("valor", amount);
        s.setHoverName(Component.literal("Billete $" + amount)
                .withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GREEN)));
        ModItems.lore(s, "Valor: $" + amount, "Se usa para pagar en la tienda.");
        return s;
    }

    public static int balance(ServerPlayer p) {
        int t = 0;
        for (ItemStack s : p.getInventory().items) {
            if (s.getItem() == Reg.BILLETE.get()) t += value(s);
        }
        return t;
    }

    public static boolean charge(ServerPlayer p, int price) {
        int total = balance(p);
        if (total < price) return false;
        for (int i = 0; i < p.getInventory().items.size(); i++) {
            if (p.getInventory().items.get(i).getItem() == Reg.BILLETE.get()) {
                p.getInventory().items.set(i, ItemStack.EMPTY);
            }
        }
        give(p, total - price);
        return true;
    }

    public static void give(ServerPlayer p, int amount) {
        if (amount <= 0) return;
        ItemStack b = bill(amount);
        if (!p.getInventory().add(b)) p.drop(b, false);
    }
}
