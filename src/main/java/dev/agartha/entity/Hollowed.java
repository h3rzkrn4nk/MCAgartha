package dev.agartha.entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilEvents;
import dev.agartha.vril.VrilField;
import dev.agartha.world.Leylines;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Hollowed (design §10): Vael emptied by the Hollowing. Hostile and drawn to Vril: one senses a
 * player carrying Vril from {@link #SCENT_RANGE} blocks, further than it can see, and walks toward
 * them. Each hit leaves {@link #HIT_CORRUPTION} corruption. Drops Hollowbone. Spawns in the dark
 * of the Hollow biomes ({@code #agartha:hollowbone_biomes} and the Understory), and rarely
 * elsewhere in Agartha, never near a leyline ({@link #checkSpawnRules}).
 */
public class Hollowed extends Monster implements GeoEntity {
    /** How many skins the plain Hollowed comes in. */
    public static final int VARIANTS = 6;
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(Hollowed.class, EntityDataSerializers.INT);
    private static final float ARMED_CHANCE = 0.3F, ARMORED_CHANCE = 0.25F, PIECE_CHANCE = 0.5F;
    /** How far a Hollowed senses a player's Vril, and the least Vril it notices. */
    public static final double SCENT_RANGE = 32.0;
    public static final float SCENT_MIN_VRIL = 10F;
    /** Corruption one hit leaves on a player (stage one is 25%). */
    public static final float HIT_CORRUPTION = 0.01F;
    /** The leyline strength up to which a Hollowed may spawn away from the Hollow biomes. */
    public static final double WILD_MAX_FIELD = 0.15;
    private static final int WILD_SPAWN_CHANCE = 20;
    /** The biomes a Hollowed calls home, where it spawns as before. */
    private static final TagKey<Biome> HOLLOW_BIOMES = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hollowbone_biomes"));
    private static final ResourceKey<Biome> UNDERSTORY = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "understory"));

    /**
     * The usual monster rules in the Hollow biomes (the Understory and the darkest woods and
     * swamps). Away from them, a Hollowed wanders in only in Agartha and only where the leyline
     * field is weak, so it haunts the far country, not the lines. Spawns that are not the world's
     * own (eggs, spawners) keep the plain monster rules.
     */
    public static boolean checkSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return true;
        ServerLevel server = level.getLevel();
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(HOLLOW_BIOMES) || biome.is(UNDERSTORY)) return true;
        if (!server.dimension().equals(VrilField.AGARTHA)) return false;
        // Many Agartha biomes have no other monster in the spawn table to outweigh this entry.
        return random.nextInt(WILD_SPAWN_CHANCE) == 0
                && Leylines.forSeed(server.getSeed()).strength(pos.getX() + 0.5, pos.getZ() + 0.5) <= WILD_MAX_FIELD;
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack.swing");
    private static final RawAnimation CAST = RawAnimation.begin().thenPlay("attack.cast");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    /** Who leads the patrol this one belongs to; a captain leads its own. Null for the ones that wander alone. */
    private @Nullable UUID captain;

    public Hollowed(EntityType<? extends Hollowed> type, Level level) {
        super(type, level);
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, SCENT_RANGE)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, combatGoal());
        goalSelector.addGoal(4, new VrilScentGoal());
        goalSelector.addGoal(5, new MarchGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // A player in the Hollowed burn-out (100% corruption) is one of them for a while: left alone unless they strike.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                target -> !(target instanceof Player p && kin(p))));
    }

    /** Whether the Hollowed take {@code player} for one of their own until struck: in the burn-out, or by the Embrace (Hollow 5). */
    public static boolean kin(Player player) {
        VrilData data = Spells.data(player);
        return data.burntOut() || data.activeTier(dev.agartha.vril.VrilPath.HOLLOW) >= 5;
    }

    /** How this kind fights. Called while the mob is built, so it must not read subclass fields. */
    protected Goal combatGoal() {
        return new MeleeAttackGoal(this, 1.0, false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    /** Which skin this one wears, 0 to {@link #VARIANTS} - 1. */
    public int variant() {
        return entityData.get(VARIANT);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        equip(level.getRandom());
        return result;
    }

    /** A skin, and for some the weapon or armor they still carry from before. */
    protected void equip(RandomSource random) {
        entityData.set(VARIANT, random.nextInt(VARIANTS));
        if (random.nextFloat() < ARMED_CHANCE) {
            Item[] weapons = {Items.STONE_SWORD, Items.STONE_AXE, Items.IRON_SWORD, Items.IRON_AXE};
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapons[random.nextInt(weapons.length)]));
        }
        if (random.nextFloat() < ARMORED_CHANCE) {
            Item[][] sets = {
                    {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
                    {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
                    {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS}};
            Item[] set = sets[random.nextInt(sets.length)];
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            boolean any = false;
            for (int i = 0; i < slots.length; i++) {
                if (random.nextFloat() >= PIECE_CHANCE && (any || i < slots.length - 1)) continue;
                setItemSlot(slots[i], new ItemStack(set[i]));
                any = true;
            }
        }
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putInt("variant", variant());
        output.storeNullable("captain", UUIDUtil.CODEC, captain);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        entityData.set(VARIANT, Math.floorMod(input.getIntOr("variant", 0), VARIANTS));
        captain = input.read("captain", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) triggerAnim("attack", "swing");
        return hit;
    }

    /** Whatever a Hollowed hurts a player with (hands, arrow, bolt or blast) leaves corruption. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof Hollowed
                && !player.getAbilities().instabuild) {
            VrilData data = Spells.data(player);
            data.addCorruption(HIT_CORRUPTION);
            VrilEvents.updateCorruptionEffect(player, data);
            Spells.sync(player);
        }
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !isRemoved() && !dead;
        super.die(source);
        if (first && source.getEntity() instanceof ServerPlayer player) {
            Spells.attune(player, VrilBalance.HOLLOWED_KILL_ATTUNEMENT);
            Spells.sync(player);
        }
    }

    /** The set of sounds this kind uses in place of the common ones, or null. */
    protected @Nullable String voiceName() {
        return null;
    }

    private SoundEvent voice(String sound, SoundEvent common) {
        String name = voiceName();
        return name == null ? common : dev.agartha.registry.AgarthaSounds.voice(name, sound);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return voice("ambient", AgarthaEntities.HOLLOWED_AMBIENT.get());
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt", AgarthaEntities.HOLLOWED_HURT.get());
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return voice("death", AgarthaEntities.HOLLOWED_DEATH.get());
    }

    /** With no target, walk toward the nearest player carrying enough Vril, seen or not. */
    private final class VrilScentGoal extends Goal {
        private @Nullable Player prey;

        VrilScentGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            // A raider has other prey, and a patrol keeps to its captain.
            if (getTarget() != null || tickCount % 40 != 0 || captain != null || dev.agartha.npc.HamletRaids.raider(Hollowed.this)
                    || !(level() instanceof ServerLevel level)) return false;
            prey = level.getNearestPlayer(getX(), getY(), getZ(), SCENT_RANGE,
                    entity -> entity instanceof Player player && !player.isSpectator() && !player.isCreative()
                            && Spells.data(player).vril() >= SCENT_MIN_VRIL);
            return prey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return prey != null && prey.isAlive() && getTarget() == null && !getNavigation().isDone();
        }

        @Override
        public void start() {
            if (prey != null) getNavigation().moveTo(prey, 0.9);
        }

        @Override
        public void stop() {
            prey = null;
        }
    }

    // ---- Patrols ----

    /** Joins the patrol of {@code captain}, or leads it if that is its own. */
    public void march(UUID captain) {
        this.captain = captain;
    }

    private @Nullable Hollowed captain(ServerLevel level) {
        return captain != null && level.getEntity(captain) instanceof Hollowed leader && leader.isAlive() ? leader : null;
    }

    /** What one of a patrol has found, all of it attacks. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (captain == null || captain.equals(getUUID()) || (tickCount + getId()) % 20 != 0) return;
        Hollowed leader = captain(level);
        if (leader == null || leader.distanceToSqr(this) > SCENT_RANGE * SCENT_RANGE) return;
        LivingEntity mine = getTarget(), theirs = leader.getTarget();
        if (mine != null && theirs == null && mine.isAlive()) leader.setTarget(mine);
        else if (mine == null && theirs != null && theirs.isAlive() && !(theirs instanceof Player player && kin(player))) setTarget(theirs);
    }

    /** A captain leads its patrol across the country, from one far point to the next; the others keep close to it. */
    private final class MarchGoal extends Goal {
        private static final int STRIDE = 18;
        private double heading = getRandom().nextDouble() * 2 * Math.PI;
        private int rest, lost;

        MarchGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (captain == null || getTarget() != null || --rest > 0 || !(level() instanceof ServerLevel level)) return false;
            rest = reducedTickDelay(20);
            Hollowed leader = captain(level);
            if (leader == null) {
                // Dead, or only in a chunk that isn't loaded: the patrol waits a while before everyone goes their own way.
                if (level.getEntity(captain) != null || ++lost > 20) captain = null;
                return false;
            }
            lost = 0;
            return leader == Hollowed.this ? stride() : distanceToSqr(leader) > 5 * 5 && getNavigation().moveTo(leader, 0.95);
        }

        /** On in the same direction, more or less. Where the way ends it turns to another. */
        private boolean stride() {
            double way = heading + (getRandom().nextDouble() - 0.5) * 0.7;
            Vec3 far = position().add(Math.cos(way) * STRIDE, 0, Math.sin(way) * STRIDE);
            Vec3 next = LandRandomPos.getPosTowards(Hollowed.this, STRIDE, 7, far);
            if (next != null && getNavigation().moveTo(next.x, next.y, next.z, 0.75)) {
                heading = way;
                return true;
            }
            heading += Math.PI / 2 + getRandom().nextDouble() * Math.PI;
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return captain != null && getTarget() == null && !getNavigation().isDone();
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    // ---- GeckoLib ----

    protected RawAnimation locomotion(boolean moving) {
        return moving ? WALK : IDLE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Hollowed>(this, "move", 4,
                test -> test.setAndContinue(locomotion(test.isMoving()))));
        controllers.add(new AnimationController<Hollowed>(this, "attack", 2, test -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("swing", ATTACK)
                .triggerableAnim("cast", CAST));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
