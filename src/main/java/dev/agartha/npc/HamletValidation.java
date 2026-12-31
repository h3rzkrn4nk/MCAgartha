package dev.agartha.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.VaelGolem;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.quest.SunStages;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaDinosaurs;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaWildlife;
import dev.agartha.vril.GlyphEffects;
import dev.agartha.vril.SpellCast;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilPath;
import dev.agartha.world.structure.HamletWallBlock;
import dev.agartha.world.structure.VaelSettlement;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;

/** tools/validate_seed.sh 12345 hamlet. Runs both outcomes in a fresh settlement selected by agartha.validate.site and agartha.validate.tier. */
public final class HamletValidation {
    private HamletValidation() {}

    public static JsonObject run(ServerLevel level) {
        var out = new JsonObject();
        var problems = new JsonArray();
        out.add("problems", problems);
        var site = VaelSettlement.valueOf(System.getProperty("agartha.validate.site", "hamlet").toUpperCase(java.util.Locale.ROOT));
        int tier = Integer.getInteger("agartha.validate.tier", 1);
        out.addProperty("site", site.getSerializedName());
        out.addProperty("tier", tier);
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(site.id).orElseThrow();
        var found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 96, false);
        if (found == null) {
            problems.add("No settlement within search radius");
            return out;
        }
        var start = level.getChunk(found.getFirst()).getStartForStructure(holder.value());
        var piece = (PoolElementStructurePiece) start.getPieces().getFirst();
        var center = site.center(piece);
        out.addProperty("center", center.toShortString());
        out.addProperty("rotation", piece.getRotation().name());
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "HamletCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        var chunks = ChunkPos.rangeClosed(new ChunkPos(center), 2).toList();
        try {
            net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for (var c : chunks) level.setChunkForced(c.x, c.z, true);
            player.teleportTo(level, center.getX() + 0.5, center.getY() + 2, center.getZ() + 0.5, 0F, 0F);
            long until = System.nanoTime() + 45_000_000_000L;
            server.managedBlock(() -> {
                level.getChunkSource().tick(() -> true, false);
                while (level.getChunkSource().pollTask()) {}  // the server itself leaves these for later while it starts
                return chunks.stream().allMatch(c -> level.isPositionEntityTicking(c.getMiddleBlockPosition(center.getY())))
                        || System.nanoTime() > until;
            });
            while (!chunks.stream().allMatch(c -> level.areEntitiesLoaded(c.toLong())) && System.nanoTime() < until) level.tick(() -> true);
            NpcSpawner.lookAround(level, new ChunkPos(center));
            // The parts don't need each other, so several can run at once in worlds of their own.
            var parts = List.of(System.getProperty("agartha.validate.parts", "defence,battle,alone,patrol").split(","));
            if (parts.contains("defence")) {
                animals(level, player, center, out, problems);
                defence(level, player, site, tier, piece, out, problems);
            }
            if (parts.contains("battle")) battle(level, player, site, tier, piece, true, out, problems);
            if (parts.contains("alone")) battle(level, player, site, tier, piece, false, out, problems);
            if (parts.contains("patrol")) patrol(level, center, out, problems);
        } finally {
            for (var c : chunks) level.setChunkForced(c.x, c.z, false);
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        out.addProperty("ok", problems.isEmpty());
        return out;
    }

    private static void animals(ServerLevel level, ServerPlayer player, BlockPos center, JsonObject out, JsonArray problems) {
        var data = Spells.data(player);
        data.setCorruption(1);
        var spell = new SpellCast(level, player, player.getUUID(), "touch", "cleanse", 10, 0);
        int cured = 0;
        List<EntityType<? extends Mob>> species = new ArrayList<>();
        for (var kind : WildlifeKind.values()) if (!kind.small()) species.add(AgarthaWildlife.type(kind));
        for (var kind : DinosaurKind.values()) species.add(AgarthaDinosaurs.type(kind));
        // First kill one extra animal outright, then cure every species in turn.
        for (int encounter = 0; encounter <= species.size(); encounter++) {
            var type = encounter == 0 ? AgarthaDinosaurs.type(DinosaurKind.VELOCIRAPTOR) : species.get(encounter - 1);
            // Each batch represents a fresh minute in the same biome of this disposable world.
            if (encounter % 3 == 0) level.removeData(AgarthaAttachments.CORRUPTION_BUDGET);
            var reason = encounter == 0 ? MobSpawnType.CHUNK_GENERATION : MobSpawnType.NATURAL;
            boolean found = false;
            for (int attempt = 0; attempt < 100; attempt++) {
                Mob mob = type.create(level, null, center.above(8), reason, false, false);
                level.addFreshEntity(mob);
                CorruptedCreatures.tick(mob);
                if (!CorruptedCreatures.isCorrupted(mob)) {
                    mob.discard();
                    continue;
                }
                int before = data.attunement();
                int shards = player.getInventory().countItem(AgarthaMagic.HOLLOWBONE_SHARD.get());
                boolean elite = CorruptedCreatures.marking(mob) == CorruptedCreatures.Marking.ELITE;
                if (encounter == 0) {
                    mob.hurt(level.damageSources().playerAttack(player), 1000);
                } else {
                    if (encounter == 2) data.awaken(VrilPath.HOLLOW);
                    mob.setTarget(player);
                    float health = mob.getHealth();
                    if (!GlyphEffects.mayHit(spell, mob, false)) problems.add("Cleanse cannot target " + type);
                    GlyphEffects.hitEntity(spell, mob, mob.position(), 10, player);
                    CorruptedCreatures.tick(mob);
                    if (mob.getHealth() != health || CorruptedCreatures.isCorrupted(mob) || mob.getTarget() != null)
                        problems.add("Cleanse failed on " + type);
                    else cured++;
                    if (encounter == 1) mob.hurt(level.damageSources().playerAttack(player), 1000);
                }
                if (data.attunement() != before + (encounter < 2 ? 1 : 0)) problems.add("Incorrect attunement for " + type);
                int expected = encounter >= 5 ? 0 : (encounter >= 2 ? 1 : 0) + (elite ? 1 : 0);
                if (player.getInventory().countItem(AgarthaMagic.HOLLOWBONE_SHARD.get()) != shards + expected)
                    problems.add("Incorrect shard reward for " + type);
                mob.discard();
                found = true;
                break;
            }
            if (!found) problems.add("No corrupted spawn for " + type);
        }
        out.addProperty("corrupted_kinds", cured);
    }

    /** One tick of this dimension. The clock is the overworld's, which stands still here. */
    private static void pass(ServerLevel level) {
        var time = (ServerLevelData) level.getServer().overworld().getLevelData();
        time.setGameTime(time.getGameTime() + 1);
        level.tick(() -> true);
    }

    /** Plays a whole raid in game time with nobody but the villagers there, with their golem or without it. */
    private static void battle(ServerLevel level, ServerPlayer player, VaelSettlement site, int tier, PoolElementStructurePiece piece, boolean golem,
            JsonObject out, JsonArray problems) {
        BlockPos center = site.center(piece);
        var sites = HamletRaids.get(level);
        var log = new JsonObject();
        out.add(golem ? "battle" : "battle_without_golem", log);
        var people = level.getEntitiesOfClass(VaelNpc.class, new AABB(center).inflate(64));
        if (people.isEmpty()) {
            problems.add("Nobody left for a battle");
            return;
        }
        // Whoever was driven off in the last battle is put back where they live.
        int[] ranges = people.stream().mapToInt(n -> (int) n.getRestrictRadius()).toArray();
        player.setInvulnerable(true);
        player.teleportTo(level, center.getX() + 0.5, center.getY() + 12, center.getZ() + 0.5, Set.of(), 0F, 0F);
        player.setNoGravity(true);
        HamletRaids.Raid old = sites.at(center);
        if (old != null) old.restUntil = level.getGameTime();
        sites.tick(level);
        if (!sites.begin(level, site, piece, tier)) {
            problems.add("Cannot start a battle");
            return;
        }
        var raid = sites.at(center);
        log.addProperty("shelters", raid.shelters(level).size());
        if (!golem) raid.golem = java.util.Optional.of(UUID.randomUUID());
        Set<UUID> chased = new HashSet<>(), hurt = new HashSet<>();
        int hidden = 0, most = 0, tick = 0, doors = 0, glowing = 0, early = 0;
        long real = System.nanoTime();
        var trace = new JsonArray();
        if (Boolean.getBoolean("agartha.validate.trace")) log.add("trace", trace);
        for (; raid.active() && tick < 20 * 600 && System.nanoTime() - real < 70_000_000_000L; tick++) {
            pass(level);
            if (tick % 20 != 0) continue;
            sites.tick(level);
            int down = (int) people.stream().filter(n -> n.isAlive() && n.cowering()).count();
            most = Math.max(most, down);
            if (raid.phase == HamletRaids.Phase.WARNING) hidden = down;
            for (var n : people) if (n.getHealth() < n.getMaxHealth()) hurt.add(n.getUUID());
            if (golem && tick % 60 == 0 && raid.phase == HamletRaids.Phase.ATTACK && raid.golem.map(level::getEntity).orElse(null) instanceof VaelGolem g)
                trace.add(raid.seconds + " GOLEM " + g.blockPosition().subtract(center).toShortString() + " hp " + g.getHealth() + " standing " + g.standing()
                        + " target " + (g.getTarget() == null ? "-" : g.getTarget().getType().toShortString() + " at " + g.getTarget().blockPosition().subtract(center).toShortString())
                        + " path " + (g.getNavigation().getPath() == null ? "-" : g.getNavigation().getPath().canReach() + " done " + g.getNavigation().isDone())
                        + " goals " + g.goalSelector.getAvailableGoals().stream().filter(x -> x.isRunning()).map(x -> x.getGoal().getClass().getSimpleName()).toList());
            for (var id : raid.raiders) {
                if (!(level.getEntity(id) instanceof Mob mob)) continue;
                if (mob.getTarget() instanceof VaelNpc) chased.add(id);
                if (tick % 60 == 0) {
                    var near = people.stream().filter(VaelNpc::isAlive).min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
                    var path = mob.getNavigation().getPath();
                    trace.add(raid.seconds + " " + mob.getType().toShortString() + " " + mob.blockPosition().subtract(center).toShortString() + " hp " + mob.getHealth()
                            + " target " + (mob.getTarget() == null ? "-" : mob.getTarget().getType().toShortString() + " at " + mob.getTarget().blockPosition().subtract(center).toShortString())
                            + " villager " + (near == null ? "-" : near.blockPosition().subtract(center).toShortString() + (near.cowering() ? " down" : ""))
                            + " path " + (path == null ? "-" : path.canReach() + " to " + path.getTarget().subtract(center).toShortString() + " done " + path.isDone())
                            + " goals " + mob.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList());
                }
                if (mob.isCurrentlyGlowing()) {
                    glowing++;
                    if (raid.seconds > HamletRaids.GLOW_SECONDS) early++;
                }
                if (raid.shelters(level).contains(mob.blockPosition())) doors++;
            }
        }
        log.addProperty("people", people.size());
        log.addProperty("hidden_before_the_raiders_came", hidden);
        log.addProperty("most_hidden_at_once", most);
        log.addProperty("raiders_after_villagers", chased.size());
        log.addProperty("raider_seconds_indoors", doors);
        log.addProperty("glowing_seconds", glowing);
        log.addProperty("villagers_hurt", hurt.size());
        log.addProperty("villagers_killed", raid.fallen.size());
        log.addProperty("outcome", raid.phase + " in wave " + raid.wave + " after " + tick / 20 + " s");
        if (golem) log.addProperty("golem_health", raid.golem.map(level::getEntity).map(e -> ((VaelGolem) e).getHealth()).orElse(0F));
        log.addProperty("milliseconds_per_tick", Math.round((System.nanoTime() - real) / 1e4 / Math.max(1, tick)) / 100.0);
        if (hidden * 2 < people.size()) problems.add("Most villagers were still outside when the raiders came");
        if (chased.isEmpty()) problems.add("No raider went after a villager");
        if (early > 0) problems.add("Raiders glowed too early");
        if (!golem && hurt.isEmpty()) problems.add("Raiders hurt nobody");
        if (raid.active()) problems.add("The battle did not end");
        for (int i = 0; i < 20 * 45; i++) {
            pass(level);
            if (i % 20 == 0) sites.tick(level);
            if (i % 200 == 0) for (var n : people) trace.add("after " + i / 20 + " " + n.blockPosition().subtract(center).toShortString() + " home "
                    + n.getRestrictCenter().subtract(center).toShortString() + " range " + (int) n.getRestrictRadius() + (n.isAlive() ? "" : " dead"));
        }
        if (golem && raid.golem.map(level::getEntity).isPresent()) problems.add("The golem stayed after the raid");
        if (raid.bar() != null) problems.add("The bar stayed after the raid");
        int home = 0, alive = 0;
        for (int i = 0; i < people.size(); i++) {
            var n = people.get(i);
            if (!n.isAlive() || n.isRemoved()) continue;
            alive++;
            if (!n.cowering() && (int) n.getRestrictRadius() == ranges[i] && n.getRestrictCenter().closerToCenterThan(n.position(), ranges[i] + 3)) home++;
        }
        log.addProperty("back_home", home + " of " + alive);
        if (home < alive) problems.add("Some villagers did not go home");
        int fallen = raid.fallen.size();
        if (raid.phase == HamletRaids.Phase.LOST) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 16));
            HamletRaids.repair(player, raid);
        } else {
            raid.restUntil = level.getGameTime();
            sites.tick(level);
        }
        int now = level.getEntitiesOfClass(VaelNpc.class, new AABB(center).inflate(64), VaelNpc::isAlive).size();
        log.addProperty("people_afterwards", now);
        if (now != people.size()) problems.add("The settlement did not fill up again: " + now + " of " + people.size() + " after " + fallen + " deaths");
    }

    /** A captain and its patrol on the march. */
    private static void patrol(ServerLevel level, BlockPos center, JsonObject out, JsonArray problems) {
        var captain = AgarthaEntities.HOLLOWED.get().create(level);
        captain.moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(captain);
        var patrol = HamletRaids.patrol(level, captain);
        var from = captain.position();
        double far = 0, apart = 0;
        for (int i = 0; i < 600; i++) {
            pass(level);
            far = Math.max(far, captain.position().distanceTo(from));
            if (i > 200) for (var member : patrol) apart = Math.max(apart, member.distanceTo(captain));
        }
        var log = new JsonObject();
        log.addProperty("members", patrol.size());
        log.addProperty("marched", Math.round(far));
        log.addProperty("furthest_apart", Math.round(apart));
        out.add("patrol", log);
        if (patrol.size() < 2 || far < 8) problems.add("The patrol does not march");
        for (var member : patrol) member.discard();
        captain.discard();
    }

    private static void defence(ServerLevel level, ServerPlayer player, VaelSettlement site, int tier, PoolElementStructurePiece piece, JsonObject out, JsonArray problems) {
        BlockPos center = site.center(piece);
        var sites = HamletRaids.get(level);
        var box = new AABB(center).inflate(34);
        var people = level.getEntitiesOfClass(VaelNpc.class, box, n -> n.profile().getPath().equals("villager"));
        out.addProperty("population", people.size());
        var walls = BlockPos.betweenClosedStream(center.offset(-26, 0, -26), center.offset(26, 0, 26))
                .filter(p -> level.getBlockState(p).is(AgarthaBlocks.HAMLET_WALL)).map(BlockPos::immutable).toList();
        out.addProperty("wall_blocks", walls.size());
        int expected = switch (site) {
            case OUTPOST -> 1;
            case FARMSTEAD -> 6;
            case VILLAGE -> 24;
            default -> 12;
        };
        if (walls.size() != expected || people.isEmpty()) {
            problems.add("Incomplete settlement");
            return;
        }
        var resident = people.getFirst();
        var light = walls.stream().filter(p -> level.getBlockState(p).getValue(HamletWallBlock.LIT)).findFirst().orElseThrow();
        var replacement = walls.stream().filter(p -> !p.equals(light)).findFirst().orElse(null);
        if (replacement != null) level.setBlockAndUpdate(replacement, AgarthaBlocks.VAEL_STONE.get().defaultBlockState());
        player.removeEffect(AgarthaMagic.HOLLOW_OMEN);
        HamletRaids.consider(level, site, piece);
        if (HamletRaids.home(level, resident) != null) problems.add("Early raid");
        // Exercise the spawn hook as well as kill credit. No raid member should grant a fresh omen.
        int captains = 0;
        for (int i = 0; i < 384 && captains < tier; i++) {
            var mob = AgarthaEntities.HOLLOWED.get().create(level, null, center.above(8), MobSpawnType.NATURAL, false, false);
            if (mob == null || !level.addFreshEntity(mob)) continue;
            if (mob.hasCustomName()) {
                mob.hurt(level.damageSources().playerAttack(player), 1000);
                captains++;
            }
            mob.discard();
        }
        out.addProperty("captains", captains);
        var omen = player.getEffect(AgarthaMagic.HOLLOW_OMEN);
        if (omen == null || omen.getAmplifier() != tier - 1) problems.add("Wrong omen rank");
        NpcSpawner.lookAround(level, new ChunkPos(center));
        SunStages.set(level.getServer(), SunStages.ECLIPSE);
        if (player.hasEffect(AgarthaMagic.HOLLOW_OMEN) || HamletRaids.home(level, resident) == null
                || sites.begin(level, site, piece, tier)) {
            problems.add("Raid did not start exactly once");
            return;
        }
        if (level.getBlockState(light).getValue(HamletWallBlock.LIT)) problems.add("Warning did not dim the wall");
        var raid = HamletRaids.home(level, resident);
        player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        sites.tick(level);
        if (raid.seconds != 30) problems.add("An unattended hamlet kept counting down");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 30; i++) {
            sites.tick(level);
            var bar = raid.bar();
            if (i < 29 && (bar == null || bar.getColor() != BossEvent.BossBarColor.YELLOW || !bar.getPlayers().contains(player)
                    || Math.abs(bar.getProgress() - (i + 1) / 30F) > 0.01F)) problems.add("Wrong preparation bar after " + (i + 1) + " s");
        }
        if (raid.golem.isEmpty() || !(level.getEntity(raid.golem.get()) instanceof VaelGolem)) problems.add("No golem woke");
        int enemies = 0, illagers = 0, leaders = 0;
        var codec = HamletRaids.Raid.CODEC;
        for (int wave = 1; wave <= tier + 2; wave++) {
            if (raid.bar() == null || raid.bar().getColor() != BossEvent.BossBarColor.RED || raid.bar().getProgress() < 0.99F)
                problems.add("Wrong bar for wave " + wave);
            if (raid.wave != wave || raid.raiders.size() != wave + 1) {
                problems.add("Bad wave " + wave + " in " + raid.phase);
                return;
            }
            var active = codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, raid).getOrThrow()).getOrThrow();
            if (!active.raiders.equals(raid.raiders) || active.wave != wave || !active.active() || active.site != site || active.tier != tier)
                problems.add("Active wave changed on reload");
            for (var id : List.copyOf(raid.raiders)) {
                Mob mob = (Mob) level.getEntity(id);
                enemies++;
                if (mob instanceof AbstractIllager illager) {
                    illagers++;
                    if (!CorruptedCreatures.isCorrupted(mob) || illager.canJoinRaid()) problems.add("Unbound illager");
                    if (mob instanceof Evoker) {
                        if (tier != 3 || wave != raid.waves() || !mob.hasCustomName())
                            problems.add("Unexpected Evoker in wave " + wave);
                        leaders++;
                        if (mob.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getPriority() == 4))
                            problems.add("Leader can summon reinforcements");
                    }
                }
                mob.hurt(level.damageSources().playerAttack(player), 1000);
                mob.discard();
            }
            sites.tick(level);
        }
        if (player.hasEffect(AgarthaMagic.HOLLOW_OMEN)) problems.add("Raid member granted an omen");
        var elite = AgarthaDinosaurs.type(DinosaurKind.VELOCIRAPTOR).create(level);
        elite.moveTo(center.above(8), 0F, 0F);
        level.addFreshEntity(elite);
        elite.setData(AgarthaAttachments.CREATURE_CORRUPTION, 2);
        elite.hurt(level.damageSources().playerAttack(player), 1000);
        elite.discard();
        if (!player.hasEffect(AgarthaMagic.HOLLOW_OMEN)) problems.add("No omen from elite");
        NpcSpawner.lookAround(level, new ChunkPos(center));
        if (!player.removeEffect(AgarthaMagic.HOLLOW_OMEN)) problems.add("Truce consumed an omen");
        int totems = level.getEntitiesOfClass(ItemEntity.class, box).stream().map(ItemEntity::getItem)
                .filter(s -> s.is(Items.TOTEM_OF_UNDYING)).mapToInt(ItemStack::getCount).sum();
        out.addProperty("raiders", enemies);
        out.addProperty("corrupted_illagers", illagers);
        out.addProperty("leaders", leaders);
        out.addProperty("totems", totems);
        int expectedMarshals = tier == 3 ? 1 : 0;
        if (totems != expectedMarshals || illagers != 2 * tier + 2 || leaders != expectedMarshals)
            problems.add("Wrong roster or Evoker loot");
        if (raid.bar() == null || raid.bar().getColor() != BossEvent.BossBarColor.GREEN) problems.add("No bar for the victory");
        if (raid.phase != HamletRaids.Phase.SAVED || !level.getBlockState(light).getValue(HamletWallBlock.LIT))
            problems.add("Victory did not restore the hamlet");
        resident.openTrade(player);
        int sale = resident.getOffers().getFirst().getCostA().getCount();
        player.closeContainer();
        raid.restUntil = level.getGameTime() + 1;
        resident.openTrade(player);
        int full = resident.getOffers().getFirst().getCostA().getCount();
        player.closeContainer();
        out.addProperty("price", sale + " then " + full);
        if (sale >= full || sale <= 0) problems.add("Discount did not expire");

        raid.restUntil = level.getGameTime();
        sites.tick(level);
        if (!sites.begin(level, site, piece, tier)) {
            problems.add("Cannot start second defence");
            return;
        }
        for (int i = 0; i < 120; i++) sites.tick(level);
        var survivors = level.getEntitiesOfClass(VaelNpc.class, box, n -> n.profile().getPath().equals("villager"));
        raid = HamletRaids.home(level, survivors.getFirst());
        if (raid.phase != HamletRaids.Phase.LOST || !level.getBlockState(light).getValue(HamletWallBlock.CRACKED)
                || survivors.size() != Math.max(1, people.size() - 1)) problems.add("Expected a damaged hamlet and one evacuee");
        var loaded = codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, raid).getOrThrow()).getOrThrow();
        if (loaded.evacuee.isPresent() != (people.size() > 1) || loaded.phase != raid.phase) problems.add("Evacuee lost on reload");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 15));
        HamletRaids.repair(player, raid);
        if (player.getMainHandItem().getCount() != 15 || raid.phase != HamletRaids.Phase.LOST) problems.add("Short payment accepted");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 20));
        HamletRaids.repair(player, raid);
        HamletRaids.repair(player, raid);
        if (player.getMainHandItem().getCount() != 4 || people.stream().anyMatch(n -> level.getEntity(n.getUUID()) == null)
                || !level.getBlockState(light).getValue(HamletWallBlock.LIT)) problems.add("Repair did not restore residents and lights once");
        if (replacement != null && !level.getBlockState(replacement).is(AgarthaBlocks.VAEL_STONE)) problems.add("Changed player replacement");

        raid.restUntil = level.getGameTime();
        sites.tick(level);
        if (!sites.begin(level, site, piece, tier)) {
            problems.add("Cannot start third defence");
            return;
        }
        raid = HamletRaids.home(level, survivors.getFirst());
        for (int i = 0; i < 30; i++) sites.tick(level);
        var attackers = List.copyOf(raid.raiders);
        level.getGameRules().getRule(GameRules.RULE_DISABLE_RAIDS).set(true, level.getServer());
        try {
            sites.tick(level);
            if (attackers.isEmpty() || attackers.stream().anyMatch(id -> level.getEntity(id) != null)
                    || raid.phase != HamletRaids.Phase.RESTING || !level.getBlockState(light).getValue(HamletWallBlock.LIT))
                problems.add("Raid did not withdraw when disabled");
            raid.restUntil = level.getGameTime();
            sites.tick(level);
            if (sites.begin(level, site, piece, tier)) problems.add("Raid started while disabled");
        } finally {
            level.getGameRules().getRule(GameRules.RULE_DISABLE_RAIDS).set(false, level.getServer());
        }
    }
}
