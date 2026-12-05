package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaParticles;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import javax.annotation.Nullable;

/**
 * Holds the bowl's offering and runs a ritual (design §15.6): started by a caster with a focus,
 * it re-checks its circle and caster every second and completes after the ritual's duration.
 * Its state is saved, so a ritual pauses while the chunk is unloaded and resumes after.
 */
public final class OfferingBowlBlockEntity extends BlockEntity {
    /** How far the caster may stray before the ritual breaks, in blocks. */
    private static final double CASTER_RANGE = 16.0;
    private static final int CHECK_INTERVAL = 20;

    private ItemStack offering = ItemStack.EMPTY;
    private @Nullable ResourceLocation ritual;
    private @Nullable UUID caster;
    private int progress;

    public OfferingBowlBlockEntity(BlockPos pos, BlockState state) {
        super(AgarthaMagic.OFFERING_BOWL_ENTITY.get(), pos, state);
    }

    public ItemStack offering() {
        return offering;
    }

    public boolean running() {
        return ritual != null;
    }

    public void setOffering(ItemStack stack) {
        offering = stack.copyWithCount(Math.min(1, stack.getCount()));
        updateFilled();
        setChanged();
    }

    public ItemStack takeOffering() {
        ItemStack taken = offering;
        offering = ItemStack.EMPTY;
        updateFilled();
        setChanged();
        return taken;
    }

    private void updateFilled() {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        boolean filled = !offering.isEmpty();
        if (state.hasProperty(OfferingBowlBlock.FILLED) && state.getValue(OfferingBowlBlock.FILLED) != filled) {
            level.setBlock(worldPosition, state.setValue(OfferingBowlBlock.FILLED, filled), 3);
        }
        // Tell clients which item lies in the bowl, for its renderer.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    /** A caster uses a focus on the bowl: find the ritual its offering calls for and begin. */
    public boolean tryBegin(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        if (running()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.running"), true);
            return false;
        }
        if (offering.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.empty"), true);
            return false;
        }
        Optional<Holder.Reference<Ritual>> match = serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL)
                .holders().filter(h -> h.value().offering().test(offering)).findFirst();
        if (match.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.no_answer"), true);
            return false;
        }
        Ritual r = match.get().value();
        String problem = check(serverLevel, r);
        if (problem != null) {
            player.displayClientMessage(Component.translatable(problem), true);
            return false;
        }
        VrilData data = Spells.data(player);
        if (!player.getAbilities().instabuild && !data.spend(r.vrilCost())) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.no_vril",
                    Math.round(r.vrilCost())), true);
            return false;
        }
        Spells.sync(player);
        ritual = match.get().key().location();
        caster = player.getUUID();
        progress = 0;
        setChanged();
        serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);
        player.displayClientMessage(Component.translatable("message.agartha.ritual.begun"), true);
        return true;
    }

    void serverTick(ServerLevel serverLevel) {
        if (ritual == null) return;
        Optional<Ritual> found = serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(ritual);
        if (found.isEmpty()) {
            fail(serverLevel, "message.agartha.ritual.no_answer");
            return;
        }
        Ritual r = found.get();
        progress++;
        setChanged();
        double cx = worldPosition.getX() + 0.5, cy = worldPosition.getY() + 0.4, cz = worldPosition.getZ() + 0.5;
        if (progress % 2 == 0) {
            // Three arms of runes spiral in from the circle's edge to the bowl as the ritual deepens.
            double radius = Ritual.RADIUS * (1.0 - 0.85 * progress / r.duration());
            for (int arm = 0; arm < 3; arm++) {
                double angle = progress * 0.18 + arm * (Math.PI * 2 / 3);
                serverLevel.sendParticles(AgarthaParticles.RUNE.get(), cx + Math.cos(angle) * radius, cy + 0.4,
                        cz + Math.sin(angle) * radius, 1, 0.05, 0.1, 0.05, 0.0);
            }
            if (progress % 6 == 0) {
                serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.8, cz, 6, 0.6, 0.3, 0.6, 0.6);
            }
        }
        // Always on the last tick too: completing must find the circle and shrine still intact.
        if (progress % CHECK_INTERVAL == 0 || progress >= r.duration()) {
            ServerPlayer player = casterPlayer(serverLevel);
            if (player == null) {
                fail(serverLevel, "message.agartha.ritual.caster_left");
                return;
            }
            String problem = check(serverLevel, r);
            if (problem != null) {
                fail(serverLevel, problem);
                return;
            }
            // A rising chime each second, so the ritual is heard over the candles.
            float pitch = 0.7F + 0.8F * progress / r.duration();
            serverLevel.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS,
                    1.2F, pitch);
            serverLevel.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS,
                    1.0F, pitch);
        }
        if (progress >= r.duration()) complete(serverLevel, r);
    }

    private @Nullable ServerPlayer casterPlayer(ServerLevel serverLevel) {
        if (caster == null) return null;
        ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(caster);
        if (player == null || player.level() != serverLevel || !player.isAlive()
                || player.distanceToSqr(worldPosition.getCenter()) > CASTER_RANGE * CASTER_RANGE) {
            return null;
        }
        return player;
    }

    /** The translation key of what the circle lacks, or null if the ritual can run. */
    private @Nullable String check(ServerLevel serverLevel, Ritual r) {
        if (r.result() == Ritual.Result.KINDLE_WAYSHRINE) {
            BlockState below = WayshrineBlock.rolled(serverLevel, worldPosition.below());
            if (!below.is(AgarthaMagic.WAYSHRINE.get())) return "message.agartha.ritual.needs_wayshrine";
            if (below.getValue(WayshrineBlock.LIT)) return "message.agartha.ritual.already_lit";
            if (WayshrineBlock.kindlingsLeft(below) == 0) {
                return "message.agartha.ritual.shrine_exhausted";
            }
        }
        if (r.minLeyline() > 0F && VrilField.strength(serverLevel, worldPosition) < r.minLeyline()) {
            return "message.agartha.ritual.needs_leyline";
        }
        Circle circle = circle(serverLevel, worldPosition);
        if (circle.candles() < r.candles()) return "message.agartha.ritual.needs_candles";
        if (circle.crystals() < r.crystals()) return "message.agartha.ritual.needs_crystal";
        return null;
    }

    /** What a ritual circle around a bowl at {@code bowl} holds. */
    public record Circle(int candles, int crystals) {}

    /** Counts the lit candles (each candle in a block) and the Vril Crystal blocks that still hold
     *  charge (a spent crystal no longer answers) in the circle around a bowl at {@code bowl}. */
    public static Circle circle(ServerLevel serverLevel, BlockPos bowl) {
        int candles = 0, crystals = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -Ritual.RADIUS; dx <= Ritual.RADIUS; dx++) {
            for (int dz = -Ritual.RADIUS; dz <= Ritual.RADIUS; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    p.setWithOffset(bowl, dx, dy, dz);
                    BlockState s = serverLevel.getBlockState(p);
                    if (dy >= -1 && dy <= 1 && s.is(BlockTags.CANDLES) && s.hasProperty(CandleBlock.LIT)
                            && s.getValue(CandleBlock.LIT)) {
                        candles += s.hasProperty(CandleBlock.CANDLES) ? s.getValue(CandleBlock.CANDLES) : 1;
                    } else if (VrilCrystalBlock.charged(s)) {
                        crystals++;
                    }
                }
            }
        }
        return new Circle(candles, crystals);
    }

    /** How far the running ritual has come, 0..1; 0 when none runs. */
    public float progress(ServerLevel serverLevel) {
        if (ritual == null) return 0F;
        return serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(ritual)
                .map(r -> Math.clamp((float) progress / r.duration(), 0F, 1F)).orElse(0F);
    }

    private void fail(ServerLevel serverLevel, String reason) {
        ServerPlayer player = caster == null ? null : serverLevel.getServer().getPlayerList().getPlayer(caster);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.failed",
                    Component.translatable(reason)));
        }
        serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.9F);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 40, 0.4, 0.3, 0.4, 0.02);
        serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 0.2, z, 8, 0.2, 0.1, 0.2, 0.01);
        serverLevel.sendParticles(ParticleTypes.SMOKE, x, y, z, 30, 0.8, 0.3, 0.8, 0.02);
        // A broken ritual burns the offering.
        if (!offering.isEmpty()) {
            offering = ItemStack.EMPTY;
            updateFilled();
        }
        stop();
    }

    private void complete(ServerLevel serverLevel, Ritual r) {
        ServerPlayer player = casterPlayer(serverLevel);
        if (player == null) {
            fail(serverLevel, "message.agartha.ritual.caster_left");
            return;
        }
        if (r.result() == Ritual.Result.KINDLE_WAYSHRINE) {
            BlockPos shrine = worldPosition.below();
            BlockState below = WayshrineBlock.rolled(serverLevel, shrine);
            int kindlings = Math.min(VrilBalance.MAX_KINDLINGS_PER_SHRINE, below.getValue(WayshrineBlock.KINDLINGS) + 1);
            serverLevel.setBlock(shrine, below.setValue(WayshrineBlock.LIT, true)
                    .setValue(WayshrineBlock.KINDLINGS, kindlings), 3);
            kindlingBurst(serverLevel, shrine);
            serverLevel.playSound(null, shrine, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.0F);
            serverLevel.playSound(null, shrine, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
            serverLevel.playSound(null, shrine, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.7F);
            Spells.onKindling(player, r.attunement(), serverLevel, shrine);
            int left = VrilBalance.kindlingsLeft(kindlings, below.getValue(WayshrineBlock.LIMIT));
            player.sendSystemMessage(left == 0
                    ? Component.translatable("message.agartha.ritual.last_kindling")
                    : Component.translatable("message.agartha.ritual.kindlings_left", left));
        }
        offering = ItemStack.EMPTY;
        updateFilled();
        stop();
    }

    /** The shrine waking: a tall pillar of light, rune rings racing outward across the circle,
     *  a fountain of sparks and motes. Sent with the long-range flag so it shows from afar. */
    private static void kindlingBurst(ServerLevel level, BlockPos shrine) {
        double x = shrine.getX() + 0.5, y = shrine.getY() + 1.0, z = shrine.getZ() + 0.5;
        // Pillar: light shafts and end rods climbing well above the shrine.
        level.sendParticles(AgarthaParticles.LIGHT_SHAFT.get(), x, y + 3.0, z, 160, 0.35, 3.0, 0.35, 0.02);
        level.sendParticles(ParticleTypes.END_ROD, x, y + 0.5, z, 80, 0.15, 0.4, 0.15, 0.25);
        // Rings of runes expanding outward over the ritual circle and beyond.
        for (int ring = 1; ring <= 5; ring++) {
            int points = 16 + ring * 8;
            double speed = 0.08 + ring * 0.05;
            for (int i = 0; i < points; i++) {
                double a = i * Math.PI * 2 / points;
                level.sendParticles(AgarthaParticles.RUNE.get(), x + Math.cos(a) * 0.6,
                        y + 0.1 + ring * 0.15, z + Math.sin(a) * 0.6, 0, Math.cos(a), 0.02, Math.sin(a), speed);
            }
        }
        // Fountain: sparks and motes thrown up and out, falling back around the circle.
        level.sendParticles(AgarthaParticles.LEYLINE_SPARK.get(), x, y + 1.0, z, 120, 1.2, 1.5, 1.2, 0.12);
        level.sendParticles(AgarthaParticles.MOTE.get(), x, y + 1.5, z, 100, 2.0, 1.5, 2.0, 0.05);
        level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), x, y + 1.0, z, 60, 1.5, 1.0, 1.5, 0.08);
    }

    private void stop() {
        ritual = null;
        caster = null;
        progress = 0;
        setChanged();
    }

    /** Drops the offering when the bowl is broken; called from {@link OfferingBowlBlock#onRemove}. */
    public void dropOffering(BlockPos pos) {
        if (level != null && !offering.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, offering);
            offering = ItemStack.EMPTY;
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        ValueOutput output = new ValueOutput(tag, registries);
        super.saveAdditional(tag, registries);
        output.store("offering", ItemStack.OPTIONAL_CODEC, offering);
        output.storeNullable("ritual", ResourceLocation.CODEC, ritual);
        output.storeNullable("caster", UUIDUtil.CODEC, caster);
        output.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        ValueInput input = new ValueInput(tag, registries);
        super.loadAdditional(tag, registries);
        offering = input.read("offering", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        ritual = input.read("ritual", ResourceLocation.CODEC).orElse(null);
        caster = input.read("caster", UUIDUtil.CODEC).orElse(null);
        progress = Math.max(0, input.getIntOr("progress", 0));
    }
}
