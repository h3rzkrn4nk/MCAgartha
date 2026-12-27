package dev.agartha.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilEvents;
import dev.agartha.vril.VrilField;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import dev.agartha.world.Leylines;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /agartha vril ...}: inspect and set the executing player's Vril state for testing and
 * balance passes (game-master permission, inherited from {@code /agartha}).
 */
final class VrilCommands {
    private VrilCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("vril")
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("reset").executes(c -> reset(c.getSource())))
                .then(Commands.literal("fill").executes(c -> fill(c.getSource())))
                .then(Commands.literal("max")
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 1000000))
                                .executes(c -> max(c.getSource(), IntegerArgumentType.getInteger(c, "value")))))
                .then(Commands.literal("corruption")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, MAX_CORRUPTION_PERCENT))
                                .executes(c -> corruption(c.getSource(), IntegerArgumentType.getInteger(c, "percent")))))
                .then(Commands.literal("attunement")
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 1000))
                                .executes(c -> attunement(c.getSource(), IntegerArgumentType.getInteger(c, "value")))))
                .then(pathNodes(Commands.literal("awaken"), false))
                .then(pathNodes(Commands.literal("tier"), true))
                .then(pathAction(Commands.literal("quiet"), PathAction.QUIET))
                .then(pathAction(Commands.literal("reopen"), PathAction.REOPEN))
                .then(pathAction(Commands.literal("primary"), PathAction.PRIMARY))
                .then(Commands.literal("insight")
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 1000))
                                .executes(c -> insight(c.getSource(), IntegerArgumentType.getInteger(c, "value")))))
                .then(Commands.literal("mastery")
                        .then(Commands.literal("reset").executes(c -> unlearn(c.getSource())))
                        .then(Commands.argument("glyph", ResourceLocationArgument.id())
                                .then(Commands.argument("rank", IntegerArgumentType.integer(0, VrilBalance.MAX_MASTERY))
                                        .executes(c -> mastery(c.getSource(), ResourceLocationArgument.getId(c, "glyph"),
                                                IntegerArgumentType.getInteger(c, "rank"))))))
                .then(Commands.literal("level")
                        .then(Commands.argument("glyph", ResourceLocationArgument.id())
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, dev.agartha.vril.SpellLevels.MAX_LEVEL))
                                        .executes(c -> spellLevel(c.getSource(), ResourceLocationArgument.getId(c, "glyph"),
                                                IntegerArgumentType.getInteger(c, "level"))))))
                .then(Commands.literal("learn_all").executes(c -> learnAll(c.getSource())))
                .then(Commands.literal("node").executes(c -> nearestNode(c.getSource())))
                .then(Commands.literal("standing").then(Commands.literal("keepers")
                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100))
                                .executes(c -> standing(c.getSource(), dev.agartha.vril.Faction.KEEPERS,
                                        IntegerArgumentType.getInteger(c, "value"))))))
                .then(Commands.literal("standing").then(Commands.literal("hollowed")
                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100))
                                .executes(c -> standing(c.getSource(), dev.agartha.vril.Faction.HOLLOWED,
                                        IntegerArgumentType.getInteger(c, "value"))))))
                .then(Commands.literal("standing").then(Commands.literal("wayfarers")
                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100))
                                .executes(c -> standing(c.getSource(), dev.agartha.vril.Faction.WAYFARERS,
                                        IntegerArgumentType.getInteger(c, "value"))))))
                .then(Commands.literal("standing").then(Commands.literal("seekers")
                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100))
                                .executes(c -> standing(c.getSource(), dev.agartha.vril.Faction.SEEKERS,
                                        IntegerArgumentType.getInteger(c, "value"))))))
                .then(Commands.literal("rain")
                        .then(Commands.literal("start").executes(c -> rain(c.getSource(), dev.agartha.vril.VrilBalance.RAIN_RADIUS))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 256))
                                        .executes(c -> rain(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("stop").executes(c -> rainStop(c.getSource(), dev.agartha.vril.VrilBalance.RAIN_SPACING))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 4096))
                                        .executes(c -> rainStop(c.getSource(), IntegerArgumentType.getInteger(c, "radius"))))))
                .then(steed())
                .then(rite())
                .then(Commands.literal("unbound")
                        .then(Commands.literal("true").executes(c -> unbound(c.getSource(), true)))
                        .then(Commands.literal("false").executes(c -> unbound(c.getSource(), false))));
    }

    /** One sub-command per awakenable Path: {@code awaken <path>} or {@code tier <path> <tier>}. */
    private static LiteralArgumentBuilder<CommandSourceStack> pathNodes(LiteralArgumentBuilder<CommandSourceStack> node,
            boolean withTier) {
        for (VrilPath path : VrilPath.AWAKENABLE) {
            LiteralArgumentBuilder<CommandSourceStack> sub = Commands.literal(path.getSerializedName());
            if (withTier) {
                sub.then(Commands.argument("tier", IntegerArgumentType.integer(0, VrilBalance.MAX_TIER))
                        .executes(c -> tier(c.getSource(), path, IntegerArgumentType.getInteger(c, "tier"))));
            } else {
                sub.executes(c -> awaken(c.getSource(), path));
            }
            node.then(sub);
        }
        return node;
    }

    private enum PathAction { QUIET, REOPEN, PRIMARY }

    /** {@code quiet|reopen|primary <path>}: changes the Path limit's state directly, for free. */
    private static LiteralArgumentBuilder<CommandSourceStack> pathAction(LiteralArgumentBuilder<CommandSourceStack> node,
            PathAction action) {
        for (VrilPath path : VrilPath.AWAKENABLE) {
            node.then(Commands.literal(path.getSerializedName()).executes(c -> pathAction(c.getSource(), path, action)));
        }
        return node;
    }

    private static int pathAction(CommandSourceStack source, VrilPath path, PathAction action)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData data = Spells.data(player);
        boolean done = switch (action) {
            case QUIET -> {
                if (!data.active(path)) yield false;
                data.quiet(path);
                Spells.endLasting(player, path);
                yield true;
            }
            case REOPEN -> {
                if (!data.quieted(path)) yield false;
                if (!data.roomForPath()) {
                    VrilPath other = data.activePaths().stream().filter(p -> p != data.primary()).findFirst()
                            .orElse(data.primary());
                    data.quiet(other);
                    Spells.endLasting(player, other);
                }
                data.reopen(path);
                yield true;
            }
            case PRIMARY -> data.setPrimary(path);
        };
        Spells.sync(player);
        if (!done) {
            source.sendFailure(Component.translatable("commands.agartha.vril.path_action.failed",
                    action.name().toLowerCase(java.util.Locale.ROOT), path.getSerializedName()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.path_action",
                action.name().toLowerCase(java.util.Locale.ROOT), path.getSerializedName()), true);
        return 1;
    }

    private static int insight(CommandSourceStack source, int value) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setAvailableInsight(value);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.insight", value), true);
        return 1;
    }

    private static int mastery(CommandSourceStack source, ResourceLocation glyph, int rank) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setMastery(glyph, rank);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.mastery", glyph.toString(), rank), true);
        return 1;
    }

    private static int spellLevel(CommandSourceStack source, ResourceLocation glyph, int level) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setSpellLevel(glyph, level);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.level", glyph.toString(), level), true);
        return 1;
    }

    private static int unlearn(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).unlearnMastery();
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.mastery.reset"), true);
        return 1;
    }

    private static int info(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData d = Spells.data(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.info",
                VrilBalance.formatVril(d.vril()), VrilBalance.formatVril(d.maxVril()), d.availableAttunement(), d.widenings(),
                d.tier(VrilPath.KEEPER), d.tier(VrilPath.HOLLOW), d.tier(VrilPath.WAYFARER),
                Math.round(d.corruption() * 100F) + "%", d.stage(),
                d.glyphs().size(), d.visitedNodeCount(), d.kindlings(), d.kindledShrineCount(),
                d.prepared(dev.agartha.item.VrilFocusItem.slotKind(player)).isEmpty()
                        ? Component.literal("-")
                        : Spells.spellName(d.prepared(dev.agartha.item.VrilFocusItem.slotKind(player)))), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).reset();
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.reset"), true);
        return 1;
    }

    private static int standing(CommandSourceStack source, dev.agartha.vril.Faction faction, int value)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        dev.agartha.vril.Standing.set(player, faction, value);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.standing",
                Component.translatable("faction.agartha." + faction.getSerializedName()), value,
                Component.translatable(VrilBalance.standingLevel(value).key())), true);
        return 1;
    }

    private static int rain(CommandSourceStack source, int radius) {
        dev.agartha.vril.VrilRain.start(source.getLevel(), net.minecraft.core.BlockPos.containing(source.getPosition()),
                VrilBalance.RAIN_TICKS, radius);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.rain.start", radius), true);
        return 1;
    }

    private static int rainStop(CommandSourceStack source, int radius) {
        int n = dev.agartha.vril.VrilRain.stop(source.getLevel(), net.minecraft.core.BlockPos.containing(source.getPosition()), radius);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.rain.stop", n), true);
        return n;
    }

    private static final String[] STEED_FORMS = {"stag", "tiger", "serpent"};

    /** {@code rite learn <ritual|all>}, {@code rite forget} (back to the starters), {@code rite list}. */
    private static LiteralArgumentBuilder<CommandSourceStack> rite() {
        return Commands.literal("rite")
                .then(Commands.literal("learn")
                        .then(Commands.literal("all").executes(c -> riteLearnAll(c.getSource())))
                        .then(Commands.argument("ritual", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(
                                        c.getSource().registryAccess().lookupOrThrow(dev.agartha.vril.VrilRegistries.RITUAL)
                                                .listElementIds().map(net.minecraft.resources.ResourceKey::location), b))
                                .executes(c -> riteLearn(c.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "ritual")))))
                .then(Commands.literal("forget").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    dev.agartha.vril.RitualKnowledge.forgetAll(player);
                    c.getSource().sendSuccess(() -> Component.literal("Forgot every rite but the starters."), false);
                    return 1;
                }))
                .then(Commands.literal("list").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    var known = dev.agartha.vril.RitualKnowledge.known(player);
                    c.getSource().sendSuccess(() -> Component.literal("Known rites (" + known.size() + "): " + known), false);
                    return known.size();
                }));
    }

    private static int riteLearn(CommandSourceStack source, net.minecraft.resources.ResourceLocation ritual) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (source.registryAccess().lookupOrThrow(dev.agartha.vril.VrilRegistries.RITUAL)
                .get(net.minecraft.resources.ResourceKey.create(dev.agartha.vril.VrilRegistries.RITUAL, ritual)).isEmpty()) {
            source.sendFailure(Component.literal("No such ritual: " + ritual));
            return 0;
        }
        boolean learned = dev.agartha.vril.RitualKnowledge.learn(player, ritual);
        if (!learned) source.sendSuccess(() -> Component.literal("Already known: " + ritual), false);
        return learned ? 1 : 0;
    }

    private static int riteLearnAll(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int[] count = {0};
        source.registryAccess().lookupOrThrow(dev.agartha.vril.VrilRegistries.RITUAL).listElementIds()
                .forEach(key -> { if (dev.agartha.vril.RitualKnowledge.learn(player, key.location())) count[0]++; });
        source.sendSuccess(() -> Component.literal("Learned " + count[0] + " rites."), false);
        return count[0];
    }

    /** {@code steed <stag|tiger|serpent>} binds that form (re-calling an out steed in it); {@code summon}, {@code dismiss}. */
    private static LiteralArgumentBuilder<CommandSourceStack> steed() {
        var node = Commands.literal("steed")
                .then(Commands.literal("summon").executes(c -> steedSummon(c.getSource())))
                .then(Commands.literal("dismiss").executes(c -> steedDismiss(c.getSource())));
        for (int form = 0; form < STEED_FORMS.length; form++) {
            int chosen = form;
            node.then(Commands.literal(STEED_FORMS[form]).executes(c -> steedForm(c.getSource(), chosen)));
        }
        return node;
    }

    private static int steedForm(CommandSourceStack source, int form) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setSteedForm(form);
        Spells.sync(player);
        // A steed already out takes the new form at once.
        boolean out = dev.agartha.entity.VrilSteed.dismissAll(player.serverLevel(), player) > 0;
        if (out) dev.agartha.entity.VrilSteed.summon(player.serverLevel(), player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.steed.form",
                Component.translatable("steed.agartha.form." + form)), true);
        return 1;
    }

    private static int steedSummon(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        dev.agartha.entity.VrilSteed.summon(player.serverLevel(), player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.steed.summon",
                Component.translatable("steed.agartha.form." + Spells.data(player).steedForm())), true);
        return 1;
    }

    private static int steedDismiss(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int n = dev.agartha.entity.VrilSteed.dismissAll(player.serverLevel(), player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.steed.dismiss", n), true);
        return n;
    }

    private static int unbound(CommandSourceStack source, boolean value) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setUnbound(value);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.unbound." + value), true);
        return 1;
    }

    private static int fill(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData d = Spells.data(player);
        d.setVril(d.maxVril());
        d.clearCooldowns();
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.fill"), true);
        return 1;
    }

    /** Highest corruption the command sets, in percent (100: the next tick starts the burn-out). */
    private static final int MAX_CORRUPTION_PERCENT = (int) Math.floor(VrilBalance.CORRUPTION_CAP * 100F);

    private static int corruption(CommandSourceStack source, int percent) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData data = Spells.data(player);
        data.setCorruption(percent / 100F);
        // Apply the stage's effect now rather than at the next once-a-second upkeep.
        VrilEvents.updateCorruptionEffect(player, data);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.corruption", percent), true);
        return 1;
    }

    private static int max(CommandSourceStack source, int value) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData data = Spells.data(player);
        int[] state=VrilBalance.maxVrilDebugState(value);
        // An exact debug maximum: the Seeker's discovery Vril is cleared too.
        data.addDiscoveryVril(-data.discoveryVril());
        if(state[0]>0 || state[1]>0) {
            int attunement=state[0];
            int widenings=state[1];
            data.setAttunement(attunement);
            data.setWidenings(widenings);
        } else {
            data.setAttunement(0);
            data.setWidenings(0);
        }
        data.setVril(value);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.max", value), true);
        return 1;
    }

    private static int attunement(CommandSourceStack source, int value) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setAvailableAttunement(value);
        Spells.grantUnlocked(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.attunement", value), true);
        return 1;
    }

    private static int awaken(CommandSourceStack source, VrilPath path) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.awaken(player, path);
        Spells.sync(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.awaken", path.getSerializedName()), true);
        return 1;
    }

    /** Sets a Path's tier directly (0 puts it back to sleep), without paying for it. */
    private static int tier(CommandSourceStack source, VrilPath path, int tier) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Spells.data(player).setTier(path, tier);
        Spells.grantUnlocked(player);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.tier", path.getSerializedName(), tier), true);
        return 1;
    }

    /** Where the nearest leyline node (stone ring, Vril well and Wayshrine) is, for playtesting. */
    private static int nearestNode(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(VrilField.AGARTHA)) {
            source.sendFailure(Component.translatable("commands.agartha.vril.node.not_agartha"));
            return 0;
        }
        Leylines lines = Leylines.forSeed(level.getSeed());
        int cx = Math.floorDiv(player.getBlockX(), Leylines.CELL), cz = Math.floorDiv(player.getBlockZ(), Leylines.CELL);
        Leylines.Node best = null;
        double bestDistance = Double.MAX_VALUE;
        // Every grid cell holds one node, so the nearest lies in this cell or one beside it.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Leylines.Node n = lines.node(cx + dx, cz + dz);
                double d = Math.hypot(player.getX() - n.x(), player.getZ() - n.z());
                if (d < bestDistance) {
                    bestDistance = d;
                    best = n;
                }
            }
        }
        int x = (int) Math.floor(best.x()), z = (int) Math.floor(best.z()), distance = (int) Math.round(bestDistance);
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.node", x, z, distance), false);
        return 1;
    }

    private static int learnAll(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        VrilData d = Spells.data(player);
        int count = 0;
        for (Holder.Reference<Glyph> holder : player.serverLevel().registryAccess()
                .registryOrThrow(VrilRegistries.GLYPH).holders().toList()) {
            if (d.learn(holder.key().location())) count++;
        }
        Spells.sync(player);
        int learned = count;
        source.sendSuccess(() -> Component.translatable("commands.agartha.vril.learn_all", learned), true);
        return learned;
    }
}
