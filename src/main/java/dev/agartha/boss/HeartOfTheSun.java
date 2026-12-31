package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.network.HeartSitePayload;
import dev.agartha.quest.Endings;
import dev.agartha.quest.SunStages;
import dev.agartha.world.structure.TileTemplatePiece;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The finale in the Heart of the Sun. Once the Sun stands at Black Noon (all three wardens fallen, {@link
 * SunStages}), stepping into the Sun Chamber wakes the Black Sun's Avatar ({@link AvatarFight}); anyone in
 * the chamber joins. When it falls, the lens takes a victory mark and the three antechamber pillars (Song,
 * Light, Silence) wake: using one chooses the world's ending (Mend, Wake or Release, {@link Endings}).
 */
public final class HeartOfTheSun {
    static final ResourceKey<Structure> HEART = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "heart_of_the_sun"));
    static final ResourceLocation TILES = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "heart_of_the_sun");
    /** Player data: set once the player has helped defeat the Avatar. */
    static final String VICTORY = "agartha_avatar_victory";
    /** The story event fired for each player present when the Avatar falls. */
    public static final String VICTORY_EVENT = "avatar_victory";
    private static final Map<HeartSite, AvatarFight> ACTIVE = new HashMap<>();
    private static final Map<HeartSite, Long> RESTORED = new HashMap<>();

    private HeartOfTheSun() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HeartOfTheSun::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(HeartOfTheSun::onChunkSent);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (ACTIVE.isEmpty()) return;
            ACTIVE.entrySet().removeIf(entry -> {
                if (entry.getKey().level().getServer() != event.getServer()) return false;
                return finishIfDone(entry.getValue(), entry.getValue().tick());
            });
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickBlock.class, HeartOfTheSun::onUse);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && !player.isCreative()
                    && fightAt(player.serverLevel(), event.getPos()) != null) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            ACTIVE.entrySet().removeIf(entry -> {
                if (entry.getKey().level().getServer() != event.getServer()) return false;
                entry.getValue().end(false);
                return true;
            });
            RESTORED.clear();
        });
    }

    /** Tells the client where a Heart stands, with any of its chunks, so that it keeps the air there clear. */
    private static void onChunkSent(ChunkWatchEvent.Sent event) {
        var heart = event.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).get(HEART);
        if (heart == null) return;
        StructureStart start = event.getChunk().getAllStarts().get(heart);
        if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof TileTemplatePiece tile)) return;
        BlockPos origin = tile.siteOrigin();
        if (origin == null || !event.getPlayer().connection.hasChannel(HeartSitePayload.TYPE)) return;
        PacketDistributor.sendToPlayer(event.getPlayer(),
                new HeartSitePayload(origin.getX() + (int) Math.ceil(HeartSite.C), origin.getZ() + (int) Math.ceil(HeartSite.C)));
    }

    /** The Heart of the Sun standing at this block, if any. */
    public static Optional<HeartSite> siteAt(ServerLevel level, BlockPos pos) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var heart = registry.get(HEART);
        if (heart == null) return Optional.empty();
        for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(pos), s -> s == heart)) {
            if (start.getPieces().isEmpty() || !(start.getPieces().getFirst() instanceof TileTemplatePiece tile)
                    || !tile.ofSite(TILES)) continue;
            BlockPos origin = tile.siteOrigin();
            if (origin != null) return Optional.of(new HeartSite(level, origin));
        }
        return Optional.empty();
    }

    private static AvatarFight fightAt(ServerLevel level, BlockPos pos) {
        for (AvatarFight fight : ACTIVE.values())
            if (fight.site().level() == level && fight.site().inChamber(pos)) return fight;
        return null;
    }

    private static AvatarFight fightFor(ServerPlayer player) {
        for (AvatarFight fight : ACTIVE.values())
            if (fight.site().level() == player.level() && fight.site().inChamber(player)) return fight;
        return null;
    }

    /** Whether the player helped defeat the Avatar (kept for the dormant quest code). */
    public static boolean passed(ServerPlayer player, AvatarFight.Ending route) {
        return player.getPersistentData().getBoolean(VICTORY);
    }

    /** The campaign's vigil is gone: an ending is chosen at a pillar instead. */
    public static boolean canConfirm(ServerPlayer player, AvatarFight.Ending route) {
        return false;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.tickCount % 10 != 0) return;
        ServerLevel level = player.serverLevel();
        if (fightFor(player) != null) return;
        Optional<HeartSite> found = siteAt(level, player.blockPosition());
        if (found.isEmpty()) return;
        HeartSite site = found.get();
        if (ACTIVE.containsKey(site) || !site.inChamber(player)) return;
        // Put back anything a fight lost to a crash left behind, once per visit.
        long now = level.getGameTime();
        if (now - RESTORED.getOrDefault(site, Long.MIN_VALUE / 2) > 1200) {
            AvatarFight.restore(site);
            RESTORED.put(site, now);
        }
        if (!Endings.sun(level.getServer()).isEmpty()) return;
        boolean tell = player.tickCount % 200 == 0;
        if (AvatarFight.defeated(site)) {
            if (tell) player.displayClientMessage(Component.translatable("message.agartha.avatar.choose"), true);
            return;
        }
        int stage = SunStages.stage(level.getServer());
        if (stage < SunStages.BLACK_NOON) {
            if (tell) player.displayClientMessage(Component.translatable("message.agartha.avatar.sleeping", stage, SunStages.BLACK_NOON), true);
            return;
        }
        // The Sun-Song: someone in the chamber must carry all four verses.
        if (level.players().stream().filter(site::inChamber).noneMatch(BossRewards::hasAllVerses)) {
            if (tell) player.displayClientMessage(Component.translatable("message.agartha.avatar.verses",
                    BossRewards.verseCount(player), BossRewards.verses().size()), true);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // No hostile mobs, so no fight: the Avatar gives way and the ending can still be chosen.
            yieldAvatar(site);
            return;
        }
        begin(site);
    }

    static AvatarFight begin(HeartSite site) {
        AvatarFight.restore(site);
        AvatarFight fight = new AvatarFight(site);
        if (!fight.start()) return null;
        ACTIVE.put(site, fight);
        Agartha.LOGGER.info("Black Sun's Avatar woke at {}", site.origin());
        return fight;
    }

    private static void yieldAvatar(HeartSite site) {
        for (int[] c : HeartSite.LENS_MARK)
            site.level().setBlock(site.at(c, HeartSite.W + 2), AvatarFight.VICTORY_MARK.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        for (ServerPlayer p : site.level().players())
            if (site.inChamber(p)) {
                p.sendSystemMessage(Component.translatable("message.agartha.avatar.yielded"));
                p.getPersistentData().putBoolean(VICTORY, true);
                BossRewards.grant(p, BossRewards.Boss.AVATAR);
            }
    }

    private static boolean finishIfDone(AvatarFight fight, String result) {
        if (result.isEmpty()) return false;
        boolean victory = result.equals("success");
        var players = fight.victors();
        fight.end(victory);
        Agartha.LOGGER.info("Black Sun's Avatar at {} ended: {}", fight.site().origin(), result);
        if (victory) {
            for (ServerPlayer p : players) {
                p.getPersistentData().putBoolean(VICTORY, true);
                dev.agartha.quest.QuestEvents.fire(p, VICTORY_EVENT);
                dev.agartha.quest.QuestEvents.fire(p, "history_never_ends");
                p.sendSystemMessage(Component.translatable("message.agartha.avatar.won"));
                BossRewards.grant(p, BossRewards.Boss.AVATAR);
            }
        } else {
            for (ServerPlayer p : fight.site().level().players())
                if (fight.site().radius(p.getX(), p.getZ()) < 60)
                    p.sendSystemMessage(Component.translatable("message.agartha.avatar.reset"));
        }
        return true;
    }

    /** Right-click a pillar: once the Avatar has fallen, it chooses the world's ending. */
    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND || !pillarBlock(player.level().getBlockState(event.getPos()))) return;
        ServerLevel level = player.serverLevel();
        Optional<HeartSite> site = siteAt(level, event.getPos());
        if (site.isEmpty()) return;
        int pillar = site.get().pillar(event.getPos());
        if (pillar < 0) return;
        AvatarFight.Ending ending = AvatarFight.Ending.values()[pillar];
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
        String chosen = Endings.sun(level.getServer());
        if (!chosen.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.agartha.avatar.answered",
                    Component.translatable("ending.agartha." + chosen)));
            return;
        }
        if (!AvatarFight.defeated(site.get()) || ACTIVE.containsKey(site.get())) {
            player.sendSystemMessage(Component.translatable("message.agartha.avatar.pillar_cold." + ending.id));
            return;
        }
        choose(player, site.get(), ending);
    }

    /** Seals the world's ending at this site. */
    static void choose(ServerPlayer player, HeartSite site, AvatarFight.Ending ending) {
        AvatarFight.markEnding(site, ending);
        Endings.confirm(player, ending.id);
        player.level().playSound(null, player.blockPosition(), switch (ending) {
            case MEND -> AgarthaSounds.cue("block.heart_of_the_sun.mend");
            case WAKE -> AgarthaSounds.cue("block.heart_of_the_sun.wake");
            case RELEASE -> AgarthaSounds.cue("block.heart_of_the_sun.release");
        }, SoundSource.BLOCKS, 2F, 1F);
    }

    private static boolean pillarBlock(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.CALCITE) || state.is(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ) || state.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.OBSIDIAN) || state.is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN)
                || state.is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    /**
     * Headless check on a generated Heart (the seed validator's sun_sites mode): the site is found from its
     * chamber; the fight starts and shuts the doorways; each phase sets up (the Eclipse's echoes shield the
     * Avatar, and killing them staggers it); a victory leaves the lens marked and the chamber open; and a
     * pillar then chooses an ending.
     */
    public static com.google.gson.JsonObject validate(ServerLevel level, BlockPos corner, com.google.gson.JsonArray problems) {
        var out = new com.google.gson.JsonObject();
        HeartSite expected = new HeartSite(level, corner);
        BlockPos inside = BlockPos.containing(expected.centreX() + 20, expected.floor(), expected.centreZ());
        Optional<HeartSite> found = siteAt(level, inside);
        if (found.isEmpty() || !found.get().origin().equals(corner)) {
            problems.add("avatar: Heart not found from its chamber (" + found.map(s -> s.origin().toShortString()).orElse("none")
                    + " instead of " + corner.toShortString() + ")");
            return out;
        }
        HeartSite site = found.get();
        AvatarFight.restore(site);
        AvatarFight.unmark(site);
        int doorways = (int) site.doorways().stream().filter(p -> level.getBlockState(p).isAir()).count();
        out.addProperty("open_doorway_blocks", doorways);
        if (doorways < 20) problems.add("avatar: the chamber's north passage is not open (" + doorways + " air blocks)");
        if (level.getDifficulty() == Difficulty.PEACEFUL) level.getServer().setDifficulty(Difficulty.NORMAL, true);
        AvatarFight fight = begin(site);
        if (fight == null) {
            problems.add("avatar: the fight did not start");
            return out;
        }
        int closed = (int) site.doorways().stream().filter(p -> level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE)).count();
        if (closed != doorways) problems.add("avatar: closed " + closed + " of " + doorways + " doorway blocks");
        boolean free = dev.agartha.world.structure.MegastructureFatigue.freeToFight(level, inside);
        out.addProperty("free_to_fight", free);
        if (!free) problems.add("avatar: the fighters are slowed, or can break the chamber");
        out.addProperty("health", fight.effectiveMaxHealth());
        out.addProperty("health_real", fight.boss().getMaxHealth());
        fight.jump(AvatarFight.ECLIPSE);
        int echoes = fight.echoCount();
        out.addProperty("eclipse_echoes", echoes);
        if (echoes < AvatarFight.ECHOES) problems.add("avatar: the Eclipse called " + echoes + " echoes");
        if (fight.vulnerable()) problems.add("avatar: the Eclipse's shield does not hold while echoes stand");
        fight.killEchoes();
        fight.act();
        if (!fight.staggered() || !fight.vulnerable()) problems.add("avatar: killing the echoes did not stagger the Avatar");
        fight.jump(AvatarFight.BLACK_NOON);
        if (fight.echoCount() != 0) problems.add("avatar: Black Noon left echoes standing");
        if (!fight.vulnerable()) problems.add("avatar: Black Noon is shielded");
        for (int i = 0; i < 400; i++) fight.tick(); // no one inside: it idles toward abandonment without acting
        ACTIVE.remove(site);
        fight.end(true);
        if (!AvatarFight.defeated(site)) problems.add("avatar: victory left no lens mark");
        boolean reopened = site.doorways().stream().noneMatch(p -> level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE));
        if (!reopened) problems.add("avatar: the chamber stayed shut after the fight");
        out.addProperty("after_victory", reopened ? "ok" : "shut");
        AvatarFight.markEnding(site, AvatarFight.Ending.WAKE);
        if (!AvatarFight.defeated(site)) problems.add("avatar: an ending's mark does not count as defeated");
        AvatarFight.unmark(site);
        if (AvatarFight.defeated(site)) problems.add("avatar: the lens could not be cleared");
        return out;
    }

    // ----------------------------------------------------------------------------------------------
    // Operator controls (/agartha boss avatar).

    /** Starts the fight at the site the player stands in, whatever the Sun's stage, moving them inside. */
    public static String debugStart(ServerPlayer player) {
        Optional<HeartSite> found = siteAt(player.serverLevel(), player.blockPosition());
        if (found.isEmpty()) return "Stand inside a Heart of the Sun first (/locate structure agartha:heart_of_the_sun).";
        HeartSite site = found.get();
        AvatarFight old = ACTIVE.remove(site);
        if (old != null) old.end(false);
        AvatarFight.unmark(site);
        if (!site.inChamber(player))
            player.teleportTo(player.serverLevel(), site.centreX(), site.floor(), site.centreZ() + 30, java.util.Set.of(), 180, 0);
        return begin(site) != null ? "The Black Sun's Avatar woke at " + site.origin().toShortString() + "."
                : "The Avatar can't wake here (Peaceful?).";
    }

    public static String debugPhase(ServerPlayer player, String phase) {
        AvatarFight fight = fightFor(player);
        if (fight == null) return "No Avatar fight here. Start one with /agartha boss avatar start.";
        fight.jump(phase);
        return "Avatar fight jumped to " + phase + ".";
    }

    public static String debugStop(ServerPlayer player) {
        AvatarFight fight = fightFor(player);
        if (fight == null) return "No Avatar fight here.";
        ACTIVE.remove(fight.site());
        fight.end(false);
        return "Avatar fight stopped; the chamber is open again.";
    }

    /** Clears the site's lens, so the Avatar can be met afresh (the world's ending stays; see /agartha sun). */
    public static String debugReset(ServerPlayer player) {
        player.getPersistentData().remove(VICTORY);
        Optional<HeartSite> found = siteAt(player.serverLevel(), player.blockPosition());
        if (found.isEmpty()) return "Stand inside a Heart of the Sun to clear its lens.";
        AvatarFight old = ACTIVE.remove(found.get());
        if (old != null) old.end(false);
        AvatarFight.restore(found.get());
        AvatarFight.unmark(found.get());
        return "The lens is clear; the Avatar can wake again.";
    }

    public static String status(ServerPlayer player) {
        var server = player.level().getServer();
        StringBuilder out = new StringBuilder("Black Sun's Avatar\nSun stage: ")
                .append(SunStages.NAMES[SunStages.stage(server)]).append(" (fallen: ").append(SunStages.fallen(server)).append(")")
                .append("\nEnding: ").append(Endings.sun(server).isEmpty() ? "none" : Endings.sun(server));
        Optional<HeartSite> site = siteAt(player.serverLevel(), player.blockPosition());
        if (site.isEmpty()) return out.append("\nNot in a Heart of the Sun.").toString();
        AvatarFight fight = ACTIVE.get(site.get());
        out.append("\nSite ").append(site.get().origin().toShortString()).append("; defeated: ").append(AvatarFight.defeated(site.get()));
        out.append("\nFight: ").append(fight == null ? "none" : fight.phase() + String.format(java.util.Locale.ROOT, " / %.0f of %.0f",
                fight.boss().getHealth(), fight.boss().getMaxHealth()));
        return out.toString();
    }
}
