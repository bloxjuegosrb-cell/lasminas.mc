package com.minamod.game;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;

/**
 * Menu de cofre del lado del servidor: el cliente ve un cofre normal (no hace falta ningun mod extra
 * en la interfaz) y cada clic en un casillero del cofre ejecuta una accion.
 */
public class ActionMenu extends ChestMenu {
    private final int rows;
    private final BiConsumer<ServerPlayer, Integer> onClick;

    public ActionMenu(int id, Inventory inv, Container c, int rows, BiConsumer<ServerPlayer, Integer> onClick) {
        super(rows == 6 ? MenuType.GENERIC_9x6 : MenuType.GENERIC_9x3, id, inv, c, rows);
        this.rows = rows;
        this.onClick = onClick;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < rows * 9) {
            if (player instanceof ServerPlayer sp && type == ClickType.PICKUP) onClick.accept(sp, slot);
            sendAllDataToRemote();
            return;
        }
        if (type == ClickType.QUICK_MOVE || type == ClickType.PICKUP_ALL || type == ClickType.QUICK_CRAFT) {
            sendAllDataToRemote();
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        return ItemStack.EMPTY;
    }

    public static void open(ServerPlayer p, String title, int rows, Container c, BiConsumer<ServerPlayer, Integer> cb) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ActionMenu(id, inv, c, rows, cb), Component.literal(title)));
    }
}
