package dev.agartha.vril;

import dev.agartha.network.WayshrineActionPayload;
import dev.agartha.network.WayshrineStatusPayload;
import dev.agartha.registry.AgarthaMagic;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the Wayshrine dialog: what the client shows ({@link WayshrineStatusPayload})
 * and what it may ask ({@link WayshrineActionPayload}). The client never decides anything; it
 * polls while the dialog is open, and the server re-checks the shrine and the player's reach.
 */
public final class Wayshrines {
    private Wayshrines() {
    }

    /** Sends the shrine's state to {@code player}; {@code open} asks the client to open the dialog. */
    public static void sendStatus(ServerPlayer player, BlockPos pos, boolean open) {
        PacketDistributor.sendToPlayer(player, status(player, pos, open));
    }

    public static void handle(ServerPlayer player, WayshrineActionPayload action) {
        BlockPos pos = action.pos();
        if (action.action() == WayshrineActionPayload.STOP) {
            VrilEvents.stopSeatedMeditation(player, pos);
            return;
        }
        if (!inReach(player, pos)) {
            sendStatus(player, pos, false);
            return;
        }
        BlockState state = player.serverLevel().getBlockState(pos);
        boolean lit = state.getValue(WayshrineBlock.LIT);
        ShrineType type = ((WayshrineBlock) state.getBlock()).shrineType();
        VrilData data = Spells.data(player);
        VrilPath path = pathOf(action.path());
        VrilPath quiet = pathOf(action.quiet());
        boolean creative = player.getAbilities().instabuild;
        switch (action.action()) {
            case WayshrineActionPayload.MEDITATE -> { if (lit) VrilEvents.startMeditation(player, pos, true); }
            case WayshrineActionPayload.REST_HERE -> {
                if (lit && type == ShrineType.WAYSTONE) ShrineRest.restHere(player, pos);
            }
            case WayshrineActionPayload.TRAVEL -> {
                if (lit) ShrineTravel.open(player, pos);
                return;
            }
            case WayshrineActionPayload.NAME -> {
                if (lit) ShrineTravel.openNaming(player, pos);
                return;
            }
            case WayshrineActionPayload.AWAKEN -> {
                if (lit && path != VrilPath.NONE) {
                    boolean debug = WayshrineBlock.unlimited(state);
                    if (!awakens(type, path, data, debug) && !creative) {
                        player.displayClientMessage(Component.translatable("message.agartha.shrine.wrong_path",
                                Component.translatable(ShrineType.of(path).key())), true);
                    } else Spells.awaken(player, path, quiet, debug);
                }
            }
            case WayshrineActionPayload.REOPEN -> {
                if (lit && Spells.reopen(player, path, quiet)) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.path_spent"));
                }
            }
            case WayshrineActionPayload.PRIMARY -> {
                if (lit && Spells.makePrimary(player, path)) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.path_spent"));
                }
            }
            case WayshrineActionPayload.MASTERY -> {
                if (lit) {
                    String refusal = creative ? null : masteryRefusal(player, type, action.glyph());
                    if (refusal != null) player.displayClientMessage(Component.translatable(refusal), true);
                    else Spells.buyMastery(player, action.glyph(), action.path());
                }
            }
            case WayshrineActionPayload.SPELL_LEVEL -> {
                if (lit) SpellLevels.buy(player, action.glyph());
            }
            case WayshrineActionPayload.LEVEL_UP -> {
                if (lit) {
                    String refusal = creative ? null : tierRefusal(type, path, data);
                    if (refusal != null) {
                        player.displayClientMessage(Component.translatable(refusal, Component.translatable(ShrineType.of(path).key())), true);
                    } else if (Spells.levelUp(player, path)) {
                        VrilEvents.stopSeatedMeditation(player, pos);
                        if (path == VrilPath.HOLLOW && data.tier(VrilPath.HOLLOW) == 2) {
                            Standing.change(player, Faction.HOLLOWED, VrilBalance.STANDING_HOLLOW_TIER_TWO);
                            Standing.change(player, Faction.KEEPERS, VrilBalance.STANDING_HOLLOW_TIER_TWO_KEEPERS);
                            Spells.sync(player);
                        }
                        if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.tier_spent"));
                    }
                }
            }
            case WayshrineActionPayload.LEARN -> {
                if (lit) {
                    if (type == ShrineType.WAYSHRINE && data.stage() >= 3 && !creative) {
                        player.displayClientMessage(Component.translatable("message.agartha.shrine.keepers_distrust"), true);
                    } else learn(player, pos, state, type);
                }
            }
            case WayshrineActionPayload.WIDEN -> {
                if (lit) Spells.widen(player);
            }
            case WayshrineActionPayload.EXTINGUISH -> {
                if (lit) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.extinguished"));
                }
            }
            default -> { }
        }
        sendStatus(player, pos, false);
    }

    /** Whether a shrine of {@code type} awakens {@code path} for this player: its own Path; the
     *  Wayshrine also any Path for one who has none yet (so the first hour works for every Path);
     *  the creative-only Debug Wayshrine ({@code debug}) every Path. */
    public static boolean awakens(ShrineType type, VrilPath path, VrilData data, boolean debug) {
        if (debug || dev.agartha.config.AgarthaConfig.wayshrineTeachesAll() || type.path() == path) return true;
        return type == ShrineType.WAYSHRINE && VrilPath.AWAKENABLE.stream().noneMatch(data::awakened);
    }

    /** Why a Path's tier can't be bought at a shrine of {@code type}, as a message key, or null. */
    public static @javax.annotation.Nullable String tierRefusal(ShrineType type, VrilPath path, VrilData data) {
        if (type == ShrineType.WAYSHRINE && data.stage() >= 3) return "message.agartha.shrine.keepers_distrust";
        if (dev.agartha.config.AgarthaConfig.wayshrineTeachesAll() || type.path() == path) return null;
        return "message.agartha.shrine.tier_elsewhere";
    }

    /** Why a mastery rank for {@code glyph} can't be bought here: only the shrine's own Path's
     *  glyphs and Pathless ones. */
    private static @javax.annotation.Nullable String masteryRefusal(ServerPlayer player, ShrineType type, ResourceLocation glyph) {
        if (dev.agartha.config.AgarthaConfig.wayshrineTeachesAll()) return null;
        Glyph g = player.serverLevel().registryAccess().registryOrThrow(VrilRegistries.GLYPH).get(glyph);
        if (g == null || g.path() == VrilPath.NONE || g.path() == type.path()) return null;
        return "message.agartha.shrine.mastery_elsewhere";
    }

    private static VrilPath pathOf(int ordinal) {
        return ordinal > 0 && ordinal < VrilPath.values().length ? VrilPath.values()[ordinal] : VrilPath.NONE;
    }

    /** Teaches a random glyph, then the shrine sleeps until it is kindled again. */
    private static void learn(ServerPlayer player, BlockPos pos, BlockState state, ShrineType type) {
        // The Debug Wayshrine teaches any glyph not yet known, whatever its usual source.
        if (Spells.learnAtShrine(player, type, WayshrineBlock.unlimited(state)) == null) return; // it said why
        if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.spent"));
    }

    /** Puts a lit shrine back to dormant, with smoke and a fading tone. A shrine with no Kindlings
     *  left becomes an Exhausted Wayshrine instead; returns whether it did (the caller's own
     *  "needs a new offering" message would then be wrong). */
    static boolean sleep(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.serverLevel();
        // The creative-only Debug Wayshrine never goes out.
        if (WayshrineBlock.unlimited(state)) {
            player.displayClientMessage(Component.translatable("message.agartha.wayshrine.debug_stays_lit"), true);
            return true;
        }
        if (exhaust(level, pos, state)) {
            player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.exhausted_now"));
            return true;
        }
        if (state.getBlock() instanceof StarLensBlock) state = StarLensBlock.rollTarget(state, level.getRandom());
        level.setBlock(pos, state.setValue(WayshrineBlock.LIT, false), 3);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.9F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                16, 0.3, 0.2, 0.3, 0.01);
        return false;
    }

    /** Turns the Wayshrine at {@code pos} into an Exhausted Wayshrine if it has no Kindlings left;
     *  returns whether it did. The bowl on top, if any, stays. */
    public static boolean exhaust(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof WayshrineBlock) || state.getValue(WayshrineBlock.LIMIT) == 0
                || WayshrineBlock.kindlingsLeft(state) > 0) {
            return false;
        }
        level.setBlock(pos, AgarthaMagic.usedUp(((WayshrineBlock) state.getBlock()).shrineType()).defaultBlockState(), 3);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.5F);
        level.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
        double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 30, 0.35, 0.3, 0.35, 0.02);
        level.sendParticles(ParticleTypes.ASH, x, y - 0.5, z, 40, 0.5, 0.6, 0.5, 0.0);
        return true;
    }

    private static boolean inReach(ServerPlayer player, BlockPos pos) {
        return player.isAlive() && !player.isSpectator()
                && player.serverLevel().getBlockState(pos).getBlock() instanceof WayshrineBlock
                && player.distanceToSqr(pos.getCenter()) <= VrilEvents.DIALOG_REACH * VrilEvents.DIALOG_REACH;
    }

    private static WayshrineStatusPayload status(ServerPlayer player, BlockPos pos, boolean open) {
        if (!inReach(player, pos)) return WayshrineStatusPayload.gone(pos);
        ServerLevel level = player.serverLevel();
        BlockState shrineState = StarLensBlock.ensureTarget(level, pos);
        ShrineType type = ((WayshrineBlock) shrineState.getBlock()).shrineType();
        VrilData data = Spells.data(player);
        // At Hostile standing the faction's shrine opens no dialog.
        if (Standing.shunned(data, type) && !player.getAbilities().instabuild) {
            if (open) player.displayClientMessage(Component.translatable("message.agartha.shrine.shunned"), true);
            return WayshrineStatusPayload.gone(pos);
        }
        boolean lit = shrineState.getValue(WayshrineBlock.LIT);
        int kindlingsLeft = WayshrineBlock.unlimited(shrineState) ? WayshrineStatusPayload.UNLIMITED
                : shrineState.getValue(WayshrineBlock.LIMIT) == 0 ? -1 : WayshrineBlock.kindlingsLeft(shrineState);
        dev.agartha.boss.DreamProgress dream = dev.agartha.boss.DreamEncounterManager.progress(player);
        int gates = dream.guardianTierUnlocked() ? 1 : 0;
        for (VrilPath path : VrilPath.AWAKENABLE) {
            if (dream.factionTierUnlocked(path.getSerializedName())) gates |= 1 << (1 + path.ordinal());
        }
        long now = level.getGameTime();
        int cooldown = (int) Math.max(0L, data.meditationReadyAt() - now);
        boolean meditatingHere = data.meditating() && data.meditationShrine() == pos.asLong();
        int meditationTicks = meditatingHere ? data.meditationTicks() : -1;
        int standing = data.standing(type.faction());
        if (lit) {
            return new WayshrineStatusPayload(pos, open, true, true, false, false, false, 0F, 0, 0, 0, 0, 0F,
                    List.of(), false, false, cooldown, meditationTicks, kindlingsLeft, gates, 0,
                    type.ordinal(), standing, List.of());
        }

        Ritual.Focus focus = Ritual.Focus.waking(type);
        Optional<Ritual> waking = level.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders()
                .sorted(java.util.Comparator.comparing(h -> h.key().location().toString()))
                .map(Holder.Reference::value)
                .filter(r -> r.result() == Ritual.Result.KINDLE_WAYSHRINE && r.extra().focus() == focus).findFirst();
        Ritual r = waking.orElse(null);
        BlockPos bowlPos = pos.above();
        OfferingBowlBlockEntity bowl = level.getBlockEntity(bowlPos) instanceof OfferingBowlBlockEntity b ? b : null;
        // Any waking ritual of this shrine the bowl's offering answers (the Feeding has two).
        if (bowl != null) {
            Optional<Ritual> offered = level.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders()
                    .map(Holder.Reference::value)
                    .filter(x -> x.result() == Ritual.Result.KINDLE_WAYSHRINE && x.extra().focus() == focus
                            && x.offeringMatches(bowl.stacks())).findFirst();
            if (offered.isPresent()) r = offered.get();
        }
        boolean offeringOk = bowl != null && r != null && r.offeringMatches(bowl.stacks());
        OfferingBowlBlockEntity.Circle circle = OfferingBowlBlockEntity.circle(level, bowlPos);
        List<ResourceLocation> offeringItems = r == null || r.offering().isEmpty() ? List.of()
                : java.util.Arrays.stream(r.offering().get().getItems()).map(net.minecraft.world.item.ItemStack::getItem).map(BuiltInRegistries.ITEM::getKey).limit(8).toList();
        if (r != null && bowl == null) {
            // The other waking rituals of this shrine offer other things: list them too (Echo Shard).
            List<ResourceLocation> more = new java.util.ArrayList<>(offeringItems);
            level.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders().map(Holder.Reference::value)
                    .filter(x -> x.result() == Ritual.Result.KINDLE_WAYSHRINE && x.extra().focus() == focus)
                    .flatMap(x -> x.offering().stream()).flatMap(o -> java.util.Arrays.stream(o.getItems()).map(net.minecraft.world.item.ItemStack::getItem))
                    .map(BuiltInRegistries.ITEM::getKey).filter(id -> !more.contains(id)).forEach(more::add);
            offeringItems = more.stream().limit(8).toList();
        }
        boolean needsField = r != null && r.minLeyline() > 0F;
        boolean fieldOk = !needsField || VrilField.strength(level, bowlPos) >= r.minLeyline();
        float cost = r == null ? 0F : bowl != null ? bowl.vrilCost(level, r, data) : r.vrilCost();
        return new WayshrineStatusPayload(pos, open, true, false, r != null, bowl != null, offeringOk,
                bowl != null && bowl.running() ? Math.max(0.001F, bowl.progress(level)) : 0F,
                circle.candles(), r == null ? 0 : r.candles(),
                circle.crystals(), r == null ? 0 : r.crystals(),
                cost, offeringItems, needsField, fieldOk, cooldown, meditationTicks, kindlingsLeft,
                gates, bowl == null ? 0 : bowl.stacks().stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum(),
                type.ordinal(), standing, r == null ? List.of() : rows(level, pos, shrineState, r, circle, data, bowl != null));
    }

    /** The waking ritual's checklist rows beyond the Kindling's own (the screen draws those). */
    private static List<WayshrineStatusPayload.Row> rows(ServerLevel level, BlockPos shrine, BlockState state, Ritual r,
            OfferingBowlBlockEntity.Circle circle, VrilData data, boolean bowl) {
        List<WayshrineStatusPayload.Row> rows = new java.util.ArrayList<>();
        Ritual.Extra x = r.extra();
        BlockPos bowlPos = shrine.above();
        if (x.candlesUnlit() > 0) {
            rows.add(row(Component.translatable("screen.agartha.wayshrine.check.unlit_candles",
                    circle.unlitCandles(), x.candlesUnlit()), circle.unlitCandles() >= x.candlesUnlit() && circle.candles() == 0));
        }
        if (x.lanterns() > 0) {
            rows.add(row(Component.translatable("screen.agartha.wayshrine.check.lanterns", circle.lanterns(), x.lanterns()),
                    circle.lanterns() >= x.lanterns()));
        }
        for (Ritual.BlockPart part : x.extraBlocks()) {
            int have = 0;
            for (BlockPos p : BlockPos.betweenClosed(bowlPos.offset(-Ritual.RADIUS, -2, -Ritual.RADIUS),
                    bowlPos.offset(Ritual.RADIUS, 3, Ritual.RADIUS))) {
                if (level.getBlockState(p).is(part.block())) have++;
            }
            Component name = part.block().stream().findFirst().map(h -> h.value().getName()).orElse(Component.literal("?"));
            rows.add(row(Component.translatable("screen.agartha.wayshrine.check.blocks", name, have, part.count()),
                    have >= part.count()));
        }
        if (x.minCorruptionField() > 0F) {
            float field = Math.max(VrilField.corruptionField(level, bowlPos),
                    circle.roots() >= 2 ? VrilBalance.FEEDING_MIN_CORRUPTION_FIELD : 0F);
            rows.add(row(Component.translatable("screen.agartha.wayshrine.check.corruption_field"),
                    field >= x.minCorruptionField()));
        }
        if (x.healthCost() > 0F) {
            rows.add(new WayshrineStatusPayload.Row(Component.translatable("screen.agartha.wayshrine.check.blood",
                    Math.round(x.healthCost())), 0));
        }
        if (x.travel() > 0F) {
            boolean ok = !data.waymarked() || data.travelled() >= x.travel();
            rows.add(row(data.waymarked()
                    ? Component.translatable("screen.agartha.wayshrine.check.travel",
                            Math.round(data.travelled()), Math.round(x.travel()))
                    : Component.translatable("screen.agartha.wayshrine.check.travel_first"), ok));
        }
        if (x.openSky()) {
            rows.add(row(Component.translatable("screen.agartha.wayshrine.check.sky"), level.canSeeSky(bowlPos.above())));
        }
        if (x.aligned() && state.getBlock() instanceof StarLensBlock) {
            rows.add(row(StarLensBlock.hint(state, shrine), StarLensBlock.aligned(state, shrine)));
        }
        return rows;
    }

    private static WayshrineStatusPayload.Row row(Component label, boolean ok) {
        return new WayshrineStatusPayload.Row(label, ok ? 1 : 2);
    }
}
