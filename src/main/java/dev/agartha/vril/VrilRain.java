package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaParticles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Vril rain (Rituals.md, "Rain"): a warm, glowing rain over a circle for a while. Crops and
 * saplings under it get extra random ticks (about twice as fast), every player under open sky in
 * it regains Vril, and cauldrons fill. It changes no fluids in the world (design §13).
 *
 * <p>Rains live in memory: one interrupted by a server restart is simply over.
 */
public final class VrilRain {
    private record Rain(BlockPos centre, int radius, long until) {}

    private static final Map<ServerLevel, List<Rain>> RAINS = new WeakHashMap<>();

    private VrilRain() {
    }

    public static void start(ServerLevel level, BlockPos centre, int ticks, int radius) {
        RAINS.computeIfAbsent(level, l -> new ArrayList<>())
                .add(new Rain(centre.immutable(), radius, level.getGameTime() + ticks));
    }

    /** Stops every rain within {@code radius} of {@code pos}; returns how many. */
    public static int stop(ServerLevel level, BlockPos pos, int radius) {
        List<Rain> rains = RAINS.get(level);
        if (rains == null) return 0;
        int before = rains.size();
        rains.removeIf(r -> r.centre().distSqr(pos) <= (double) radius * radius);
        return before - rains.size();
    }

    /** Whether a rain falls with its centre within {@code range} of {@code pos}. */
    public static boolean near(ServerLevel level, BlockPos pos, int range) {
        List<Rain> rains = RAINS.get(level);
        if (rains == null) return false;
        long now = level.getGameTime();
        return rains.stream().anyMatch(r -> r.until() > now && r.centre().distSqr(pos) <= (double) range * range);
    }

    /** Whether {@code pos} is under a Vril rain (inside one and under open sky). */
    public static boolean under(ServerLevel level, BlockPos pos) {
        List<Rain> rains = RAINS.get(level);
        if (rains == null || !level.canSeeSky(pos)) return false;
        long now = level.getGameTime();
        for (Rain r : rains) {
            if (r.until() > now && horizontal(r.centre(), pos) <= (double) r.radius() * r.radius()) return true;
        }
        return false;
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        List<Rain> rains = RAINS.get(level);
        if (rains == null || rains.isEmpty()) return;
        long now = level.getGameTime();
        rains.removeIf(r -> r.until() <= now);
        for (Rain rain : rains) {
            if (now % 4 == 0) fall(level, rain);
            if (now % 20 == 0) second(level, rain);
        }
    }

    /** The visible rain: glowing drops around each player inside it. */
    private static void fall(ServerLevel level, Rain rain) {
        RandomSource random = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (horizontal(rain.centre(), p.blockPosition()) > (double) rain.radius() * rain.radius()) continue;
            for (int i = 0; i < 36; i++) {
                double x = p.getX() + (random.nextDouble() - 0.5) * 24, z = p.getZ() + (random.nextDouble() - 0.5) * 24;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
                double y = top + 2.5 + random.nextDouble() * 7;
                // A count of 0 makes the offsets a velocity: straight down.
                level.sendParticles(p, AgarthaParticles.VRIL_RAIN.get(), false, false, x, y, z, 0, 0, -0.32, 0, 1);
                if (i % 12 == 0) {
                    level.sendParticles(p, AgarthaMagic.SPELL_LIGHT.get(), false, false, x, y, z, 1, 0, -0.3, 0, 0.1);
                }
            }
        }
    }

    /** Once a second: Vril for players under it, growth, cauldrons. */
    private static void second(ServerLevel level, Rain rain) {
        for (ServerPlayer p : level.players()) {
            if (!under(level, p.blockPosition())) continue;
            VrilData data = Spells.data(p);
            if (data.vril() < data.maxVril() && !data.burntOut()) {
                data.setVril(data.vril() + VrilBalance.RAIN_VRIL_PER_SECOND);
                Spells.sync(p);
            }
        }
        RandomSource random = level.getRandom();
        int r = rain.radius();
        for (int i = 0; i < VrilBalance.RAIN_GROWTH_TICKS; i++) {
            int x = rain.centre().getX() + random.nextInt(2 * r + 1) - r;
            int z = rain.centre().getZ() + random.nextInt(2 * r + 1) - r;
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            for (BlockPos pos : new BlockPos[] {top, top.below()}) {
                BlockState state = level.getBlockState(pos);
                if ((state.getBlock() instanceof CropBlock || state.getBlock() instanceof SaplingBlock
                        || state.getBlock() instanceof BonemealableBlock && state.isRandomlyTicking())
                        && state.isRandomlyTicking()) {
                    state.randomTick(level, pos, random);
                    break;
                }
                if (state.is(Blocks.CAULDRON)) {
                    level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
                    break;
                }
                if (state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) < 3) {
                    level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL,
                            state.getValue(LayeredCauldronBlock.LEVEL) + 1));
                    break;
                }
            }
        }
    }
}
