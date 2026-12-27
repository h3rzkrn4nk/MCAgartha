package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.world.structure.FactionHubs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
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
 * Holds the bowl's offerings and runs a ritual (design §15.6): started by a caster with a focus,
 * it re-checks its circle and caster every second and completes after the ritual's duration.
 * Its state is saved, so a ritual pauses while the chunk is unloaded and resumes after.
 */
public final class OfferingBowlBlockEntity extends BlockEntity {
    /** How far the caster may stray before the ritual breaks, in blocks. */
    private static final double CASTER_RANGE = 16.0;
    private static final int CHECK_INTERVAL = 20;
    private static final com.mojang.serialization.Codec<Map<String, Long>> PLACE_COOLDOWNS =
            com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.LONG);

    /** Kinds of item the bowl holds at once, and how many of each. */
    public static final int MAX_KINDS = 4, MAX_EACH = 8;

    /** The bowl's contents: up to {@link #MAX_KINDS} stacks, in the order they were added. */
    private final List<ItemStack> stacks = new ArrayList<>();
    private @Nullable ResourceLocation ritual;
    private @Nullable UUID caster;
    private int progress;
    /** Health still to take for a ritual with a blood price, in half-hearts. */
    private float bloodLeft;
    /** A puzzle bowl whose door has opened: it no longer answers for any door (PuzzleDoors). */
    private boolean doorOpened;
    /** Per-place cooldowns: ritual id → game time it is ready again. */
    private final Map<String, Long> placeCooldowns = new HashMap<>();

    public OfferingBowlBlockEntity(BlockPos pos, BlockState state) {
        super(AgarthaMagic.OFFERING_BOWL_ENTITY.get(), pos, state);
    }

    /** The first offering in the bowl, or empty. */
    public ItemStack offering() {
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.getFirst();
    }

    /** Everything in the bowl. Do not modify. */
    public List<ItemStack> stacks() {
        return java.util.Collections.unmodifiableList(stacks);
    }

    public boolean running() {
        return ritual != null;
    }

    /** The running ritual's id, as cooldowns key it; empty when none runs. */
    String ritualKey() {
        return ritual == null ? "" : ritual.toString();
    }

    public void setOffering(ItemStack stack) {
        stacks.clear();
        if (!stack.isEmpty()) stacks.add(stack.copyWithCount(Math.min(capacity(stack), stack.getCount())));
        updateFilled();
        setChanged();
    }

    /** The normal stack limit, with the shrine's roll limit applied to its waking ingredients. */
    public int capacity(ItemStack stack) {
        if (!(level instanceof ServerLevel serverLevel)) return MAX_EACH;
        BlockState below = level.getBlockState(worldPosition.below());
        ShrineType shrine = WayshrineBlock.typeOf(below);
        if (shrine == null || below.getValue(WayshrineBlock.LIT) || WayshrineBlock.unlimited(below)) return MAX_EACH;

        int rolls = WayshrineBlock.limitRolled(below) ? 1 : VrilBalance.MAX_OFFERING;
        return serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders()
                .map(Holder::value)
                .filter(r -> r.result() == Ritual.Result.KINDLE_WAYSHRINE && r.extra().focus().wakes() == shrine
                        && r.offering().filter(ingredient -> ingredient.test(stack)).isPresent())
                .mapToInt(r -> Math.max(rolls, r.extra().offeringCount()))
                .max().orElse(MAX_EACH);
    }

    /** Adds one of {@code stack} to the bowl: onto a stack of the same item, or as a new kind.
     *  Returns how many of that item now lie in the bowl, or 0 if it did not fit. */
    /** Whether this bowl's puzzle door has opened. */
    public boolean doorOpened() {
        return doorOpened;
    }

    public void markDoorOpened() {
        doorOpened = true;
        setChanged();
    }

    public int add(ItemStack stack) {
        if (running() || stack.isEmpty()) return 0;
        for (ItemStack s : stacks) {
            if (ItemStack.isSameItemSameComponents(s, stack)) {
                if (s.getCount() >= capacity(stack)) return 0;
                s.grow(1);
                updateFilled();
                setChanged();
                return s.getCount();
            }
        }
        if (stacks.size() >= MAX_KINDS) return 0;
        stacks.add(stack.copyWithCount(1));
        updateFilled();
        setChanged();
        return 1;
    }

    /** Takes the last kind put in (all of it). */
    public ItemStack takeOffering() {
        if (stacks.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = stacks.removeLast();
        updateFilled();
        setChanged();
        return taken;
    }

    /** Consumes up to {@code count} matching items from an idle bowl and returns the number taken. */
    public int consumeOfferings(Predicate<ItemStack> matches, int count) {
        if (running()) return 0;
        int consumed = take(matches, count);
        if (consumed > 0) {
            stacks.removeIf(ItemStack::isEmpty);
            updateFilled();
            setChanged();
        }
        return consumed;
    }

    private boolean glows(ServerLevel serverLevel) {
        var puzzle = dev.agartha.world.puzzle.PuzzleDoors.answers(serverLevel, worldPosition, stacks);
        if (puzzle.isPresent()) return puzzle.get();
        // Any ritual whose offering this is, whole or in part: a wrong item anywhere puts it out.
        return serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders()
                        .anyMatch(h -> h.value().offeringPart(stacks))
                || dev.agartha.world.structure.SunkenSanctuary.holdsGift(serverLevel, worldPosition, stacks);
    }

    private void updateFilled() {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        // The inlay glows only for a right offering, not for whatever was dropped in: a puzzle bowl's
        // answer, a sea gift in a Sunken Sanctuary, or all or part of some ritual's offering.
        boolean filled = !stacks.isEmpty() && level instanceof ServerLevel serverLevel && glows(serverLevel);
        if (state.hasProperty(OfferingBowlBlock.FILLED) && state.getValue(OfferingBowlBlock.FILLED) != filled) {
            level.setBlock(worldPosition, state.setValue(OfferingBowlBlock.FILLED, filled), 3);
        }
        // Sync all the contents, including when the block already has its filled model.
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

    /** The rituals whose offering the bowl holds, Wayshrine-focused first and by id, for a stable order. */
    public List<Holder.Reference<Ritual>> candidates(ServerLevel serverLevel) {
        return serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).holders()
                .filter(h -> h.value().offeringMatches(stacks))
                .sorted(java.util.Comparator.comparing(h -> h.key().location().toString()))
                .toList();
    }

    /** The ritual this bowl would run now: of those its offering calls for, the first whose focus
     *  fits where the bowl stands, else the first at all (so its failure can be told). */
    public Optional<Holder.Reference<Ritual>> match(ServerLevel serverLevel) {
        List<Holder.Reference<Ritual>> all = candidates(serverLevel);
        for (Holder.Reference<Ritual> h : all) {
            if (focusProblem(serverLevel, h.value()) == null) return Optional.of(h);
        }
        return all.stream().findFirst();
    }

    /** A caster uses a focus on the bowl: find the ritual its offering calls for and begin. */
    public boolean tryBegin(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        if (running()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.running"), true);
            return false;
        }
        if (stacks.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.empty"), true);
            return false;
        }
        Optional<Holder.Reference<Ritual>> match = match(serverLevel);
        if (match.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.no_answer"), true);
            return false;
        }
        Ritual r = match.get().value();
        ResourceLocation id = match.get().key().location();
        Component problem = problem(serverLevel, r, player, true);
        if (problem != null) {
            player.displayClientMessage(problem, true);
            return false;
        }
        VrilData data = Spells.data(player);
        if (data.burntOut() && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("message.agartha.burnout.ritual"), true);
            return false;
        }
        Component cooldown = cooldownProblem(serverLevel, id, r, data);
        if (cooldown != null && !player.getAbilities().instabuild) {
            player.displayClientMessage(cooldown, true);
            return false;
        }
        float cost = vrilCost(serverLevel, r, data);
        boolean passage = r.result() == Ritual.Result.FACTION_PASSAGE;
        if (!player.getAbilities().instabuild && !(passage ? data.vril() >= cost : data.spend(cost))) {
            player.displayClientMessage(Component.translatable("message.agartha.ritual.no_vril", Math.round(cost)), true);
            return false;
        }
        Spells.sync(player);
        ritual = id;
        caster = player.getUUID();
        progress = 0;
        bloodLeft = player.getAbilities().instabuild ? 0F : r.extra().healthCost();
        setChanged();
        serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);
        ShrineType destination = passage ? r.extra().focus().litShrine() : null;
        player.displayClientMessage(destination == null ? Component.translatable("message.agartha.ritual.begun")
                : Component.translatable("message.agartha.ritual.passage.begun", FactionHubs.name(destination)), true);
        return true;
    }

    /** What {@code r} costs this caster here: Hearthkeeper (Keeper 1) pays less for the Kindling;
     *  the Return's second form, to the spawn point, costs more. */
    public float vrilCost(ServerLevel serverLevel, Ritual r, VrilData data) {
        if (r.result() == Ritual.Result.KINDLE_WAYSHRINE && r.extra().focus() == Ritual.Focus.WAYSHRINE_DORMANT
                && data.activeTier(VrilPath.KEEPER) >= 1) {
            return Math.min(r.vrilCost(), VrilBalance.HEARTHKEEPER_KINDLING_COST);
        }
        if (r.result() == Ritual.Result.DREAM_DOOR && RitualResults.homeward(serverLevel, worldPosition, data)) {
            return VrilBalance.HOMEWARD_DOOR_COST;
        }
        return r.vrilCost();
    }

    private @Nullable Component cooldownProblem(ServerLevel serverLevel, ResourceLocation id, Ritual r, VrilData data) {
        long now = serverLevel.getGameTime();
        long ready = r.extra().cooldown().map(c -> c.place()
                ? placeCooldowns.getOrDefault(id.toString(), 0L) : data.ritualReadyAt(id.toString())).orElse(0L);
        if (r.result() == Ritual.Result.DREAM_DOOR && RitualResults.homeward(serverLevel, worldPosition, data)) {
            ready = Math.max(ready, data.ritualReadyAt(id + "#home"));
        }
        if (r.result() == Ritual.Result.RAIN && VrilRain.near(serverLevel, worldPosition, VrilBalance.RAIN_SPACING)) {
            return Component.translatable("message.agartha.ritual.rain_nearby");
        }
        if (ready > now) {
            return Component.translatable("message.agartha.ritual.cooldown", Math.max(1, (ready - now + 1199) / 1200));
        }
        return null;
    }

    void serverTick(ServerLevel serverLevel) {
        if (ritual == null) return;
        Optional<Ritual> found = serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(ritual);
        if (found.isEmpty()) {
            fail(serverLevel, Component.translatable("message.agartha.ritual.no_answer"));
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
                fail(serverLevel, Component.translatable("message.agartha.ritual.caster_left"));
                return;
            }
            Component problem = problem(serverLevel, r, player, false);
            if (problem != null) {
                fail(serverLevel, problem);
                return;
            }
            if (!takeBlood(serverLevel, player, r)) return;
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
        if (player == null || player.serverLevel() != serverLevel || !player.isAlive()
                || player.distanceToSqr(worldPosition.getCenter()) > CASTER_RANGE * CASTER_RANGE) {
            return null;
        }
        return player;
    }

    /** Takes the ritual's blood price a share at a time; at 1 health the ritual falters. */
    private boolean takeBlood(ServerLevel serverLevel, ServerPlayer player, Ritual r) {
        if (bloodLeft <= 0F) return true;
        int checks = Math.max(1, r.duration() / CHECK_INTERVAL);
        float share = Math.min(bloodLeft, Math.max(1F, r.extra().healthCost() / checks));
        if (player.getHealth() - share < 1F) {
            fail(serverLevel, Component.translatable("message.agartha.ritual.falters"));
            return false;
        }
        player.hurt( serverLevel.damageSources().magic(), share);
        bloodLeft -= share;
        serverLevel.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY() + 1.0, player.getZ(),
                3, 0.2, 0.3, 0.2, 0.0);
        return true;
    }

    /** What keeps {@code r} from running here for {@code player}, or null if it can run. */
    public @Nullable Component problem(ServerLevel serverLevel, Ritual r, ServerPlayer player, boolean starting) {
        String focus = focusProblem(serverLevel, r);
        if (focus != null) return Component.translatable(focus);
        VrilData data = Spells.data(player);
        BlockPos shrinePos = worldPosition.below();
        BlockState below = StarLensBlock.ensureTarget(serverLevel, shrinePos);
        ShrineType shrine = WayshrineBlock.typeOf(below);
        if (shrine == null && below.getBlock() instanceof ExhaustedWayshrineBlock used) shrine = used.shrineType();
        if (shrine != null && Standing.shunned(data, shrine) && !player.getAbilities().instabuild) {
            return Component.translatable("message.agartha.shrine.shunned");
        }
        Ritual.Extra x = r.extra();
        if (x.requires().isPresent() && !player.getAbilities().instabuild) {
            Ritual.Requires req = x.requires().get();
            if (req.path() != VrilPath.NONE && data.activeTier(req.path()) < Math.max(1, req.tier())) {
                return Component.translatable("message.agartha.ritual.needs_path",
                        Component.translatable("screen.agartha.wayshrine.path." + req.path().getSerializedName()), Math.max(1, req.tier()));
            }
            if (req.standing().isPresent()) {
                Faction f = Faction.of(req.path());
                if (f != null && !Standing.meets(data, f, req.standing().get())) {
                    return Component.translatable("message.agartha.ritual.needs_standing",
                            Component.translatable("faction.agartha." + f.getSerializedName()),
                            Component.translatable(req.standing().get().key()));
                }
            }
        }
        if (r.minLeyline() > 0F && VrilField.strength(serverLevel, worldPosition) < r.minLeyline()) {
            return Component.translatable("message.agartha.ritual.needs_leyline");
        }
        Circle circle = circle(serverLevel, worldPosition);
        if (x.minCorruptionField() > 0F && corruptionField(serverLevel, circle) < x.minCorruptionField()) {
            return Component.translatable("message.agartha.ritual.needs_corruption");
        }
        if (circle.candles() < r.candles()) return Component.translatable("message.agartha.ritual.needs_candles");
        if (x.candlesUnlit() > 0 && circle.candles() > 0) return Component.translatable("message.agartha.ritual.lit_candle");
        if (circle.unlitCandles() < x.candlesUnlit()) return Component.translatable("message.agartha.ritual.needs_unlit_candles");
        if (circle.lanterns() < x.lanterns()) return Component.translatable("message.agartha.ritual.needs_lanterns");
        if (circle.crystals() < r.crystals()) return Component.translatable("message.agartha.ritual.needs_crystal");
        for (Ritual.BlockPart part : x.extraBlocks()) {
            if (countBlocks(serverLevel, worldPosition, part) < part.count()) {
                return Component.translatable("message.agartha.ritual.needs_blocks", part.count(),
                        part.block().stream().findFirst().map(b -> b.value().getName())
                                .orElse(Component.literal("?")));
            }
        }
        if (x.openSky() && !serverLevel.canSeeSky(worldPosition.above())) {
            return Component.translatable("message.agartha.ritual.needs_sky");
        }
        if (x.aligned() && !StarLensBlock.aligned(below, shrinePos)) {
            return below.getBlock() instanceof StarLensBlock ? StarLensBlock.hint(below, shrinePos)
                    : Component.translatable("message.agartha.ritual.focus.lens_dormant");
        }
        if (x.travel() > 0F && data.waymarked() && data.travelled() < x.travel() && !player.getAbilities().instabuild) {
            return Component.translatable("message.agartha.ritual.needs_travel",
                    Math.round(data.travelled()), Math.round(x.travel()));
        }
        String result = RitualResults.problem(serverLevel, worldPosition, r, player, starting);
        return result == null ? null : Component.translatable(result);
    }

    /** Whether the bowl stands where {@code r} needs it, as a message key, or null. */
    public @Nullable String focusProblem(ServerLevel serverLevel, Ritual r) {
        BlockPos shrinePos = worldPosition.below();
        BlockState below = StarLensBlock.ensureTarget(serverLevel, shrinePos);
        ShrineType type = WayshrineBlock.typeOf(below);
        Ritual.Focus focus = r.extra().focus();
        ShrineType wakes = focus.wakes();
        if (wakes != null) {
            if (type != wakes) return focus.key();
            if (below.getValue(WayshrineBlock.LIT)) return "message.agartha.ritual.already_lit";
            if (WayshrineBlock.kindlingsLeft(below) == 0) return "message.agartha.ritual.shrine_exhausted";
            return null;
        }
        ShrineType lit = focus.litShrine();
        if (lit != null) return type == lit && below.getValue(WayshrineBlock.LIT) ? null : focus.key();
        return switch (focus) {
            case WAYSHRINE_EXHAUSTED -> below.getBlock() instanceof ExhaustedWayshrineBlock used
                    && used.shrineType() == ShrineType.WAYSHRINE ? null : focus.key();
            case NEAR_MAW -> RitualResults.nearMaw(serverLevel, worldPosition);
            case NODE -> RitualResults.nearNode(serverLevel, worldPosition) ? null : focus.key();
            default -> below.isFaceSturdy(serverLevel, shrinePos, net.minecraft.core.Direction.UP) ? null : focus.key();
        };
    }

    /** The corruption field at the bowl: a fed altar or a Hollow biome, or 0.2 for Dead Vael Roots
     *  in the circle ("the altar's own roots count"). */
    private float corruptionField(ServerLevel serverLevel, Circle circle) {
        float field = VrilField.corruptionField(serverLevel, worldPosition);
        if (circle.roots() >= 2) field = Math.max(field, VrilBalance.FEEDING_MIN_CORRUPTION_FIELD);
        return field;
    }

    /** What a ritual circle around a bowl at {@code bowl} holds. */
    public record Circle(int candles, int unlitCandles, int crystals, int lanterns, int roots) {}

    /** Counts what the circle around a bowl at {@code bowl} holds: lit and unlit candles (each
     *  candle in a block), Vril Crystal blocks that still hold charge (a spent crystal no longer
     *  answers), lanterns, and Dead Vael Roots. */
    public static Circle circle(ServerLevel serverLevel, BlockPos bowl) {
        int candles = 0, unlit = 0, crystals = 0, lanterns = 0, roots = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -Ritual.RADIUS; dx <= Ritual.RADIUS; dx++) {
            for (int dz = -Ritual.RADIUS; dz <= Ritual.RADIUS; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    p.setWithOffset(bowl, dx, dy, dz);
                    BlockState s = serverLevel.getBlockState(p);
                    if (dy >= -1 && dy <= 1 && s.is(BlockTags.CANDLES) && s.hasProperty(CandleBlock.LIT)) {
                        int n = s.hasProperty(CandleBlock.CANDLES) ? s.getValue(CandleBlock.CANDLES) : 1;
                        if (s.getValue(CandleBlock.LIT)) candles += n;
                        else unlit += n;
                    } else if (VrilCrystalBlock.charged(s)) {
                        crystals++;
                    } else if (s.getBlock() instanceof net.minecraft.world.level.block.LanternBlock) {
                        lanterns++;
                    } else if (s.is(AgarthaMagic.DEAD_VAEL_ROOTS_TAG)) {
                        roots++;
                    }
                }
            }
        }
        return new Circle(candles, unlit, crystals, lanterns, roots);
    }

    private static int countBlocks(ServerLevel serverLevel, BlockPos bowl, Ritual.BlockPart part) {
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -Ritual.RADIUS; dx <= Ritual.RADIUS; dx++) {
            for (int dz = -Ritual.RADIUS; dz <= Ritual.RADIUS; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    p.setWithOffset(bowl, dx, dy, dz);
                    if (serverLevel.getBlockState(p).is(part.block())) n++;
                }
            }
        }
        return n;
    }

    /** How far the running ritual has come, 0..1; 0 when none runs. */
    public float progress(ServerLevel serverLevel) {
        if (ritual == null) return 0F;
        return serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(ritual)
                .map(r -> Math.clamp((float) progress / r.duration(), 0F, 1F)).orElse(0F);
    }

    private void fail(ServerLevel serverLevel, Component reason) {
        ServerPlayer player = caster == null ? null : serverLevel.getServer().getPlayerList().getPlayer(caster);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.failed", reason));
        }
        serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.9F);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 40, 0.4, 0.3, 0.4, 0.02);
        serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 0.2, z, 8, 0.2, 0.1, 0.2, 0.01);
        serverLevel.sendParticles(ParticleTypes.SMOKE, x, y, z, 30, 0.8, 0.3, 0.8, 0.02);
        // A broken ritual burns the offering (what it asked for; anything else stays).
        Optional<Ritual> r = ritual == null ? Optional.empty()
                : serverLevel.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(ritual);
        if (r.isPresent()) consume(r.get(), r.get().result() == Ritual.Result.KINDLE_WAYSHRINE);
        else stacks.clear();
        updateFilled();
        stop();
    }

    private void complete(ServerLevel serverLevel, Ritual r) {
        ServerPlayer player = casterPlayer(serverLevel);
        if (player == null) {
            fail(serverLevel, Component.translatable("message.agartha.ritual.caster_left"));
            return;
        }
        VrilData data = Spells.data(player);
        ResourceLocation id = ritual;
        if (r.result() == Ritual.Result.FACTION_PASSAGE) {
            Component problem = RitualResults.factionPassage(serverLevel, worldPosition, r, player);
            if (problem != null) {
                // A failed destination or payment leaves the offering available for another try.
                player.sendSystemMessage(Component.translatable("message.agartha.ritual.failed", problem));
                stop();
                return;
            }
        }
        int offered = r.offering().map(o -> Ritual.count(stacks, o)).orElse(0);
        boolean firstKindling = r.result() == Ritual.Result.KINDLE_WAYSHRINE
                && !WayshrineBlock.limitRolled(serverLevel.getBlockState(worldPosition.below()));
        boolean done = switch (r.result()) {
            case FACTION_PASSAGE -> true;
            case KINDLE_WAYSHRINE -> {
                wake(serverLevel, player, r, firstKindling
                        ? Math.max(1, Math.min(offered, VrilBalance.MAX_OFFERING)) : 1);
                yield true;
            }
            default -> RitualResults.complete(serverLevel, worldPosition, r, player, this);
        };
        if (!done) {
            fail(serverLevel, Component.translatable("message.agartha.ritual.no_answer"));
            return;
        }
        // Performing a rite, learned or not, writes it into the journal.
        if (id != null) RitualKnowledge.learn(player, id);
        // Quests ask for particular rites, by ritual id ("ritual_feeding").
        if (id != null) dev.agartha.quest.QuestEvents.fire(player, "ritual_" + id.getPath());
        if (r.result() != Ritual.Result.KINDLE_WAYSHRINE && r.attunement() > 0) Spells.attune(player, r.attunement());
        if (r.extra().corruption() != 0F) data.addCorruption(r.extra().corruption());
        r.extra().standing().forEach((faction, delta) -> Standing.change(player, faction, delta));
        long now = serverLevel.getGameTime();
        if (id != null) {
            r.extra().cooldown().ifPresent(c -> {
                if (c.place()) placeCooldowns.put(id.toString(), now + c.ticks());
                else data.setRitualReadyAt(id.toString(), now + c.ticks());
            });
        }
        Spells.sync(player);
        consume(r, firstKindling);
        updateFilled();
        stop();
    }

    /** Takes what {@code r} asked for out of the bowl; with {@code allOffered}, every matching
     *  offering (the Kindling's extra rolls), else only {@code offering_count} of it. A water
     *  bucket leaves an empty bucket behind. */
    private void consume(Ritual r, boolean allOffered) {
        r.offering().ifPresent(o -> take(o::test, allOffered ? Integer.MAX_VALUE : r.extra().offeringCount()));
        for (Ritual.Part part : r.extra().offeringAll()) take(part.item()::test, part.count());
        stacks.removeIf(ItemStack::isEmpty);
    }

    private int take(Predicate<ItemStack> matches, int count) {
        int remaining = count;
        for (int i = 0; i < stacks.size() && remaining > 0; i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty() || !matches.test(s)) continue;
            int n = Math.min(remaining, s.getCount());
            remaining -= n;
            ItemStack remainder = s.getItem() == net.minecraft.world.item.Items.WATER_BUCKET
                    ? new ItemStack(net.minecraft.world.item.Items.BUCKET, n) : ItemStack.EMPTY;
            s.shrink(n);
            if (!remainder.isEmpty()) {
                if (s.isEmpty()) stacks.set(i, remainder);
                else if (level != null) Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, remainder);
            }
        }
        return count - remaining;
    }

    /** Wakes the dormant shrine below: the Kindling, Feeding, Waymarking or Alignment. */
    private void wake(ServerLevel serverLevel, ServerPlayer player, Ritual r, int offered) {
        VrilData data = Spells.data(player);
        BlockPos shrine = worldPosition.below();
        BlockState before = serverLevel.getBlockState(shrine);
        ShrineType type = WayshrineBlock.typeOf(before);
        if (type == null) type = ShrineType.WAYSHRINE;
        boolean firstRoll = !WayshrineBlock.limitRolled(before);
        // The Rekindling (Keeper 5): a shrine whose limit this player rolls first rolls twice.
        int rolls = type == ShrineType.WAYSHRINE && data.activeTier(VrilPath.KEEPER) >= 5 ? offered * 2 : offered;
        BlockState below = WayshrineBlock.rollLimit(serverLevel, shrine, rolls);
        if (firstRoll && offered > 1 && !WayshrineBlock.unlimited(below)) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.offering_rolls", offered));
        }
        int kindlings = Math.min(VrilBalance.MAX_KINDLINGS_PER_SHRINE, below.getValue(WayshrineBlock.KINDLINGS) + 1);
        serverLevel.setBlock(shrine, below.setValue(WayshrineBlock.LIT, true)
                .setValue(WayshrineBlock.KINDLINGS, kindlings), 3);
        if (!serverLevel.dimensionType().hasFixedTime()
                && dev.agartha.quest.AdventureProgress.isNight(serverLevel.getDayTime())) {
            dev.agartha.quest.QuestEvents.fire(player, dev.agartha.quest.QuestEvents.SHRINE_WOKEN_AT_NIGHT);
        }
        kindlingBurst(serverLevel, shrine, type);
        serverLevel.playSound(null, shrine, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.0F);
        serverLevel.playSound(null, shrine, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
        serverLevel.playSound(null, shrine, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.7F);
        int attunement = Standing.level(data, type.faction()) == Faction.Level.REVERED
                ? Math.max(r.attunement(), VrilBalance.REVERED_WAKING_ATTUNEMENT) : r.attunement();
        Spells.onKindling(player, attunement, serverLevel, shrine);
        Standing.change(player, type.faction(), VrilBalance.STANDING_WAKING);
        if (type == ShrineType.WAYSTONE) data.markWay(r.extra().travel());
        int left = VrilBalance.kindlingsLeft(kindlings, below.getValue(WayshrineBlock.LIMIT));
        if (WayshrineBlock.unlimited(below)) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.kindlings_unlimited"));
        } else player.sendSystemMessage(left == 0
                ? Component.translatable("message.agartha.ritual.last_kindling")
                : Component.translatable("message.agartha.ritual.kindlings_left", left));
    }

    /** The shrine waking: a tall pillar of light, rune rings racing outward across the circle,
     *  a fountain of sparks and motes. Sent with the long-range flag so it shows from afar. */
    static void kindlingBurst(ServerLevel level, BlockPos shrine, ShrineType type) {
        if (type == ShrineType.HOLLOW_ALTAR) {
            double x = shrine.getX() + 0.5, y = shrine.getY() + 1.0, z = shrine.getZ() + 0.5;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 1.5, z, 120, 0.3, 2.0, 0.3, 0.03);
            level.sendParticles(ParticleTypes.WITCH, x, y + 1.0, z, 100, 1.5, 1.2, 1.5, 0.05);
            level.sendParticles(ParticleTypes.SQUID_INK, x, y + 0.3, z, 40, 1.2, 0.2, 1.2, 0.02);
            return;
        }
        if (type == ShrineType.WAYSTONE) {
            double x = shrine.getX() + 0.5, y = shrine.getY() + 1.0, z = shrine.getZ() + 0.5;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 80, 0.4, 0.8, 0.4, 0.04);
            level.sendParticles(ParticleTypes.SOUL, x, y + 1.0, z, 30, 1.0, 1.0, 1.0, 0.02);
            level.sendParticles(AgarthaParticles.MOTE.get(), x, y + 1.5, z, 60, 2.0, 1.5, 2.0, 0.05);
            return;
        }
        kindlingBurst(level, shrine);
    }

    private static void kindlingBurst(ServerLevel level, BlockPos shrine) {
        double x = shrine.getX() + 0.5, y = shrine.getY() + 1.0, z = shrine.getZ() + 0.5;
        // Pillar of end rods climbing well above the shrine.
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
        bloodLeft = 0F;
        ritual = null;
        caster = null;
        progress = 0;
        setChanged();
    }

    public void dropOffering(BlockPos pos) {
        if (level != null) {
            for (ItemStack s : stacks) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
            stacks.clear();
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        ValueOutput output = new ValueOutput(tag, registries);
        super.saveAdditional(tag, registries);
        output.store("offering", ItemStack.OPTIONAL_CODEC, offering());
        if (stacks.size() > 1) output.store("offerings", ItemStack.CODEC.listOf(), List.copyOf(stacks.subList(1, stacks.size())));
        output.putFloat("blood_left", bloodLeft);
        if (!placeCooldowns.isEmpty()) output.store("place_cooldowns", PLACE_COOLDOWNS, Map.copyOf(placeCooldowns));
        output.storeNullable("ritual", ResourceLocation.CODEC, ritual);
        output.storeNullable("caster", UUIDUtil.CODEC, caster);
        output.putInt("progress", progress);
        if (doorOpened) output.putBoolean("door_opened", true);
    }

    @Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        ValueInput input = new ValueInput(tag, registries);
        super.loadAdditional(tag, registries);
        stacks.clear();
        ItemStack first = input.read("offering", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        if (!first.isEmpty()) stacks.add(first);
        input.read("offerings", ItemStack.CODEC.listOf()).ifPresent(list -> list.forEach(st -> stacks.add(st.copy())));
        bloodLeft = input.getFloatOr("blood_left", 0F);
        placeCooldowns.clear();
        input.read("place_cooldowns", PLACE_COOLDOWNS).ifPresent(placeCooldowns::putAll);
        ritual = input.read("ritual", ResourceLocation.CODEC).orElse(null);
        caster = input.read("caster", UUIDUtil.CODEC).orElse(null);
        progress = Math.max(0, input.getIntOr("progress", 0));
        doorOpened = input.getBooleanOr("door_opened", false);
    }
}
