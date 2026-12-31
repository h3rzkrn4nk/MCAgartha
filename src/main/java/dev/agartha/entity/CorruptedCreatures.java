package dev.agartha.entity;

import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.dinosaur.Dinosaur;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.SeaWildlife;
import dev.agartha.npc.HamletRaids;
import dev.agartha.quest.Endings;
import dev.agartha.quest.SunStages;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaSounds;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilField;
import dev.agartha.vril.VrilPath;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

/** A one-time roll on new wildlife, never a contagion or an extra spawn. */
public final class CorruptedCreatures {
    private static final String PENDING = "agartha:check_corruption";
    private static final ResourceLocation HASTE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "corrupted_haste");
    private static final TagKey<Biome> DARK = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hollowbone_biomes"));
    private static final int RANGE = 96;
    private static final int CHUNK_LIMIT = 2, AREA_LIMIT = 4;
    private static final int ELITE = 2;

    private CorruptedCreatures() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CorruptedCreatures::onSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CorruptedCreatures::onDeath);
    }

    private static boolean eligible(Entity entity) {
        return entity instanceof Dinosaur || entity instanceof LandWildlife animal && !animal.kind().small() || entity instanceof SeaWildlife;
    }

    public enum Marking { NONE, PRIMARY, ALTERNATE, ELITE }

    /** Both clients see the same pattern after a reload without another attachment or a random roll each frame. */
    static Marking marking(UUID id, int rank) {
        if (rank <= 0) return Marking.NONE;
        if (rank == ELITE) return Marking.ELITE;
        return (id.hashCode() & 1) == 0 ? Marking.PRIMARY : Marking.ALTERNATE;
    }

    public static Marking marking(Entity entity) {
        if (!(entity instanceof AbstractIllager || eligible(entity)) || !entity.hasData(AgarthaAttachments.CREATURE_CORRUPTION))
            return Marking.NONE;
        return marking(entity.getUUID(), entity.getData(AgarthaAttachments.CREATURE_CORRUPTION));
    }

    public static boolean isCorrupted(Entity entity) {
        return marking(entity) != Marking.NONE;
    }

    /** Worldgen may run on a worker. Wait until the animal ticks in the live level to look for players. */
    private static void onSpawn(FinalizeSpawnEvent event) {
        if ((event.getSpawnType() == MobSpawnType.NATURAL || event.getSpawnType() == MobSpawnType.CHUNK_GENERATION)
                && eligible(event.getEntity()) && event.getLevel().getLevel().dimension().equals(Agartha.AGARTHA_LEVEL))
            event.getEntity().getPersistentData().putBoolean(PENDING, true);
    }

    /** The normal melee goals already know how to use horns and teeth. */
    public static void addHostility(Animal animal, Predicate<LivingEntity> canChase) {
        animal.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(animal, Player.class, 10, true, false,
                canChase) {
            @Override
            public boolean canUse() {
                return isCorrupted(animal) && !animal.isBaby() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return isCorrupted(animal) && super.canContinueToUse();
            }
        });
    }

    public static void tick(Mob animal) {
        if (!eligible(animal) || !animal.isAlive()) return;
        if (animal.level() instanceof ServerLevel level) {
            if ((animal.tickCount == 1 || animal.tickCount % 40 == 0) && animal.getPersistentData().contains(PENDING))
                roll(level, animal);
        } else motes(animal);
    }

    public static void motes(Mob mob) {
        Marking mark = marking(mob);
        if (mark == Marking.NONE || mob.tickCount % (mark == Marking.ELITE ? 2 : 5) != 0) return;
        var particle = mark == Marking.ELITE && mob.tickCount % 4 == 0
                ? AgarthaMagic.SPELL_LIGHT.get() : AgarthaMagic.SPELL_SHADOW.get();
        mob.level().addParticle(particle, mob.getRandomX(0.7), mob.getRandomY(),
                mob.getRandomZ(0.7), 0, 0.025, 0);
    }

    static float chance(int stage, int sun, boolean dark, boolean field) {
        if (stage < 2) return 0F;
        float base = stage == 2 ? 0.12F : stage == 3 ? 0.27F : 0.42F;
        return base + sun * 0.02F + (dark ? 0.06F : 0) + (field ? 0.12F : 0);
    }

    private static void roll(ServerLevel level, Mob animal) {
        int stage = -1;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(animal) > RANGE * RANGE) continue;
            VrilData data = Spells.data(player);
            stage = Math.max(stage, data.burntOut() ? 4 : data.stage());
        }
        if (stage < 0) return;
        animal.getPersistentData().remove(PENDING);
        if (stage < 2 || animal.isBaby() || animal.hasCustomName() || animal.isPersistenceRequired() || animal.isLeashed()
                || level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING) || !level.dimension().equals(Agartha.AGARTHA_LEVEL)) return;
        BlockPos pos = animal.blockPosition();
        Holder<Biome> biome = level.getBiome(pos);
        int sun = Endings.sun(level.getServer()).isEmpty() ? SunStages.stage(level.getServer()) : 0;
        boolean field = VrilField.corruptionField(level, pos) > 0 || HamletRaids.underAttack(level, pos);
        if (animal.getRandom().nextFloat() >= chance(stage, sun, biome.is(DARK), field)) return;
        var local = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(48, level.getHeight(), 48),
                other -> eligible(other) && other.isAlive() && isCorrupted(other));
        if (local.size() >= AREA_LIMIT || local.stream().filter(other -> other.chunkPosition().equals(animal.chunkPosition()))
                .count() >= CHUNK_LIMIT) return;
        if (!level.getData(AgarthaAttachments.CORRUPTION_BUDGET).admit(biome, pos, stage, level.getGameTime())) return;

        int rank = stage == 4 && animal.getRandom().nextInt(12) == 0 ? ELITE : 1;
        corrupt(animal, rank);
        level.playSound(null, pos, AgarthaSounds.cue("spell.omen"), SoundSource.HOSTILE, 0.55F, 0.8F);
    }

    /** Raid illagers are event spawns. Their equipment and loot still come from their own type. */
    public static void corruptRaider(AbstractIllager mob) {
        corrupt(mob, 1);
    }

    private static void corrupt(Mob mob, int rank) {
        mob.setData(AgarthaAttachments.CREATURE_CORRUPTION, rank);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).addPermanentModifier(new AttributeModifier(HASTE,
                rank == ELITE ? 0.25 : 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** One small pack per biome in each 64-block square per minute. Owned by the level. */
    public static final class Budget {
        private record Area(Holder<Biome> biome, int x, int z) {}
        private record Pack(long until, int size) {}
        private final Map<Area, Pack> packs = new HashMap<>();

        boolean admit(Holder<Biome> biome, BlockPos pos, int stage, long now) {
            packs.values().removeIf(p -> p.until <= now);
            Area key = new Area(biome, pos.getX() >> 6, pos.getZ() >> 6);
            Pack pack = packs.getOrDefault(key, new Pack(now + 1200, 0));
            if (pack.size >= stage - 1) return false;
            packs.put(key, new Pack(pack.until, pack.size + 1));
            return true;
        }
    }

    /** Keep the animal's UUID, health, herd, age and harvest state. Clear the last attacker's revenge too. */
    public static boolean cleanse(LivingEntity target, @Nullable ServerPlayer caster) {
        if (!(target instanceof Mob mob) || !mob.isAlive() || !isCorrupted(mob)
                || !(mob.level() instanceof ServerLevel level)) return false;
        int rank = mob.getData(AgarthaAttachments.CREATURE_CORRUPTION);
        mob.removeData(AgarthaAttachments.CREATURE_CORRUPTION);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(HASTE);
        // An ordinary illager remains a raider. Removing the curse does not also pay out its loot.
        if (eligible(mob)) {
            mob.setTarget(null);
            mob.setLastHurtByMob(null);
            mob.getNavigation().stop();
        }
        level.sendParticles(Spells.particleFor("cleanse"), mob.getX(), mob.getY(0.5), mob.getZ(),
                24, 0.5, 0.45, 0.5, 0.03);
        if (caster != null) reward(caster, rank);
        return true;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (isCorrupted(event.getEntity()) && event.getSource().getEntity() instanceof ServerPlayer player)
            reward(player, event.getEntity().getData(AgarthaAttachments.CREATURE_CORRUPTION));
    }

    private static void reward(ServerPlayer player, int rank) {
        VrilData data = Spells.data(player);
        if (!data.claimCreatureReward(player.level().getGameTime() / 24000L)) return;
        boolean hollow = data.active(VrilPath.HOLLOW);
        if (!hollow) {
            Spells.attune(player, 1);
            Spells.sync(player);
        }
        int shards = (hollow ? 1 : 0) + (rank == ELITE ? 1 : 0);
        if (shards > 0) player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaMagic.HOLLOWBONE_SHARD.get(), shards));
    }
}
