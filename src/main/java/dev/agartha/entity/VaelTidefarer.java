package dev.agartha.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import dev.agartha.registry.AgarthaSeafaring;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A ship for five and a hold of cargo. It isn't rowed: forward lets the sail down a step (furled, half, full) and back
 * takes it in, and the ship then keeps its way with nobody touching the oars. It gathers speed slowly, turns wide, and
 * at full sail outruns a boat, though not the Spirit Skiff. Any player aboard may take the helm if it is free.
 */
public final class VaelTidefarer extends AbstractBoat implements GeoEntity, HasCustomInventoryScreen, ContainerEntity {
    public static final int SEATS = 5, HOLD = 54;
    /** The pull of each sail setting, a tick. Water leaves nine tenths of a boat's way, so it settles at ten times this:
     *  about 4.5 and 11 blocks a second (a boat makes 8, the Skiff 15). */
    public static final float[] PULL = {0F, 0.025F, 0.06F};
    /** How much of the difference to that pull the ship makes up each tick. */
    private static final float GATHER = 0.03F;
    /** Degrees a tick at the helm, standing still and at full speed. */
    private static final float TURN = 0.6F, TURN_UNDER_WAY = 1.3F;
    /** Damage it takes, of what a boat would. */
    private static final float STURDY = 0.4F;
    /** Where the crew sit, in blocks: to the side, up and ahead of the middle. The first is the helm. */
    private static final Vec3[] SEAT = {new Vec3(0.44, 1.125, -1.84), new Vec3(0.69, 1.125, 0.78), new Vec3(-0.69, 1.125, 0.78),
            new Vec3(0.69, 1.125, -0.78), new Vec3(-0.69, 1.125, -0.78)};
    private static final RawAnimation FLOAT = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation[] SAILS = {RawAnimation.begin().thenLoop("sail.furled"), RawAnimation.begin().thenLoop("sail.half"),
            RawAnimation.begin().thenLoop("sail.full")};

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private NonNullList<ItemStack> cargo = NonNullList.withSize(HOLD, ItemStack.EMPTY);
    private @Nullable ResourceKey<LootTable> lootTable;
    private long lootTableSeed;

    // The helmsman's client steers; these are only its own.
    private int set;
    private boolean heldUp, heldDown;
    private int rudder;
    private float way, turn;

    public VaelTidefarer(EntityType<? extends VaelTidefarer> type, Level level) {
        super(type, level, () -> AgarthaSeafaring.VAEL_TIDEFARER_ITEM.get());
    }

    // ---- Sailing ----

    @Override
    public void setInput(boolean left, boolean right, boolean up, boolean down) {
        if (up && !heldUp && !down) set = Math.min(PULL.length - 1, set + 1);
        boolean backing = down && (set == 0 && (!heldDown || way < 0.001F));
        if (down && !heldDown && !up) set = Math.max(0, set - 1);
        heldUp = up;
        heldDown = down;
        rudder = (right ? 1 : 0) - (left ? 1 : 0);
        super.setInput(false, false, false, backing);
    }

    /** How much sail is set: 0 furled, 1 half, 2 full. */
    public int sail() {
        return (getPaddleState(0) ? 1 : 0) + (getPaddleState(1) ? 2 : 0);
    }

    /** It has no paddles, so their two switches, which the game already sends both ways, carry the sail. */
    @Override
    public void setPaddleState(boolean left, boolean right) {
        if (level().isClientSide()) {
            if (isLocalInstanceAuthoritative()) super.setPaddleState((set & 1) != 0, (set & 2) != 0);
            return;
        }
        int before = sail();
        super.setPaddleState(left, right && !left);
        if (before != sail()) {
            level().playSound(null, blockPosition(), sail() > before ? SoundEvents.WOOL_PLACE : SoundEvents.WOOL_BREAK, SoundSource.NEUTRAL, 1F, 0.7F);
        }
    }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            if (isLocalInstanceAuthoritative() && getControllingPassenger() instanceof Player) {
                steer();
            } else {
                set = rudder = 0;
                way = turn = 0F;
                heldUp = heldDown = false;
            }
        }
        super.tick();
        if (level().isClientSide()) wake();
    }

    private void steer() {
        boolean afloat = isInWater() && !isUnderWater();
        way += ((afloat ? PULL[set] : 0F) - way) * GATHER;
        double speed = getDeltaMovement().horizontalDistance();
        float goal = afloat ? rudder * (TURN + TURN_UNDER_WAY * (float) Math.min(1.0, speed / 0.6)) : 0F;
        turn += (goal - turn) * 0.12F;
        setYRot(getYRot() + turn);
        if (afloat && way > 0.0005F) {
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            setDeltaMovement(getDeltaMovement().add(-Mth.sin(yaw) * way, 0, Mth.cos(yaw) * way));
        }
    }

    /** Foam at the bow and astern once it has some way on. */
    private void wake() {
        double speed = Math.hypot(getX() - xo, getZ() - zo);
        if (speed < 0.12 || !isInWater() || random.nextFloat() > speed * 2.5) return;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 bow = new Vec3(side * 0.9, 0.65, 1.7).yRot(-getYRot() * Mth.DEG_TO_RAD).add(position());
            level().addParticle(ParticleTypes.SPLASH, bow.x, bow.y, bow.z, 0, 0.1, 0);
        }
        Vec3 stern = new Vec3((random.nextDouble() - 0.5) * 1.6, 0.62, -2.5).yRot(-getYRot() * Mth.DEG_TO_RAD).add(position());
        level().addParticle(ParticleTypes.BUBBLE_POP, stern.x, stern.y, stern.z, 0, 0.02, 0);
    }

    // ---- Crew ----

    @Override
    protected int getMaxPassengers() {
        return SEATS;
    }

    /** The first player aboard has the helm, whoever else boarded before. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        for (Entity passenger : getPassengers()) if (passenger instanceof Player player) return player;
        return null;
    }

    /** Animals may walk aboard; monsters may not. */
    @Override
    public boolean hasEnoughSpaceFor(Entity entity) {
        return !(entity instanceof Enemy) && super.hasEnoughSpaceFor(entity);
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return SEAT[0].y;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        Entity helmsman = getControllingPassenger();
        int seat = 0;
        if (passenger != helmsman) {
            for (Entity other : getPassengers()) {
                if (other == helmsman) continue;
                seat++;
                if (other == passenger) break;
            }
        }
        return SEAT[Math.min(seat, SEAT.length - 1)].yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        if (turn != 0F && !passenger.is(EntityTypeTags.CAN_TURN_IN_BOATS)) {
            passenger.setYRot(passenger.getYRot() + turn);
            passenger.setYHeadRot(passenger.getYHeadRot() + turn);
            clampRotation(passenger);
        }
    }

    @Override
    protected @Nullable SoundEvent getPaddleSound() {
        return null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return super.hurtServer(level, source, damage * STURDY);
    }

    // ---- Hold ----

    /** Sneaking opens the hold; so does the inventory key aboard. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        InteractionResult result = super.interact(player, hand, at);
        if (result != InteractionResult.PASS || canAddPassenger(player) && !player.isSecondaryUseActive()) return result;
        InteractionResult opened = interactWithContainerVehicle(player);
        if (opened.consumesAction() && !player.level().isClientSide()) gameEvent(GameEvent.CONTAINER_OPEN, player);
        return opened;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        player.openMenu(this);
        if (!player.level().isClientSide()) gameEvent(GameEvent.CONTAINER_OPEN, player);
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (lootTable != null && player.isSpectator()) return null;
        unpackChestVehicleLootTable(inventory.player);
        return ChestMenu.sixRows(id, inventory, this);
    }

    @Override
    protected void destroy(ServerLevel level, DamageSource source) {
        destroy(level, getDropItem());
        chestVehicleDestroyed(source, level, this);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide() && reason.shouldDestroy()) Containers.dropContents(level(), this, this);
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        addChestVehicleSaveData(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        readChestVehicleSaveData(input);
    }

    @Override
    public void clearContent() {
        clearChestVehicleContent();
    }

    @Override
    public int getContainerSize() {
        return HOLD;
    }

    @Override
    public ItemStack getItem(int slot) {
        return getChestVehicleItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        return removeChestVehicleItem(slot, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return removeChestVehicleItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        setChestVehicleItem(slot, stack);
    }

    @Override
    public @Nullable SlotAccess getSlot(int slot) {
        return getChestVehicleSlot(slot);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return isChestVehicleStillValid(player);
    }

    @Override
    public void stopOpen(ContainerUser user) {
        level().gameEvent(GameEvent.CONTAINER_CLOSE, position(), GameEvent.Context.of(user.getLivingEntity()));
    }

    @Override
    public @Nullable ResourceKey<LootTable> getContainerLootTable() {
        return lootTable;
    }

    @Override
    public void setContainerLootTable(@Nullable ResourceKey<LootTable> table) {
        lootTable = table;
    }

    @Override
    public long getContainerLootTableSeed() {
        return lootTableSeed;
    }

    @Override
    public void setContainerLootTableSeed(long seed) {
        lootTableSeed = seed;
    }

    @Override
    public NonNullList<ItemStack> getItemStacks() {
        return cargo;
    }

    @Override
    public void clearItemStacks() {
        cargo = NonNullList.withSize(HOLD, ItemStack.EMPTY);
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VaelTidefarer>("float", 0, test -> test.setAndContinue(FLOAT)));
        controllers.add(new AnimationController<VaelTidefarer>("sail", 12, test -> test.setAndContinue(SAILS[Math.min(2, sail())])));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
