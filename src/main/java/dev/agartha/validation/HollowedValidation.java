package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.entity.Hollowed;
import dev.agartha.entity.HollowedArcher;
import dev.agartha.entity.HollowedCaster;
import dev.agartha.entity.HollowedCreeper;
import dev.agartha.entity.HollowedDrowned;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Spells;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Spawns each Hollowed kind and makes it do what it does. Disposable worlds only. */
final class HollowedValidation {
    private static final int SAMPLE = 600;

    private HollowedValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject report = new JsonObject();
        JsonArray problems = new JsonArray();
        BlockPos floor = new BlockPos(8, level.getMaxBuildHeight() - 1 - 30, 8);
        level.getChunk(floor);
        for (BlockPos at : BlockPos.betweenClosed(floor.offset(-7, 0, -7), floor.offset(7, 0, 7))) {
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        }

        Map<Integer, Integer> variants = new HashMap<>();
        int armed = 0, armored = 0;
        for (int i = 0; i < SAMPLE; i++) {
            Hollowed mob = spawn(level, AgarthaEntities.HOLLOWED.get(), floor);
            variants.merge(mob.variant(), 1, Integer::sum);
            if (!mob.getMainHandItem().isEmpty()) armed++;
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                if (mob.getItemBySlot(slot).isEmpty()) continue;
                armored++;
                break;
            }
            mob.discard();
        }
        report.addProperty("variants", variants.toString());
        report.addProperty("armed_percent", armed * 100 / SAMPLE);
        report.addProperty("armored_percent", armored * 100 / SAMPLE);
        if (variants.size() != Hollowed.VARIANTS) problems.add("variants seen: " + variants.keySet());
        if (armed == 0 || armored == 0) problems.add("armed " + armed + ", armored " + armored);

        for (var type : java.util.List.of(AgarthaEntities.HOLLOWED.get(), AgarthaEntities.HOLLOWED_ARCHER.get(),
                AgarthaEntities.HOLLOWED_CASTER.get(), AgarthaEntities.HOLLOWED_CREEPER.get(),
                AgarthaEntities.HOLLOWED_DROWNED.get())) {
            var key = ResourceKey.create(Registries.LOOT_TABLE, EntityType.getKey(type).withPrefix("entities/"));
            if (level.getServer().reloadableRegistries().getLootTable(key)
                    == net.minecraft.world.level.storage.loot.LootTable.EMPTY) {
                problems.add("no loot table " + key.location());
            }
        }

        spawning(level, problems);

        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "HollowCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        try {
            net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.teleportTo(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 2.5, 0, 0);
            player.hasChangedDimension();
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            // The server normally gives a player three seconds of invulnerability after login.
            for (int tick = 0; tick < 60; tick++) player.tick();
            AABB around = new AABB(floor).inflate(16);

            HollowedArcher archer = make(level, AgarthaEntities.HOLLOWED_ARCHER.get(), floor);
            archer.performRangedAttack(player, 1F);
            int arrows = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, around).size();
            HollowedCaster caster = make(level, AgarthaEntities.HOLLOWED_CASTER.get(), floor);
            caster.performRangedAttack(player, 1F);
            int bolts = level.getEntitiesOfClass(dev.agartha.entity.SpellBolt.class, around).size();
            report.addProperty("arrows", arrows);
            report.addProperty("bolts", bolts);
            if (arrows != 1 || bolts != 1) problems.add("arrows " + arrows + ", bolts " + bolts);
            level.getEntitiesOfClass(Projectile.class, around).forEach(p -> p.discard());

            float before = Spells.data(player).corruption();
            Hollowed plain = make(level, AgarthaEntities.HOLLOWED.get(), floor);
            player.invulnerableTime = 0;
            report.addProperty("blow_landed", plain.doHurtTarget(player));
            float after = Spells.data(player).corruption();
            report.addProperty("corruption", before + " to " + after);
            if (after <= before) problems.add("no corruption from a blow");

            HollowedDrowned drowned = make(level, AgarthaEntities.HOLLOWED_DROWNED.get(), floor);
            var towardDrowned = drowned.position().subtract(player.position());
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            drowned.lash(level, player);
            boolean pulled = towardDrowned.dot(player.getDeltaMovement()) > 0;
            report.addProperty("drowned_current_pulled", pulled);
            if (!pulled) problems.add("the drowned current did not pull the player");
            if (!drowned.getType().is(net.minecraft.tags.EntityTypeTags.CAN_BREATHE_UNDER_WATER)) {
                problems.add("drowned cannot breathe underwater");
            }
            drowned.discard();

            HollowedCreeper creeper = spawn(level, AgarthaEntities.HOLLOWED_CREEPER.get(), floor);
            creeper.setTarget(player);
            int ticks = 0;
            while (!creeper.isRemoved() && ticks < 60) {
                creeper.setTarget(player);
                creeper.tick();
                ticks++;
            }
            report.addProperty("creeper_burst_after", ticks);
            if (!creeper.isRemoved()) problems.add("creeper never burst");
            archer.discard();
            caster.discard();
            plain.discard();
        } finally {
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        report.add("problems", problems);
        Agartha.LOGGER.info("[HollowedValidation] problems: {}", problems);
        return report;
    }

    /**
     * That each kind can spawn by itself: it is in the biome's monster list, after the biome
     * modifiers, and its rules let it onto a dark floor (in dark water, for the drowned).
     */
    private static void spawning(ServerLevel level, JsonArray problems) {
        var land = java.util.List.<EntityType<? extends Monster>>of(AgarthaEntities.HOLLOWED.get(),
                AgarthaEntities.HOLLOWED_ARCHER.get(), AgarthaEntities.HOLLOWED_CASTER.get(),
                AgarthaEntities.HOLLOWED_CREEPER.get());
        var sea = java.util.List.<EntityType<? extends Monster>>of(AgarthaEntities.HOLLOWED_DROWNED.get());
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var expected = Map.of("ominous_woods", land, "sadistic_swamp", land, "understory", land, "plains", land,
                "dreaming_ocean", sea, "deep_ocean", sea);
        expected.forEach((path, kinds) -> {
            var biome = biomes.getOrThrow(ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path)));
            var listed = biome.getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                    .map(entry -> entry.type).collect(Collectors.toSet());
            for (var kind : kinds) {
                if (!listed.contains(kind)) problems.add(path + " does not list " + EntityType.getKey(kind));
            }
        });

        // A sealed box deep underground: a stone floor, then a second one under two layers of water.
        BlockPos dry = new BlockPos(40, level.getMinBuildHeight() + 20, 40), wet = dry.east(16);
        for (BlockPos centre : java.util.List.of(dry, wet)) {
            level.getChunk(centre);
            for (BlockPos at : BlockPos.betweenClosed(centre.offset(-3, -2, -3), centre.offset(3, 4, 3))) {
                boolean shell = Math.abs(at.getX() - centre.getX()) == 3 || Math.abs(at.getZ() - centre.getZ()) == 3
                        || at.getY() < centre.getY() || at.getY() == centre.getY() + 4;
                boolean water = centre == wet && at.getY() <= centre.getY() + 1;
                level.setBlockAndUpdate(at, (shell && !(water && at.getY() == centre.getY() - 1)
                        ? Blocks.STONE : water ? Blocks.WATER : Blocks.AIR).defaultBlockState());
            }
        }
        var random = level.getRandom();
        for (var kind : land) rules(level, kind, dry, random, problems);
        for (var kind : sea) rules(level, kind, wet, random, problems);
    }

    private static <T extends Monster> void rules(ServerLevel level, EntityType<T> kind, BlockPos pos,
            RandomSource random, JsonArray problems) {
        int allowed = 0;
        boolean drowned = kind == AgarthaEntities.HOLLOWED_DROWNED.get();
        int attempts = drowned ? 60000 : 4000;
        if (drowned) random = RandomSource.create(12345L);
        for (int i = 0; i < attempts; i++) {
            if (SpawnPlacements.checkSpawnRules(kind, level, MobSpawnType.NATURAL, pos, random)) allowed++;
        }
        if (drowned && allowed > 100) problems.add("Hollowed Drowned spawn too often: " + allowed + "/" + attempts);
        if (allowed == 0) problems.add(EntityType.getKey(kind) + " never passes its spawn rules in the dark");
        if (!SpawnPlacements.isSpawnPositionOk(kind, level, pos)) problems.add("bad position for " + EntityType.getKey(kind));
        T mob = kind.create(level);
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0F, 0F);
        if (!mob.checkSpawnObstruction(level)) problems.add(EntityType.getKey(kind) + " finds its spot obstructed");
    }

    private static <T extends Hollowed> T spawn(ServerLevel level, EntityType<T> type, BlockPos floor) {
        T mob = make(level, type, floor);
        level.addFreshEntity(mob);
        return mob;
    }

    /**
     * Not added to the world, so no player tracks it: the fake player cannot receive the animation
     * packet an attack sends.
     */
    private static <T extends Hollowed> T make(ServerLevel level, EntityType<T> type, BlockPos floor) {
        T mob = type.create(level);
        mob.moveTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0F, 0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(floor), MobSpawnType.COMMAND, null);
        return mob;
    }
}
