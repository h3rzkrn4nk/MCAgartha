package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.quest.QuestEvents;
import dev.agartha.vril.VrilField;
import dev.agartha.world.PolarMawLocator;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The expedition's sounding line: a lead weight on a long cord, let down through ice, snow or open
 * water. Held for {@link #USE_TICKS}, it reports how deep the line ran (in fathoms) and, when a
 * Polar Maw is near enough, a bell answers from below.
 *
 * <p>Three things tell the player where the hollow is, none of them a pointer:
 * <ul>
 *   <li>the depth: ordinary ground stops the lead at about 70 fathoms; within {@link #REACH} blocks
 *       of a Maw the line runs deeper the closer it is, and above the Maw itself there is no bottom;</li>
 *   <li>the echo: the bell sounds from the Maw's side of the player (stereo, and in subtitles), and
 *       it takes longer to answer the farther away the Maw lies;</li>
 *   <li>the log: the last soundings are written on the line, so readings can be compared.</li>
 * </ul>
 * Quest events: {@link QuestEvents#SOUNDING_TAKEN} for each sounding at a new place,
 * {@link QuestEvents#SOUNDING_DEEP} past the depth log's last column, {@link QuestEvents#SOUNDING_BOTTOMLESS}.
 */
public class SoundingLineItem extends Item {
    public static final int USE_TICKS = 40;
    private static final int COOLDOWN = 30;
    /** Farthest a Maw makes itself felt in a reading, in blocks. */
    public static final int REACH = 2048;
    /** Closer than this (blocks), the line finds no bottom. */
    public static final int BOTTOMLESS_WITHIN = 160;
    /** The line's length; a bottomless reading runs it all out. */
    public static final int LINE_FATHOMS = 300;
    /** The last column of the expedition's depth log. */
    public static final int LOG_LAST_COLUMN = 100;
    private static final double BLOCKS_PER_FATHOM = 1.8;
    /** Soundings closer together than this (blocks) are the same place. */
    public static final int NEW_PLACE_DISTANCE = 48;
    private static final int LOG_SIZE = 8;
    private static final String LOG_KEY = "agartha_soundings";
    private static final List<Echo> ECHOES = new ArrayList<>();

    private record Echo(ServerPlayer player, int[] ticks, Vec3 at, float volume, float pitch) {}

    public SoundingLineItem(Properties properties) {
        super(properties);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SoundingLineItem::tickEchoes);
    }

    // ---- Using it ----

    /** Where the lead goes in: water, ice or snow within reach, or nothing. */
    private static Optional<BlockPos> hole(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        boolean soundable = level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                || state.is(BlockTags.ICE) || state.is(BlockTags.SNOW);
        return soundable ? Optional.of(pos) : Optional.empty();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hole(level, player).isEmpty()) {
            if (player instanceof ServerPlayer server) {
                server.sendOverlayMessage(Component.translatable("message.agartha.sounding.no_hole"));
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        level.playSound(player, player.blockPosition(), AgarthaSounds.cue("item.sounding_line.cast"), SoundSource.PLAYERS, 0.8F, 1F);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    /** The line pays out: clicks falling in pitch as it goes down. */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
        if (!(level instanceof ServerLevel server) || ticksRemaining % 4 != 0) return;
        float progress = 1F - (float) ticksRemaining / USE_TICKS;
        server.playSound(null, user.blockPosition(), AgarthaSounds.cue("item.sounding_line.run"), SoundSource.PLAYERS,
                0.35F, 1.4F - progress * 0.8F);
        if (user instanceof Player player) {
            hole(level, player).ifPresent(pos -> server.sendParticles(ParticleTypes.SNOWFLAKE,
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.15, 0.02, 0.15, 0.0));
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player && level instanceof ServerLevel server) {
            sound(player, server, stack);
            player.getCooldowns().addCooldown(stack, COOLDOWN);
        }
        return stack;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
        if (user instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sounding.reeled_in"));
        }
        return true;
    }

    // ---- The reading ----

    /** What the line says at {@code pos}: fathoms, or -1 for no bottom. Same place, same answer. */
    public static int fathoms(ServerLevel level, BlockPos pos, Optional<BlockPos> maw) {
        int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ());
        double ground = Math.max(pos.getY(), surface) - level.getMinY();
        double extra = 0;
        if (maw.isPresent()) {
            double distance = horizontal(pos, maw.get());
            if (distance <= BOTTOMLESS_WITHIN) return -1;
            if (distance < REACH) {
                double near = 1.0 - distance / REACH;
                extra = 240 * near * near * BLOCKS_PER_FATHOM;
            }
        }
        // A little scatter, fixed per 4x4 patch, so the line reads like rope and not a ruler.
        long hash = (pos.getX() >> 2) * 341873128712L ^ (pos.getZ() >> 2) * 132897987541L ^ level.getSeed();
        int jitter = (int) Math.floorMod(hash >>> 17, 5L) - 2;
        return Math.min(LINE_FATHOMS - 1, (int) Math.round((ground + extra) / BLOCKS_PER_FATHOM) + jitter);
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    private static void sound(ServerPlayer player, ServerLevel level, ItemStack stack) {
        BlockPos pos = player.blockPosition();
        if (level.dimension().equals(VrilField.AGARTHA)) {
            player.sendSystemMessage(Component.translatable("message.agartha.sounding.agartha").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!level.dimension().equals(Level.OVERWORLD)) {
            player.sendSystemMessage(Component.translatable("message.agartha.sounding.dead").withStyle(ChatFormatting.GRAY));
            return;
        }
        PolarMawLocator.Result found = PolarMawLocator.nearest(level, pos);
        if (!found.done() && found.maw().isEmpty()) {
            // The background search has not reached this far yet: try again shortly.
            player.sendOverlayMessage(Component.translatable("message.agartha.sounding.unsettled"));
            return;
        }
        Optional<BlockPos> maw = found.maw().filter(m -> horizontal(pos, m) < REACH);
        int depth = fathoms(level, pos, maw);

        int[] log = log(stack);
        Integer previous = log.length >= 3 ? log[log.length - 1] : null;
        boolean newPlace = true;
        for (int i = 0; i + 2 < log.length; i += 3) {
            if (Math.hypot(log[i] - pos.getX(), log[i + 1] - pos.getZ()) < NEW_PLACE_DISTANCE) newPlace = false;
        }
        record(stack, log, pos, depth);

        Component reading = depth < 0
                ? Component.translatable("message.agartha.sounding.bottomless", LINE_FATHOMS)
                : Component.translatable("message.agartha.sounding.bottom", depth);
        player.sendSystemMessage(reading.copy().withStyle(ChatFormatting.AQUA));
        if (previous != null && depth >= 0 && previous >= 0 && previous != depth) {
            int change = depth - previous;
            player.sendSystemMessage(Component.translatable(change > 0 ? "message.agartha.sounding.deeper"
                    : "message.agartha.sounding.shallower", Math.abs(change)).withStyle(ChatFormatting.GRAY));
        }
        level.playSound(null, pos, AgarthaSounds.cue("item.sounding_line.reel"), SoundSource.PLAYERS, 0.8F, 1F);

        if (newPlace) QuestEvents.fire(player, QuestEvents.SOUNDING_TAKEN);
        if (depth < 0 || depth >= LOG_LAST_COLUMN) QuestEvents.fire(player, QuestEvents.SOUNDING_DEEP);
        if (depth < 0) QuestEvents.fire(player, QuestEvents.SOUNDING_BOTTOMLESS);

        maw.ifPresent(foundMaw -> echo(player, foundMaw, depth < 0));
        // Last, so a line that wears out on this sounding still logs it.
        stack.hurtAndBreak(1, player, player.getUsedItemHand());
    }

    /** A bell answers from below: from the Maw's side, later the farther it is. */
    private static void echo(ServerPlayer player, BlockPos maw, boolean underfoot) {
        Vec3 here = player.position();
        double dx = maw.getX() + 0.5 - here.x, dz = maw.getZ() + 0.5 - here.z;
        double distance = Math.max(1, Math.hypot(dx, dz));
        double near = 1.0 - Math.min(1.0, distance / REACH);
        Vec3 at;
        if (underfoot) {
            at = here.add(0, -6, 0);
        } else {
            at = here.add(dx / distance * 8, -4, dz / distance * 8);
        }
        int delay = underfoot ? 6 : 10 + (int) Math.round(70 * (1.0 - near));
        float volume = underfoot ? 1.0F : (float) (0.35 + 0.65 * near);
        synchronized (ECHOES) {
            ECHOES.add(new Echo(player, new int[] {delay}, at, volume, underfoot ? 0.5F : 0.6F));
        }
    }

    private static void tickEchoes(ServerTickEvent.Post event) {
        synchronized (ECHOES) {
            if (ECHOES.isEmpty()) return;
            for (Iterator<Echo> it = ECHOES.iterator(); it.hasNext(); ) {
                Echo echo = it.next();
                if (echo.player().isRemoved() || echo.player().hasDisconnected()) {
                    it.remove();
                    continue;
                }
                if (--echo.ticks()[0] > 0) continue;
                it.remove();
                var bell = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(AgarthaSounds.cue("item.sounding_line.echo"));
                echo.player().connection.send(new ClientboundSoundPacket(bell, SoundSource.AMBIENT,
                        echo.at().x, echo.at().y, echo.at().z, echo.volume(), echo.pitch(),
                        echo.player().getRandom().nextLong()));
            }
        }
    }

    // ---- The log on the line ----

    /** x, z, fathoms for each logged sounding, oldest first; fathoms -1 = no bottom. */
    public static int[] log(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return new int[0];
        return data.copyTag().getIntArray(LOG_KEY).orElse(new int[0]);
    }

    private static void record(ItemStack stack, int[] log, BlockPos pos, int depth) {
        int keep = Math.min(log.length / 3, LOG_SIZE - 1);
        int[] next = new int[keep * 3 + 3];
        System.arraycopy(log, log.length - keep * 3, next, 0, keep * 3);
        next[keep * 3] = pos.getX();
        next[keep * 3 + 1] = pos.getZ();
        next[keep * 3 + 2] = depth;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, (CompoundTag tag) -> tag.putIntArray(LOG_KEY, next));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.agartha.sounding_line.desc").withStyle(ChatFormatting.GRAY));
        int[] log = log(stack);
        if (log.length < 3) return;
        builder.accept(Component.translatable("item.agartha.sounding_line.log").withStyle(ChatFormatting.DARK_AQUA));
        for (int i = Math.max(0, log.length - 12); i + 2 < log.length; i += 3) {
            Component depth = log[i + 2] < 0
                    ? Component.translatable("item.agartha.sounding_line.no_bottom")
                    : Component.translatable("item.agartha.sounding_line.fathoms", log[i + 2]);
            builder.accept(Component.translatable("item.agartha.sounding_line.entry", log[i], log[i + 1], depth)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
