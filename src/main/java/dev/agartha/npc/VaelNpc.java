package dev.agartha.npc;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.Agartha;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;

/**
 * A Vael NPC (design §11, §15.7): a person defined by an {@link NpcProfile} (name, skin,
 * dialogue). They can't be hurt or pushed, never despawn, keep near the spot they were placed
 * and turn to talk when used ({@link Dialogues#open}).
 */
public final class VaelNpc extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<String> TEXTURE =
            SynchedEntityData.defineId(VaelNpc.class, EntityDataSerializers.STRING);
    /** How far a Vael NPC strays from where it was placed. */
    public static final int HOME_RADIUS = 5;
    public static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/npc/keeper.png");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation INTERACT = RawAnimation.begin().thenPlay("misc.interact");
    private static final RawAnimation POINT = RawAnimation.begin().thenPlay("misc.point");
    /** How long an NPC keeps pointing after the conversation that asked for the way ends. */
    static final int POINT_LINGER_TICKS = 200;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private ResourceLocation profile = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "keeper");
    /** Game time until which the NPC stands still, facing whoever it talks to. */
    private long talkingUntil;
    /** Game time until which the NPC points at {@link #pointYaw}; held while the conversation lasts. */
    private long pointingUntil;
    private float pointYaw;

    public VaelNpc(EntityType<? extends VaelNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TEXTURE, DEFAULT_TEXTURE.toString());
    }

    public ResourceLocation profile() {
        return profile;
    }

    /** Becomes {@code id}: takes its name and skin (server side). */
    public void setProfile(ResourceLocation id) {
        this.profile = id;
        applyProfile();
    }

    private void applyProfile() {
        if (!(level() instanceof ServerLevel level)) return;
        NpcRegistries.profile(level, profile).ifPresentOrElse(p -> {
            setCustomName(p.name());
            setCustomNameVisible(true);
            entityData.set(TEXTURE, p.texture().toString());
        }, () -> Agartha.LOGGER.warn("Vael NPC {} has an unknown profile {}", getUUID(), profile));
    }

    /** The skin to draw (client side). */
    public ResourceLocation texture() {
        ResourceLocation id = ResourceLocation.tryParse(entityData.get(TEXTURE));
        return id == null ? DEFAULT_TEXTURE : id;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5, 0.002F) {
            @Override
            public boolean canUse() {
                return !isTalking() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    private boolean isTalking() {
        return level().getGameTime() < talkingUntil || isPointing();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        getNavigation().stop();
        getLookControl().setLookAt(player);
        talkingUntil = level().getGameTime() + 200;
        triggerAnim("interact", "greet");
        Dialogues.open(serverPlayer, this);
        return InteractionResult.SUCCESS;
    }

    /** Turns toward ({@code x}, {@code z}) and holds an arm out that way while the conversation
     *  lasts and for {@link #POINT_LINGER_TICKS} after it ends. */
    public void pointAt(double x, double z) {
        pointYaw = (float) (Math.toDegrees(Math.atan2(z - getZ(), x - getX())) - 90.0);
        pointingUntil = Long.MAX_VALUE;
        getNavigation().stop();
        triggerAnim("interact", "point");
    }

    /** Lowers the arm at once (the player asked about something else). */
    public void stopPointing() {
        if (!isPointing()) return;
        pointingUntil = 0;
        stopTriggeredAnim("interact", "point");
    }

    private boolean isPointing() {
        return level().getGameTime() < pointingUntil;
    }

    @Override
    public void tick() {
        super.tick();
        if (pointingUntil != 0 && !isPointing()) stopPointing();
        if (pointingUntil == Long.MAX_VALUE && !Dialogues.inConversation(this))
            pointingUntil = level().getGameTime() + POINT_LINGER_TICKS;
        if (isPointing()) {
            // Override the look goals: body and head face the way she points.
            setYRot(pointYaw);
            setYBodyRot(pointYaw);
            setYHeadRot(pointYaw);
            setXRot(0);
            return;
        }
        if (isTalking() && level() instanceof ServerLevel level) {
            Player near = level.getNearestPlayer(this, 6.0);
            if (near != null) getLookControl().setLookAt(near);
        }
    }

    /** Only the void and commands remove a Vael NPC. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putString("profile", profile.toString());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        ResourceLocation saved = ResourceLocation.tryParse(input.getStringOr("profile", ""));
        if (saved != null) profile = saved;
        applyProfile();
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VaelNpc>(this, "move", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<VaelNpc>(this, "interact", 2, test -> PlayState.STOP)
                .triggerableAnim("greet", INTERACT)
                .triggerableAnim("point", POINT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
