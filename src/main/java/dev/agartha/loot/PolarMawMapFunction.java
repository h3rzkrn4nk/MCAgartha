package dev.agartha.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.PolarMawLocator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * {@code agartha:polar_maw_map}: turns an empty map into an explorer's map of the nearest
 * Overworld Polar Maw, like vanilla's exploration maps but aimed at the Maw itself (a Maw is a
 * feature, not a structure, so vanilla's structure search cannot find it). Uses the Polar
 * Compass's locator and leaves the empty map unchanged when no Maw lies within reach.
 */
public final class PolarMawMapFunction extends LootItemConditionalFunction {
    public static final DeferredRegister<LootItemFunctionType<?>> TYPES =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, "agartha");
    public static final int DEFAULT_SEARCH_RADIUS_CHUNKS = 512;
    public static final MapCodec<PolarMawMapFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).and(i.group(
            MapDecorationType.CODEC.optionalFieldOf("decoration", MapDecorationTypes.RED_X).forGetter(f -> f.decoration),
            Codec.BYTE.optionalFieldOf("zoom", (byte) 2).forGetter(f -> f.zoom),
            Codec.intRange(16, 2048).optionalFieldOf("search_radius_chunks", DEFAULT_SEARCH_RADIUS_CHUNKS)
                    .forGetter(f -> f.searchRadiusChunks)
    )).apply(i, PolarMawMapFunction::new));

    private static final java.util.function.Supplier<LootItemFunctionType<PolarMawMapFunction>> TYPE;

    static {
        TYPE = TYPES.register("polar_maw_map", () -> new LootItemFunctionType<>(MAP_CODEC));
    }

    private final Holder<MapDecorationType> decoration;
    private final byte zoom;
    private final int searchRadiusChunks;

    private PolarMawMapFunction(List<LootItemCondition> predicates, Holder<MapDecorationType> decoration, byte zoom,
            int searchRadiusChunks) {
        super(predicates);
        this.decoration = decoration;
        this.zoom = zoom;
        this.searchRadiusChunks = searchRadiusChunks;
    }

    @Override public LootItemFunctionType<PolarMawMapFunction> getType() { return TYPE.get(); }

    @Override public Set<LootContextParam<?>> getReferencedContextParams() { return Set.of(LootContextParams.ORIGIN); }

    @Override protected ItemStack run(ItemStack stack, LootContext context) {
        if (!stack.is(Items.MAP)) return stack;
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        ServerLevel level = context.getLevel();
        if (origin == null || !level.dimension().equals(Level.OVERWORLD)) return stack;
        BlockPos maw = PolarMawLocator.nearestNow(level, BlockPos.containing(origin), searchRadiusChunks);
        if (maw == null) return stack;
        ItemStack map = MapItem.create(level, maw.getX(), maw.getZ(), zoom, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, maw, "+", decoration);
        return map;
    }
}
