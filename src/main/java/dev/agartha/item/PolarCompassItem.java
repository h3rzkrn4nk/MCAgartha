package dev.agartha.item;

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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/** Points to the nearest Polar Maw in the holder's dimension, and spins when none is within
 *  {@link PolarMawLocator#SEARCH_RADIUS_CHUNKS} chunks. The server stores the target as an
 *  untracked lodestone target, which the vanilla compass renderer already turns into a needle
 *  angle (see assets/agartha/items/polar_compass.json). */
public class PolarCompassItem extends Item {
    private static final int UPDATE_INTERVAL_TICKS = 10;
    /** A finished search is reused until the holder moves this far (blocks). */
    private static final int RESEARCH_DISTANCE = 48;
    private static final Map<Entity, Search> SEARCHES = new WeakHashMap<>();

    private record Search(ServerLevel level, BlockPos from, Optional<BlockPos> maw, boolean done) {}

    public PolarCompassItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if ((level.getGameTime() + owner.getId()) % UPDATE_INTERVAL_TICKS != 0) return;
        Search search = SEARCHES.get(owner);
        BlockPos here = owner.blockPosition();
        boolean stale = search == null || search.level() != level
                || (search.done() && search.from().distSqr(here) > (double) RESEARCH_DISTANCE * RESEARCH_DISTANCE);
        if (stale || !search.done()) {
            BlockPos from = stale ? here : search.from();
            PolarMawLocator.Result result = PolarMawLocator.nearest(level, from);
            // Keep pointing at the previous answer until the new search has settled.
            Optional<BlockPos> maw = result.done() || search == null || search.level() != level ? result.maw() : search.maw();
            search = new Search(level, from, maw, result.done());
            SEARCHES.put(owner, search);
        }
        LodestoneTracker target = new LodestoneTracker(search.maw().map(pos -> GlobalPos.of(level.dimension(), pos)), false);
        if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), target)) {
            stack.set(DataComponents.LODESTONE_TRACKER, target);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.agartha.polar_compass.desc").withStyle(ChatFormatting.GRAY));
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        if (tracker != null && tracker.target().isEmpty()) {
            builder.accept(Component.translatable("item.agartha.polar_compass.none").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
