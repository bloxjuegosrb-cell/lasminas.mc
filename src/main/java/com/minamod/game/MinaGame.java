package com.minamod.game;

import com.minamod.Economy;
import com.minamod.MinaMod;
import com.minamod.ModItems;
import com.minamod.Reg;
import com.minamod.entity.AmigoFalso;
import com.minamod.entity.Monstruo;
import com.minamod.entity.NpcMina;
import com.minamod.entity.Vagoneta;
import com.minamod.voice.VoiceServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = MinaMod.ID)
public class MinaGame {
    // ---------- AJUSTES (editalos si quieres) ----------
    public static final int START_MONEY = 1500;   // dinero inicial por jugador
    public static final int VIATICO = 300;        // dinero base que recibe cada jugador al terminar un turno
    public static final String DEAD = "mina_muerto";

    // Lobby (plataforma en el cielo del Overworld)
    public static final int LX = 10000, LY = 200, LZ = 10000, LS = 41;
    // Mina (bloque de roca bajo tierra en el Overworld)
    public static final int MX = 20000, MY = 20, MZ = 20000, MS = 96, MH = 16;

    public static final Map<Block, Item> ORE = Map.of(
            Blocks.COPPER_ORE, Items.RAW_COPPER,
            Blocks.IRON_ORE, Items.RAW_IRON,
            Blocks.GOLD_ORE, Items.RAW_GOLD,
            Blocks.REDSTONE_ORE, Items.REDSTONE,
            Blocks.LAPIS_ORE, Items.LAPIS_LAZULI,
            Blocks.DIAMOND_ORE, Items.DIAMOND,
            Blocks.OBSIDIAN, Items.OBSIDIAN);
    /** Nivel de pico necesario: 0 madera, 1 piedra, 2 hierro, 3 diamante. */
    private static final Map<Block, Integer> TIER = Map.of(
            Blocks.COPPER_ORE, 0, Blocks.IRON_ORE, 1, Blocks.LAPIS_ORE, 1, Blocks.GOLD_ORE, 2,
            Blocks.REDSTONE_ORE, 2, Blocks.DIAMOND_ORE, 2, Blocks.OBSIDIAN, 3);
    public static final Set<Block> RUBBLE = Set.of(Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL);
    private static final List<Block> ORE_POOL = new ArrayList<>();

    static {
        add(Blocks.COPPER_ORE, 30);
        add(Blocks.IRON_ORE, 25);
        add(Blocks.REDSTONE_ORE, 15);
        add(Blocks.LAPIS_ORE, 12);
        add(Blocks.GOLD_ORE, 10);
        add(Blocks.DIAMOND_ORE, 5);
        add(Blocks.OBSIDIAN, 3);
    }

    private static void add(Block b, int n) {
        for (int i = 0; i < n; i++) ORE_POOL.add(b);
    }

    public static final Set<BlockPos> DRILLED = new HashSet<>();
    public static final Map<UUID, Map<String, Integer>> bought = new HashMap<>();

    private static final Deque<Runnable> jobs = new ArrayDeque<>();
    private static int jobsTotal = 0;
    private static boolean generating = false;
    private static boolean lobbyBuilding = false;
    private static final List<UUID> pending = new ArrayList<>();
    private static final List<UUID> waitLobby = new ArrayList<>();
    private static final List<Fuse> fuses = new ArrayList<>();
    private static int tickN = 0;
    private static int spawnTimer = 600;
    private static int wipeTimer = 0;

    private static class Fuse {
        ServerLevel l;
        BlockPos pos;
        int t = 60;
        boolean rubble;
    }

    // ---------- zonas ----------
    public static boolean inMine(BlockPos p) {
        return p.getX() >= MX && p.getX() < MX + MS && p.getZ() >= MZ && p.getZ() < MZ + MS
                && p.getY() >= MY && p.getY() <= MY + MH;
    }

    private static boolean inLobby(BlockPos p) {
        return p.getX() >= LX && p.getX() < LX + LS && p.getZ() >= LZ && p.getZ() < LZ + LS
                && p.getY() >= LY && p.getY() <= LY + 9;
    }

    private static boolean inProtected(BlockPos p) {
        int x = p.getX() - MX, z = p.getZ() - MZ, y = p.getY() - MY;
        return x >= 2 && x <= 14 && z >= 2 && z <= 14 && y >= 3 && y <= 10;
    }

    private static AABB mineBox() {
        return new AABB(MX, MY, MZ, MX + MS, MY + MH + 1, MZ + MS);
    }

    private static ServerLevel ow(MinecraftServer s) {
        return s.overworld();
    }

    // ---------- trabajos por ticks ----------
    private static void job(Runnable r) {
        jobs.add(r);
        jobsTotal++;
    }

    private static void box(ServerLevel l, int x1, int y1, int z1, int x2, int y2, int z2, BlockState st) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = y1; y <= y2; y++)
            for (int x = x1; x <= x2; x++)
                for (int z = z1; z <= z2; z++)
                    l.setBlock(m.set(x, y, z), st, 2);
    }

    private static void layers(ServerLevel l, int x1, int y1, int z1, int x2, int y2, int z2, BlockState st) {
        for (int y = y1; y <= y2; y++) {
            final int yy = y;
            job(() -> box(l, x1, yy, z1, x2, yy, z2, st));
        }
    }

    private static void rel(ServerLevel l, int x1, int y1, int z1, int x2, int y2, int z2, BlockState st) {
        job(() -> box(l, MX + x1, MY + y1, MZ + z1, MX + x2, MY + y2, MZ + z2, st));
    }

    private static void rubbleBox(ServerLevel l, int x1, int y1, int z1, int x2, int y2, int z2, long seed) {
        job(() -> {
            RandomSource r = RandomSource.create(seed);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int y = y1; y <= y2; y++)
                for (int x = x1; x <= x2; x++)
                    for (int z = z1; z <= z2; z++) {
                        BlockState st = (r.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
                        l.setBlock(m.set(MX + x, MY + y, MZ + z), st, 2);
                    }
        });
    }

    private static void cabin(ServerLevel l, int x, int y, int z) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        job(() -> {
            box(l, x, y, z, x + 4, y, z + 4, Blocks.POLISHED_ANDESITE.defaultBlockState());
            box(l, x + 1, y, z + 1, x + 3, y, z + 3, Blocks.IRON_BLOCK.defaultBlockState());
            box(l, x, y + 1, z, x + 4, y + 4, z + 4, bars);
            box(l, x + 1, y + 1, z + 1, x + 3, y + 4, z + 3, Blocks.AIR.defaultBlockState());
            box(l, x, y + 5, z, x + 4, y + 5, z + 4, Blocks.SMOOTH_STONE.defaultBlockState());
            l.setBlock(new BlockPos(x + 2, y + 5, z + 2), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            box(l, x + 2, y + 1, z + 4, x + 2, y + 2, z + 4, Blocks.AIR.defaultBlockState());
        });
    }

    // ---------- NPC ----------
    private static NpcMina spawnNpc(ServerLevel l, int kind, double x, double y, double z, float yaw, String name) {
        NpcMina n = Reg.NPC.get().create(l);
        if (n == null) return null;
        n.setKind(kind);
        n.setCustomName(Component.literal(name));
        n.setCustomNameVisible(true);
        n.moveTo(x, y, z, yaw, 0f);
        n.setYHeadRot(yaw);
        n.setYBodyRot(yaw);
        n.setPersistenceRequired();
        l.addFreshEntity(n);
        return n;
    }

    // ---------- LOBBY ----------
    public static void buildLobby(MinecraftServer s) {
        ServerLevel l = ow(s);
        MinaData d = MinaData.get(s);
        lobbyBuilding = true;
        d.lobby = false;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        layers(l, LX, LY + 1, LZ, LX + LS - 1, LY + 9, LZ + LS - 1, air);
        job(() -> {
            box(l, LX, LY, LZ, LX + LS - 1, LY, LZ + LS - 1, Blocks.STONE_BRICKS.defaultBlockState());
            for (int x = 0; x < LS; x += 8)
                for (int z = 0; z < LS; z += 8)
                    l.setBlock(new BlockPos(LX + x, LY, LZ + z), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            box(l, LX, LY + 1, LZ, LX + LS - 1, LY + 6, LZ, glass);
            box(l, LX, LY + 1, LZ + LS - 1, LX + LS - 1, LY + 6, LZ + LS - 1, glass);
            box(l, LX, LY + 1, LZ, LX, LY + 6, LZ + LS - 1, glass);
            box(l, LX + LS - 1, LY + 1, LZ, LX + LS - 1, LY + 6, LZ + LS - 1, glass);
            // mostrador de la tienda
            box(l, LX + 8, LY + 1, LZ + 10, LX + 14, LY + 1, LZ + 10, Blocks.OAK_PLANKS.defaultBlockState());
            l.setBlock(new BlockPos(LX + 8, LY + 1, LZ + 8), Blocks.BARREL.defaultBlockState(), 2);
            l.setBlock(new BlockPos(LX + 14, LY + 1, LZ + 8), Blocks.ANVIL.defaultBlockState(), 2);
            // escritorio del capataz
            box(l, LX + 27, LY + 1, LZ + 10, LX + 33, LY + 1, LZ + 10, Blocks.SPRUCE_PLANKS.defaultBlockState());
            // luces de ambiente
            for (int x = 4; x < LS; x += 8) {
                l.setBlock(new BlockPos(LX + x, LY + 6, LZ + 1), Blocks.SEA_LANTERN.defaultBlockState(), 2);
                l.setBlock(new BlockPos(LX + x, LY + 6, LZ + LS - 2), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            }
        });
        cabin(l, LX + 18, LY, LZ + 28);
        job(() -> {
            l.getEntitiesOfClass(NpcMina.class, new AABB(LX, LY, LZ, LX + LS, LY + 10, LZ + LS)).forEach(Entity::discard);
            spawnNpc(l, 0, LX + 11.5, LY + 1, LZ + 8.5, 0f, "§6Tendero");
            spawnNpc(l, 1, LX + 30.5, LY + 1, LZ + 8.5, 0f, "§eCapataz");
            spawnNpc(l, 2, LX + 20.5, LY + 1, LZ + 30.5, 0f, "§bAscensorista");
            d.lobby = true;
            d.setDirty();
            lobbyBuilding = false;
        });
    }

    public static void tpLobby(ServerPlayer p) {
        if (p.getTags().contains(DEAD)) {
            p.removeTag(DEAD);
            p.setGameMode(GameType.SURVIVAL);
            p.setHealth(p.getMaxHealth());
        }
        p.teleportTo(ow(p.server), LX + 20.5, LY + 1, LZ + 36.5, 180f, 0f);
    }

    // ---------- MINA ----------
    private static void tpMine(ServerPlayer p, MinaData d) {
        if (p.getTags().contains(DEAD)) {
            p.removeTag(DEAD);
            p.setGameMode(GameType.SURVIVAL);
        }
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
        p.teleportTo(ow(p.server), MX + 5.5, MY + 4, MZ + 5.5, -90f, 0f);
        title(p, "§6Nivel " + d.nivel, "§7Meta: $" + d.requerido() + (d.deuda > 0 ? " (incluye deuda $" + d.deuda + ")" : ""));
    }

    private static void title(ServerPlayer p, String t, String sub) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
    }

    private static List<ServerPlayer> near(Entity e, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : ((ServerLevel) e.level()).players()) {
            if (!p.isSpectator() && p.distanceToSqr(e) <= r * r) out.add(p);
        }
        return out;
    }

    private static void descend(ServerPlayer clicker, Entity npc) {
        MinecraftServer s = clicker.server;
        MinaData d = MinaData.get(s);
        List<ServerPlayer> group = near(npc, 6);
        if (!group.contains(clicker)) group.add(clicker);
        if (d.activo && !generating) {
            for (ServerPlayer p : group) tpMine(p, d);
            return;
        }
        for (ServerPlayer p : group) {
            if (!pending.contains(p.getUUID())) pending.add(p.getUUID());
            p.displayClientMessage(Component.literal("§eGenerando la mina del nivel " + d.nivel + "..."), true);
        }
        if (!generating) startMine(s);
    }

    private static void ascend(ServerPlayer clicker, Entity npc) {
        List<ServerPlayer> group = near(npc, 6);
        if (!group.contains(clicker)) group.add(clicker);
        for (ServerPlayer p : group) tpLobby(p);
    }

    private static void clearEntities(ServerLevel l) {
        l.getEntitiesOfClass(Entity.class, mineBox(), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    private static void startMine(MinecraftServer s) {
        MinaData d = MinaData.get(s);
        ServerLevel l = ow(s);
        generating = true;
        DRILLED.clear();
        jobsTotal = jobs.size();
        RandomSource r = RandomSource.create();
        int lv = d.nivel;
        BlockState air = Blocks.AIR.defaultBlockState();

        layers(l, MX, MY, MZ, MX + MS - 1, MY + MH - 1, MZ + MS - 1, Blocks.STONE.defaultBlockState());
        job(() -> clearEntities(l));

        int[] lines = {8, 24, 40, 56, 72, 88};
        for (int c : lines) {
            rel(l, c - 1, 4, 4, c + 1, 6, MS - 5, air);
            rel(l, 4, 4, c - 1, MS - 5, 6, c + 1, air);
        }
        int rooms = 6 + r.nextInt(4);
        for (int i = 0; i < rooms; i++) {
            int cx = lines[r.nextInt(6)], cz = lines[r.nextInt(6)];
            if (Math.abs(cx - 8) < 12 && Math.abs(cz - 8) < 12) continue;
            rel(l, cx - 4, 4, cz - 4, cx + 4, 9, cz + 4, air);
        }
        rel(l, 2, 4, 2, 14, 9, 14, air);

        // sala de inicio: ascensor principal + mini ascensor de entrega
        cabin(l, MX + 3, MY + 3, MZ + 3);
        job(() -> {
            BlockState glass = Blocks.GLASS.defaultBlockState();
            box(l, MX + 10, MY + 3, MZ + 4, MX + 12, MY + 3, MZ + 6, Blocks.GOLD_BLOCK.defaultBlockState());
            box(l, MX + 9, MY + 4, MZ + 3, MX + 13, MY + 7, MZ + 7, glass);
            box(l, MX + 10, MY + 4, MZ + 4, MX + 12, MY + 7, MZ + 6, Blocks.AIR.defaultBlockState());
            box(l, MX + 9, MY + 8, MZ + 3, MX + 13, MY + 8, MZ + 7, glass);
            box(l, MX + 11, MY + 4, MZ + 7, MX + 11, MY + 5, MZ + 7, Blocks.AIR.defaultBlockState());
            l.setBlock(new BlockPos(MX + 11, MY + 8, MZ + 5), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            l.setBlock(new BlockPos(MX + 8, MY + 8, MZ + 12), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        });

        // derrumbes (mas por nivel)
        int rubble = Math.min(45, 7 + 5 * (lv - 1));
        for (int i = 0; i < rubble; i++) {
            boolean alongZ = r.nextBoolean();
            int c = lines[r.nextInt(6)];
            int p = 20 + r.nextInt(MS - 30);
            int len = 2 + r.nextInt(3 + Math.min(lv, 4));
            long seed = r.nextLong();
            if (alongZ) rubbleBox(l, c - 1, 4, p, c + 1, 6, p + len - 1, seed);
            else rubbleBox(l, p, 4, c - 1, p + len - 1, 6, c + 1, seed);
        }

        // menas (menos por nivel)
        int ores = Math.max(10, (int) Math.round(48 * Math.pow(0.85, lv - 1)));
        for (int i = 0; i < ores; i++) {
            long seed = r.nextLong();
            job(() -> placeOre(l, RandomSource.create(seed), lines));
        }
        // antorchas (menos por nivel) y telaranas (mas por nivel)
        int torches = Math.max(10, 70 - 9 * (lv - 1));
        for (int i = 0; i < torches; i++) {
            long seed = r.nextLong();
            job(() -> decorate(l, RandomSource.create(seed), lines, true));
        }
        int webs = 10 + 5 * lv;
        for (int i = 0; i < webs; i++) {
            long seed = r.nextLong();
            job(() -> decorate(l, RandomSource.create(seed), lines, false));
        }

        // entidades finales
        int items = Math.max(6, (int) Math.round(36 * Math.pow(0.8, lv - 1)));
        job(() -> {
            spawnNpc(l, 2, MX + 5.5, MY + 4, MZ + 5.5, -90f, "§bAscensorista");
            for (double x : new double[]{8.5, 10.5}) {
                Vagoneta v = Reg.VAGONETA.get().create(l);
                if (v != null) {
                    v.setPos(MX + x, MY + 4, MZ + 10.5);
                    l.addFreshEntity(v);
                }
            }
            RandomSource rr = RandomSource.create();
            for (int i = 0; i < items; i++) {
                boolean alongZ = rr.nextBoolean();
                int c = lines[rr.nextInt(6)];
                int p = 18 + rr.nextInt(MS - 30);
                double x = MX + (alongZ ? c : p) + 0.5, z = MZ + (alongZ ? p : c) + 0.5;
                Block b = ORE_POOL.get(rr.nextInt(ORE_POOL.size()));
                BlockPos bp = new BlockPos((int) x, MY + 4, (int) z);
                if (!l.getBlockState(bp).isAir()) continue;
                drop(l, new Vec3(x, MY + 4.2, z), ORE.get(b), 1 + rr.nextInt(3), false);
            }
            d.activo = true;
            d.setDirty();
            generating = false;
            spawnTimer = 600;
            for (UUID id : pending) {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) tpMine(p, d);
            }
            pending.clear();
        });
    }

    private static void placeOre(ServerLevel l, RandomSource r, int[] lines) {
        for (int tries = 0; tries < 25; tries++) {
            boolean alongZ = r.nextBoolean();
            int c = lines[r.nextInt(6)];
            int p = 6 + r.nextInt(MS - 12);
            int side = r.nextBoolean() ? 2 : -2;
            int x = alongZ ? c + side : p, z = alongZ ? p : c + side;
            if (x >= 1 && x <= 15 && z >= 1 && z <= 15) continue;
            BlockPos pos = new BlockPos(MX + x, MY + 4 + r.nextInt(3), MZ + z);
            if (l.getBlockState(pos).is(Blocks.STONE)) {
                l.setBlock(pos, ORE_POOL.get(r.nextInt(ORE_POOL.size())).defaultBlockState(), 2);
                return;
            }
        }
    }

    private static void decorate(ServerLevel l, RandomSource r, int[] lines, boolean torch) {
        for (int tries = 0; tries < 15; tries++) {
            boolean alongZ = r.nextBoolean();
            int c = lines[r.nextInt(6)];
            int p = 16 + r.nextInt(MS - 26);
            int off = torch ? (r.nextBoolean() ? 1 : -1) : r.nextInt(3) - 1;
            int x = alongZ ? c + off : p, z = alongZ ? p : c + off;
            BlockPos pos = new BlockPos(MX + x, MY + (torch ? 4 : 4 + r.nextInt(2)), MZ + z);
            if (l.getBlockState(pos).isAir() && !l.getBlockState(pos.below()).isAir()) {
                l.setBlock(pos, (torch ? Blocks.TORCH : Blocks.COBWEB).defaultBlockState(), 2);
                return;
            }
        }
    }

    // ---------- dinamita ----------
    public static void addFuse(ServerLevel l, BlockPos pos, boolean rubble) {
        Fuse f = new Fuse();
        f.l = l;
        f.pos = pos;
        f.rubble = rubble;
        fuses.add(f);
        l.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1f, 1f);
    }

    private static void explode(Fuse f) {
        ServerLevel l = f.l;
        Vec3 c = Vec3.atCenterOf(f.pos);
        l.explode(null, c.x, c.y, c.z, 1.8f, Level.ExplosionInteraction.NONE);
        l.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, .3, .3, .3, 0);
        if (f.rubble) {
            for (int dx = -2; dx <= 2; dx++)
                for (int dy = -2; dy <= 2; dy++)
                    for (int dz = -2; dz <= 2; dz++) {
                        BlockPos q = f.pos.offset(dx, dy, dz);
                        if (RUBBLE.contains(l.getBlockState(q).getBlock())) l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
                    }
        } else {
            Block b = l.getBlockState(f.pos).getBlock();
            Item unit = ORE.get(b);
            if (unit != null) {
                l.setBlock(f.pos, Blocks.AIR.defaultBlockState(), 3);
                DRILLED.remove(f.pos);
                drop(l, c, unit, 10, true);
            }
        }
    }

    private static void drop(ServerLevel l, Vec3 at, Item it, int n, boolean pop) {
        ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, new ItemStack(it, n));
        e.setUnlimitedLifetime();
        e.setDeltaMovement(pop ? (l.random.nextDouble() - .5) * .2 : 0, pop ? .2 : 0, pop ? (l.random.nextDouble() - .5) * .2 : 0);
        l.addFreshEntity(e);
    }

    public static void spawnBills(Level level, Vec3 at, int amount) {
        if (!(level instanceof ServerLevel l)) return;
        ItemEntity e = new ItemEntity(l, at.x, at.y + 0.5, at.z, Economy.bill(amount));
        e.setUnlimitedLifetime();
        l.addFreshEntity(e);
        l.playSound(null, BlockPos.containing(at), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 1f, 1f);
    }

    // ---------- entregas (mini ascensor) ----------
    private static void deliveries(ServerLevel l, MinaData d) {
        AABB zone = new AABB(MX + 10, MY + 4, MZ + 4, MX + 13, MY + 8, MZ + 7);
        for (Vagoneta v : l.getEntitiesOfClass(Vagoneta.class, mineBox())) {
            if (v.away > 0) continue;
            if (v.isCarried() || !zone.contains(v.position())) {
                v.zoneTicks = 0;
                continue;
            }
            v.zoneTicks += 10;
            if (v.zoneTicks < 40) continue;
            v.zoneTicks = 0;
            int val = (int) Math.round(v.value());
            v.inv.clearContent();
            deliver(l, d, v, val);
        }
    }

    private static void deliver(ServerLevel l, MinaData d, Vagoneta v, int val) {
        int pay = 0;
        if (val > 0) {
            d.entregado += val;
            int req = d.requerido();
            String msg = "§6Entregaste $" + val + "§7 | Total entregado: §a$" + d.entregado + " §7/ meta $" + req;
            if (d.entregado >= req) {
                if (!d.bono) {
                    d.bono = true;
                    pay += d.meta() / 10;
                    msg += " §e¡META CUMPLIDA! Bono $" + (d.meta() / 10);
                }
                int surplus = d.entregado - req;
                pay += surplus - d.pagado;
                d.pagado = surplus;
            }
            d.setDirty();
            tellMine(l.getServer(), msg);
        } else {
            tellMine(l.getServer(), "§7La vagoneta subio vacia.");
        }
        v.pay = pay;
        v.backPos = v.position();
        v.away = 80;
        v.setNoGravity(true);
        l.playSound(null, v.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.8f);
        v.setPos(v.getX(), MY + 15, v.getZ());
    }

    private static void tellMine(MinecraftServer s, String msg) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (inMine(p.blockPosition()) || inLobby(p.blockPosition())) p.sendSystemMessage(Component.literal(msg));
        }
    }

    // ---------- fin de turno ----------
    public static void finishShift(MinecraftServer s) {
        if (generating) return;
        MinaData d = MinaData.get(s);
        ServerLevel l = ow(s);
        int req = d.requerido();
        boolean ok = d.entregado >= req;
        int newDebt = ok ? 0 : req - d.entregado;
        String msg = ok ? "§a¡Turno terminado! Cumplieron la meta de $" + req + ". Deuda: $0"
                : "§cTurno terminado. Faltaron $" + newDebt + ": quedan en deuda y se suman a la proxima meta.";
        s.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
        d.deuda = newDebt;
        d.nivel++;
        d.entregado = 0;
        d.pagado = 0;
        d.bono = false;
        d.activo = false;
        d.setDirty();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (inMine(p.blockPosition())) tpLobby(p);
            if (p.getTags().contains("mina_init")) Economy.give(p, VIATICO);
        }
        job(() -> clearEntities(l));
        fuses.clear();
        DRILLED.clear();
        bought.clear();
        s.getPlayerList().broadcastSystemMessage(Component.literal(
                "§6Siguiente: nivel " + d.nivel + " | Meta $" + d.requerido() + " (deuda $" + d.deuda + "). Cobraron $" + VIATICO + " de viatico."), false);
    }

    private static void down(ServerPlayer p) {
        p.getInventory().dropAll();
        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        p.addTag(DEAD);
        p.setGameMode(GameType.SPECTATOR);
        p.server.getPlayerList().broadcastSystemMessage(Component.literal(
                "§c" + p.getGameProfile().getName() + " cayo en la mina. Compra un totem de reanimacion en la tienda."), false);
    }

    // ---------- NPC ----------
    public static void openNpc(ServerPlayer p, NpcMina n) {
        switch (n.kind()) {
            case 0 -> Shop.open(p);
            case 1 -> openForeman(p);
            default -> openElevator(p, n);
        }
    }

    private static ItemStack statusStack(MinaData d) {
        ItemStack st = new ItemStack(Items.PAPER);
        ModItems.named(st, "Estado del turno", ChatFormatting.YELLOW);
        ModItems.lore(st, "Nivel: " + d.nivel, "Meta del nivel: $" + d.meta(), "Deuda acumulada: $" + d.deuda,
                "A juntar en total: $" + d.requerido(), "Entregado: $" + d.entregado,
                d.entregado >= d.requerido() ? "META CUMPLIDA (lo extra se te paga)" : "Faltan: $" + (d.requerido() - d.entregado));
        return st;
    }

    private static void openForeman(ServerPlayer p) {
        MinaData d = MinaData.get(p.server);
        SimpleContainer c = new SimpleContainer(27);
        c.setItem(11, statusStack(d));
        ItemStack fin = new ItemStack(Items.EMERALD);
        ModItems.named(fin, "Terminar el turno", ChatFormatting.GREEN);
        ModItems.lore(fin, "Cierra el nivel actual y manda a todos al lobby.",
                "Si no llegaste a la meta, lo que falte queda como deuda.", "Clic para terminar.");
        c.setItem(15, fin);
        ActionMenu.open(p, "Capataz", 3, c, (pl, slot) -> {
            if (slot == 15) {
                pl.closeContainer();
                finishShift(pl.server);
            } else if (slot == 11 && pl.containerMenu instanceof ActionMenu m) {
                m.getContainer().setItem(11, statusStack(MinaData.get(pl.server)));
            }
        });
    }

    private static void openElevator(ServerPlayer p, Entity npc) {
        MinaData d = MinaData.get(p.server);
        boolean inMine = inMine(npc.blockPosition());
        SimpleContainer c = new SimpleContainer(27);
        ItemStack b = new ItemStack(Items.IRON_DOOR);
        if (inMine) {
            ModItems.named(b, "Subir al lobby", ChatFormatting.AQUA);
            ModItems.lore(b, "Sube con los jugadores que estan cerca del ascensor.");
        } else {
            ModItems.named(b, d.activo ? "Bajar a la mina (nivel " + d.nivel + ")" : "Bajar: crear mina del nivel " + d.nivel, ChatFormatting.AQUA);
            ModItems.lore(b, "Bajan los jugadores que estan cerca del ascensor.", "Meta: $" + d.requerido());
        }
        c.setItem(13, b);
        ActionMenu.open(p, "Ascensor", 3, c, (pl, slot) -> {
            if (slot != 13) return;
            pl.closeContainer();
            if (inMine) ascend(pl, npc);
            else descend(pl, npc);
        });
    }

    // ---------- monstruos ----------
    public static void friendHello(AmigoFalso a, ServerPlayer seer) {
        seer.server.getPlayerList().broadcastSystemMessage(Component.literal("<" + a.friendName() + "> hola"), false);
        VoiceServer.replay(a, a.getFriend());
    }

    public static void monsterAppears(Monstruo m) {
        VoiceServer.replay(m, m.getFriend());
    }

    private static List<ServerPlayer> playersInMine(MinecraftServer s, boolean aliveOnly) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (inMine(p.blockPosition()) && (!aliveOnly || !p.getTags().contains(DEAD))) out.add(p);
        }
        return out;
    }

    private static BlockPos findSpot(ServerLevel l, BlockPos c, int min, int max) {
        RandomSource r = l.random;
        for (int i = 0; i < 40; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            int dist = min + r.nextInt(max - min + 1);
            BlockPos p = new BlockPos(c.getX() + (int) (Math.cos(a) * dist), MY + 4, c.getZ() + (int) (Math.sin(a) * dist));
            if (!inMine(p) || inProtected(p)) continue;
            if (l.getBlockState(p).isAir() && l.getBlockState(p.above()).isAir() && !l.getBlockState(p.below()).isAir()) return p;
        }
        return null;
    }

    private static void spawnWave(MinecraftServer s, MinaData d) {
        ServerLevel l = ow(s);
        List<ServerPlayer> alive = playersInMine(s, true);
        if (alive.isEmpty()) return;
        int cap = Math.min(8, 2 + d.nivel);
        int now = l.getEntitiesOfClass(Mob.class, mineBox(), m -> m instanceof Monstruo || m instanceof AmigoFalso).size();
        if (now >= cap) return;
        ServerPlayer target = alive.get(l.random.nextInt(alive.size()));
        BlockPos pos = findSpot(l, target.blockPosition(), 16, 26);
        if (pos == null) return;
        if (alive.size() >= 2) {
            ServerPlayer friend = target;
            for (int i = 0; i < 10 && friend == target; i++) friend = alive.get(l.random.nextInt(alive.size()));
            AmigoFalso a = Reg.AMIGO.get().create(l);
            if (a == null) return;
            a.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, l.random.nextFloat() * 360f, 0f);
            a.setFriend(friend.getUUID(), friend.getGameProfile().getName());
            l.addFreshEntity(a);
        } else {
            Monstruo m = Reg.MONSTRUO.get().create(l);
            if (m == null) return;
            m.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, l.random.nextFloat() * 360f, 0f);
            m.setPersistenceRequired();
            l.addFreshEntity(m);
            m.setTarget(target);
            monsterAppears(m);
        }
    }

    // ---------- eventos ----------
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        tickN++;
        long t0 = System.nanoTime();
        while (!jobs.isEmpty() && System.nanoTime() - t0 < 20_000_000L) {
            try {
                jobs.poll().run();
            } catch (Exception ex) {
                MinaMod.LOG.error("Error generando la mina", ex);
            }
        }
        if (generating && tickN % 20 == 0) {
            int pct = jobsTotal == 0 ? 100 : (int) (100.0 * (jobsTotal - jobs.size()) / jobsTotal);
            for (UUID id : pending) {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) p.displayClientMessage(Component.literal("§eGenerando la mina... " + pct + "%"), true);
            }
        }
        Iterator<Fuse> it = fuses.iterator();
        while (it.hasNext()) {
            Fuse f = it.next();
            f.t--;
            if (f.t % 4 == 0) {
                f.l.sendParticles(ParticleTypes.SMOKE, f.pos.getX() + .5, f.pos.getY() + 1.1, f.pos.getZ() + .5, 3, .1, .1, .1, .01);
            }
            if (f.t <= 0) {
                it.remove();
                explode(f);
            }
        }
        MinaData d = MinaData.get(s);
        if (!waitLobby.isEmpty() && d.lobby && !lobbyBuilding) {
            for (UUID id : waitLobby) {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                if (p != null) tpLobby(p);
            }
            waitLobby.clear();
        }
        if (d.activo && !generating) {
            if (tickN % 10 == 0) deliveries(ow(s), d);
            if (--spawnTimer <= 0) {
                spawnTimer = Math.max(400, 1500 - 150 * d.nivel);
                spawnWave(s, d);
            }
            if (tickN % 40 == 0) {
                List<ServerPlayer> all = playersInMine(s, false);
                if (!all.isEmpty() && playersInMine(s, true).isEmpty()) {
                    if (++wipeTimer >= 3) {
                        wipeTimer = 0;
                        s.getPlayerList().broadcastSystemMessage(Component.literal("§cTodos cayeron en la mina. Se acaba el turno."), false);
                        finishShift(s);
                    }
                } else {
                    wipeTimer = 0;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        BlockPos pos = e.getPos();
        Player p = e.getPlayer();
        if (inLobby(pos) || (inMine(pos) && inProtected(pos))) {
            if (!p.isCreative()) e.setCanceled(true);
            return;
        }
        if (!inMine(pos)) return;
        Block b = e.getState().getBlock();
        Item unit = ORE.get(b);
        if (unit == null) return;
        e.setCanceled(true);
        ItemStack tool = p.getMainHandItem();
        int tier = tool.getItem() instanceof PickaxeItem pi ? pi.getTier().getLevel() : -1;
        if (tier < TIER.get(b)) {
            p.displayClientMessage(Component.literal("§cNecesitas un pico mejor para esta mena (o usa taladro + dinamita)."), true);
            return;
        }
        l.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        DRILLED.remove(pos);
        drop(l, Vec3.atCenterOf(pos), unit, 1, true);
        tool.hurtAndBreak(1, p, pl -> pl.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!inMine(p.blockPosition()) || p.getTags().contains(DEAD)) return;
        if (p.getHealth() - e.getAmount() > 0) return;
        e.setCanceled(true);
        down(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.getTags().contains("mina_init")) {
            p.addTag("mina_init");
            Economy.give(p, START_MONEY);
            if (!waitLobby.contains(p.getUUID())) waitLobby.add(p.getUUID());
            p.sendSystemMessage(Component.literal("§6Bienvenido a la Mina. Tienes $" + START_MONEY + ". Habla con la tienda y baja en el ascensor. Mantén U para hablar."));
        }
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        MinecraftServer s = e.getServer();
        s.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, s);
        jobs.clear();
        generating = false;
        lobbyBuilding = false;
        MinaData d = MinaData.get(s);
        if (!d.lobby) buildLobby(s);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        jobs.clear();
        fuses.clear();
        DRILLED.clear();
        bought.clear();
        pending.clear();
        waitLobby.clear();
        generating = false;
        lobbyBuilding = false;
        Stamina.clear();
        VoiceServer.clear();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("mina")
                .then(Commands.literal("lobby").executes(c -> {
                    tpLobby(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("instalar").requires(src -> src.hasPermission(2)).executes(c -> {
                    buildLobby(c.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("dinero").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("monto", IntegerArgumentType.integer(1)).executes(c -> {
                            Economy.give(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "monto"));
                            return 1;
                        }))));
    }
}
