package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.BlastpodBlock;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Blastpod in a real Agartha world: shears, a redstone signal, a chain, what a burst does to a creature and to
 * the blocks round it, how fast it ripens, and how much of it generates in its biomes. Disposable worlds only.
 */
final class BlastpodValidation {
    private static final int HALF = 128;
    private static final int TRIALS = 40;

    private BlastpodValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        BlastpodBlock crop = (BlastpodBlock) AgarthaBlocks.BLASTPOD.get();
        BlockPos at = new BlockPos(8, level.getMaxY() - 30, 8);
        level.getChunk(at);

        // A real player, whose ticket makes the entities round the plot visible.
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "BlastpodCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
            player.teleportTo(level, at.getX() + 0.5, at.getY() + 6, at.getZ() + 0.5, Set.of(), 0F, 0F, false);
            long until = System.nanoTime() + 20_000_000_000L;
            server.managedBlock(() -> {
                level.getChunkSource().tick(() -> true, false);
                return level.isPositionEntityTicking(at) || System.nanoTime() > until;
            });
            if (level.isPositionEntityTicking(at)) harvest(level, at, player, out, problems);
            else problems.add("the plot's chunk never became entity ticking");
        } finally {
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        growth(level, at, out, problems);
        for (String biome : new String[] {"ember_basin", "canyon", "volcano"}) out.add(biome, natural(level, biome, crop));
        out.add("problems", problems);
        out.addProperty("ok", problems.isEmpty());
        return out;
    }

    private static void harvest(ServerLevel level, BlockPos at, ServerPlayer player, JsonObject out, JsonArray problems) {
        BlastpodBlock crop = (BlastpodBlock) AgarthaBlocks.BLASTPOD.get();
        BlockState ripe = crop.getStateForAge(BlastpodBlock.RIPE);
        // Shears: two or three powder each time, and the plant stays.
        int least = Integer.MAX_VALUE, most = 0;
        for (int i = 0; i < TRIALS; i++) {
            plot(level, at);
            level.setBlockAndUpdate(at, ripe);
            ItemStack shears = new ItemStack(Items.SHEARS);
            player.setItemInHand(InteractionHand.MAIN_HAND, shears);
            level.getBlockState(at).useItemOn(shears, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            int powder = collect(level, at);
            least = Math.min(least, powder);
            most = Math.max(most, powder);
            if (age(level, at) != BlastpodBlock.SHORN) problems.add("shorn plant is at age " + age(level, at));
            if (shears.getDamageValue() != 1) problems.add("shears took " + shears.getDamageValue() + " damage");
        }
        out.addProperty("sheared_powder", least + "-" + most);
        if (least < 2 || most > 3) problems.add("shears gave " + least + "-" + most);

        // A signal beside it: it bursts, spills one or two, hurts a pig and leaves the blocks alone.
        least = Integer.MAX_VALUE;
        most = 0;
        float hurt = 0;
        for (int i = 0; i < TRIALS; i++) {
            plot(level, at);
            level.setBlockAndUpdate(at, ripe);
            level.setBlockAndUpdate(at.west(), Blocks.GLASS.defaultBlockState());
            LivingEntity pig = (LivingEntity) EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            level.addFreshEntity(pig);
            level.setBlockAndUpdate(at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            hurt = Math.max(hurt, pig.getMaxHealth() - pig.getHealth());
            pig.discard();
            int powder = collect(level, at);
            least = Math.min(least, powder);
            most = Math.max(most, powder);
            if (age(level, at) != BlastpodBlock.SHORN) problems.add("burst plant is at age " + age(level, at));
            if (!level.getBlockState(at.west()).is(Blocks.GLASS) || !level.getBlockState(at.below()).is(Blocks.FARMLAND)) {
                problems.add("the burst broke a block");
            }
        }
        out.addProperty("burst_powder", least + "-" + most);
        out.addProperty("burst_damage", hurt);
        if (least < 1 || most > 2) problems.add("bursts gave " + least + "-" + most);
        if (hurt != BlastpodBlock.BURST_DAMAGE) problems.add("a pig took " + hurt);

        // Unripe: a signal does nothing.
        plot(level, at);
        level.setBlockAndUpdate(at, crop.getStateForAge(2));
        level.setBlockAndUpdate(at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        if (age(level, at) != 2 || collect(level, at) != 0) problems.add("an unripe plant burst");

        // The chain: a ripe plant beside a burst is scheduled, and its tick bursts it.
        plot(level, at);
        level.setBlockAndUpdate(at, ripe);
        level.setBlockAndUpdate(at.east(), ripe);
        crop.burst(level, at, null);
        boolean scheduled = level.getBlockTicks().hasScheduledTick(at.east(), crop);
        level.getBlockState(at.east()).tick(level, at.east(), level.getRandom());
        out.addProperty("chain", scheduled && age(level, at.east()) == BlastpodBlock.SHORN);
        if (!scheduled || age(level, at.east()) != BlastpodBlock.SHORN) problems.add("the chain stopped");
        collect(level, at);

        // A ripe plant hurts whoever tears it out by hand, and drops its powder all the same.
        plot(level, at);
        level.setBlockAndUpdate(at, ripe);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 1.5, Set.of(), 0F, 0F, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setHealth(player.getMaxHealth());
        player.gameMode.destroyBlock(at);
        int torn = collect(level, at);
        out.addProperty("torn_out_powder", torn);
        out.addProperty("torn_out_damage", player.getMaxHealth() - player.getHealth());
        if (torn < 1 || torn > 2) problems.add("tearing it out gave " + torn);
        if (player.getHealth() >= player.getMaxHealth()) problems.add("tearing it out did not hurt");

        // An arrow bursts it.
        plot(level, at);
        level.setBlockAndUpdate(at, ripe);
        shoot(level, at, EntityType.ARROW.create(level, EntitySpawnReason.COMMAND));
        if (age(level, at) != BlastpodBlock.SHORN) problems.add("an arrow did not burst it");
        collect(level, at);
        coconuts(level, at.above(3), player, out, problems);
    }

    /** Sends a projectile level through the block from two blocks away. */
    private static void shoot(ServerLevel level, BlockPos at, net.minecraft.world.entity.projectile.Projectile shot) {
        shot.setPos(at.getX() - 1.5, at.getY() + 0.5, at.getZ() + 0.5);
        shot.setDeltaMovement(1.5, 0, 0);
        level.addFreshEntity(shot);
        for (int i = 0; i < 4 && !shot.isRemoved(); i++) shot.tick();
        shot.discard();
    }

    /** Coconuts: arrows and spells that do damage bring them down, other spells and people walking by don't. */
    private static void coconuts(ServerLevel level, BlockPos at, ServerPlayer player, JsonObject out, JsonArray problems) {
        var cluster = dev.agartha.registry.AgarthaFlora.block("coconut_cluster");
        var coconut = dev.agartha.registry.AgarthaItems.COCONUT.get();
        java.util.Map<String, java.util.function.Consumer<BlockPos>> ways = new java.util.LinkedHashMap<>();
        ways.put("arrow", p -> shoot(level, p, EntityType.ARROW.create(level, EntitySpawnReason.COMMAND)));
        for (String effect : new String[] {"radiance", "shadow", "ember", "heal", "light"}) {
            ways.put(effect + " bolt", p -> shoot(level, p, new dev.agartha.entity.SpellBolt(level, player, effect, 4F)));
        }
        for (String effect : new String[] {"blast", "shadow", "cleanse"}) {
            ways.put(effect + " area", p -> dev.agartha.vril.GlyphEffects.area(new dev.agartha.vril.SpellCast(level, player,
                    player.getUUID(), "rune", effect, 4F, 0), Vec3.atCenterOf(p).add(1.5, 0, 0), 3, 4F, player));
        }
        ways.put("beam", p -> dev.agartha.world.Coconuts.cross(level, Vec3.atCenterOf(p).subtract(4, 1, 0), Vec3.atCenterOf(p).add(4, 1, 0), player));
        ways.put("nothing", p -> {});
        Set<String> harmless = Set.of("heal bolt", "light bolt", "cleanse area", "nothing");
        JsonObject rows = new JsonObject();
        ways.forEach((way, act) -> {
            level.setBlockAndUpdate(at.above(), Blocks.JUNGLE_LEAVES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            level.setBlockAndUpdate(at, cluster.defaultBlockState());
            act.accept(at);
            boolean down = !level.getBlockState(at).is(cluster);
            int dropped = 0;
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6))) {
                if (item.getItem().is(coconut)) dropped += item.getItem().getCount();
                item.discard();
            }
            rows.addProperty(way, dropped);
            if (down == harmless.contains(way) || down && (dropped < 1 || dropped > 3) || !down && dropped > 0) {
                problems.add(way + " on coconuts: " + (down ? "down, " : "still up, ") + dropped + " dropped");
            }
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        });
        level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
        out.add("coconuts", rows);
    }

    /** From seed on moist farmland, under random ticks. */
    private static void growth(ServerLevel level, BlockPos at, JsonObject out, JsonArray problems) {
        BlastpodBlock crop = (BlastpodBlock) AgarthaBlocks.BLASTPOD.get();
        long total = 0;
        int ripened = 0;
        for (int trial = 0; trial < 20; trial++) {
            plot(level, at);
            level.setBlock(at, crop.defaultBlockState(), 2);
            RandomSource random = RandomSource.create(42 + trial);
            for (int t = 1; t <= 6000; t++) {
                BlockState state = level.getBlockState(at);
                if (!state.is(crop)) break;
                state.randomTick(level, at, random);
                if (age(level, at) == BlastpodBlock.RIPE) {
                    ripened++;
                    total += t;
                    break;
                }
            }
        }
        out.addProperty("trials_ripe", ripened);
        // Each block gets a random tick about once every 4096/3 game ticks at randomTickSpeed 3.
        if (ripened > 0) out.addProperty("approx_minutes_to_ripe", Math.round((double) total / ripened * 4096 / 3 / 20 / 60 * 10) / 10.0);
        if (ripened < 20) problems.add("only " + ripened + " of 20 ripened");
    }

    /** A clear patch of moist farmland on stone. */
    private static void plot(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            level.setBlock(p, (p.getY() < at.getY() - 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, -1, 2))) {
            level.setBlock(p, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7), 2);
        }
    }

    private static int age(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(AgarthaBlocks.BLASTPOD.get()) ? state.getValue(BlockStateProperties.AGE_3) : -1;
    }

    /** Takes up every drop and counts the gunpowder. */
    private static int collect(ServerLevel level, BlockPos at) {
        int powder = 0;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4))) {
            if (drop.getItem().is(Items.GUNPOWDER)) powder += drop.getItem().getCount();
            drop.discard();
        }
        return powder;
    }

    private static JsonObject natural(ServerLevel level, String biome, BlastpodBlock crop) {
        JsonObject out = new JsonObject();
        var key = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("agartha", biome));
        var found = level.findClosestBiome3d(h -> h.is(key), new BlockPos(0, 140, 0), 12000, 64, 32);
        if (found == null) {
            out.addProperty("found", false);
            return out;
        }
        BlockPos centre = found.getFirst();
        out.addProperty("centre", centre.getX() + " " + centre.getZ());
        int columns = 0, plants = 0, suitable = 0;
        var ground = new java.util.TreeMap<String, Integer>();
        for (int x = centre.getX() - HALF; x < centre.getX() + HALF; x++) {
            for (int z = centre.getZ() - HALF; z < centre.getZ() + HALF; z++) {
                var chunk = level.getChunk(x >> 4, z >> 4);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                if (!level.getBiome(new BlockPos(x, top, z)).is(key)) continue;
                columns++;
                if (level.getBlockState(new BlockPos(x, top - 1, z)).is(BlastpodBlock.GROUND)) suitable++;
                for (int y = top - 3; y <= top + 1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).is(crop)) continue;
                    plants++;
                    ground.merge(BuiltInRegistries.BLOCK.getKey(level.getBlockState(p.below()).getBlock()).getPath(), 1, Integer::sum);
                }
            }
        }
        out.addProperty("columns", columns);
        out.addProperty("columns_it_could_stand_on", suitable);
        out.addProperty("plants", plants);
        out.addProperty("plants_per_100_chunks", columns == 0 ? 0 : Math.round(plants * 25600.0 / columns));
        var groundJson = new JsonObject();
        ground.forEach(groundJson::addProperty);
        out.add("ground", groundJson);
        return out;
    }
}
