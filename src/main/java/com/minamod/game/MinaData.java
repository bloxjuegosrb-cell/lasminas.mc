package com.minamod.game;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class MinaData extends SavedData {
    public int nivel = 1;
    public int deuda = 0;
    public int entregado = 0;
    public int pagado = 0;
    public boolean bono = false;
    public boolean activo = false;
    public boolean lobby = false;

    public static MinaData load(CompoundTag t) {
        MinaData d = new MinaData();
        d.nivel = Math.max(1, t.getInt("nivel"));
        d.deuda = t.getInt("deuda");
        d.entregado = t.getInt("entregado");
        d.pagado = t.getInt("pagado");
        d.bono = t.getBoolean("bono");
        d.activo = t.getBoolean("activo");
        d.lobby = t.getBoolean("lobby");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("nivel", nivel);
        t.putInt("deuda", deuda);
        t.putInt("entregado", entregado);
        t.putInt("pagado", pagado);
        t.putBoolean("bono", bono);
        t.putBoolean("activo", activo);
        t.putBoolean("lobby", lobby);
        return t;
    }

    public static MinaData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(MinaData::load, MinaData::new, "minamod_estado");
    }

    /** Meta base del nivel: 2000, 3400, 5800, 9850, 16700... */
    public int meta() {
        return (int) (Math.round(2000 * Math.pow(1.7, nivel - 1) / 50.0) * 50);
    }

    /** Lo que hay que juntar: meta del nivel + deuda acumulada. */
    public int requerido() {
        return meta() + deuda;
    }
}
