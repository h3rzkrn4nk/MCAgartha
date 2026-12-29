package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.entity.DreamDoor;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.world.Leylines;
import dev.agartha.world.PolarMawLocator;
import dev.agartha.world.structure.FactionHubs;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What each ritual but the wakings does on success, and what it alone checks beforehand
 * (docs/magic/Rituals.md). Called by {@link OfferingBowlBlockEntity}.
 */
public final class RitualResults {
    private static final ResourceKey<Biome> VERDANT_CANOPY = ResourceKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath("agartha", "verdant_canopy"));
    /** How far the Cleansing looks for whom to cleanse, and the Binding for water. */
    private static final double CLEANSE_REACH = 8.0;
    private static final int SERPENT_WATER_REACH = 8;

    private RitualResults() {
    }

    /** The Steed forms, as {@link VrilData#steedForm} stores them. */
    public static final int STAG = 0, CAT = 1, SERPENT = 2;

    // ---- Checks ----

    /** What keeps {@code r} from running beyond the common checks, as a message key, or null. */
    static @Nullable String problem(ServerLevel level, BlockPos bowl, Ritual r, ServerPlayer player, boolean starting) {
        VrilData data = Spells.data(player);
        boolean creative = player.getAbilities().instabuild;
        return switch (r.result()) {
            case CLEANSE -> {
                ServerPlayer target = cleansed(level, bowl, player);
                yield creative ? null : cleanseGate(Spells.data(target));
            }
            case BIND -> creative ? null : bindProblem(level, bowl, data, r);
            case UNLEARN -> data.masteryRanks().isEmpty() ? "message.agartha.ritual.nothing_to_unlearn" : null;
            case FACTION_PASSAGE -> !level.dimension().equals(VrilField.AGARTHA)
                    ? "message.agartha.ritual.passage.agartha"
                    : r.extra().focus().litShrine() == null ? "message.agartha.ritual.no_answer" : null;
            default -> null;
        };
    }

    /** Why the Cleansing can't reach this player's corruption, or null (Corruption.md, "Cures").
     *  From Hollowing on it needs the Unbinding (Elder Ilsa's quest; a flag until the quest exists). */
    public static @Nullable String cleanseGate(VrilData target) {
        if (target.stage() >= 3 && !target.unbound()) return "message.agartha.ritual.needs_unbinding";
        return null;
    }

    private static @Nullable String bindProblem(ServerLevel level, BlockPos bowl, VrilData data, Ritual ritual) {
        if (!(level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity be)) return "message.agartha.ritual.no_answer";
        int form = bindForm(level, bowl, data, offered(be, ritual));
        if (form < 0) return null; // the wisp: no Path needed
        if (data.activeTier(VrilPath.WAYFARER) < 2) return "message.agartha.ritual.bind.needs_wayfarer";
        if (form == SERPENT && !nearWater(level, bowl)) return "message.agartha.ritual.bind.needs_water";
        return null;
    }

    /** What the Binding binds with {@code offered}: a Steed form, or −1 for a wisp. A Spirit Bloom
     *  binds the cat at a shrine in the Verdant Canopy (for a Wayfarer of tier 2), else a wisp. */
    static int bindForm(ServerLevel level, BlockPos bowl, VrilData data, ItemStack offered) {
        if (offered.is(Items.ENDER_PEARL)) return SERPENT;
        if (offered.is(AgarthaBlocks.SPIRITWOOD_SAPLING.get().asItem())) return STAG;
        if (level.getBiome(bowl).is(VERDANT_CANOPY) && data.activeTier(VrilPath.WAYFARER) >= 2) return CAT;
        return -1;
    }

    private static ItemStack offered(OfferingBowlBlockEntity be, Ritual ritual) {
        return ritual.offering().flatMap(ingredient -> be.stacks().stream().filter(ingredient::test).findFirst())
                .orElse(ItemStack.EMPTY);
    }

    private static boolean nearWater(ServerLevel level, BlockPos bowl) {
        for (BlockPos p : BlockPos.betweenClosed(bowl.offset(-SERPENT_WATER_REACH, -3, -SERPENT_WATER_REACH),
                bowl.offset(SERPENT_WATER_REACH, 2, SERPENT_WATER_REACH))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** The player the Cleansing reaches: whoever stands nearest the bowl, the caster if alone. */
    static ServerPlayer cleansed(ServerLevel level, BlockPos bowl, ServerPlayer caster) {
        ServerPlayer best = caster;
        double bestD = caster.distanceToSqr(bowl.getCenter());
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(bowl.getCenter());
            if (d < bestD && d <= CLEANSE_REACH * CLEANSE_REACH && p.isAlive()) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** Whether a Maw lies within {@link VrilBalance#RETURN_MAW_RANGE} blocks, as a message key, or null. */
    static @Nullable String nearMaw(ServerLevel level, BlockPos bowl) {
        PolarMawLocator.Result found = PolarMawLocator.nearest(level, bowl);
        Optional<BlockPos> maw = found.maw();
        if (maw.isPresent()) {
            double dx = maw.get().getX() - bowl.getX(), dz = maw.get().getZ() - bowl.getZ();
            if (dx * dx + dz * dz <= (double) VrilBalance.RETURN_MAW_RANGE * VrilBalance.RETURN_MAW_RANGE) return null;
        }
        return found.done() ? "message.agartha.ritual.focus.near_maw" : "message.agartha.ritual.maw_sensing";
    }

    /** Whether the bowl stands within {@link VrilBalance#SIGIL_NODE_RANGE} of a leyline node in Agartha. */
    static boolean nearNode(ServerLevel level, BlockPos bowl) {
        return level.dimension().equals(VrilField.AGARTHA) && Leylines.forSeed(level.getSeed())
                .nodeNear(bowl.getX() + 0.5, bowl.getZ() + 0.5, VrilBalance.SIGIL_NODE_RANGE) != null;
    }

    /** Whether a Return here takes the second form, home to the spawn point: a bed in the circle
     *  and the Wayfarer or Seeker at tier 4. */
    public static boolean homeward(ServerLevel level, BlockPos bowl, VrilData data) {
        if (data.activeTier(VrilPath.WAYFARER) < 4 && data.activeTier(VrilPath.SEEKER) < 4) return false;
        for (BlockPos p : BlockPos.betweenClosed(bowl.offset(-Ritual.RADIUS, -2, -Ritual.RADIUS),
                bowl.offset(Ritual.RADIUS, 3, Ritual.RADIUS))) {
            if (level.getBlockState(p).is(BlockTags.BEDS)) return true;
        }
        return false;
    }

    // ---- Results ----

    static @Nullable Component factionPassage(ServerLevel level, BlockPos bowl, Ritual ritual, ServerPlayer player) {
        ShrineType shrine = ritual.extra().focus().litShrine();
        if (shrine == null) return Component.translatable("message.agartha.ritual.no_answer");
        var data = Spells.data(player);
        float cost = player.getAbilities().instabuild ? 0F : ritual.vrilCost();
        if (data.burntOut() && !player.getAbilities().instabuild) {
            return Component.translatable("message.agartha.burnout.ritual");
        }
        if (data.vril() < cost) return Component.translatable("message.agartha.ritual.no_vril", Math.round(cost));
        BlockPos arrival = FactionHubs.arrival(level, shrine);
        if (arrival == null) return Component.translatable("message.agartha.ritual.passage.unavailable", FactionHubs.name(shrine));
        if (FactionHubs.atDestination(level, shrine, bowl, arrival)) {
            return Component.translatable("message.agartha.ritual.passage.already_there", FactionHubs.name(shrine));
        }
        if (!data.spend(cost)) return Component.translatable("message.agartha.ritual.no_vril", Math.round(cost));
        if (!player.teleportTo(level, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5,
                Set.of(), player.getYRot(), player.getXRot(), false)) {
            data.setVril(data.vril() + cost);
            Spells.sync(player);
            return Component.translatable("message.agartha.ritual.passage.unavailable", FactionHubs.name(shrine));
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        level.playSound(null, arrival, AgarthaSounds.cue("block.offering_bowl.passage"), SoundSource.PLAYERS, 1F, 1F);
        player.sendSystemMessage(Component.translatable("message.agartha.ritual.passage.arrived", FactionHubs.name(shrine)));
        return null;
    }

    /** Carries out {@code r}; returns false if it could not (the bowl then fails it). */
    static boolean complete(ServerLevel level, BlockPos bowl, Ritual r, ServerPlayer player, OfferingBowlBlockEntity be) {
        VrilData data = Spells.data(player);
        double x = bowl.getX() + 0.5, y = bowl.getY() + 0.6, z = bowl.getZ() + 0.5;
        switch (r.result()) {
            case CLEANSE -> {
                ServerPlayer target = cleansed(level, bowl, player);
                VrilData t = Spells.data(target);
                t.addCorruption(-VrilBalance.CLEANSING_RITUAL);
                target.removeEffect(AgarthaMagic.CORRUPTION_TOUCHED);
                Spells.sync(target);
                target.sendSystemMessage(Component.translatable("message.agartha.ritual.cleansed",
                        Math.round(t.corruption() * 100)));
                if (target != player) {
                    Standing.change(player, Faction.KEEPERS, VrilBalance.STANDING_CLEANSE_OTHER);
                    player.sendSystemMessage(Component.translatable("message.agartha.ritual.cleansed_other",
                            target.getDisplayName()));
                }
                level.sendParticles(AgarthaMagic.SPELL_HEAL.get(), target.getX(), target.getY() + 1, target.getZ(),
                        60, 0.5, 0.8, 0.5, 0.05);
                level.playSound(null, target.blockPosition(), AgarthaSounds.cue("block.offering_bowl.cleanse"), SoundSource.PLAYERS, 1F, 1F);
            }
            case BIND -> {
                int form = bindForm(level, bowl, data, offered(be, r));
                if (form < 0) {
                    data.setWisp(true);
                    WispCompanion.ensure(player);
                    player.sendSystemMessage(Component.translatable("message.agartha.ritual.bind.wisp"));
                } else {
                    data.setSteedForm(form);
                    player.sendSystemMessage(Component.translatable("message.agartha.ritual.bind.steed",
                            Component.translatable("steed.agartha.form." + form)));
                }
                level.sendParticles(ParticleTypes.SOUL, x, y + 0.5, z, 30, 0.6, 0.6, 0.6, 0.03);
                level.playSound(null, bowl, AgarthaSounds.cue("block.offering_bowl.bind"), SoundSource.BLOCKS, 1F, 1F);
            }
            case RAIN -> {
                VrilRain.start(level, bowl, VrilBalance.RAIN_TICKS, VrilBalance.RAIN_RADIUS);
                player.sendSystemMessage(Component.translatable("message.agartha.ritual.rain"));
            }
            case DREAM_DOOR -> {
                boolean home = homeward(level, bowl, data);
                BlockPos at = doorSpot(level, bowl);
                DreamDoor.open(level, at, player, home, VrilBalance.DREAM_DOOR_TICKS);
                if (home) {
                    data.setRitualReadyAt(be.ritualKey() + "#home", level.getGameTime() + VrilBalance.HOMEWARD_COOLDOWN);
                }
                player.sendSystemMessage(Component.translatable(home
                        ? "message.agartha.ritual.door_home" : "message.agartha.ritual.door"));
            }
            case MAKE_SIGIL -> {
                ItemEntity sigil = new ItemEntity(level, x, y + 0.4, z, new ItemStack(AgarthaBlocks.TURNING_SIGIL.get()));
                sigil.setDeltaMovement(0, 0.2, 0);
                level.addFreshEntity(sigil);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 0.5, z, 60, 0.3, 0.5, 0.3, 0.05);
                level.playSound(null, bowl, AgarthaSounds.cue("block.offering_bowl.sigil"), SoundSource.BLOCKS, 1F, 1F);
            }
            case REKINDLE -> {
                BlockPos shrine = bowl.below();
                int limit = VrilBalance.bestLimit(2, () -> 1 + level.getRandom().nextInt(VrilBalance.REKINDLED_MAX_KINDLINGS));
                level.setBlock(shrine, AgarthaMagic.WAYSHRINE.get().defaultBlockState()
                        .setValue(WayshrineBlock.LIMIT, Math.max(1, limit)), 3);
                OfferingBowlBlockEntity.kindlingBurst(level, shrine, ShrineType.WAYSHRINE);
                player.sendSystemMessage(Component.translatable("message.agartha.ritual.rekindled", limit));
            }
            case UNLEARN -> {
                data.unlearnMastery();
                BlockPos shrine = bowl.below();
                BlockState state = level.getBlockState(shrine);
                if (state.getBlock() instanceof WayshrineBlock) Wayshrines.sleep(player, shrine, state);
                player.sendSystemMessage(Component.translatable("message.agartha.ritual.unlearned"));
                level.sendParticles(AgarthaMagic.SPELL_SHADOW.get(), x, y + 0.5, z, 40, 0.6, 0.6, 0.6, 0.02);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** A clear two-high spot beside the bowl for the Dream Door; the bowl's own column if none. */
    private static BlockPos doorSpot(ServerLevel level, BlockPos bowl) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (int dist = 2; dist >= 1; dist--) {
                BlockPos p = bowl.relative(d, dist);
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                    return p;
                }
            }
        }
        return bowl.above();
    }
}
