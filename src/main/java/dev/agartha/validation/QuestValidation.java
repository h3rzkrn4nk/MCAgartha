package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.entity.ShadowFish;
import dev.agartha.entity.SkyLife;
import dev.agartha.entity.SkyWhale;
import dev.agartha.network.WhaleDeckActionPayload;
import dev.agartha.npc.DialogueCondition;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.quest.QuestDef;
import dev.agartha.quest.QuestDialogue;
import dev.agartha.quest.QuestLog;
import dev.agartha.quest.Quests;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilPath;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Checks every quest's references and texts, finishes each one in the order its requirements
 * allow, and runs the bosses, waves, escorts, hand-ins, the sky whale and the shadow fish for
 * real. Disposable worlds only.
 */
final class QuestValidation {
    private QuestValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject report = new JsonObject();
        JsonArray problems = new JsonArray();
        var quests = level.registryAccess().lookupOrThrow(NpcRegistries.QUEST);
        report.addProperty("quests", quests.size());
        data(level, problems);

        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "QuestCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.connection.handleAcceptPlayerLoad(
                    new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
            finishAll(player, problems, report);
            handIn(player, problems, report);
            boss(player, problems, report);
            waves(player, problems, report);
            escort(player, problems, report);
            sky(player, problems, report);
            bellStory(player, problems, report);
        } catch (RuntimeException e) {
            Agartha.LOGGER.error("[QuestValidation] failed", e);
            problems.add("exception: " + e);
        } finally {
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        report.add("problems", problems);
        Agartha.LOGGER.info("[QuestValidation] problems: {}", problems);
        return report;
    }

    private static void data(ServerLevel level, JsonArray problems) {
        var quests = level.registryAccess().lookupOrThrow(NpcRegistries.QUEST);
        var profiles = level.registryAccess().lookupOrThrow(NpcRegistries.PROFILE);
        JsonObject lang;
        try (var in = QuestValidation.class.getResourceAsStream("/assets/agartha/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        quests.entrySet().forEach(entry -> {
            Identifier id = entry.getKey().identifier();
            QuestDef quest = entry.getValue();
            List<String> keys = new ArrayList<>(List.of("title", "offer", "done"));
            quest.giver().ifPresent(g -> {
                if (!profiles.containsKey(g)) problems.add(id + ": no giver " + g);
            });
            if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(quest.icon()))) problems.add(id + ": no icon " + quest.icon());
            requires(level, id, quest.requires(), problems);
            for (int n = 0; n < quest.steps().size(); n++) {
                keys.add("step." + n);
                QuestDef.Step step = quest.steps().get(n);
                step.options().forEach(o -> keys.addAll(List.of("option." + o, "reply." + o)));
                step.npc().forEach(npc -> {
                    if (!profiles.containsKey(npc)) problems.add(id + ": no npc " + npc);
                });
                step.items().forEach(need -> item(id, need.item(), problems));
                step.at().ifPresent(at -> location(level, id, at, problems));
                step.hint().ifPresent(at -> location(level, id, at, problems));
                step.near().ifPresent(e -> entity(id, e, problems));
                switch (step.type()) {
                    case VISIT -> location(level, id, step.target(), problems);
                    case HAVE -> item(id, step.target(), problems);
                    case KILL, INTERACT, BOSS -> entity(id, step.target(), problems);
                    case ESCORT -> {
                        if (step.target().startsWith("npc:")) {
                            if (!profiles.containsKey(Identifier.parse(step.target().substring(4)))) {
                                problems.add(id + ": no traveller " + step.target());
                            }
                        } else entity(id, step.target(), problems);
                    }
                    case USE -> {
                        for (String block : step.target().split(",")) {
                            if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse(block))) {
                                problems.add(id + ": no block " + block);
                            }
                        }
                    }
                    case ADVANCEMENT -> {
                        if (level.getServer().getAdvancements().get(Identifier.parse(step.target())) == null) {
                            problems.add(id + ": no advancement " + step.target());
                        }
                    }
                    case DEFEND -> step.waves().forEach(wave -> {
                        for (String part : wave.split(",")) entity(id, part.split("\\*")[0], problems);
                    });
                    default -> {
                    }
                }
            }
            for (String key : keys) {
                if (!lang.has("quest.agartha." + id.getPath() + "." + key)) problems.add(id + ": no text " + key);
            }
        });
    }

    private static void requires(ServerLevel level, Identifier id, List<DialogueCondition> conditions, JsonArray problems) {
        var quests = level.registryAccess().lookupOrThrow(NpcRegistries.QUEST);
        for (DialogueCondition condition : conditions) {
            if (condition.type().equals("any")) requires(level, id, ((DialogueCondition.AnyOf) condition).of(), problems);
            if (condition instanceof DialogueCondition.QuestState state && !quests.containsKey(state.id())) {
                problems.add(id + ": requires missing quest " + state.id());
            }
            if (condition instanceof DialogueCondition.AdvancementDone adv
                    && level.getServer().getAdvancements().get(adv.id()) == null) {
                problems.add(id + ": requires missing advancement " + adv.id());
            }
            if (condition instanceof DialogueCondition.InLocation in) location(level, id, in.at(), problems);
        }
    }

    private static void item(Identifier quest, String item, JsonArray problems) {
        boolean ok = item.startsWith("#")
                ? BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, Identifier.parse(item.substring(1))))
                        .iterator().hasNext()
                : BuiltInRegistries.ITEM.containsKey(Identifier.parse(item));
        if (!ok) problems.add(quest + ": no item " + item);
    }

    private static void entity(Identifier quest, String type, JsonArray problems) {
        boolean ok = type.startsWith("#")
                ? BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(TagKey.create(Registries.ENTITY_TYPE,
                        Identifier.parse(type.substring(1)))).iterator().hasNext()
                : BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(type));
        if (!ok) problems.add(quest + ": no entity " + type);
    }

    private static void location(ServerLevel level, Identifier quest, String at, JsonArray problems) {
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        boolean ok;
        if (at.startsWith("biome:")) {
            ok = level.registryAccess().lookupOrThrow(Registries.BIOME).containsKey(Identifier.parse(at.substring(6)));
        } else if (at.startsWith("#")) {
            ok = structures.get(TagKey.create(Registries.STRUCTURE, Identifier.parse(at.substring(1))))
                    .map(set -> set.size() > 0).orElse(false);
        } else {
            ok = structures.containsKey(Identifier.parse(at));
        }
        if (!ok) problems.add(quest + ": no location " + at);
    }

    private static boolean questsMet(QuestDef quest, Set<Identifier> done) {
        return quest.requires().stream().allMatch(c -> met(c, done));
    }

    private static boolean met(DialogueCondition c, Set<Identifier> done) {
        if (c instanceof DialogueCondition.QuestState state) return state.invert() || done.contains(state.id());
        if (c instanceof DialogueCondition.AnyOf any) return any.of().stream().anyMatch(o -> met(o, done));
        return true;
    }

    /** Starts and advances every quest, in an order the quest requirements allow. */
    private static void finishAll(ServerPlayer player, JsonArray problems, JsonObject report) {
        var quests = Quests.all(player);
        Set<Identifier> done = new HashSet<>();
        boolean moved = true;
        while (moved) {
            moved = false;
            for (var entry : quests.entrySet()) {
                Identifier id = entry.getKey().identifier();
                if (done.contains(id) || !questsMet(entry.getValue(), done)) continue;
                Quests.start(player, id);
                for (int n = 0; n < entry.getValue().steps().size(); n++) Quests.advance(player, id);
                if (!Quests.log(player).done.containsKey(id)) problems.add(id + ": did not finish");
                done.add(id);
                moved = true;
            }
        }
        for (var entry : quests.entrySet()) {
            if (!done.contains(entry.getKey().identifier())) problems.add(entry.getKey().identifier() + ": unreachable");
        }
        report.addProperty("finished", done.size());
        reset(player);
    }

    private static void reset(ServerPlayer player) {
        QuestLog log = Quests.log(player);
        log.active.clear();
        log.done.clear();
        log.flags.clear();
        player.getInventory().clearContent();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static void handIn(ServerPlayer player, JsonArray problems, JsonObject report) {
        Identifier quest = id("winter_hides"), tolo = id("tolo");
        dev.agartha.vril.Standing.set(player, dev.agartha.vril.Faction.WAYFARERS, 0);
        var list = QuestDialogue.open(player, tolo, "list", false);
        QuestDialogue.open(player, tolo, "accept|" + quest, false);
        var before = QuestDialogue.open(player, tolo, "turn|" + quest, false);
        player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.getValue(id("spirit_hide")), 4));
        var ready = QuestDialogue.open(player, tolo, "turn|" + quest, false);
        QuestDialogue.open(player, tolo, "give|" + quest, false);
        report.addProperty("hand_in", list.choices().size() + " offers; " + before.actions() + " then " + ready.actions());
        if (before.actions().contains("give|" + quest) || !ready.actions().contains("give|" + quest)) {
            problems.add("hand-in offered without the items, or not with them");
        }
        if (!Quests.log(player).done.containsKey(quest)) problems.add("winter_hides not done after hand-in");
        reset(player);
    }

    /** Puts the player inside the nearest structure of the location, loading the ground first. */
    private static boolean goTo(ServerPlayer player, String location) {
        ServerLevel level = player.level();
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        HolderSet<net.minecraft.world.level.levelgen.structure.Structure> set = location.startsWith("#")
                ? structures.get(TagKey.create(Registries.STRUCTURE, Identifier.parse(location.substring(1)))).orElseThrow()
                : HolderSet.direct(structures.get(Identifier.parse(location)).orElseThrow());
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, set, BlockPos.ZERO, 64, false);
        if (found == null) return false;
        BlockPos at = found.getFirst();
        var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true)
                .getStartForStructure(found.getSecond().value());
        if (start == null || !start.isValid()) return false;
        var box = start.getPieces().getFirst().getBoundingBox();
        BlockPos centre = box.getCenter();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) level.getChunk((centre.getX() >> 4) + x, (centre.getZ() >> 4) + z);
        }
        player.teleportTo(centre.getX() + 0.5, box.minY() + 1, centre.getZ() + 0.5);
        return Quests.at(level, player.blockPosition(), location);
    }

    private static List<LivingEntity> foes(ServerPlayer player) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(96),
                e -> e.isAlive() && e.entityTags().stream().anyMatch(t -> t.startsWith("agartha_foe|")));
    }

    private static void begin(ServerPlayer player, Identifier quest, int step) {
        Quests.start(player, quest);
        for (int i = 0; i < step; i++) Quests.advance(player, quest);
    }

    private static void kill(ServerPlayer player, LivingEntity foe) {
        foe.invulnerableTime = 0;
        foe.hurtServer(player.level(), player.damageSources().playerAttack(player), 100_000F);
    }

    /** Use the installed bells, bread hopper and NPC choice in a generated monastery. */
    private static void bellStory(ServerPlayer player, JsonArray problems, JsonObject report) {
        reset(player);
        if (!goTo(player, "agartha:frostspire_monastery")) {
            problems.add("Frostspire not found for the lower noon");
            return;
        }
        var level = player.level();
        BlockPos center = player.blockPosition();
        BlockPos[] bells = new BlockPos[4];
        BlockPos hopper = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-21, -2, -21), center.offset(21, 14, 21))) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.HOPPER)) hopper = pos.immutable();
            if (!state.is(Blocks.BELL)) continue;
            int gold = 0;
            while (gold < 4 && level.getBlockState(pos.below(gold + 1)).is(Blocks.GOLD_BLOCK)) gold++;
            if (gold > 0 && gold < 4) bells[gold] = pos.immutable();
        }
        if (hopper == null || bells[1] == null || bells[2] == null || bells[3] == null) {
            problems.add("Frostspire is missing bells or hopper");
            return;
        }
        Identifier hour = id("the_hour_below_noon");
        Quests.start(player, hour);
        Quests.look(player);
        for (int height : new int[]{3, 1, 3, 2, 1}) useSiteBlock(player, bells[height], ItemStack.EMPTY);
        var active = Quests.log(player).active.get(hour);
        if (active == null || active.step != 4) problems.add("Frostspire bell sequence failed");
        QuestDialogue.open(player, id("archivist"), "give|" + hour, false);
        Identifier bread = id("the_bread_at_the_pole");
        QuestDialogue.open(player, id("archivist"), "accept|" + bread, false);
        ItemStack loaves = new ItemStack(net.minecraft.world.item.Items.BREAD, 2);
        useSiteBlock(player, hopper, loaves);
        if (loaves.getCount() != 1) problems.add("Frostspire did not accept exactly one bread");
        QuestDialogue.open(player, id("archivist"), "choose|" + bread + "|moon", false);
        boolean done = Quests.log(player).done.containsKey(bread) && Quests.log(player).flags.contains("the_bread_at_the_pole:moon");
        report.addProperty("lower_noon_and_moon_reply", done);
        if (!done) problems.add("bread reply did not complete");
        reset(player);
    }

    private static void useSiteBlock(ServerPlayer player, BlockPos pos, ItemStack held) {
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP, pos, false);
        player.gameMode.useItemOn(player, player.level(), held, InteractionHand.MAIN_HAND, hit);
    }

    private static void boss(ServerPlayer player, JsonArray problems, JsonObject report) {
        Identifier quest = id("the_sunwarden");
        if (!goTo(player, "#agartha:sun_temples")) {
            problems.add("no sun temple to test the boss in");
            return;
        }
        begin(player, quest, 0);
        // The Sunwarden belongs to the temple, not to the quest: only its defeat counts.
        Quests.look(player);
        if (!foes(player).isEmpty()) problems.add("the quest spawned a Sunwarden of its own");
        dev.agartha.quest.QuestEvents.fire(player, "sunwarden_victory");
        QuestLog.Active active = Quests.log(player).active.get(quest);
        report.addProperty("sunwarden_step", active == null ? -1 : active.step);
        if (active == null || active.step != 1) problems.add("the Sunwarden's defeat did not advance the quest");
        reset(player);
    }

    private static void waves(ServerPlayer player, JsonArray problems, JsonObject report) {
        Identifier quest = id("the_hollow_raid");
        if (!goTo(player, "#agartha:wayshrine_sites")) {
            problems.add("no wayshrine to test waves at");
            return;
        }
        begin(player, quest, 0);
        List<Integer> sizes = new ArrayList<>();
        for (int i = 0; i < 6 && Quests.log(player).active.containsKey(quest); i++) {
            Quests.look(player);
            var found = foes(player);
            if (!found.isEmpty()) sizes.add(found.size());
            found.forEach(f -> {
                kill(player, f);
                f.discard();
            });
        }
        report.addProperty("waves", sizes.toString());
        if (!sizes.equals(List.of(4, 5, 5)) || !Quests.log(player).done.containsKey(quest)) {
            problems.add("waves " + sizes + ", done " + Quests.log(player).done.containsKey(quest));
        }
        reset(player);
    }

    private static void escort(ServerPlayer player, JsonArray problems, JsonObject report) {
        Identifier quest = id("the_pack_beast");
        if (!goTo(player, "#agartha:wayfarer_sites")) {
            problems.add("no camp to escort to");
            return;
        }
        begin(player, quest, 0);
        Quests.look(player);
        Quests.look(player);
        Quests.look(player);
        boolean done = Quests.log(player).done.containsKey(quest);
        report.addProperty("escort_arrived", done);
        if (!done) problems.add("escort never arrived");
        reset(player);
    }

    /** Down, with its flank by the player rather than over them. */
    private static void checkDeckSleep(ServerPlayer player, SkyWhale whale, JsonArray problems, JsonObject report) {
        var level = player.level();
        var clock = level.dimensionType().defaultClock().orElseThrow();
        var clocks = level.getServer().clockManager();
        long originalTime = clocks.getTotalTicks(clock);
        var data = Spells.data(player);
        int originalTier = data.tier(VrilPath.HOLLOW);
        BlockPos foot = new BlockPos(2, 0, 2);
        var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        whale.plot().set(foot, bed.setValue(BedBlock.PART, BedPart.FOOT));
        whale.plot().set(foot.south(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        whale.tick();
        var use = new WhaleDeckActionPayload(whale.getId(), false, foot, Direction.UP, new Vec3(2.5, 23.8, 2.5));
        try {
            for (boolean hollow : new boolean[]{false, true}) {
                data.setTier(VrilPath.HOLLOW, hollow ? 1 : 0);
                for (boolean night : new boolean[]{false, true}) {
                    clocks.setTotalTicks(clock, night ? 18000 : 6000);
                    level.environmentAttributes().invalidateTickCache();
                    level.updateSkyBrightness();
                    whale.deckAction(player, use);
                    player.doTick();
                    boolean asleep = player.isSleeping();
                    String key = "deck_sleep_" + (hollow ? "hollow_" : "ordinary_") + (night ? "night" : "day");
                    report.addProperty(key, asleep);
                    if (asleep != (night != hollow)) problems.add(key + " returned " + asleep);
                    if (asleep) player.stopSleepInBed(true, true);
                    whale.tick();
                }
            }
        } finally {
            data.setTier(VrilPath.HOLLOW, originalTier);
            clocks.setTotalTicks(clock, originalTime);
            level.environmentAttributes().invalidateTickCache();
            level.updateSkyBrightness();
        }
    }

    private static boolean beside(SkyWhale whale, ServerPlayer player) {
        double flat = Math.hypot(whale.getX() - player.getX(), whale.getZ() - player.getZ());
        return flat > 10 && flat < 20 && Math.abs(whale.getY() - player.getY()) < 4;
    }

    private static void sky(ServerPlayer player, JsonArray problems, JsonObject report) {
        ServerLevel level = player.level();
        BlockPos floor = new BlockPos(8, level.getMaxY() - 220, 8);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk(x, z);
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);

        SkyWhale whale = AgarthaEntities.SKY_WHALE.get().create(level, EntitySpawnReason.COMMAND);
        whale.snapTo(floor.getX() + 20.5, floor.getY() + 80, floor.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(whale);
        double startDistance = whale.distanceTo(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.AETHER_SILK.get(), 3));
        for (int i = 0; i < 300; i++) {
            whale.tickCount++;
            whale.travel(net.minecraft.world.phys.Vec3.ZERO);
        }
        report.addProperty("whale_came", startDistance + " to " + whale.distanceTo(player));
        whale.tick();
        var head = whale.getParts()[0];
        boolean found = level.getEntities(player, head.getBoundingBox().deflate(1)).contains(head);
        report.addProperty("head_reachable", found);
        if (!found) problems.add("the whale's head is not a hitbox of its own");
        if (!beside(whale, player)) problems.add("lured whale stayed " + whale.distanceTo(player) + " away");

        begin(player, id("the_whale_above_the_storm"), 0);
        for (int i = 0; i < 3; i++) {
            net.neoforged.neoforge.common.CommonHooks.onInteractEntity(player, whale, InteractionHand.MAIN_HAND);
        }
        QuestLog.Active active = Quests.log(player).active.get(id("the_whale_above_the_storm"));
        report.addProperty("silk_left", player.getMainHandItem().getCount());
        if (active == null || active.step != 1) problems.add("three silk did not mend the whale");

        // A second whale, untouched by any quest: its shadow calls it down, food earns a ride.
        SkyWhale other = AgarthaEntities.SKY_WHALE.get().create(level, EntitySpawnReason.COMMAND);
        other.snapTo(floor.getX() + 0.5, floor.getY() + 80, floor.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(other);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        report.addProperty("shaded", other.shades(player));
        other.lookBelow(level);
        // A passing player can keep walking while the whale visits the spot where they were noticed.
        player.teleportTo(floor.getX() + 40.5, floor.getY(), floor.getZ() + 0.5);
        for (int i = 0; i < 300; i++) {
            other.tickCount++;
            other.travel(net.minecraft.world.phys.Vec3.ZERO);
        }
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        report.addProperty("after_shadow", other.distanceTo(player));
        if (!beside(other, player)) problems.add("the whale did not visit the original shadow spot: " + other.distanceTo(player));
        reset(player);
        other.interact(player, InteractionHand.MAIN_HAND, other.position());
        if (player.getVehicle() != null) problems.add("an unfed whale was ridden");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(id("lanternfruit")), 4));
        for (int i = 0; i < SkyWhale.FEEDINGS_TO_TRUST; i++) other.interact(player, InteractionHand.MAIN_HAND, other.position());
        report.addProperty("fruit_left", player.getMainHandItem().getCount());
        if (!player.getInventory().contains(new ItemStack(AgarthaItems.GOLDEN_WHISTLE.get()))) {
            problems.add("no whistle for a trusting whale");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        other.interact(player, InteractionHand.MAIN_HAND, other.position());
        report.addProperty("riding_fed_whale", player.getVehicle() == other);
        if (player.getVehicle() != other || other.getControllingPassenger() != player) problems.add("fed whale not rideable");
        double low = other.getY();
        SkyWhale.clientFlightInput = 1;
        for (int i = 0; i < 20; i++) other.travel(net.minecraft.world.phys.Vec3.ZERO);
        double high = other.getY();
        SkyWhale.clientFlightInput = -1;
        for (int i = 0; i < 40; i++) other.travel(net.minecraft.world.phys.Vec3.ZERO);
        SkyWhale.clientFlightInput = 0;
        report.addProperty("flew", low + " up " + high + " down " + other.getY());
        if (!(high > low + 3 && other.getY() < high - 3)) problems.add("the whale did not climb and sink");
        player.stopRiding();
        if (!player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) problems.add("no slow fall on leaving");
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        other.snapTo(floor.getX() + 0.5, floor.getY() + 180, floor.getZ() + 0.5, 0F, 0F);
        var before = other.position();
        ItemStack whistle = new ItemStack(AgarthaItems.GOLDEN_WHISTLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, whistle);
        whistle.use(level, player, InteractionHand.MAIN_HAND);
        boolean boarded = player.getVehicle() == other && other.position().equals(before)
                && player.getY() > other.getY();
        report.addProperty("whistle_calls_same", boarded);
        if (!boarded) problems.add("the whistle failed to put the rider on the bonded whale in place");
        if (whistle.getDamageValue() != 1) problems.add("boarding did not cost one whistle durability");
        player.stopRiding();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        dev.agartha.entity.WhaleBond.dismiss(player);
        if (other.isRemoved()) problems.add("the whale left without a whistle in hand");
        player.setItemInHand(InteractionHand.OFF_HAND, whistle);
        dev.agartha.entity.WhaleBond.dismiss(player);
        report.addProperty("whistle_dismissed", other.isRemoved());
        if (!other.isRemoved()) problems.add("the whistle did not dismiss the bonded whale");
        if (whistle.getDamageValue() != 1) problems.add("offhand dismissal wore out the whistle");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        SkyWhale arrived = dev.agartha.entity.WhaleBond.call(player);
        report.addProperty("whistle_after_loss", arrived != null && arrived.rideable());
        if (arrived == null || !arrived.rideable()) {
            problems.add("no whale answered after the old one was gone");
        } else {
            if (player.getVehicle() != arrived || player.getY() <= floor.getY()) problems.add("the whistle did not lift the rider");
            player.stopRiding();
            arrived.discard();
        }
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.WHALE_HARNESS.get()));
        whale.interact(player, InteractionHand.MAIN_HAND, whale.position());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        whale.interact(player, InteractionHand.MAIN_HAND, whale.position());
        // A harnessed whale is walked on, not ridden: the hand on its flank brings the player aboard.
        report.addProperty("aboard_harnessed_whale", whale.carries(player));
        if (!whale.harnessed() || player.getVehicle() != null || !whale.carries(player)) {
            problems.add("harness or boarding failed: " + whale.harnessed() + " " + player.position() + " whale " + whale.position());
        }
        player.stopRiding();
        player.setItemInHand(InteractionHand.MAIN_HAND, whistle);
        dev.agartha.entity.WhaleBond.dismiss(player);
        if (whale.isRemoved()) problems.add("the whale left with a player on deck");
        if (whistle.getDamageValue() != 1) problems.add("a refused dismissal wore out the whistle");
        player.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        int plot = whale.plotIndex();
        dev.agartha.entity.WhaleBond.dismiss(player);
        if (whistle.getDamageValue() != 1) problems.add("main hand dismissal wore out the whistle");
        whistle.setDamageValue(whistle.getMaxDamage() - 1);
        whistle.use(level, player, InteractionHand.MAIN_HAND);
        if (!whistle.isEmpty()) problems.add("the whistle did not break on its last use");
        Entity bonded = dev.agartha.entity.WhaleBond.of(player).whale().map(level::getEntity).orElse(null);
        SkyWhale recalled = bonded instanceof SkyWhale skyWhale ? skyWhale : null;
        boolean keptDeck = whale.isRemoved() && recalled != null && recalled.harnessed()
                && plot >= 0 && recalled.plot() != null && recalled.plotIndex() == plot;
        report.addProperty("whistle_kept_deck", keptDeck);
        if (!keptDeck) problems.add("the recalled whale lost its deck");
        if (recalled == null || !recalled.carries(player) || player.isPassenger()) problems.add("the whistle did not board the deck");
        if (keptDeck) checkDeckSleep(player, recalled, problems, report);
        if (recalled != null) recalled.discard();
        whale.discard();
        reset(player);
        begin(player, id("shadows_on_the_stone"), 0);
        ShadowFish fish = AgarthaEntities.SHADOW_FISH.get().create(level, EntitySpawnReason.COMMAND);
        fish.snapTo(player.getX(), player.getY(), player.getZ(), 0F, 0F);
        fish.touched(level, player);
        var met = dev.agartha.crossing.AgarthaAttachments.SHADOWS_MET;
        // The spawn ring round the player has to be loaded.
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) level.getChunk(x, z);
        player.setData(met, SkyLife.SHADOWS_BEFORE_WHALES - 1);
        if (SkyLife.whale(level, player) != null) problems.add("a whale came before the fourth shadow");
        player.setData(met, SkyLife.SHADOWS_BEFORE_WHALES);
        QuestLog.Active shadows = Quests.log(player).active.get(id("shadows_on_the_stone"));
        if (shadows == null || shadows.step != 1) problems.add("shadow fish did not count");

        boolean natural = SkyLife.whale(level, player) != null;
        report.addProperty("natural_whale", natural);
        if (!natural) problems.add("no whale after four shadows");
        player.setData(met, 0);
        level.getEntitiesOfClass(SkyWhale.class, new AABB(floor).inflate(128)).forEach(Entity::discard);
        reset(player);
    }
}
