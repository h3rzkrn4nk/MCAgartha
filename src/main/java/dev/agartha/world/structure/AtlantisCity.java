package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilCrystalBlock;
import dev.agartha.world.puzzle.PuzzleDoors;
import dev.agartha.world.puzzle.SealBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Atlantis's three pressure locks and the Choir Dome door ({@code docs/structures/Atlantis.md}).
 *
 * <p>Each lock is a station in a dry room; restoring it turns its marker and one of the three marks
 * over the dome door from a Vael seal into a sea lantern. The dome door opens once all three marks
 * burn. Nothing is stored: a lock is restored exactly when its marker is no longer a seal, so the city
 * keeps its state in its own blocks, as the temples' puzzle doors do ({@link PuzzleDoors}).
 *
 * <ul>
 *   <li>Spring lock: water from the spring runs into all three gauges at once. The nymphaeum's levers
 *       work its copper sluices (a lever up opens its sluice); its room cannot be dug, built in or
 *       filled from a bucket, so the levers are the only way to steer the water.</li>
 *   <li>Lantern lock: three passes. In each the mural shows a pattern of lit and dark lanterns, and the
 *       crystals below must be set to match it. A touch with an empty hand wakes or stills a crystal on its
 *       copper socket; socketed crystals give no Vril. A matched pass darkens the crystals and shows the
 *       next pattern; a pass not matched within {@link #LANTERN_PASS_TICKS} sends the lock back to the
 *       first. The mural is the lock's state; only the running pass's deadline is kept in memory.</li>
 *   <li>Tithe lock: its alcove seals are gone (its Offering Bowls open them through {@link PuzzleDoors}).</li>
 * </ul>
 *
 * <p>Positions come from {@link AtlantisLayout}, relative to the site's corner: tiles are never rotated.
 */
public final class AtlantisCity {
    public static final ResourceKey<Structure> STRUCTURE = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "atlantis"));
    /** How often the locks are read around each player, in ticks. */
    private static final int CHECK_INTERVAL = 20;
    /** The copper socket under each of the lantern lock's crystals. */
    public static final Block SOCKET = Blocks.WAXED_CHISELED_COPPER;
    /** A shut sluice in the nymphaeum's cascade. */
    public static final Block SLUICE = Blocks.WAXED_OXIDIZED_COPPER;

    /** The lantern lock's three passes: which of the mural's seven lanterns burn in each. The first is
     *  the pattern the tile was built with. */
    static final boolean[][] LANTERN_PASSES = {
            {true, false, true, true, false, false, true},
            {false, true, true, false, true, false, false},
            {true, true, false, false, true, true, false}};
    /** How long a pass of the lantern lock may take, in ticks, from its first touch (or from the last pass). */
    public static final int LANTERN_PASS_TICKS = 80; // 4 s (5 s up to 3.2.0.0, 30 s before 3.0.0.0)
    /** When the running pass of each site's lantern lock runs out (by dimension and corner). */
    private static final java.util.Map<String, Long> LANTERN_DEADLINES = new java.util.HashMap<>();

    private AtlantisCity() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, AtlantisCity::onServerTick);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, AtlantisCity::onUse);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, AtlantisCity::onUseItem);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, AtlantisCity::onBreak);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, AtlantisCity::onPlace);
    }

    /** Players inside an Atlantis site at the last check. */
    private static final Set<java.util.UUID> INSIDE = new HashSet<>();
    /** Inside the city, one breath in this many is given back underwater: air lasts half as long again. */
    static final int BREATH_EVERY = 3;
    /** Mining Fatigue II by the city's sealed rooms, renewed every check, so nobody digs around their locks. */
    public static final int FATIGUE_AMPLIFIER = 1;

    private static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!INSIDE.isEmpty() && server.getTickCount() % BREATH_EVERY == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (INSIDE.contains(player.getUUID())) breathe(player);
            }
        }
        if (server.getTickCount() % CHECK_INTERVAL != 0) return;
        INSIDE.clear();
        for (ServerLevel level : server.getAllLevels()) {
            Set<BlockPos> seen = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                BlockPos corner = siteAt(level, player.blockPosition());
                if (corner == null) continue;
                INSIDE.add(player.getUUID());
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, dev.agartha.network.AtlantisViewPayload.INSTANCE);
                if (sealedOff(corner, player.blockPosition())) fatigue(player);
                if (seen.add(corner)) evaluate(level, corner);
            }
        }
    }

    /** Gives one breath back to a player under water (called every {@link #BREATH_EVERY} ticks inside). */
    public static boolean breathe(ServerPlayer player) {
        if (!player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() >= player.getMaxAirSupply()) return false;
        player.setAirSupply(player.getAirSupply() + 1);
        return true;
    }

    /** The rooms that digging would get round, from the site's corner (generate_atlantis.py): the Pantheon with the
     *  observatory under it, the treasury and the temple of lamps. The cascade room guards its own blocks. */
    private static final List<BoundingBox> SEALED = List.of(new BoundingBox(192, 14, 192, 224, 73, 229),
            new BoundingBox(224, 30, 155, 236, 43, 167), new BoundingBox(224, 30, 249, 236, 43, 261));

    /** Whether one of the city's sealed rooms lies here or close by. */
    public static boolean sealedOff(BlockPos corner, BlockPos pos) {
        return SEALED.stream().anyMatch(room -> room.inflatedBy(MegastructureFatigue.MARGIN).isInside(pos.subtract(corner)));
    }

    /** Mining Fatigue by a sealed room, renewed at every check (not in Creative or Spectator). */
    public static void fatigue(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.MINING_FATIGUE, CHECK_INTERVAL * 3, FATIGUE_AMPLIFIER, true, true, true));
    }

    /** The corner of the Atlantis site whose tile holds this position, or null. */
    public static @Nullable BlockPos siteAt(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(STRUCTURE);
        if (structure == null || !level.isLoaded(pos)) return null;
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
        if (!start.isValid()) return null;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof TileTemplatePiece tile) {
                int[] index = tile.tileIndex();
                if (index == null) continue;
                var box = piece.getBoundingBox();
                return new BlockPos(box.minX() - index[0] * TiledSiteStructure.TILE, box.minY(),
                        box.minZ() - index[1] * TiledSiteStructure.TILE);
            }
        }
        return null;
    }

    /** Whether a position lies in the cascade room of the site at this corner. */
    public static boolean inSpringRoom(BlockPos corner, BlockPos pos) {
        BlockPos min = corner.offset(AtlantisLayout.SPRING_ROOM_MIN), max = corner.offset(AtlantisLayout.SPRING_ROOM_MAX);
        return pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /** The flooded 2 x 2 entrance shaft up through the cascade room's floor, from the hall below. It lies
     *  inside the room's bounds, but its water is not the cascade's: a fresh run must leave it. */
    public static boolean inHatch(BlockPos corner, BlockPos pos) {
        BlockPos d = pos.subtract(corner.offset(AtlantisLayout.SPRING_ROOM_MIN));
        return d.getX() >= 1 && d.getX() <= 2 && d.getY() >= 0 && d.getY() <= 3 && d.getZ() >= 10 && d.getZ() <= 11;
    }

    /** Refills an entrance shaft that was drained with the cascade (worlds from before the shaft was kept). */
    private static void fillHatch(ServerLevel level, BlockPos corner) {
        BlockPos min = at(corner, AtlantisLayout.SPRING_ROOM_MIN);
        BlockPos low = min.offset(1, 0, 10), high = min.offset(2, 3, 11);
        if (!level.isLoaded(low) || !level.isLoaded(high)) return;
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            if (level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The corner of the site whose cascade room holds this position, or null. */
    private static @Nullable BlockPos springRoomAt(ServerLevel level, BlockPos pos) {
        BlockPos corner = siteAt(level, pos);
        return corner != null && inSpringRoom(corner, pos) ? corner : null;
    }

    private static boolean guarded(ServerPlayer player) {
        return !player.isCreative() && !player.isSpectator();
    }

    private static void refuse(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.agartha.atlantis.sluice"), true);
    }

    private static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && guarded(player) && event.getLevel() instanceof ServerLevel level
                && springRoomAt(level, event.getPos()) != null) {
            event.setCanceled(true);
            refuse(player);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && guarded(player) && event.getLevel() instanceof ServerLevel level
                && springRoomAt(level, event.getPos()) != null) {
            event.setCanceled(true);
            refuse(player);
        }
    }

    private static boolean pours(ItemStack stack) {
        return stack.getItem() instanceof BucketItem || stack.is(Items.ICE) || stack.is(Items.POWDER_SNOW_BUCKET);
    }

    /** Buckets (filling or emptying) are refused anywhere in the cascade room. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && guarded(player) && pours(event.getItemStack())
                && springRoomAt(player.level(), player.blockPosition()) != null) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            refuse(player);
        }
    }

    /** A touch on a socketed crystal in the city wakes it or stills it; a lever in the cascade room
     *  works its sluice at once; a bucket in the cascade room is refused. */
    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        ServerLevel level = player.level();
        BlockPos pos = event.getPos();
        if (guarded(player) && pours(event.getItemStack())
                && (springRoomAt(level, pos) != null || springRoomAt(level, pos.relative(event.getFace() == null
                        ? net.minecraft.core.Direction.UP : event.getFace())) != null)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            refuse(player);
            return;
        }
        if (level.getBlockState(pos).getBlock() instanceof LeverBlock) {
            BlockPos corner = springRoomAt(level, pos);
            if (corner != null) {
                var server = level.getServer();
                server.schedule(new net.minecraft.server.TickTask(server.getTickCount() + 1, () -> evaluate(level, corner)));
            }
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VrilCrystalBlock) || !socketed(level, pos)) return;
        BlockPos corner = siteAt(level, pos);
        if (corner == null) return;
        toggle(level, pos);
        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        event.setCanceled(true);
        evaluate(level, corner);
    }

    /** Whether a crystal stands on a lock's copper socket: it is part of a puzzle, not a well of Vril. */
    public static boolean socketed(ServerLevel level, BlockPos crystal) {
        return level.getBlockState(crystal.below()).is(SOCKET);
    }

    /** Wakes a spent crystal or stills a lit one (validation calls this too). */
    public static void toggle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VrilCrystalBlock)) return;
        boolean lit = state.getValue(VrilCrystalBlock.CHARGE) > 0;
        level.setBlock(pos, state.setValue(VrilCrystalBlock.CHARGE, lit ? 0 : VrilBalance.CRYSTAL_MAX_CHARGE),
                Block.UPDATE_ALL);
        level.playSound(null, pos, lit ? AgarthaSounds.cue("block.atlantis.lamp") : AgarthaSounds.cue("block.atlantis.lamp"),
                SoundSource.BLOCKS, 1F, lit ? 0.85F : 1F);
        if (!lit) {
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                    6, 0.2, 0.2, 0.2, 0.01);
        }
    }

    /** Reads the three locks and the dome door of the site at this corner, restoring what is solved. */
    public static void evaluate(ServerLevel level, BlockPos corner) {
        fillHatch(level, corner);
        if (syncSluices(level, corner)) reflow(level, corner);
        if (springHolds(level, corner)) restore(level, corner, AtlantisLayout.SPRING_LOCK, 0);
        tickLantern(level, corner);
        if (titheHolds(level, corner)) restore(level, corner, AtlantisLayout.TITHE_LOCK, 2);
        openDome(level, corner);
    }

    private static BlockPos at(BlockPos corner, BlockPos relative) {
        return corner.offset(relative);
    }

    /** Sets each sluice to its lever: a lever up opens its sluice (air), a lever down shuts it. */
    public static boolean syncSluices(ServerLevel level, BlockPos corner) {
        boolean moved = false;
        for (int i = 0; i < AtlantisLayout.SPRING_LEVERS.size(); i++) {
            BlockPos lever = at(corner, AtlantisLayout.SPRING_LEVERS.get(i));
            BlockPos gate = at(corner, AtlantisLayout.SPRING_GATES.get(i));
            if (!level.isLoaded(lever) || !level.isLoaded(gate)) return false;
            BlockState state = level.getBlockState(lever);
            if (!(state.getBlock() instanceof LeverBlock)) continue;
            boolean open = state.getValue(LeverBlock.POWERED);
            boolean shut = level.getBlockState(gate).is(SLUICE);
            if (open == shut) moved = true;
            if (open && shut) {
                level.setBlock(gate, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.playSound(null, gate, AgarthaSounds.cue("block.atlantis.door_open"), SoundSource.BLOCKS, 1F, 1F);
            } else if (!open && !shut) {
                level.setBlock(gate, SLUICE.defaultBlockState(), Block.UPDATE_ALL);
                level.playSound(null, gate, AgarthaSounds.cue("block.atlantis.door_close"), SoundSource.BLOCKS, 1F, 1F);
            }
        }
        return moved;
    }

    /**
     * Runs the cascade afresh from its spring: every other water block in the room (bar the entrance
     * shaft's) is taken away, then the
     * water is ticked in sweeps (top down, then by x and z) until it settles. Minecraft's water can settle
     * differently depending on what it held before, so without this the gauges a setting fills would hang
     * on the order the levers were thrown; run fresh, a setting always ends as the generator predicted.
     */
    public static void reflow(ServerLevel level, BlockPos corner) {
        BlockPos min = at(corner, AtlantisLayout.SPRING_ROOM_MIN), max = at(corner, AtlantisLayout.SPRING_ROOM_MAX);
        BlockPos source = at(corner, AtlantisLayout.SPRING_SOURCE);
        if (!level.isLoaded(min) || !level.isLoaded(max)) return;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!pos.equals(source) && !inHatch(corner, pos) && level.getBlockState(pos).is(Blocks.WATER)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        if (!level.getBlockState(source).is(Blocks.WATER)) level.setBlock(source, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int sweep = 0; sweep < 400; sweep++) {
            java.util.List<BlockPos> wet = new java.util.ArrayList<>();
            java.util.Map<BlockPos, BlockState> before = new java.util.HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (!level.getFluidState(pos).isEmpty()) {
                    wet.add(pos.immutable());
                }
            }
            wet.sort(java.util.Comparator.comparingInt((BlockPos p) -> -p.getY()).thenComparingInt(BlockPos::getX)
                    .thenComparingInt(BlockPos::getZ));
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) before.put(pos.immutable(), level.getBlockState(pos));
            for (BlockPos pos : wet) {
                var fluid = level.getFluidState(pos);
                if (!fluid.isEmpty()) fluid.tick(level, pos, level.getBlockState(pos));
            }
            boolean changed = false;
            for (var entry : before.entrySet()) {
                if (level.getBlockState(entry.getKey()) != entry.getValue()) { changed = true; break; }
            }
            if (!changed) return;
        }
    }

    /** All three gauges hold the spring's water; each gauge's bulb shows whether it runs. */
    static boolean springHolds(ServerLevel level, BlockPos corner) {
        boolean all = true;
        for (int i = 0; i < AtlantisLayout.SPRING_GAUGES.size(); i++) {
            BlockPos gauge = at(corner, AtlantisLayout.SPRING_GAUGES.get(i));
            if (!level.isLoaded(gauge)) return false;
            boolean wet = level.getFluidState(gauge).is(FluidTags.WATER);
            all &= wet;
            BlockPos bulb = at(corner, AtlantisLayout.SPRING_BULBS.get(i));
            BlockState state = level.getBlockState(bulb);
            if (state.getBlock() instanceof CopperBulbBlock && state.getValue(CopperBulbBlock.LIT) != wet) {
                level.setBlock(bulb, state.setValue(CopperBulbBlock.LIT, wet), Block.UPDATE_CLIENTS);
            }
        }
        return all;
    }

    private static String lanternKey(ServerLevel level, BlockPos corner) {
        return level.dimension().identifier() + "|" + corner.asLong();
    }

    /** Which pass the mural shows (0-2), or -1 if it is not loaded or matches none. */
    public static int lanternPass(ServerLevel level, BlockPos corner) {
        boolean[] shown = new boolean[AtlantisLayout.LANTERN_MURAL.size()];
        for (int i = 0; i < shown.length; i++) {
            BlockPos pos = at(corner, AtlantisLayout.LANTERN_MURAL.get(i));
            if (!level.isLoaded(pos)) return -1;
            shown[i] = level.getBlockState(pos).is(Blocks.SEA_LANTERN);
        }
        for (int pass = 0; pass < LANTERN_PASSES.length; pass++) {
            if (java.util.Arrays.equals(shown, LANTERN_PASSES[pass])) return pass;
        }
        return -1;
    }

    /** Lit state of each crystal, or null if one is not loaded or not a crystal. */
    private static boolean @Nullable [] lanternCrystals(ServerLevel level, BlockPos corner) {
        boolean[] lit = new boolean[AtlantisLayout.LANTERN_CRYSTALS.size()];
        for (int i = 0; i < lit.length; i++) {
            BlockPos pos = at(corner, AtlantisLayout.LANTERN_CRYSTALS.get(i));
            if (!level.isLoaded(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof VrilCrystalBlock)) return null;
            lit[i] = state.getValue(VrilCrystalBlock.CHARGE) > 0;
        }
        return lit;
    }

    /** Shows pass {@code pass} on the mural and darkens every crystal. */
    private static void showLanternPass(ServerLevel level, BlockPos corner, int pass) {
        for (int i = 0; i < AtlantisLayout.LANTERN_MURAL.size(); i++) {
            BlockPos lamp = at(corner, AtlantisLayout.LANTERN_MURAL.get(i));
            level.setBlock(lamp, (LANTERN_PASSES[pass][i] ? Blocks.SEA_LANTERN : Blocks.BLACK_CONCRETE).defaultBlockState(),
                    Block.UPDATE_ALL);
            BlockPos crystal = at(corner, AtlantisLayout.LANTERN_CRYSTALS.get(i));
            BlockState state = level.getBlockState(crystal);
            if (state.getBlock() instanceof VrilCrystalBlock && state.getValue(VrilCrystalBlock.CHARGE) > 0) {
                level.setBlock(crystal, state.setValue(VrilCrystalBlock.CHARGE, 0), Block.UPDATE_ALL);
            }
        }
    }

    /**
     * The lantern lock, read once a second and on every touch: a matched pass shows the next (the third
     * restores the lock); a pass running past its deadline sends the lock back to the first pattern.
     */
    static void tickLantern(ServerLevel level, BlockPos corner) {
        BlockPos lock = at(corner, AtlantisLayout.LANTERN_LOCK);
        String key = lanternKey(level, corner);
        if (!level.isLoaded(lock) || !isSeal(level, lock)) {
            LANTERN_DEADLINES.remove(key);
            return;
        }
        int pass = lanternPass(level, corner);
        boolean[] lit = lanternCrystals(level, corner);
        if (pass < 0 || lit == null) return;
        long now = level.getGameTime();
        BlockPos mural = at(corner, AtlantisLayout.LANTERN_MURAL.get(AtlantisLayout.LANTERN_MURAL.size() / 2));
        if (java.util.Arrays.equals(lit, LANTERN_PASSES[pass])) {
            if (pass == LANTERN_PASSES.length - 1) {
                LANTERN_DEADLINES.remove(key);
                restore(level, corner, AtlantisLayout.LANTERN_LOCK, 1);
                return;
            }
            showLanternPass(level, corner, pass + 1);
            LANTERN_DEADLINES.put(key, now + LANTERN_PASS_TICKS);
            level.playSound(null, mural, AgarthaSounds.cue("block.atlantis.pass"), SoundSource.BLOCKS, 1.2F, 0.9F + 0.1F * pass);
            tell(level, mural, Component.translatable("message.agartha.atlantis.lantern_pass", pass + 2, LANTERN_PASSES.length));
            return;
        }
        Long deadline = LANTERN_DEADLINES.get(key);
        boolean begun = pass > 0;
        for (boolean b : lit) begun |= b;
        if (deadline == null) {
            // The first touch of a pass starts its clock (and a later pass found without one, after a restart).
            if (begun) LANTERN_DEADLINES.put(key, now + LANTERN_PASS_TICKS);
            return;
        }
        long left = deadline - now;
        if (left <= 0) {
            LANTERN_DEADLINES.remove(key);
            showLanternPass(level, corner, 0);
            level.playSound(null, mural, AgarthaSounds.cue("block.atlantis.reset"), SoundSource.BLOCKS, 1F, 1F);
            tell(level, mural, Component.translatable("message.agartha.atlantis.lantern_reset"));
        } else {
            // The whole pass ticks away (it is only four seconds long).
            level.playSound(null, mural, AgarthaSounds.cue("block.atlantis.tick"), SoundSource.BLOCKS, 0.8F, 1F);
        }
    }

    private static void tell(ServerLevel level, BlockPos pos, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(pos, 48)) player.sendOverlayMessage(message);
        }
    }

    /** Validation: lets the running pass of this site's lantern lock run out at the next read. */
    public static void expireLanternPass(ServerLevel level, BlockPos corner) {
        LANTERN_DEADLINES.computeIfPresent(lanternKey(level, corner), (k, v) -> Long.MIN_VALUE);
    }

    static boolean titheHolds(ServerLevel level, BlockPos corner) {
        for (BlockPos relative : AtlantisLayout.TITHE_ALCOVE) {
            BlockPos pos = at(corner, relative);
            if (!level.isLoaded(pos) || level.getBlockState(pos).getBlock() instanceof SealBlock) return false;
        }
        return true;
    }

    private static boolean isSeal(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof SealBlock;
    }

    /** Turns a lock's marker and its mark over the dome door to sea lanterns, once. */
    private static void restore(ServerLevel level, BlockPos corner, BlockPos lockRelative, int mark) {
        BlockPos lock = at(corner, lockRelative);
        BlockPos sign = at(corner, AtlantisLayout.DOME_MARKS.get(mark));
        if (!level.isLoaded(lock) || !isSeal(level, lock)) return;
        light(level, lock);
        if (level.isLoaded(sign) && isSeal(level, sign)) light(level, sign);
        level.playSound(null, lock, AgarthaSounds.cue("block.atlantis.unlock"), SoundSource.BLOCKS, 1F, 1F);
        int held = 0;
        for (BlockPos relative : AtlantisLayout.DOME_MARKS) {
            BlockPos pos = at(corner, relative);
            if (level.isLoaded(pos) && !isSeal(level, pos)) held++;
        }
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(lock, 48)) {
                player.sendSystemMessage(Component.translatable("message.agartha.atlantis.lock", held));
            }
        }
    }

    private static void light(ServerLevel level, BlockPos pos) {
        level.levelEvent(2001, pos, Block.getId(level.getBlockState(pos)));
        level.setBlock(pos, Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.4, 0.4, 0.4, 0.02);
    }

    /** Opens the dome door once all three marks burn. */
    private static void openDome(ServerLevel level, BlockPos corner) {
        for (BlockPos relative : AtlantisLayout.DOME_MARKS) {
            BlockPos pos = at(corner, relative);
            if (!level.isLoaded(pos) || isSeal(level, pos)) return;
        }
        List<BlockPos> seals = new ArrayList<>();
        for (BlockPos relative : AtlantisLayout.DOME_DOOR) {
            BlockPos pos = at(corner, relative);
            if (level.isLoaded(pos) && isSeal(level, pos)) seals.add(pos);
        }
        if (seals.isEmpty()) return;
        PuzzleDoors.open(level, seals, seals.getFirst());
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(seals.getFirst(), 64)) {
                player.sendSystemMessage(Component.translatable("message.agartha.atlantis.dome"));
            }
        }
    }
}
