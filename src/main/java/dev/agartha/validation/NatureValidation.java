package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.entity.wildlife.Plumage;
import dev.agartha.entity.wildlife.SmallWildlife;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.registry.AgarthaFlora;
import dev.agartha.registry.AgarthaFruits;
import dev.agartha.registry.AgarthaWildlife;
import dev.agartha.world.fruit.FruitBlock;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fruits, small animals and small plants in a real Agartha world: whether a planted fruit grows, bears and bears again;
 * whether birds take off, land and flee; and, biome by biome, which plants stand there and which small animals appear in
 * which plumage. {@code agartha.validate.nature_biomes} chooses the biomes. Disposable worlds only.
 */
final class NatureValidation {
    /** Chunks to each side of a biome's sample. */
    private static final int REACH = 2;

    private NatureValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "NatureCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        BlockPos at = new BlockPos(8, level.getMaxBuildHeight() - 61, 8);
        try {
            net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
            player.teleportTo(level, at.getX() + 0.5, at.getY() + 40, at.getZ() + 0.5, 0F, 0F);
            player.hasChangedDimension();  // as the client would say
            long until = System.nanoTime() + 30_000_000_000L;
            server.managedBlock(() -> {
                level.getChunkSource().tick(() -> true, false);
                while (level.getChunkSource().pollTask()) {}  // the server itself leaves these for later while it starts
                return level.isPositionEntityTicking(at) || System.nanoTime() > until;
            });
            if (Boolean.getBoolean("agartha.validate.nature_census_only")) {
                // Every sampled chunk stays loaded, so many biomes take several runs, and those need the plot only once.
            } else if (level.isPositionEntityTicking(at)) {
                out.add("fruits", fruits(level, at, player, problems));
                out.add("animals", animals(level, at, player, problems));
            } else {
                problems.add("the plot's chunk never became entity ticking");
            }
            String biomes = System.getProperty("agartha.validate.nature_biomes", "");
            JsonObject census = new JsonObject();
            for (String biome : biomes.split(",")) if (!biome.isBlank()) census.add(biome, census(level, biome.trim(), player, problems));
            out.add("census", census);
        } finally {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, false);
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        out.add("problems", problems);
        out.addProperty("ok", problems.isEmpty());
        return out;
    }

    // ---- Fruits ----

    private static JsonObject fruits(ServerLevel level, BlockPos at, ServerPlayer player, JsonArray problems) {
        JsonObject out = new JsonObject();
        RandomSource random = RandomSource.create(42);
        for (String fruit : AgarthaFruits.ITEMS.keySet()) {
            JsonObject row = new JsonObject();
            for (Block soil : new Block[] {Blocks.GRASS_BLOCK, Blocks.SAND}) {
                ground(level, at, soil);
                boolean vine = fruit.equals("passionfruit");
                BlockPos spot = vine ? at.above(3) : at;
                if (vine) level.setBlock(at.above(4), Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                String where = fruit + " on " + BuiltInRegistries.BLOCK.getKey(soil).getPath();
                // Planted from the hand.
                ItemStack stack = new ItemStack(AgarthaFruits.ITEMS.get(fruit).get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.setPos(at.getX() + 3.5, at.getY(), at.getZ() + 0.5);
                var hit = vine ? new BlockHitResult(Vec3.atCenterOf(spot).add(0, 0.5, 0), Direction.DOWN, spot.above(), false)
                        : new BlockHitResult(Vec3.atCenterOf(spot).add(0, -0.5, 0), Direction.UP, spot.below(), false);
                player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
                if (level.getBlockState(spot).isAir()) {
                    problems.add(where + " cannot be planted");
                    continue;
                }
                // Saplings become trees under bone meal.
                for (int i = 0; i < 60 && level.getBlockState(spot).getBlock() instanceof net.minecraft.world.level.block.SaplingBlock sapling; i++)
                    ((BonemealableBlock) sapling).performBonemeal(level, random, spot, level.getBlockState(spot));
                if (level.getBlockState(spot).getBlock() instanceof net.minecraft.world.level.block.SaplingBlock) {
                    problems.add(where + " never grew up");
                    continue;
                }
                // Two crops: ripen, pick, bear again.
                for (int crop = 1; crop <= 2; crop++) {
                    int ticks = 0;
                    BlockPos ripe = null;
                    for (; ripe == null && ticks < 4000; ticks++) {
                        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, 0, -6), at.offset(6, 14, 6))) {
                            BlockState state = level.getBlockState(p);
                            if (state.getBlock() instanceof FruitBlock block && block.isRipe(state)) {
                                ripe = p.immutable();
                                break;
                            }
                            if (state.isRandomlyTicking() && !state.is(Blocks.GRASS_BLOCK)) state.randomTick(level, p, random);
                        }
                    }
                    if (ripe == null) {
                        problems.add(where + " bore nothing for crop " + crop);
                        break;
                    }
                    row.addProperty(BuiltInRegistries.BLOCK.getKey(soil).getPath() + "_ticks_" + crop, ticks);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    collect(level, at, fruit);
                    level.getBlockState(ripe).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(ripe), Direction.UP, ripe, false));
                    int got = collect(level, at, fruit);
                    row.addProperty(BuiltInRegistries.BLOCK.getKey(soil).getPath() + "_picked_" + crop, got);
                    if (got < 1) problems.add(where + " gave nothing when picked");
                    BlockState bare = level.getBlockState(ripe);
                    if (!(bare.getBlock() instanceof FruitBlock block) || block.isRipe(bare)) problems.add(where + " is " + bare + " after picking");
                }
            }
            out.add(fruit, row);
        }
        ground(level, at, Blocks.AIR);
        return out;
    }

    private static void ground(ServerLevel level, BlockPos at, Block soil) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-7, -3, -7), at.offset(7, 15, 7)))
            level.setBlock(p, (p.getY() >= at.getY() || soil == Blocks.AIR ? Blocks.AIR : p.getY() < at.getY() - 2 ? Blocks.STONE : soil).defaultBlockState(), 2);
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16))) drop.discard();
    }

    private static int collect(ServerLevel level, BlockPos at, String fruit) {
        int count = 0;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16))) {
            if (drop.getItem().is(AgarthaFruits.ITEMS.get(fruit).get())) count += drop.getItem().getCount();
            drop.discard();
        }
        return count;
    }

    // ---- Animals ----

    private static void tick(ServerLevel level, List<? extends Entity> entities) {
        level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime() + 1);
        for (Entity entity : entities) {
            if (entity.isRemoved()) continue;
            entity.setOldPosAndRot();
            entity.tickCount++;
            entity.tick();
        }
    }

    /** A meadow with a pond and eight little trees, in the air. */
    private static void meadow(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-26, -3, -26), at.offset(26, 30, 26)))
            level.setBlock(p, (p.getY() >= at.getY() ? Blocks.AIR : p.getY() < at.getY() - 1 ? Blocks.STONE
                    : p.getX() - at.getX() > 12 ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        for (int i = 0; i < 8; i++) {
            BlockPos foot = at.offset((int) (Math.cos(i * Math.PI / 4) * 9), 0, (int) (Math.sin(i * Math.PI / 4) * 9));
            for (int y = 0; y < 4; y++) level.setBlock(foot.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
            for (BlockPos p : BlockPos.betweenClosed(foot.offset(-1, 4, -1), foot.offset(1, 4, 1)))
                level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
            level.setBlock(foot.offset(2, 0, 2), Blocks.POPPY.defaultBlockState(), 2);
        }
    }

    private static JsonObject animals(ServerLevel level, BlockPos at, ServerPlayer player, JsonArray problems) {
        JsonObject out = new JsonObject();
        meadow(level, at);
        for (WildlifeKind kind : WildlifeKind.values()) {
            if (!kind.small()) continue;
            JsonObject row = new JsonObject();
            player.setPos(at.getX() + 0.5, at.getY() + 60, at.getZ() + 0.5);
            var flock = new ArrayList<SmallWildlife>();
            for (int i = 0; i < 4; i++) {
                SmallWildlife one = (SmallWildlife) AgarthaWildlife.type(kind).create(level);
                one.moveTo(at.getX() + i, at.getY(), at.getZ() - 2 + i, 0, 0);
                one.setPlumage(i % Plumage.of(kind).size());
                level.addFreshEntity(one);
                flock.add(one);
            }
            // Left alone for two minutes.
            int flying = 0, landings = 0, onLeaves = 0, wet = 0, samples = 0;
            double high = 0, far = 0;
            var was = new boolean[flock.size()];
            for (int t = 0; t < 2400; t++) {
                // As if a player were near: otherwise they stop strolling after five seconds.
                flock.forEach(one -> one.setNoActionTime(0));
                tick(level, flock);
                for (int i = 0; i < flock.size(); i++) {
                    SmallWildlife one = flock.get(i);
                    samples++;
                    if (one.isFlying()) flying++;
                    if (was[i] && one.onGround()) {
                        landings++;
                        if (level.getBlockState(one.getOnPos()).is(Blocks.OAK_LEAVES)) onLeaves++;
                    }
                    was[i] = one.isFlying();
                    if (one.isInWater()) wet++;
                    high = Math.max(high, one.getY() - at.getY());
                    far = Math.max(far, one.position().subtract(Vec3.atCenterOf(at)).horizontalDistance());
                }
            }
            row.addProperty("flying", Math.round(100F * flying / samples) + "%");
            row.addProperty("landings", landings);
            row.addProperty("on_leaves", onLeaves);
            row.addProperty("wet", Math.round(100F * wet / samples) + "%");
            row.addProperty("highest", Math.round(high * 10) / 10.0);
            row.addProperty("farthest", Math.round(far * 10) / 10.0);
            for (SmallWildlife one : flock) {
                if (!one.isAlive()) problems.add(kind.id() + " died on its own at " + one.position());
                else if (one.getHealth() < one.getMaxHealth()) problems.add(kind.id() + " hurt itself");
                if (one.getY() < at.getY() - 8 && far < 24) problems.add(kind.id() + " fell through the ground");
            }
            // Birds that perch spend most of their time on the perch.
            if (kind.way == WildlifeKind.Way.PERCH && (landings < 2 || flying > samples / 2)) problems.add(kind.id() + " flies " + 100 * flying / samples + "% of the time");
            if ((kind.way == WildlifeKind.Way.WADDLE || kind.way == WildlifeKind.Way.WADE) && wet < samples / 50) problems.add(kind.id() + " is hardly ever in the water");

            // Someone walks up to one that sits on the ground.
            SmallWildlife first = (SmallWildlife) AgarthaWildlife.type(kind).create(level);
            level.addFreshEntity(first);
            flock.addFirst(first);
            first.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            first.setDeltaMovement(Vec3.ZERO);
            for (int i = 0; i < 20; i++) {
                first.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                tick(level, List.of(first));
            }
            player.setPos(at.getX() + 3.5, at.getY(), at.getZ() + 0.5);
            double fled = 0;
            int airborne = 0;
            for (int i = 0; i < 100; i++) {
                tick(level, List.of(first));
                fled = Math.max(fled, first.position().distanceTo(player.position()));
                if (first.isFlying()) airborne++;
            }
            row.addProperty("fled_to", Math.round(fled * 10) / 10.0);
            row.addProperty("airborne_ticks", airborne);
            boolean shy = switch (kind.way) {
                case PERCH, SOAR, WADE, NIGHT -> true;
                default -> false;
            };
            if (shy && (airborne < 10 || fled < 6)) problems.add(kind.id() + " did not flee: " + fled + " blocks, " + airborne + " ticks in the air");

            // Its food, its young and what is saved of it.
            var food = BuiltInRegistries.ITEM.getTagOrEmpty(kind.food).iterator();
            if (!food.hasNext()) problems.add(kind.id() + " eats nothing");
            else if (!first.isFood(new ItemStack(food.next()))) problems.add(kind.id() + " refuses its food");
            if (!(first.getBreedOffspring(level, flock.get(1)) instanceof SmallWildlife young) || young.getType() != first.getType())
                problems.add(kind.id() + " has no young");
            flock.forEach(Entity::discard);
            out.add(kind.id(), row);
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-26, -3, -26), at.offset(26, 30, 26))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        return out;
    }

    // ---- What grows and lives where ----

    private static JsonObject census(ServerLevel level, String biome, ServerPlayer player, JsonArray problems) {
        JsonObject out = new JsonObject();
        long start = System.nanoTime();
        var key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", biome));
        var found = level.findClosestBiome3d(h -> h.is(key), new BlockPos(0, 140, 0), 12000, 64, 32);
        if (found == null) {
            out.addProperty("found", false);
            return out;
        }
        BlockPos centre = found.getFirst();
        out.addProperty("centre", centre.getX() + " " + centre.getY() + " " + centre.getZ());
        var plants = new TreeMap<String, Integer>();
        int cx = centre.getX() >> 4, cz = centre.getZ() >> 4, columns = 0;
        boolean cave = biome.equals("azure_caverns") || biome.equals("understory") || biome.equals("dreaming_deep");
        for (int x = (cx - REACH) << 4; x < (cx + REACH + 1) << 4; x++) {
            for (int z = (cz - REACH) << 4; z < (cz + REACH + 1) << 4; z++) {
                var chunk = level.getChunk(x >> 4, z >> 4);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                if (!cave && !level.getBiome(new BlockPos(x, top, z)).is(key)) continue;
                columns++;
                int from = cave ? level.getMinBuildHeight() : top - 40;
                for (int y = from; y <= top + 1; y++) {
                    BlockState state = chunk.getBlockState(new BlockPos(x, y, z));
                    if (state.isAir() || state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) continue;
                    if (state.getBlock() instanceof net.minecraft.world.level.block.BushBlock) {
                        if (state.hasProperty(net.minecraft.world.level.block.DoublePlantBlock.HALF)
                                && state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) continue;
                        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        plants.merge(id.getNamespace().equals("agartha") ? id.getPath() : id.toString(), 1, Integer::sum);
                    }
                }
            }
        }
        out.addProperty("columns", columns);
        JsonObject counts = new JsonObject();
        plants.forEach(counts::addProperty);
        out.add("plants", counts);
        // The natural spawner, with a player some way off.
        MobCategory small = WildlifeKind.DAWN_FINCH.category;
        var seen = new TreeMap<String, Integer>();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ());
        player.setPos(centre.getX() + 0.5, top + 45, centre.getZ() + 0.5);
        var spawned = new ArrayList<Entity>();
        for (int round = 0; round < 40; round++) {
            for (int dx = -REACH; dx <= REACH; dx++) for (int dz = -REACH; dz <= REACH; dz++) {
                Consumer<Entity> note = spawned::add;
                NaturalSpawner.spawnCategoryForChunk(small, level, level.getChunk(cx + dx, cz + dz), (type, pos, chunk) -> true, (mob, chunk) -> note.accept(mob));
            }
        }
        for (Entity entity : spawned) {
            if (entity instanceof SmallWildlife animal) {
                Plumage worn = Plumage.of(animal.kind()).get(animal.plumage());
                seen.merge(animal.kind().id() + "/" + worn.name(), 1, Integer::sum);
                if (level.getBiome(animal.blockPosition()).is(key) && !worn.biomes().contains(biome)) problems.add(biome + ": " + animal.kind().id() + " in " + worn.name());
                if (!level.noCollision(animal)) problems.add(biome + ": " + animal.kind().id() + " spawned inside something at " + animal.blockPosition());
            }
            entity.discard();
        }
        JsonObject animals = new JsonObject();
        seen.forEach(animals::addProperty);
        out.add("animals", animals);
        out.addProperty("ms", (System.nanoTime() - start) / 1_000_000L);
        return out;
    }
}
