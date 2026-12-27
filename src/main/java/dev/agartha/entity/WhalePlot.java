package dev.agartha.entity;

import dev.agartha.network.WhaleDeckEventPayload;
import dev.agartha.network.WhaleDeckPayload;
import dev.agartha.registry.AgarthaBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.WitherRoseBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import javax.annotation.Nullable;

/**
 * One whale's deck as real blocks, in its plot of {@link WhalePlots#LEVEL}: the server's half of a deck. The
 * plot is laid out along the axes whatever way the whale faces, so a deck cell is a block there and vanilla's
 * own code places, uses, ticks and breaks it. {@link #refresh} then copies what changed into the whale's
 * {@link WhaleDeck}, which is what everyone sees, walks on and aims at.
 */
public final class WhalePlot {
    private static final int TICKET_RADIUS = 2;
    /** As short-lived as the ticket of an ender pearl in flight, which 1.21.1 doesn't have. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("agartha_whale_deck", Comparator.comparingLong(ChunkPos::toLong), 40);
    /** Every cell that can hold a block. */
    private static final List<BlockPos> CELLS = new ArrayList<>();

    static {
        for (int y = 0; y < WhaleDeck.HEIGHT; y++)
            for (int x = WhaleDeck.MIN_X; x < WhaleDeck.MAX_X; x++)
                for (int z = WhaleDeck.MIN_Z; z < WhaleDeck.MAX_Z; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (WhaleDeck.inBounds(cell)) CELLS.add(cell);
                }
    }

    /** Someone or something on the whale's back, with its feet in the whale's frame. */
    private record Rider(Entity entity, Vec3 local) {
        AABB box() {
            double half = entity.getBbWidth() / 2;
            return new AABB(local.x - half, local.y, local.z - half, local.x + half, local.y + entity.getBbHeight(), local.z + half);
        }
    }

    private final SkyWhale whale;
    private final ServerLevel level;
    private final int index;
    private final BlockPos origin;
    /** Cells whose block entities have something new to show. */
    private final Set<BlockPos> touched = new LinkedHashSet<>();
    /** Who sleeps in which bed (its head's cell). */
    private final Map<UUID, BlockPos> sleepers = new HashMap<>();
    private List<Rider> riders = List.of();
    private long ridersAt = Long.MIN_VALUE;
    /** While a block is broken: what comes out of it goes to whoever broke it. */
    private @Nullable List<ItemStack> takings;

    private WhalePlot(SkyWhale whale, ServerLevel level, int index) {
        this.whale = whale;
        this.level = level;
        this.index = index;
        this.origin = WhalePlots.origin(index);
    }

    /**
     * The plot of a harnessed whale, laid out on first use with {@code cells} and {@code stores} (a deck saved
     * before decks had plots) and a helm. Null for a whale that another has taken the place of.
     */
    static @Nullable WhalePlot open(SkyWhale whale, ServerLevel at, List<WhaleDeck.Cell> cells, List<WhaleDeck.Store> stores) {
        WhalePlots plots = WhalePlots.of(at.getServer());
        if (plots == null || plots.replaced(whale.getUUID())) return null;
        Integer known = plots.plot(whale.getUUID());
        int index = known != null ? known : plots.allocate(whale.getUUID());
        WhalePlot plot = new WhalePlot(whale, at.getServer().getLevel(WhalePlots.LEVEL), index);
        plot.keepLoaded();
        plot.layFloor();
        WhalePlots.live(index, plot);
        if (known == null) {
            for (WhaleDeck.Cell cell : cells) if (WhaleDeck.inBounds(cell.pos())) plot.set(cell.pos(), cell.state());
            for (WhaleDeck.Store store : stores) {
                if (!(plot.level.getBlockEntity(plot.toPlot(store.pos())) instanceof Container container)) continue;
                for (WhaleDeck.Slot slot : store.slots()) {
                    if (slot.slot() >= 0 && slot.slot() < container.getContainerSize()) container.setItem(slot.slot(), slot.stack().copy());
                }
            }
            plot.layHelm();
        } else {
            // Nobody can still be lying in them.
            for (BlockPos cell : CELLS) {
                BlockState state = plot.level.getBlockState(plot.toPlot(cell));
                if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.OCCUPIED)) plot.set(cell, state.setValue(BedBlock.OCCUPIED, false));
            }
        }
        plot.refresh();
        return plot;
    }

    int index() {
        return index;
    }

    /** The whale is unloaded or gone; its plot stops with it. */
    void close() {
        WhalePlots.gone(index, this);
    }

    /** A plot runs while its whale does. */
    private void keepLoaded() {
        for (int x = -1; x <= 0; x++)
            for (int z = -1; z <= 0; z++) {
                ChunkPos chunk = new ChunkPos((origin.getX() >> 4) + x, (origin.getZ() >> 4) + z);
                // Forced: crops grow though no player is near the plot.
                level.getChunkSource().addRegionTicket(TICKET, chunk, TICKET_RADIUS, chunk, true);
            }
    }

    /**
     * What holds the blocks up and in: barriers for the harness plate, the fin and the open sides, so that sand
     * lies, pistons stop and nothing leaves the deck. The top is closed by a block that, unlike a barrier,
     * lets the chests under it open.
     */
    private void layFloor() {
        if (level.getBlockState(toPlot(new BlockPos(0, -1, 0))).is(Blocks.BARRIER)) return;
        BlockState wall = Blocks.BARRIER.defaultBlockState(), top = Blocks.MOVING_PISTON.defaultBlockState();
        for (int x = WhaleDeck.MIN_X - 1; x <= WhaleDeck.MAX_X; x++)
            for (int y = -1; y <= WhaleDeck.HEIGHT; y++)
                for (int z = WhaleDeck.MIN_Z - 1; z <= WhaleDeck.MAX_Z; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (!WhaleDeck.inBounds(cell)) {
                        level.setBlock(toPlot(cell), y == WhaleDeck.HEIGHT ? top : wall, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
    }

    /** A new harness comes with its helm, near the head, facing ahead. */
    private void layHelm() {
        for (BlockPos cell : CELLS) if (level.getBlockState(toPlot(cell)).is(helm())) return;
        if (!level.getBlockState(toPlot(WhaleDeck.DEFAULT_HELM)).isAir()) return;
        set(WhaleDeck.DEFAULT_HELM, helm().defaultBlockState().setValue(WhaleHelmBlock.FACING, Direction.SOUTH));
    }

    private static Block helm() {
        return AgarthaBlocks.WHALE_HELM.get();
    }

    /** Puts a block on the deck exactly as given, joining nothing up. */
    public void set(BlockPos cell, BlockState state) {
        level.setBlock(toPlot(cell), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    public ServerLevel level() {
        return level;
    }

    // ---- Frames ----

    public BlockPos toPlot(BlockPos cell) {
        return origin.offset(cell);
    }

    private BlockPos toCell(BlockPos pos) {
        return pos.subtract(origin);
    }

    Vec3 toPlot(Vec3 local) {
        return local.add(origin.getX(), origin.getY() - WhaleDeck.DECK_Y, origin.getZ());
    }

    private Vec3 toWorld(Vec3 plot) {
        return whale.frame().toWorld(plot.subtract(origin.getX(), origin.getY() - WhaleDeck.DECK_Y, origin.getZ()));
    }

    // ---- Every tick ----

    void tick() {
        WhalePlots plots = WhalePlots.of(level.getServer());
        if (plots == null || !Integer.valueOf(index).equals(plots.plot(whale.getUUID()))) {
            whale.discard();
            return;
        }
        if (whale.tickCount % 20 == 0) keepLoaded();
        // 1.21.1 stops the block entities of a level nobody has been in for a while.
        level.resetEmptyTime();
        press();
        wake();
        refresh();
    }

    private List<Rider> riders() {
        long now = level.getGameTime();
        if (now != ridersAt) {
            ridersAt = now;
            riders = new ArrayList<>();
            for (Entity entity : whale.level().getEntities(whale, whale.deckBox(), e -> !e.isPassenger()
                    && (e instanceof Player player ? !player.isSpectator() && player.isAlive() : WhaleDeckPhysics.cargo(e)))) {
                Vec3 local = WhaleDeckPhysics.local(entity, whale);
                if (WhaleDeck.aboard(local)) riders.add(new Rider(entity, local));
            }
        }
        return riders;
    }

    void borne(AABB box, Consumer<Entity> found) {
        AABB local = box.move(-origin.getX(), WhaleDeck.DECK_Y - origin.getY(), -origin.getZ());
        for (Rider rider : riders()) if (!rider.entity().isRemoved() && rider.box().intersects(local)) found.accept(rider.entity());
    }

    /** Blocks that answer to being stood in: pressure plates, tripwires, and the ones that hurt. */
    private void press() {
        for (Rider rider : riders()) {
            AABB box = rider.box().deflate(1e-5);
            for (BlockPos cell : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY - WhaleDeck.DECK_Y), Mth.floor(box.minZ),
                    Mth.floor(box.maxX), Mth.floor(box.maxY - WhaleDeck.DECK_Y), Mth.floor(box.maxZ))) {
                BlockState state = whale.deck().get(cell);
                if (state == null || rider.entity().isRemoved()) continue;
                Block block = state.getBlock();
                if (block instanceof BasePressurePlateBlock || block instanceof TripWireBlock || block instanceof CampfireBlock
                        || block instanceof CactusBlock || block instanceof WitherRoseBlock) {
                    // The plot may have moved on since the deck was last copied.
                    BlockPos pos = toPlot(cell);
                    BlockState now = level.getBlockState(pos);
                    if (now.is(block)) now.entityInside(level, pos, rider.entity());
                } else if (block instanceof BaseFireBlock && whale.level() instanceof ServerLevel world) {
                    rider.entity().igniteForSeconds(8);
                    rider.entity().hurt(world.damageSources().inFire(), 1);
                }
            }
        }
    }

    /** Copies what changed in the plot onto the whale, and sends it to everyone who sees the whale. */
    void refresh() {
        WhaleDeck deck = whale.deck();
        List<WhaleDeck.Cell> changed = new ArrayList<>();
        for (BlockPos cell : CELLS) {
            BlockPos pos = toPlot(cell);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LiquidBlock) {
                // Melted ice, an emptied bucket: no deck holds water.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                state = Blocks.AIR.defaultBlockState();
            } else if (state.is(Blocks.MOVING_PISTON) && level.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving) {
                // Shown where it is going.
                state = moving.getMovedState();
            }
            BlockState shown = deck.get(cell);
            if (state.isAir() ? shown == null : state == shown) continue;
            if (state.isAir()) deck.remove(cell);
            else deck.put(cell, state);
            changed.add(new WhaleDeck.Cell(cell, state.isAir() ? Blocks.AIR.defaultBlockState() : state));
            if (state.hasBlockEntity()) touched.add(cell);
        }
        if (changed.isEmpty() && touched.isEmpty()) return;
        List<WhaleDeckPayload.Contents> contents = contents(touched);
        touched.clear();
        if (changed.isEmpty() && contents.isEmpty()) return;
        PacketDistributor.sendToPlayersTrackingEntity(whale, new WhaleDeckPayload(whale.getId(), index, false, changed, contents));
    }

    /** Everything, for someone who has just come to see the whale. */
    void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new WhaleDeckPayload(whale.getId(), index, true, whale.deck().cells(),
                contents(whale.deck().cells().stream().filter(c -> c.state().hasBlockEntity()).map(WhaleDeck.Cell::pos).toList())));
    }

    private List<WhaleDeckPayload.Contents> contents(Iterable<BlockPos> cells) {
        List<WhaleDeckPayload.Contents> out = new ArrayList<>();
        for (BlockPos cell : cells) {
            BlockEntity entity = level.getBlockEntity(toPlot(cell));
            if (entity == null || entity instanceof PistonMovingBlockEntity) continue;
            CompoundTag tag = entity.getUpdateTag(level.registryAccess());
            if (!tag.isEmpty()) out.add(new WhaleDeckPayload.Contents(cell, tag));
        }
        return out;
    }

    void touched(BlockPos pos) {
        BlockPos cell = toCell(pos);
        if (WhaleDeck.inBounds(cell) && level.getBlockState(pos).hasBlockEntity()) touched.add(cell.immutable());
    }

    // ---- What comes out of the plot ----

    void forward(Vec3 at, double range, Packet<?> packet) {
        Vec3 world = toWorld(at);
        Packet<?> out;
        switch (packet) {
            case ClientboundSoundPacket sound -> out = new ClientboundSoundPacket(sound.getSound(), sound.getSource(), world.x, world.y, world.z,
                    sound.getVolume(), sound.getPitch(), sound.getSeed());
            case ClientboundLevelParticlesPacket p -> out = new ClientboundLevelParticlesPacket(p.getParticle(), p.isOverrideLimiter(),
                    world.x, world.y, world.z, p.getXDist(), p.getYDist(), p.getZDist(), p.getMaxSpeed(), p.getCount());
            case ClientboundBlockEventPacket event -> {
                PacketDistributor.sendToPlayersTrackingEntity(whale, new WhaleDeckEventPayload(whale.getId(), WhaleDeckEventPayload.BLOCK,
                        toCell(event.getPos()), event.getB0(), event.getB1()));
                return;
            }
            case ClientboundLevelEventPacket event -> {
                if (event.getType() == 1010 || event.getType() == 1011) {
                    // Records play on as the whale moves, so its viewers follow the jukebox themselves.
                    PacketDistributor.sendToPlayersTrackingEntity(whale, new WhaleDeckEventPayload(whale.getId(),
                            event.getType() == 1010 ? WhaleDeckEventPayload.RECORD : WhaleDeckEventPayload.RECORD_STOPPED,
                            toCell(event.getPos()), event.getData(), 0));
                    return;
                }
                out = new ClientboundLevelEventPacket(event.getType(), BlockPos.containing(toWorld(Vec3.atCenterOf(event.getPos()))), event.getData(), false);
            }
            default -> {
                return;
            }
        }
        level.getServer().getPlayerList().broadcast(null, world.x, world.y, world.z, range, whale.level().dimension(), out);
    }

    void writeOn(ServerPlayer player, SignBlockEntity sign, boolean front) {
        // The sign itself may be new: it goes first.
        refresh();
        PacketDistributor.sendToPlayer(player, new WhaleDeckEventPayload(whale.getId(), WhaleDeckEventPayload.WRITE_SIGN,
                toCell(sign.getBlockPos()), front ? 1 : 0, 0));
    }

    /** An item dropped, arrow shot or TNT lit in the plot appears in its place on the whale. */
    void release(Entity entity) {
        if (takings != null && entity instanceof ItemEntity item) {
            takings.add(item.getItem());
            return;
        }
        // Nothing hangs on a deck: it would hang on air.
        if (entity instanceof HangingEntity) return;
        Vec3 at = toWorld(entity.position()), speed = whale.frame().direction(entity.getDeltaMovement(), false);
        entity.setLevel(whale.level());
        entity.moveTo(at.x, at.y, at.z, entity.getYRot() + whale.getYRot(), entity.getXRot());
        entity.setDeltaMovement(speed);
        whale.level().addFreshEntity(entity);
    }

    /** The whale has died: what its blocks held falls with it, and its plot is cleared. */
    void spill() {
        for (BlockPos cell : CELLS) {
            BlockPos pos = toPlot(cell);
            BlockState state = level.getBlockState(pos);
            if (!state.hasBlockEntity()) continue;
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof ShulkerBoxBlockEntity) Block.dropResources(state, level, pos, entity);
            level.removeBlock(pos, false);
        }
        for (BlockPos cell : CELLS) set(cell, Blocks.AIR.defaultBlockState());
        refresh();
        WhalePlots plots = WhalePlots.of(level.getServer());
        if (plots != null) plots.release(whale.getUUID());
    }

    // ---- Using, building, breaking ----

    /** The player used what they hold, or a bare hand, on a face of a deck cell (y = −1 for the deck itself). */
    void use(ServerPlayer player, BlockPos cell, Direction face, Vec3 at) {
        BlockHitResult hit = new BlockHitResult(toPlot(new Vec3(Mth.clamp(at.x, cell.getX(), cell.getX() + 1),
                Mth.clamp(at.y, WhaleDeck.DECK_Y + cell.getY(), WhaleDeck.DECK_Y + cell.getY() + 1),
                Mth.clamp(at.z, cell.getZ(), cell.getZ() + 1))), face, toPlot(cell), false);
        // As in the world: sneaking with something in hand builds against a block instead of using it.
        boolean usesBlock = cell.getY() >= 0
                && !(player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()));
        // Blocks ask which way the player looks. In the plot that is their view in the whale's frame.
        float yaw = player.getYRot();
        player.setYRot(yaw - whale.getYRot());
        try {
            for (InteractionHand hand : InteractionHand.values()) {
                if (usesBlock && useBlock(player, hand, cell, hit) || useItem(player, hand, hit)) break;
            }
        } finally {
            player.setYRot(yaw);
        }
        refresh();
    }

    private boolean useBlock(ServerPlayer player, InteractionHand hand, BlockPos cell, BlockHitResult hit) {
        BlockState struck = level.getBlockState(hit.getBlockPos());
        if (struck.is(helm())) {
            wakeAll();
            whale.seatHelmsman(player);
            return true;
        }
        if (struck.getBlock() instanceof BedBlock) {
            sleep(player, cell, struck);
            return true;
        }
        ItemInteractionResult result = struck.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
        if (result.consumesAction()) return true;
        return result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION && hand == InteractionHand.MAIN_HAND
                && struck.useWithoutItem(level, player, hit).consumesAction();
    }

    private boolean useItem(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() || !player.mayBuild()) return false;
        // Used without a player, as a dispenser would: with one, the game looks for the block in the player's own level.
        ItemStack stack = player.getAbilities().instabuild ? held.copy() : held;
        if (held.getItem() instanceof BlockItem item) return build(player, hand, item, stack, hit);
        if (!WhaleDeck.worksOnBlocks(held)) return false;
        if (held.getItem() instanceof BoneMealItem) {
            if (!BoneMealItem.applyBonemeal(stack, level, hit.getBlockPos(), null)) return false;
            level.levelEvent(1505, hit.getBlockPos(), 15);
        } else {
            // The off hand: an axe in the main one asks its (missing) player about their shield.
            if (!held.getItem().useOn(new UseOnContext(level, null, InteractionHand.OFF_HAND, stack, hit)).consumesAction()) return false;
            if (stack.isDamageableItem()) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        player.swing(hand, true);
        return true;
    }

    private boolean build(ServerPlayer player, InteractionHand hand, BlockItem item, ItemStack stack, BlockHitResult hit) {
        BlockPlaceContext context = new DeckPlaceContext(level, player, stack, hit);
        BlockPos pos = context.getClickedPos(), cell = toCell(pos);
        if (!WhaleDeck.inBounds(cell) || !context.canPlace()) return true;
        BlockState state = item.getBlock().getStateForPlacement(context);
        if (!WhaleDeck.buildable(state != null ? state : item.getBlock().defaultBlockState())) return refuse(player, "deck_blocked");
        if (state == null) return true;
        if (level.getBlockState(pos).isAir() && whale.deck().size() >= WhaleDeck.MAX_BLOCKS) return refuse(player, "deck_full");
        if (state.is(helm())) {
            if (whale.deck().helm(helm()).isPresent()) return refuse(player, "one_helm");
        }
        // Not into anyone standing there.
        var shape = state.getCollisionShape(level, pos);
        if (!shape.isEmpty()) {
            AABB box = shape.bounds().move(cell.getX(), WhaleDeck.DECK_Y + cell.getY(), cell.getZ());
            for (Rider rider : riders()) if (rider.entity() instanceof LivingEntity && rider.box().intersects(box)) return true;
        }
        if (!item.place(context).consumesAction()) return true;
        // Whichever way its builder stood, the helm looks ahead.
        if (state.is(helm())) set(cell, state.setValue(WhaleHelmBlock.FACING, Direction.SOUTH));
        player.swing(hand, true);
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign && level.getBlockState(pos).getBlock() instanceof SignBlock block) {
            block.openTextEdit(player, sign, true);
        }
        return true;
    }

    private static boolean refuse(Player player, String message) {
        player.displayClientMessage(Component.translatable("message.agartha.sky_whale." + message), true);
        return true;
    }

    /** Takes a block off, whole, into the player's inventory with whatever it held. */
    void breakBlock(ServerPlayer player, BlockPos cell) {
        BlockPos pos = toPlot(cell);
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !player.mayBuild()) return;
        if (state.is(helm())) whale.ejectPassengers();
        BlockEntity entity = level.getBlockEntity(pos);
        List<ItemStack> taken = new ArrayList<>();
        takings = taken;
        try {
            if (!player.getAbilities().instabuild || entity instanceof ShulkerBoxBlockEntity) {
                ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
                tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
                Block.dropResources(state, level, pos, entity, null, tool);
            }
            level.removeBlock(pos, false);
        } finally {
            takings = null;
        }
        for (ItemStack stack : taken) player.getInventory().placeItemBackInInventory(stack);
        level.playSound(null, pos, state.getSoundType(level, pos, null).getBreakSound(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F);
        refresh();
    }

    // ---- Beds ----

    private void sleep(ServerPlayer player, BlockPos cell, BlockState bed) {
        if (player.isSleeping() || !player.isAlive()) return;
        if (bed.getValue(BedBlock.PART) == BedPart.FOOT) cell = cell.relative(bed.getValue(BedBlock.FACING));
        bed = level.getBlockState(toPlot(cell));
        if (!(bed.getBlock() instanceof BedBlock)) return;
        if (whale.isVehicle()) {
            refuse(player, "no_sleep_under_way");
            return;
        }
        if (bed.getValue(BedBlock.OCCUPIED)) {
            player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
            return;
        }
        ServerLevel world = player.serverLevel();
        BlockPos at = BlockPos.containing(WhaleDeckPhysics.bedMiddle(whale, cell));
        // Whether and when one can sleep is the whale's dimension's rule. A bed that moves never sets the spawn point.
        Player.BedSleepingProblem problem = !world.dimensionType().bedWorks() || !world.dimensionType().natural() ? Player.BedSleepingProblem.NOT_POSSIBLE_HERE
                : world.isDay() ? Player.BedSleepingProblem.NOT_POSSIBLE_NOW
                : !player.isCreative() && !world.getEntitiesOfClass(Monster.class, new AABB(at).inflate(8, 5, 8),
                        monster -> monster.isPreventingPlayerRest(player)).isEmpty() ? Player.BedSleepingProblem.NOT_SAFE : null;
        if (problem != null) {
            if (problem.getMessage() != null) player.displayClientMessage(problem.getMessage(), true);
            return;
        }
        // It lies still for its sleepers.
        whale.setDeltaMovement(Vec3.ZERO);
        sleepers.put(player.getUUID(), cell);
        if (player.startSleepInBed(at).left().isPresent()) sleepers.remove(player.getUUID());
        else set(cell, bed.setValue(BedBlock.OCCUPIED, true));
    }

    boolean holdsSleeper(Player player) {
        BlockPos cell = sleepers.get(player.getUUID());
        return cell != null && player.level() == whale.level() && level.getBlockState(toPlot(cell)).getBlock() instanceof BedBlock;
    }

    /** Makes up the beds of those who have got up. */
    private void wake() {
        sleepers.entrySet().removeIf(entry -> {
            if (whale.level().getPlayerByUUID(entry.getKey()) instanceof Player player && player.isSleeping()) return false;
            BlockState bed = level.getBlockState(toPlot(entry.getValue()));
            if (bed.getBlock() instanceof BedBlock) set(entry.getValue(), bed.setValue(BedBlock.OCCUPIED, false));
            return true;
        });
    }

    /** Someone takes the helm: nobody sleeps on a whale under way. */
    private void wakeAll() {
        for (UUID id : List.copyOf(sleepers.keySet())) {
            if (whale.level().getPlayerByUUID(id) instanceof ServerPlayer player && player.isSleeping()) player.stopSleepInBed(true, true);
        }
        wake();
    }

    /** Placing by a player who isn't in the level the block goes to: it carries their view instead of them. */
    private static final class DeckPlaceContext extends BlockPlaceContext {
        private final Vec3 look;
        private final float yaw;
        private final boolean sneaking;

        DeckPlaceContext(Level level, Player player, ItemStack stack, BlockHitResult hit) {
            super(level, null, InteractionHand.OFF_HAND, stack, hit);
            look = player.getLookAngle();
            yaw = player.getYRot();
            sneaking = player.isSecondaryUseActive();
            // Asked again now that it is known whether they sneak.
            replaceClicked = level.getBlockState(hit.getBlockPos()).canBeReplaced(this);
        }

        @Override
        public Direction getNearestLookingDirection() {
            return byView()[0];
        }

        @Override
        public Direction getNearestLookingVerticalDirection() {
            return look.y > 0 ? Direction.UP : Direction.DOWN;
        }

        @Override
        public Direction[] getNearestLookingDirections() {
            Direction[] order = byView();
            if (replaceClicked) return order;
            // The clicked block first, then as they look.
            Direction clicked = getClickedFace().getOpposite();
            Arrays.sort(order, Comparator.comparing(direction -> direction != clicked));
            return order;
        }

        private Direction[] byView() {
            Direction[] order = Direction.values();
            Arrays.sort(order, Comparator.comparingDouble(direction -> -look.dot(Vec3.atLowerCornerOf(direction.getNormal()))));
            return order;
        }

        @Override
        public Direction getHorizontalDirection() {
            return Direction.fromYRot(yaw);
        }

        @Override
        public float getRotation() {
            return yaw;
        }

        @Override
        public boolean isSecondaryUseActive() {
            return sneaking;
        }
    }
}
