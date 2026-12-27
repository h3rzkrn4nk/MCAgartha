package dev.agartha.item;

import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.crossing.NetherLinks;
import dev.agartha.world.PolarMawLocator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.registries.Registries;
import javax.annotation.Nullable;

/** Points to the nearest Polar Maw in the holder's dimension, and spins when none is within
 *  {@link PolarMawLocator#SEARCH_RADIUS_CHUNKS} chunks. In the Nether it points to the place that matches the
 *  nearest Maw of the world the holder came from ({@link NetherLinks#compassWorld}). The server stores the target as an
 *  untracked lodestone target, which the vanilla compass renderer already turns into a needle
 *  angle (see assets/agartha/items/polar_compass.json). */
public class PolarCompassItem extends Item {
    private static final int UPDATE_INTERVAL_TICKS = 10;
    /** A finished search is reused until the holder moves this far (blocks of the world searched). */
    private static final int RESEARCH_DISTANCE = 48;
    private static final int REFRESH_INTERVAL_TICKS = 100;
    private static final Map<Entity, Search> SEARCHES = new WeakHashMap<>();
    private static final ResourceKey<Biome> DREAMING_EXPANSE = biome("dreaming_expanse");
    private static final ResourceKey<Biome> DREAMING_DEEP = biome("dreaming_deep");
    private static final ResourceKey<Biome> OMINOUS_WOODS = biome("ominous_woods");

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", name));
    }

    /** {@code level} is the world searched, and both places are in it. */
    private record Search(ServerLevel level, BlockPos from, Optional<BlockPos> maw, boolean done, long refreshedAt) {}

    public PolarCompassItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level in, Entity owner, int slotId, boolean selected) {
        if (!(in instanceof ServerLevel level)) return;
        if ((level.getGameTime() + owner.getId()) % UPDATE_INTERVAL_TICKS != 0) return;
        ServerLevel world = NetherLinks.compassWorld(level, owner);
        if (world == null || level.dimension().equals(DreamEncounterManager.ASTRAL)
                || level.getBiome(owner.blockPosition()).is(DREAMING_EXPANSE)
                || level.getBiome(owner.blockPosition()).is(DREAMING_DEEP)
                || level.getBiome(owner.blockPosition()).is(OMINOUS_WOODS)) {
            LodestoneTracker spinning = new LodestoneTracker(Optional.empty(), false);
            if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), spinning)) {
                stack.set(DataComponents.LODESTONE_TRACKER, spinning);
            }
            return;
        }
        Search search = SEARCHES.get(owner);
        BlockPos here = NetherLinks.matching(owner.blockPosition(), level, world);
        boolean stale = search == null || search.level() != world
                || (search.done() && (search.from().distSqr(here) > (double) RESEARCH_DISTANCE * RESEARCH_DISTANCE
                        || level.getGameTime() - search.refreshedAt() >= REFRESH_INTERVAL_TICKS));
        if (stale || !search.done()) {
            BlockPos from = stale ? here : search.from();
            PolarMawLocator.Result result = PolarMawLocator.nearest(world, from);
            // Keep pointing at the previous answer until the new search has settled.
            Optional<BlockPos> maw = result.done() || search == null || search.level() != world ? result.maw() : search.maw();
            search = new Search(world, from, maw, result.done(), level.getGameTime());
            SEARCHES.put(owner, search);
        }
        LodestoneTracker target = new LodestoneTracker(search.maw()
                .map(pos -> GlobalPos.of(level.dimension(), NetherLinks.matching(pos, world, level))), false);
        if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), target)) {
            stack.set(DataComponents.LODESTONE_TRACKER, target);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> lines,
                                TooltipFlag flag) {
        Consumer<Component> builder = lines::add;
        builder.accept(Component.translatable("item.agartha.polar_compass.desc").withStyle(ChatFormatting.GRAY));
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        if (tracker != null && tracker.target().isEmpty()) {
            boolean nether = context.level() != null && context.level().dimension() == Level.NETHER;
            builder.accept(Component.translatable(nether ? "item.agartha.polar_compass.none_nether" : "item.agartha.polar_compass.none").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
