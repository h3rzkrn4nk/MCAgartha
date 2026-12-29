package dev.agartha.vril;

import dev.agartha.network.ShrineNamePayload;
import dev.agartha.network.ShrineTravelPayload;
import dev.agartha.registry.AgarthaSounds;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Fast travel: from any lit shrine to any other the player has woken themself, for Vril that grows
 * with the distance. The Gate spell is the way for company and cargo; this carries one traveller.
 * The list is a client screen (26.1 has vanilla dialogs for it) whose buttons run
 * {@code /agartha shrine_travel}, and everything is checked again when one is pressed.
 */
public final class ShrineTravel {
    private static final int MOST = 30;
    public static final int NAME_LENGTH = 32;
    static final float BASE_COST = 5, MOST_COST = 60, BLOCKS_PER_VRIL = 150;
    private static final String[] DIRECTIONS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};

    private ShrineTravel() {
    }

    static float cost(double distance) {
        return Math.min(MOST_COST, BASE_COST + (float) (distance / BLOCKS_PER_VRIL));
    }

    /** Opens the list of shrines for {@code player}, who stands at the lit one at {@code from}. */
    static void open(ServerPlayer player, BlockPos from) {
        List<BlockPos> goals = goals(player, from);
        if (goals.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.none"), true);
            return;
        }
        List<ShrineTravelPayload.Goal> shown = new ArrayList<>();
        for (BlockPos goal : goals) {
            double dx = goal.getX() - from.getX(), dz = goal.getZ() - from.getZ(), distance = Math.sqrt(from.distSqr(goal));
            int sector = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
            Component place = place(player.serverLevel(), goal);
            String name = Spells.data(player).shrineName(player.level().dimension().location(), goal.asLong());
            Component label = Component.translatable("screen.agartha.travel.goal", name.isEmpty() ? place : Component.literal(name), Math.round(distance),
                    Component.translatable("direction.agartha." + DIRECTIONS[sector]));
            Component price = Component.translatable("screen.agartha.travel.cost", Math.round(cost(distance)));
            // A name hides the biome, so the tooltip tells it.
            if (!name.isEmpty()) price = Component.empty().append(place).append("\n").append(price);
            shown.add(new ShrineTravelPayload.Goal(goal, label, price));
        }
        PacketDistributor.sendToPlayer(player, new ShrineTravelPayload(from, shown));
    }

    /** The biome is known from the terrain's plan, without loading the place. */
    private static Component place(ServerLevel level, BlockPos pos) {
        return level.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ())).unwrapKey()
                .map(key -> (Component) Component.translatable(key.location().toLanguageKey("biome")))
                .orElse(Component.translatable("screen.agartha.travel.somewhere"));
    }

    /** The other shrines in this dimension that {@code player} has woken, nearest first. */
    static List<BlockPos> goals(ServerPlayer player, BlockPos from) {
        String prefix = player.level().dimension().location() + "@";
        return Spells.data(player).kindledShrineKeys().stream().filter(key -> key.startsWith(prefix))
                .map(key -> BlockPos.of(Long.parseLong(key.substring(prefix.length())))).filter(pos -> !pos.equals(from))
                .sorted(Comparator.comparingDouble(from::distSqr)).limit(MOST).toList();
    }

    /** Opens the box to name the lit shrine at {@code pos} in. */
    static void openNaming(ServerPlayer player, BlockPos pos) {
        VrilData data = Spells.data(player);
        ResourceLocation dimension = player.level().dimension().location();
        if (!data.kindledShrineKeys().contains(dimension + "@" + pos.asLong())) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.name.not_yours"), true);
            return;
        }
        PacketDistributor.sendToPlayer(player, new ShrineNamePayload(pos, place(player.serverLevel(), pos), data.shrineName(dimension, pos.asLong())));
    }

    /**
     * The name as typed. The naming box wraps it in quotes and escapes quotes and backslashes
     * ({@link #quoted}); someone typing the command need not.
     */
    static String cleanName(String raw) {
        String text = raw.strip();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1).replaceAll("\\\\(.)", "$1");
        }
        text = StringUtil.filterText(text).strip();
        return text.length() > NAME_LENGTH ? text.substring(0, NAME_LENGTH).strip() : text;
    }

    /** How the naming box hands a name to the command, so that spaces and quotes survive. */
    public static String quoted(String name) {
        return "\"" + name.replaceAll("([\\\\\"])", "\\\\$1") + "\"";
    }

    static boolean name(ServerPlayer player, BlockPos pos, String raw) {
        if (!atLitShrine(player, pos)) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.away"), true);
            return false;
        }
        String name = cleanName(raw);
        if (!Spells.data(player).nameShrine(player.level().dimension().location(), pos.asLong(), name)) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.name.not_yours"), true);
            return false;
        }
        player.displayClientMessage(name.isEmpty() ? Component.translatable("message.agartha.travel.name.cleared")
                : Component.translatable("message.agartha.travel.name.set", name), true);
        return true;
    }

    private static boolean atLitShrine(ServerPlayer player, BlockPos pos) {
        return player.isAlive() && !player.isSpectator()
                && player.distanceToSqr(pos.getCenter()) <= VrilEvents.DIALOG_REACH * VrilEvents.DIALOG_REACH && lit(player.serverLevel(), pos);
    }

    private static boolean lit(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof WayshrineBlock && state.getValue(WayshrineBlock.LIT);
    }

    static boolean travel(ServerPlayer player, BlockPos from, BlockPos to) {
        ServerLevel level = player.serverLevel();
        if (!atLitShrine(player, from) || !goals(player, from).contains(to)) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.away"), true);
            return false;
        }
        // Only now is the far end loaded, to see whether it still burns.
        if (!lit(level, to)) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.dormant"), true);
            return false;
        }
        VrilData data = Spells.data(player);
        float cost = cost(Math.sqrt(from.distSqr(to)));
        if (!player.getAbilities().instabuild && !data.spend(cost)) {
            player.displayClientMessage(Component.translatable("message.agartha.travel.no_vril", Math.round(cost)), true);
            return false;
        }
        Spells.sync(player);
        VrilEvents.stopSeatedMeditation(player, from);
        Vec3 there = GlyphEffects.safeSpot(level, to.relative(net.minecraft.core.Direction.SOUTH, 2));
        level.playSound(null, from, AgarthaSounds.cue("block.wayshrine.travel"), SoundSource.PLAYERS, 0.8F, 1F);
        player.stopRiding();
        player.teleportTo(level, there.x, there.y, there.z, 180, 0);
        player.resetFallDistance();
        level.playSound(null, to, AgarthaSounds.cue("block.wayshrine.travel"), SoundSource.PLAYERS, 0.8F, 1F);
        return true;
    }

    /** {@code /agartha shrine_travel <from> <to>}: what the dialog's buttons run. Anyone may; it checks the shrines itself. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("shrine_travel").then(Commands.argument("from", LongArgumentType.longArg())
                .then(Commands.argument("to", LongArgumentType.longArg()).executes(context -> travel(context.getSource().getPlayerOrException(),
                        BlockPos.of(LongArgumentType.getLong(context, "from")), BlockPos.of(LongArgumentType.getLong(context, "to"))) ? 1 : 0)));
    }

    /** {@code /agartha shrine_name <pos> <name>}: what the naming box runs, with the same checks. */
    public static LiteralArgumentBuilder<CommandSourceStack> nameCommand() {
        return Commands.literal("shrine_name").then(Commands.argument("pos", LongArgumentType.longArg())
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(context -> name(context.getSource().getPlayerOrException(),
                        BlockPos.of(LongArgumentType.getLong(context, "pos")), StringArgumentType.getString(context, "name")) ? 1 : 0)));
    }
}
