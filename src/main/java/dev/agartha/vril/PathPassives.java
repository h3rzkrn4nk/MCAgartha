package dev.agartha.vril;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.world.Leylines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Path passives at tiers 1, 2, 4 and 5 (Paths and Progression, "Path passives"). Each works
 * only while its Path is active. The ones that change a price or a roll live where that price is
 * paid (Hearthkeeper and the Rekindling in {@link OfferingBowlBlockEntity}, Shrinewarden in
 * {@link VrilEvents}, Hollow tolerance, the Embrace's discount and Gatewright in {@link Spells},
 * the Satchel's 36 slots in {@link SpellLevels}); this class holds the rest.
 *
 * <ul>
 * <li>Keeper 4, Sun-touched: Hollowed and corrupted mobs take 15% more damage.</li>
 * <li>Hollow 2, Eyes of the Understory: night vision in block light 4 or less.</li>
 * <li>Hollow 5, the Embrace: Hollowed leave the player alone unless struck ({@code Hollowed}).</li>
 * <li>Wayfarer 1, Light step: fall damage −25%.</li>
 * <li>Wayfarer 2, Deep skiff: the Spirit Skiff dives ({@code SpiritSkiff}).</li>
 * <li>Wayfarer 4, Double jump: once per jump, for 2 Vril ({@code DoubleJumpPayload}).</li>
 * <li>Wayfarer 5, Leyline stride: +20% speed on a leyline; the Steed's upkeep is free there.</li>
 * <li>Seeker 1, Line-sense: crouch 2 s for a spark trail toward the nearest living leyline node.</li>
 * <li>Seeker 2, Lore-reader: the first entry into each Vael site gives 1 attunement.</li>
 * <li>Seeker 5, True cartography: Line-sense reaches 2,048 blocks and tells the node's shrine state.</li>
 * </ul>
 */
public final class PathPassives {
    private static final ResourceLocation STRIDE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "leyline_stride");
    /** The Vael sites a Lore-reader reads. */
    public static final TagKey<Structure> VAEL_SITES = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "vael_sites"));
    /** Corrupted mobs, for Sun-touched. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> CORRUPTED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "corrupted"));
    /** The leyline strength that counts as "on a leyline" for Leyline stride. */
    public static final float STRIDE_FIELD = 0.3F;
    /** Night vision granted at a time: renewed each second while dark, so it never flickers. */
    private static final int UNDERSTORY_TICKS = 260;
    private static final int INTERVAL = 20;

    private PathPassives() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PathPassives::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PathPassives::onFall);
        NeoForge.EVENT_BUS.addListener(PathPassives::onIncomingDamage);
    }

    // ---- Keeper 4: Sun-touched ----

    /** Whether {@code target} is Hollowed or corrupted, for Sun-touched. */
    public static boolean hollowed(net.minecraft.world.entity.Entity target) {
        return target instanceof dev.agartha.entity.Hollowed
                || target.getType().builtInRegistryHolder().is(CORRUPTED);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && hollowed(event.getEntity())
                && Spells.data(p).activeTier(VrilPath.KEEPER) >= 4) {
            event.setAmount(event.getAmount() * VrilBalance.SUN_TOUCHED_DAMAGE);
        }
    }

    // ---- Wayfarer 1: Light step ----

    private static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Spells.data(p).activeTier(VrilPath.WAYFARER) >= 1) {
            event.setDamageMultiplier(event.getDamageMultiplier() * VrilBalance.LIGHT_STEP_FALL);
        }
    }

    // ---- Once a second ----

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        VrilData data = Spells.data(p);
        ServerLevel level = p.serverLevel();
        // Line-sense counts crouching ticks every tick, and fires at 2 s.
        if (data.activeTier(VrilPath.SEEKER) >= 1) {
            int crouched = data.lineSense(p.isShiftKeyDown() && p.onGround());
            if (crouched == VrilBalance.LINE_SENSE_TICKS) lineSense(p, level, data);
        }
        if (p.tickCount % INTERVAL != 0) return;
        understory(p, level, data);
        stride(p, level, data);
        if (data.activeTier(VrilPath.SEEKER) >= 2) loreReader(p, level, data);
    }

    /** Hollow 2: night vision while the block light is 4 or less. */
    private static void understory(ServerPlayer p, ServerLevel level, VrilData data) {
        boolean dark = data.activeTier(VrilPath.HOLLOW) >= 2
                && level.getBrightness(LightLayer.BLOCK, p.blockPosition()) <= VrilBalance.UNDERSTORY_LIGHT;
        MobEffectInstance now = p.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = now != null && now.isAmbient() && now.getDuration() <= UNDERSTORY_TICKS;
        if (dark && (now == null || ours)) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, UNDERSTORY_TICKS, 0, true, false, true));
        } else if (!dark && ours) {
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** Whether {@code p} stands on a leyline in Agartha. */
    public static boolean onLeyline(ServerPlayer p) {
        return p.serverLevel().dimension().equals(VrilField.AGARTHA)
                && Leylines.forSeed(p.serverLevel().getSeed()).strength(p.getX(), p.getZ()) >= STRIDE_FIELD;
    }

    /** Wayfarer 5: +20% speed on a leyline. */
    private static void stride(ServerPlayer p, ServerLevel level, VrilData data) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        boolean on = data.activeTier(VrilPath.WAYFARER) >= 5 && onLeyline(p);
        if (on && !speed.hasModifier(STRIDE)) {
            speed.addTransientModifier(new AttributeModifier(STRIDE, VrilBalance.LEYLINE_STRIDE_SPEED,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else if (!on && speed.hasModifier(STRIDE)) {
            speed.removeModifier(STRIDE);
        }
    }

    /** Wayfarer 5: whether the Steed's upkeep is free for {@code p} right now. */
    public static boolean freeSteed(ServerPlayer p) {
        return Spells.data(p).activeTier(VrilPath.WAYFARER) >= 5 && onLeyline(p);
    }

    /** Seeker 1 (and 5): a spark trail toward the nearest leyline node whose Wayshrine isn't
     *  Exhausted; True cartography reaches farther and tells the shrine's state. */
    static void lineSense(ServerPlayer p, ServerLevel level, VrilData data) {
        if (!level.dimension().equals(VrilField.AGARTHA)) {
            p.displayClientMessage(Component.translatable("message.agartha.line_sense.no_lines"), true);
            return;
        }
        boolean cartography = data.activeTier(VrilPath.SEEKER) >= 5;
        int range = cartography ? VrilBalance.CARTOGRAPHY_RANGE : VrilBalance.LINE_SENSE_RANGE;
        Leylines lines = Leylines.forSeed(level.getSeed());
        Leylines.Node best = null;
        String state = "unknown";
        double bestD = Double.MAX_VALUE;
        int cx = Math.floorDiv(p.getBlockX(), Leylines.CELL), cz = Math.floorDiv(p.getBlockZ(), Leylines.CELL);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            Leylines.Node n = lines.node(cx + dx, cz + dz);
            double d = Math.hypot(n.x() - p.getX(), n.z() - p.getZ());
            if (d > range || d >= bestD) continue;
            String s = shrineState(level, n);
            if (s.equals("exhausted")) continue; // an exhausted node is skipped for the next nearest
            best = n;
            bestD = d;
            state = s;
        }
        if (best == null) {
            p.displayClientMessage(Component.translatable("message.agartha.line_sense.none", range), true);
            return;
        }
        Vec3 from = p.position().add(0, 1.0, 0);
        Vec3 dir = new Vec3(best.x() - p.getX(), 0, best.z() - p.getZ()).normalize();
        for (int i = 1; i <= 24; i++) {
            Vec3 at = from.add(dir.scale(i * 0.5));
            level.sendParticles(p, AgarthaParticles.LEYLINE_SPARK.get(), true, at.x, at.y + Math.sin(i * 0.4) * 0.2,
                    at.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        p.displayClientMessage(cartography
                ? Component.translatable("message.agartha.line_sense.cartography", Math.round(bestD),
                        Component.translatable("message.agartha.line_sense.state." + state))
                : Component.translatable("message.agartha.line_sense.found", Math.round(bestD)), true);
    }

    /** The node's Wayshrine, if its chunk is loaded: lit, dormant, exhausted, or unknown. */
    private static String shrineState(ServerLevel level, Leylines.Node n) {
        BlockPos column = BlockPos.containing(n.x() + 3, 0, n.z());
        if (!level.hasChunkAt(column)) return "unknown";
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ());
        for (int y = top + 2; y > top - 12; y--) {
            BlockState s = level.getBlockState(column.atY(y));
            if (s.getBlock() instanceof ExhaustedWayshrineBlock) return "exhausted";
            if (s.getBlock() instanceof WayshrineBlock) return s.getValue(WayshrineBlock.LIT) ? "lit" : "dormant";
        }
        return "unknown";
    }

    /** Seeker 2: the first entry into each Vael site gives 1 attunement. */
    private static void loreReader(ServerPlayer p, ServerLevel level, VrilData data) {
        StructureStart start = level.structureManager().getStructureWithPieceAt(p.blockPosition(), VAEL_SITES);
        if (!start.isValid()) return;
        long key = start.getChunkPos().toLong();
        if (data.readLore(key)) {
            p.sendSystemMessage(Component.translatable("message.agartha.lore_reader"));
            Spells.attune(p, VrilBalance.LORE_READER_ATTUNEMENT);
        }
    }
}
