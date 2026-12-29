package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.crossing.NetherLinks;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import javax.annotation.Nullable;

/**
 * Leads to the nearest of one kind of megabuild. Using it takes a bearing, which it then keeps: the
 * needle is an untracked lodestone target, as with {@link PolarCompassItem}. Using it again, far
 * from where the bearing was taken, may name a nearer one. A compass that {@code movesOn} remembers each
 * site its holder has stood over and then seeks the next.
 *
 * <p>It seeks in Agartha, and also from the Nether for a holder who came from there. The bearing is kept apart from
 * the needle, which in the Nether points to the matching place there.
 */
public final class PathfinderCompassItem extends Item {
    private static final int COOLDOWN = 100;
    /** Farthest it reaches, in blocks. */
    private static final int FARTHEST = 48_000;
    private static final String VISITED = "visited_sites";
    /** The site found, in Agartha. */
    private static final String BEARING = "bearing";
    private static final int UPDATE_INTERVAL_TICKS = 10;
    /** How near a site, in blocks, counts as standing over it. */
    private static final int STOOD_OVER = 48;
    /** Players whose needle is still swinging. */
    private static final Set<UUID> SEEKING = ConcurrentHashMap.newKeySet();

    private final String goal;
    private final List<String> structures;
    private final boolean movesOn;

    public PathfinderCompassItem(Properties properties, String goal, List<String> structures) {
        this(properties, goal, structures, false);
    }

    public PathfinderCompassItem(Properties properties, String goal, List<String> structures, boolean movesOn) {
        super(properties);
        this.movesOn = movesOn;
        this.goal = goal;
        this.structures = structures;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer holder)) return InteractionResultHolder.success(player.getItemInHand(hand));
        ItemStack stack = player.getItemInHand(hand);
        ServerLevel agartha = agarthaFrom(server, holder);
        if (agartha == null) {
            holder.displayClientMessage(Component.translatable("message.agartha.pathfinder.elsewhere"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        if (!SEEKING.add(holder.getUUID())) return InteractionResultHolder.fail(stack);
        holder.displayClientMessage(Component.translatable("message.agartha.pathfinder.seeking", name()), true);
        UUID id = holder.getUUID();
        BlockPos from = NetherLinks.matching(holder.blockPosition(), server, agartha);
        var search = search(agartha);
        // Standing at the matching place in the Nether is not standing over the site.
        Set<Long> visited = movesOn ? visited(stack, from, server == agartha) : Set.of();
        // Weighing far sites takes seconds, so the world goes on meanwhile.
        CompletableFuture.supplyAsync(() -> search.nearest(from, visited), Util.backgroundExecutor()).whenCompleteAsync((found, failure) -> {
            SEEKING.remove(id);
            if (failure != null) Agartha.LOGGER.error("Could not seek {}", goal, failure);
            ServerPlayer seeker = server.getServer().getPlayerList().getPlayer(id);
            if (seeker != null) settle(agartha, seeker, stack, found);
        }, server.getServer());
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level world, Entity owner, int slotId, boolean selected) {
        if (!(world instanceof ServerLevel level)) return;
        if ((level.getGameTime() + owner.getId()) % UPDATE_INTERVAL_TICKS != 0) return;
        BlockPos site = bearing(stack);
        if (site != null) point(stack, site, level, owner);
    }

    /** Agartha, if {@code holder} is there, or in the Nether and came from there; else null. */
    private static @Nullable ServerLevel agarthaFrom(ServerLevel level, Entity holder) {
        ServerLevel world = NetherLinks.compassWorld(level, holder);
        return world != null && world.dimension().equals(Agartha.AGARTHA_LEVEL) ? world : null;
    }

    /** The site the compass was last set to; one set before the bearing was kept has it in the needle alone. */
    private static @Nullable BlockPos bearing(ItemStack stack) {
        var saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (saved.contains(BEARING, net.minecraft.nbt.Tag.TAG_LONG)) return BlockPos.of(saved.getLong(BEARING));
        LodestoneTracker needle = stack.get(DataComponents.LODESTONE_TRACKER);
        return needle == null ? null : needle.target().filter(at -> at.dimension().equals(Agartha.AGARTHA_LEVEL)).map(GlobalPos::pos).orElse(null);
    }

    /** Points the needle to {@code site} as seen by {@code holder} in {@code level}; where it can't be, the needle spins. */
    private static void point(ItemStack stack, BlockPos site, ServerLevel level, Entity holder) {
        ServerLevel agartha = agarthaFrom(level, holder);
        GlobalPos at = agartha == null ? GlobalPos.of(Agartha.AGARTHA_LEVEL, site)
                : GlobalPos.of(level.dimension(), NetherLinks.matching(site, agartha, level));
        LodestoneTracker needle = new LodestoneTracker(Optional.of(at), false);
        if (Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), needle)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(BEARING, site.asLong()));
        stack.set(DataComponents.LODESTONE_TRACKER, needle);
    }

    /** The sites already stood over, and the one pointed to if the holder, in Agartha at {@code from}, stands there now. */
    private static Set<Long> visited(ItemStack stack, BlockPos from, boolean inAgartha) {
        var saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Set<Long> visited = new LinkedHashSet<>();
        for (long site : saved.getLongArray(VISITED)) visited.add(site);
        BlockPos at = inAgartha ? bearing(stack) : null;
        if (at != null) {
            if (Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ()) <= STOOD_OVER && visited.add(at.asLong())) {
                long[] all = visited.stream().mapToLong(Long::longValue).toArray();
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLongArray(VISITED, all));
            }
        }
        return visited;
    }

    /** Sets the needle, if the player still carries the compass. */
    private void settle(ServerLevel agartha, ServerPlayer player, ItemStack used, @Nullable BlockPos found) {
        if (found == null) {
            player.displayClientMessage(Component.translatable("message.agartha.pathfinder.none", name()), true);
            return;
        }
        ItemStack compass = null;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack carried = player.getInventory().getItem(slot);
            if (carried == used || compass == null && carried.is(this)) compass = carried;
        }
        if (compass == null) return;
        ServerLevel here = player.serverLevel();
        point(compass, found, here, player);
        // Left for another world while the needle swung: it is set, but there is no distance to tell.
        if (agarthaFrom(here, player) == null) return;
        BlockPos at = NetherLinks.matching(found, agartha, here);
        int step = here == agartha ? 50 : 10;
        int distance = (int) Math.round(Math.hypot(at.getX() - player.getX(), at.getZ() - player.getZ()) / step) * step;
        player.displayClientMessage(Component.translatable("message.agartha.pathfinder.found", name(), distance), true);
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("item.compass.lock"), SoundSource.PLAYERS, 1, 1F);
    }

    /** Everything a search needs, gathered on the server thread. */
    public Search search(ServerLevel level) {
        var known = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var state = level.getChunkSource().getGeneratorState();
        List<Structure> sought = new ArrayList<>();
        RandomSpreadStructurePlacement grid = null;
        for (String structure : structures) {
            var holder = known.get(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, structure))).orElse(null);
            if (holder == null) continue;
            sought.add(holder.value());
            for (var placement : state.getPlacementsForStructure(holder)) {
                // Tiled sites have a second set that offers every chunk; the wide one names their centres.
                if (placement instanceof RandomSpreadStructurePlacement spread && (grid == null || spread.spacing() > grid.spacing())) grid = spread;
            }
        }
        return new Search(level, List.copyOf(sought), grid);
    }

    /** Asks the terrain's plan, as world generation does on its own threads; loads no chunks. */
    public record Search(ServerLevel level, List<Structure> structures, @Nullable RandomSpreadStructurePlacement grid) {
        public @Nullable BlockPos nearest(BlockPos from) {
            return nearest(from, Set.of());
        }

        /** The nearest site that isn't one of {@code visited}. */
        public @Nullable BlockPos nearest(BlockPos from, Set<Long> visited) {
            if (grid == null) return null;
            var state = level.getChunkSource().getGeneratorState();
            int spacing = grid.spacing(), rings = Math.ceilDiv(FARTHEST, spacing * 16);
            BlockPos best = null;
            double nearest = Double.MAX_VALUE;
            for (int ring = 0, last = rings; ring <= last; ring++) {
                for (int x = -ring; x <= ring; x++) {
                    for (int z = -ring; z <= ring; z += Math.abs(x) == ring ? 1 : Math.max(1, 2 * ring)) {
                        ChunkPos chunk = grid.getPotentialStructureChunk(level.getSeed(), (from.getX() >> 4) + spacing * x, (from.getZ() >> 4) + spacing * z);
                        BlockPos site = grid.getLocatePos(chunk);
                        double distance = Math.hypot(site.getX() - from.getX(), site.getZ() - from.getZ());
                        if (distance >= nearest || visited.contains(site.asLong()) || !grid.isStructureChunk(state, chunk.x, chunk.z) || !stands(chunk)) continue;
                        best = site;
                        nearest = distance;
                        // One more ring may hold a nearer one; past that, none does by much.
                        last = Math.min(last, ring + 1);
                    }
                }
            }
            return best;
        }

        private boolean stands(ChunkPos chunk) {
            var source = level.getChunkSource();
            for (Structure structure : structures) {
                var context = new Structure.GenerationContext(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                        source.randomState(), level.getStructureManager(), level.getSeed(), chunk, level, structure.biomes()::contains);
                if (structure.findValidGenerationPoint(context).isPresent()) return true;
            }
            return false;
        }
    }

    private Component name() {
        return Component.translatable("megabuild.agartha." + goal);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.LODESTONE_TRACKER) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.agartha.pathfinder_compass.desc", name()).withStyle(ChatFormatting.GRAY));
        if (!stack.has(DataComponents.LODESTONE_TRACKER)) {
            lines.add(Component.translatable("item.agartha.pathfinder_compass.use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
