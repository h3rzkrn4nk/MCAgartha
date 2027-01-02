package dev.agartha.client;

import com.mojang.math.OctahedralGroup;
import com.mojang.math.Quadrant;
import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * Minecraft's own small plants have depth in Agartha, like those of the mod, and stay as they are in every other dimension. The
 * setting {@code plants_3d} governs them too. Their models come from {@code dev/generators/vanilla_plant_models.py}.
 */
final class VanillaPlants extends DelegateBlockStateModel {
    /** One block high. */
    static final List<String> LOW = List.of("short_grass", "fern", "dead_bush", "bush", "firefly_bush", "short_dry_grass", "tall_dry_grass",
            "sugar_cane", "seagrass", "brown_mushroom", "red_mushroom", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
            "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "wither_rose", "torchflower");
    static final List<String> TALL = List.of("tall_grass", "large_fern", "tall_seagrass", "sunflower", "lilac", "rose_bush", "peony");
    static final String BERRIES = "sweet_berry_bush";
    /** Canes stand in columns that must meet, and sunflowers look east. */
    private static final Set<String> UNTURNED = Set.of("sugar_cane", "sunflower");

    /** The folders of the looks, by {@link PlantDetail}'s levels. */
    private static final List<String> LOOKS = List.of("far/vanilla/", "mid/vanilla/", "vanilla/");
    private static final Map<String, List<StandaloneModelKey<BlockStateModel>>> KEYS = new HashMap<>();

    static {
        for (String name : LOW) key(name, !UNTURNED.contains(name));
        for (String name : TALL) for (String half : List.of("_bottom", "_top")) key(name + half, !UNTURNED.contains(name));
        for (int age = 0; age <= SweetBerryBushBlock.MAX_AGE; age++) key(BERRIES + "_stage" + age, true);
    }

    /** For every level of detail, the model in each of its turns. */
    private final List<List<BlockStateModel>> looks;

    private VanillaPlants(BlockStateModel flat, List<List<BlockStateModel>> looks) {
        super(flat);
        this.looks = looks;
    }

    private static void key(String model, boolean turned) {
        for (String look : LOOKS) {
            List<StandaloneModelKey<BlockStateModel>> keys = new ArrayList<>();
            for (int turn = 0; turn < (turned ? 4 : 1); turn++) {
                String name = Agartha.MOD_ID + ":" + look + model + "#" + turn;
                keys.add(new StandaloneModelKey<>(() -> name));
            }
            KEYS.put(look + model, keys);
        }
    }

    static void register(ModelEvent.RegisterStandalone event) {
        KEYS.forEach((model, keys) -> {
            Identifier id = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "block/" + model);
            for (int turn = 0; turn < keys.size(); turn++) {
                var rotation = BlockModelRotation.get(Quadrant.fromXYAngles(Quadrant.R0, Quadrant.values()[turn]));
                event.register(keys.get(turn), SimpleUnbakedStandaloneModel.blockStateModel(id, rotation));
            }
        });
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        var baked = event.getBakingResult().standaloneModels();
        event.getBakingResult().blockStateModels().replaceAll((state, flat) -> {
            String model = model(state);
            return model == null ? flat : new VanillaPlants(flat,
                    LOOKS.stream().map(look -> KEYS.get(look + model).stream().map(baked::get).toList()).toList());
        });
    }

    /** The model a state has in Agartha, or null if it keeps its own. */
    static String model(BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) return null;
        String name = id.getPath();
        if (LOW.contains(name)) return name;
        if (TALL.contains(name)) return name + (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? "_top" : "_bottom");
        return name.equals(BERRIES) ? name + "_stage" + state.getValue(SweetBerryBushBlock.AGE) : null;
    }

    private static boolean here(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        return PlantLook.inUse() && level != null && level.dimension() == Agartha.AGARTHA_LEVEL;
    }

    private BlockStateModel look(BlockPos pos, RandomSource random) {
        List<BlockStateModel> deep = looks.get(PlantDetail.at(pos));
        return deep.size() == 1 ? deep.getFirst() : deep.get(random.nextInt(deep.size()));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        if (here(pos)) look(pos, random).collectParts(level, pos, state, random, parts);
        else super.collectParts(level, pos, state, random, parts);
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return here(pos) ? look(pos, random) : super.createGeometryKey(level, pos, state, random);
    }
}
