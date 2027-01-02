package dev.agartha.registry;

import dev.agartha.vril.DeadVaelRootsBlock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Registry families match the checked-in wood_sets manifest. Entity-rendered
 * furniture is tracked separately: no fake inventories, signs, or boat entities.
 */
public final class AgarthaFlora {
    public static final String[] SETS = {
        "spiritwood", "great_tree", "pale", "dreambloom", "palm", "duskwood", "mire",
        "vael_laced_spiritwood", "vael_laced_great_tree", "vael_laced_pale", "vael_laced_dreambloom", "vael_laced_duskwood",
        "amber_laced_spiritwood", "amber_laced_great_tree", "amber_laced_pale", "amber_laced_palm", "amber_laced_duskwood",
        "frostpine","galewood","cinderthorn","cloudcedar","brinewood","sinterwood","azurecap","hollowwood",
        "moonbirch","crimsonmaple","goldenash","cragpine","bloomwillow","glassroot","dreamcap","bonewood"
    };
    private static final java.util.Set<String> NEW_FAMILIES=java.util.Set.of("frostpine","galewood","cinderthorn","cloudcedar","brinewood","sinterwood","azurecap","hollowwood","moonbirch","crimsonmaple","goldenash","cragpine","bloomwillow","glassroot","dreamcap","bonewood");
    /** Partial laced sets (log, wood, stripped log and wood, leaves, sapling) of trees that had
     *  no laced form: {colour, base}. laced_variants.json, from tools/generate_laced_variants.py. */
    public static final String[][] LACED_VARIANTS = lacedVariants();
    /**
     * Small plants of dev/generators/generate_wild_plants.py: name, kind (grass gives way to blocks placed on it; tall is two
     * blocks high), what it stands on besides soil, and light.
     */
    static final String[][] NEW_WILD_PLANTS = {
        {"steppe_plumegrass", "grass", "DRY"}, {"highland_sedge", "grass", "ROCK"}, {"mist_fern", "grass", "ROCK"}, {"woodland_bracken", "grass", "SOIL"},
        {"split_leaf", "grass", "SOIL"}, {"gloom_bramble", "grass", "ASH"}, {"cinder_sprig", "grass", "ASH", "2"}, {"frost_tussock", "grass", "FROST"},
        {"dreamgrass", "grass", "DREAM"}, {"dune_grass", "grass", "DRY"}, {"scrub_sage", "grass", "DRY"}, {"meadow_clover", "grass", "SOIL"},
        {"crystal_sprout", "grass", "SURFACE", "5"}, {"azure_frond", "grass", "SURFACE", "6"}, {"hollow_tendril", "grass", "SURFACE", "3"},
        {"bird_of_paradise", "flower", "DRY"}, {"hibiscus", "flower", "DRY"}, {"canopy_orchid", "flower", "SOIL"}, {"steppe_poppy", "flower", "DRY"},
        {"mountain_gentian", "flower", "ROCK"}, {"cliff_edelweiss", "flower", "FROST"}, {"mire_pitcher", "flower", "SOIL"}, {"ember_lily", "flower", "ASH", "6"},
        {"ghost_pipe", "flower", "SOIL"}, {"snow_crocus", "flower", "FROST"}, {"sun_thistle", "flower", "DRY"}, {"sea_thrift", "flower", "ROCK"},
        {"steam_iris", "flower", "ROCK"}, {"prism_bloom", "flower", "ROCK", "5"}, {"amber_aster", "flower", "SOIL"},
        {"marsh_reed", "tall", "SOIL"}, {"heliconia", "tall", "SOIL"}, {"grove_foxglove", "tall", "SOIL"}};
    private static final String[][] OLD_WILD_PLANTS = {
        {"shore_blossom_coral", "grass", "DRY"}, {"shore_blossom_cream", "grass", "DRY"}, {"reef_bloom", "grass", "DRY"}, {"woodland_bell", "grass", "SOIL"},
        {"woodland_star", "grass", "SOIL"}, {"woodland_daisy", "grass", "SOIL"}, {"spirit_bloom", "grass", "SOIL"}, {"frostbell", "grass", "FROST"},
        {"aurora_bloom", "grass", "FROST"}, {"ash_flower_cluster", "grass", "ASH"}, {"dry_grass", "grass", "DRY"}, {"ash_grass", "grass", "ASH"},
        {"tall_tropical_grass", "tall", "DRY"}};
    static final String[][] WILD_PLANTS = java.util.stream.Stream.of(OLD_WILD_PLANTS, NEW_WILD_PLANTS)
            .flatMap(java.util.Arrays::stream).toArray(String[][]::new);
    private static final java.util.Set<String> VANILLA_TREES = java.util.Set.of(
            "oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak");
    public static final Map<String, Supplier<Block>> BLOCKS = new LinkedHashMap<>();
    public static final Map<String, WoodType> WOOD_TYPES = new LinkedHashMap<>();
    private static final Map<String, String> STRIPPED = new LinkedHashMap<>();

    public static void register() {
        for (String set : SETS) {
            int logLight = set.startsWith("vael_") ? 4 : set.startsWith("amber_") ? 6 : 0;
            int leafLight = set.startsWith("vael_") ? 2 : set.startsWith("amber_") ? 3 : 0;
            if (set.equals("cinderthorn")) { logLight=5; leafLight=3; }
            if (set.equals("azurecap") || set.equals("dreamcap")) logLight=6;
            if (set.equals("glassroot")) leafLight=5;
            int furnitureLight=NEW_FAMILIES.contains(set)?0:logLight;
            String stripped = stripped(set);
            if (set.equals("azurecap") || set.equals("dreamcap"))
                add(set+"_log",HugeMushroomBlock::new,Blocks.MUSHROOM_STEM,logLight);
            else add(set+"_log", FloraFireBlocks.Pillar::new, Blocks.OAK_LOG, logLight);
            add(stripped, FloraFireBlocks.Pillar::new, Blocks.STRIPPED_OAK_LOG, furnitureLight);
            add(set+"_wood", FloraFireBlocks.Pillar::new, Blocks.OAK_WOOD, furnitureLight);
            add(stripped.replace("_log", "_wood"), FloraFireBlocks.Pillar::new, Blocks.STRIPPED_OAK_WOOD, furnitureLight);
            STRIPPED.put(set+"_log", stripped);
            STRIPPED.put(set+"_wood", stripped.replace("_log", "_wood"));
            add(set+"_planks", FloraFireBlocks.Wood::new, Blocks.OAK_PLANKS, 0);
            if (set.equals("azurecap") || set.equals("dreamcap")) add(set+"_cap",HugeMushroomBlock::new,Blocks.BROWN_MUSHROOM_BLOCK,10);
            else if (set.equals("hollowwood")) add("hollowwood_roots",MangroveRootsBlock::new,Blocks.MANGROVE_ROOTS,0);
            else add(set+"_leaves", FloraFireBlocks.Leaves::new, Blocks.OAK_LEAVES, leafLight);
            add(set+"_sapling", p -> sapling(set+"_tree", p), Blocks.OAK_SAPLING, 0);
            add(set+"_slab", FloraFireBlocks.Slab::new, Blocks.OAK_SLAB, 0);
            add(set+"_stairs", p -> new FloraFireBlocks.Stairs(block(set+"_planks").defaultBlockState(),p), Blocks.OAK_STAIRS, 0);
            add(set+"_fence", FloraFireBlocks.Fence::new, Blocks.OAK_FENCE, 0);
            add(set+"_fence_gate", FloraFireBlocks.Gate::new, Blocks.OAK_FENCE_GATE, 0);
            add(set+"_door", FloraFireBlocks.Door::new, Blocks.OAK_DOOR, 0);
            add(set+"_trapdoor", FloraFireBlocks.Trapdoor::new, Blocks.OAK_TRAPDOOR, 0);
            add(set+"_button", FloraFireBlocks.Button::new, Blocks.OAK_BUTTON, 0);
            add(set+"_pressure_plate", FloraFireBlocks.Plate::new, Blocks.OAK_PRESSURE_PLATE, 0);
            add(set+"_ladder", FloraFireBlocks.Ladder::new, Blocks.LADDER, 0);
            add(set+"_bookshelf", FloraFireBlocks.Wood::new, Blocks.BOOKSHELF, 0);
            add(set+"_barrel", FloraFireBlocks.Barrel::new, Blocks.BARREL, 0);
            add(set+"_chest", p -> new SingleChest(set,p), Blocks.CHEST, 0);
            registerSigns(set);
        }
        for (String[] variant : LACED_VARIANTS) registerLacedVariant(variant[0], variant[1]);
        for(String family : new String[]{"frostpine","galewood","cinderthorn","cloudcedar","brinewood","sinterwood","azurecap","hollowwood","moonbirch","crimsonmaple","goldenash","cragpine","bloomwillow","glassroot","dreamcap","bonewood"})
            add("potted_"+family+"_sapling",p->new FlowerPotBlock(block(family+"_sapling"),p),Blocks.POTTED_DANDELION,0);
        add("frostpine_leaves_snowy",FloraFireBlocks.Leaves::new,Blocks.OAK_LEAVES,0);
        add("sinterwood_crust",Block::new,Blocks.CALCITE,0);
        for(String extra : new String[]{"frostpine_cone","galewood_tumbleweed","cinderthorn_thorns","hollowwood_stalagwood","crimsonmaple_fallen_leaf","goldenash_seedpod","cragpine_boulder_moss","glassroot_shard","bonewood_ribs"})
            add(extra,extra.equals("galewood_tumbleweed")?TumbleweedBlock::new:SurfaceFungus::new,Blocks.SHORT_GRASS,extra.equals("cinderthorn_thorns")?4:extra.equals("glassroot_shard")?5:0);
        for(String extra : new String[]{"moonbirch_catkin","brinewood_coral_fruit","bloomwillow_blossom_vine","cloudcedar_mist_moss"})
            add(extra,HangingPlant::new,Blocks.SHORT_GRASS,0);
        for(String family : new String[]{"azurecap","dreamcap"}) add(family+"_shelf",ShelfFungus::new,Blocks.BROWN_MUSHROOM,7);
        add("spiritwood_leaves_grove", FloraFireBlocks.Leaves::new, Blocks.OAK_LEAVES,0);
        add("great_tree_leaves_lanternfruit", FloraFireBlocks.Leaves::new, Blocks.OAK_LEAVES,4);
        add("dreambloom_leaves_grove", FloraFireBlocks.Leaves::new, Blocks.OAK_LEAVES,0);
        for (String name : new String[]{"dreamroot_flower","fern_glade_tuft","young_giant_fern","withered_giant_fern","foggy_hill_heath"})
            add(name,name.equals("dreamroot_flower") ? SurfaceFungus::new : FloraFireBlocks.Plant::new,Blocks.SHORT_GRASS,0);
        for (String[] plant : WILD_PLANTS) {
            String name = plant[0];
            var ground = WildPlants.Ground.valueOf(plant[2]);
            int light = plant.length > 3 ? Integer.parseInt(plant[3]) : 0;
            switch (plant[1]) {
                case "tall" -> add(name, p -> new WildPlants.Tall(ground, p), Blocks.TALL_GRASS, light);
                case "flower" -> add(name, p -> new WildPlants.Single(ground, p), Blocks.DANDELION, light);
                default -> add(name, p -> new WildPlants.Single(ground, p), Blocks.SHORT_GRASS, light);
            }
        }
        for (String[] plant : NEW_WILD_PLANTS) if (!plant[1].equals("tall"))
            add("potted_" + plant[0], p -> new FlowerPotBlock(block(plant[0]), p), Blocks.POTTED_DANDELION, plant.length > 3 ? Integer.parseInt(plant[3]) : 0);
        for (String name : new String[]{"pearlcap_small","dusk_mushroom","mire_mushroom","hot_spring_toadstool"}) {
            add(name,SurfaceFungus::new,Blocks.BROWN_MUSHROOM,name.equals("dusk_mushroom") ? 3 : 0);
        }
        for (String name : new String[]{"spring_moss","frost_moss","cliff_glow_lichen"})
            add(name,CarpetBlock::new,Blocks.MOSS_CARPET,name.equals("cliff_glow_lichen") ? 3 : 0);
        add("pale_moss_block",Block::new,Blocks.MOSS_BLOCK,0);
        add("mire_roots",MangroveRootsBlock::new,Blocks.MANGROVE_ROOTS,0);
        add("mire_water_lily",LilyPadBlock::new,Blocks.LILY_PAD,0);
        add("pearlcap_cap",HugeMushroomBlock::new,Blocks.BROWN_MUSHROOM_BLOCK,0);
        add("pearlcap_stem",HugeMushroomBlock::new,Blocks.MUSHROOM_STEM,0);
        add("pearlescent_froglight_cap",RotatedPillarBlock::new,Blocks.PEARLESCENT_FROGLIGHT,12);
        add("fallen_petals",FlowerBedBlock::new,Blocks.PINK_PETALS,0);
        add("coconut_cluster",HangingCluster::new,Blocks.HANGING_ROOTS,0);
        add("vael_laced_dead_vael_roots",DeadVaelRootsBlock::new,Blocks.SHORT_GRASS,2);
        for (String name : new String[]{"great_tree_vines","glow_vine","pale_hanging_moss","mire_hanging_moss"})
            add(name,FloraFireBlocks.Vine::new,Blocks.VINE,name.equals("glow_vine") ? 5 : 0);
        for (String plant : new String[]{"amber_laced_duskwood_sapling","amber_laced_great_tree_sapling","amber_laced_pale_sapling","amber_laced_palm_sapling","amber_laced_spiritwood_sapling","ash_flower","aurora_bloom","dreambloom_sapling","dreamroot_flower","dusk_mushroom","duskwood_sapling","fern_glade_tuft","foggy_hill_heath","frostbell","great_tree_sapling","hot_spring_toadstool","mire_mushroom","mire_sapling","pale_sapling","palm_sapling","pearlcap_small","reef_bloom","shore_blossom_coral","shore_blossom_cream","spirit_bloom","vael_laced_dreambloom_sapling","vael_laced_duskwood_sapling","vael_laced_great_tree_sapling","vael_laced_pale_sapling","vael_laced_spiritwood_sapling","woodland_bell","woodland_daisy","woodland_star"}) {
            add("potted_"+plant,p -> new FlowerPotBlock(block(plant),p),Blocks.POTTED_DANDELION,0);
        }
    }

    public static SaplingBlock sapling(String feature, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath("agartha",feature));
        var grower = new TreeGrower("agartha:"+feature, Optional.empty(),Optional.of(key),Optional.empty());
        // A laced sapling plants where its base family's sapling does.
        String base = feature.replaceFirst("_tree$","").replaceFirst("^(vael|amber)_laced_","");
        return base.equals("palm")
                ? new PalmSapling(grower,properties) : NEW_FAMILIES.contains(base)
                    ? new TerrainSapling(grower,properties) : new SaplingBlock(grower,properties);
    }

    private static String[][] lacedVariants() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String base : new String[]{"frostpine","bonewood","crimsonmaple","moonbirch","brinewood","sinterwood","cloudcedar","galewood","cinderthorn"})
            for (String colour : new String[]{"vael","amber"}) out.add(new String[]{colour, base});
        out.add(new String[]{"vael","palm"});
        out.add(new String[]{"amber","dreambloom"});
        for (String base : new String[]{"oak","birch","spruce","jungle","acacia","dark_oak","mangrove","cherry","pale_oak"})
            for (String colour : new String[]{"vael","amber"}) out.add(new String[]{colour, base});
        return out.toArray(String[][]::new);
    }

    /** Log, wood, stripped log and wood, leaves and sapling of one partial laced set. They
     *  glow as the full laced sets do (logs 4 or 6, leaves 2 or 3) and copy their base tree's
     *  block properties (vanilla bases: the vanilla blocks' sounds and strength). */
    private static void registerLacedVariant(String colour, String base) {
        String family = colour + "_laced_" + base;
        int logLight = colour.equals("vael") ? 4 : 6, leafLight = colour.equals("vael") ? 2 : 3;
        boolean vanilla = VANILLA_TREES.contains(base);
        Block log = vanilla ? vanillaBlock(base + "_log") : Blocks.OAK_LOG;
        Block stripped = vanilla ? vanillaBlock("stripped_" + base + "_log") : Blocks.STRIPPED_OAK_LOG;
        Block wood = vanilla ? vanillaBlock(base + "_wood") : Blocks.OAK_WOOD;
        Block strippedWood = vanilla ? vanillaBlock("stripped_" + base + "_wood") : Blocks.STRIPPED_OAK_WOOD;
        Block leaves = vanilla ? vanillaBlock(base + "_leaves") : Blocks.OAK_LEAVES;
        Block sapling = base.equals("mangrove") ? Blocks.MANGROVE_PROPAGULE : vanilla ? vanillaBlock(base + "_sapling") : Blocks.OAK_SAPLING;
        String strippedLog = stripped(family);
        add(family + "_log", FloraFireBlocks.Pillar::new, log, logLight);
        add(strippedLog, FloraFireBlocks.Pillar::new, stripped, logLight);
        add(family + "_wood", FloraFireBlocks.Pillar::new, wood, logLight);
        add(strippedLog.replace("_log", "_wood"), FloraFireBlocks.Pillar::new, strippedWood, logLight);
        STRIPPED.put(family + "_log", strippedLog);
        STRIPPED.put(family + "_wood", strippedLog.replace("_log", "_wood"));
        add(family + "_leaves", FloraFireBlocks.Leaves::new, leaves, leafLight);
        // Propagule properties (hanging, waterlogging) do not fit an ordinary sapling.
        add(family + "_sapling", p -> sapling(family + "_tree", p), sapling == Blocks.MANGROVE_PROPAGULE ? Blocks.OAK_SAPLING : sapling, 0);
    }

    private static Block vanillaBlock(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
    }
    private static void add(String name, Function<BlockBehaviour.Properties, ? extends Block> factory, Block template, int light) {
        var existing = AgarthaBlocks.BLOCKS.getEntries().stream().filter(e -> e.getId().getPath().equals(name)).findFirst();
        if (existing.isPresent()) { BLOCKS.put(name, () -> existing.get().get()); return; }
        var holder = AgarthaBlocks.BLOCKS.registerBlock(name, factory,
                () -> BlockBehaviour.Properties.ofFullCopy(template).lightLevel(s -> light)
                        .overrideDescription("block.agartha."+name)
                        .overrideLootTable(Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                                Identifier.fromNamespaceAndPath("agartha","blocks/"+name)))));
        BLOCKS.put(name, holder::get);
        if (name.equals("mire_water_lily")) {
            AgarthaBlocks.ITEMS.registerItem(name,p -> new net.minecraft.world.item.PlaceOnWaterBlockItem(holder.get(),p));
        } else {
            AgarthaBlocks.ITEMS.registerSimpleBlockItem(name,holder);
        }
    }
    public static Block block(String name) {
        var entry=BLOCKS.get(name);
        if (entry!=null) return entry.get();
        return AgarthaBlocks.BLOCKS.getEntries().stream().filter(e -> e.getId().getPath().equals(name)).findFirst().orElseThrow().get();
    }
    private static void registerSigns(String family) {
        WoodType type=WoodType.register(new WoodType("agartha:"+family,BlockSetType.OAK));
        WOOD_TYPES.put(family,type);
        var standing=AgarthaBlocks.BLOCKS.registerBlock(family+"_sign",p -> new StandingSignBlock(type,p),
                () -> BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SIGN)
                        .overrideDescription("block.agartha."+family+"_sign")
                        .overrideLootTable(Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                                Identifier.fromNamespaceAndPath("agartha","blocks/"+family+"_sign")))));
        var wall=AgarthaBlocks.BLOCKS.registerBlock(family+"_wall_sign",p -> new WallSignBlock(type,p),
                () -> BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WALL_SIGN)
                        .overrideDescription("block.agartha."+family+"_sign")
                        .overrideLootTable(Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                                Identifier.fromNamespaceAndPath("agartha","blocks/"+family+"_wall_sign")))));
        BLOCKS.put(family+"_sign",standing::get); BLOCKS.put(family+"_wall_sign",wall::get);
        AgarthaBlocks.ITEMS.registerItem(family+"_sign",p -> new net.minecraft.world.item.SignItem(standing.get(),wall.get(),p.stacksTo(16)));
    }
    public static void addEntityBlocks(net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent event) {
        event.modify(net.minecraft.world.level.block.entity.BlockEntityType.BARREL,
                java.util.Arrays.stream(SETS).map(s -> block(s+"_barrel")).toArray(Block[]::new));
        event.modify(net.minecraft.world.level.block.entity.BlockEntityType.SIGN,
                java.util.Arrays.stream(SETS).flatMap(s -> java.util.stream.Stream.of(block(s+"_sign"),block(s+"_wall_sign"))).toArray(Block[]::new));
        event.modify(net.minecraft.world.level.block.entity.BlockEntityType.CHEST,
                java.util.Arrays.stream(SETS).map(s -> block(s+"_chest")).toArray(Block[]::new));
    }
    public static String stripped(String set) {
        return set.startsWith("vael_laced_") ? "vael_laced_stripped_"+set.substring(11)+"_log"
                : set.startsWith("amber_laced_") ? "amber_laced_stripped_"+set.substring(12)+"_log"
                : "stripped_"+set+"_log";
    }
    public static void strip(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != ItemAbilities.AXE_STRIP) return;
        STRIPPED.forEach((from,to) -> {
            if (event.getState().is(block(from))) event.setFinalState(block(to).defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS,event.getState().hasProperty(RotatedPillarBlock.AXIS) ? event.getState().getValue(RotatedPillarBlock.AXIS) : Direction.Axis.Y));
        });
    }
    private static final class TerrainSapling extends SaplingBlock {
        TerrainSapling(TreeGrower grower,BlockBehaviour.Properties p){super(grower,p);}
        @Override protected boolean mayPlaceOn(BlockState state,BlockGetter level,BlockPos pos){
            return super.mayPlaceOn(state,level,pos) || state.isFaceSturdy(level,pos,Direction.UP);
        }
    }
    private static final class HangingPlant extends BushBlock {
        // Grass also sinks a little into the ground at random: up here that would tear a plant off its leaves.
        HangingPlant(BlockBehaviour.Properties p){super(p.offsetType(BlockBehaviour.OffsetType.XZ));}
        // Not so far that it hangs beside its leaves.
        @Override protected float getMaxHorizontalOffset(){return .125F;}
        @Override protected boolean canSurvive(BlockState s,net.minecraft.world.level.LevelReader l,BlockPos p){
            var above=l.getBlockState(p.above());
            return above.is(net.minecraft.tags.BlockTags.LEAVES) || above.is(net.minecraft.tags.BlockTags.LOGS) || above.getBlock() instanceof HangingPlant;
        }
    }
    /** Brackets that grow out of the side of a giant mushroom; FACING points away from it. */
    public static final class ShelfFungus extends BushBlock {
        public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING =
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        private static final Map<Direction,net.minecraft.world.phys.shapes.VoxelShape> SHAPES =
                net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(Block.box(1,2,8,15,14,16));
        ShelfFungus(BlockBehaviour.Properties p){
            super(p.randomTicks());
            registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){return SHAPES.get(s.getValue(FACING));}
        private static boolean holds(BlockGetter l,BlockPos p,Direction facing){
            return l.getBlockState(p.relative(facing.getOpposite())).getBlock() instanceof HugeMushroomBlock;
        }
        /** Turned to a mushroom beside it if it hangs on none: also those from worlds in which shelves had no direction. */
        public static BlockState held(BlockState s,BlockGetter l,BlockPos p){
            if(holds(l,p,s.getValue(FACING)))return s;
            for(Direction d:Direction.Plane.HORIZONTAL)if(holds(l,p,d))return s.setValue(FACING,d);
            return s;
        }
        @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){
            Direction side=c.getClickedFace();
            var s=held(side.getAxis().isHorizontal()?defaultBlockState().setValue(FACING,side):defaultBlockState(),c.getLevel(),c.getClickedPos());
            return s.canSurvive(c.getLevel(),c.getClickedPos())?s:null;
        }
        @Override protected boolean canSurvive(BlockState s,net.minecraft.world.level.LevelReader l,BlockPos p){
            for(Direction d:Direction.Plane.HORIZONTAL)if(holds(l,p,d))return true;
            return false;
        }
        @Override protected BlockState updateShape(BlockState s,net.minecraft.world.level.LevelReader l,net.minecraft.world.level.ScheduledTickAccess t,BlockPos p,
                Direction d,BlockPos np,BlockState n,net.minecraft.util.RandomSource r){
            var next=super.updateShape(s,l,t,p,d,np,n,r);
            return next.is(this)?held(next,l,p):next;
        }
        @Override protected void randomTick(BlockState s,net.minecraft.server.level.ServerLevel l,BlockPos p,net.minecraft.util.RandomSource r){
            var next=held(s,l,p);
            if(next!=s)l.setBlock(p,next,Block.UPDATE_CLIENTS);
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
        @Override protected BlockState mirror(BlockState s,Mirror m){return s.setValue(FACING,m.mirror(s.getValue(FACING)));}
    }
    private static final class SurfaceFungus extends BushBlock {
        SurfaceFungus(BlockBehaviour.Properties p) { super(p); }
        @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.isFaceSturdy(level,pos,Direction.UP);
        }
    }
    private static final class PalmSapling extends SaplingBlock {
        PalmSapling(TreeGrower grower, BlockBehaviour.Properties properties) { super(grower,properties); }
        @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return super.mayPlaceOn(state,level,pos) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND);
        }
    }
    private static final class HangingCluster extends BushBlock {
        HangingCluster(BlockBehaviour.Properties p) { super(p); }
        @Override protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.above()).is(net.minecraft.tags.BlockTags.LEAVES);
        }
        @Override protected void entityInside(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity entity,
                net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean precise) {
            super.entityInside(state, level, pos, entity, effects, precise);
            if (level instanceof net.minecraft.server.level.ServerLevel server) dev.agartha.world.Coconuts.struck(server, pos, entity);
        }
    }
    /** Supplied chest artwork has single chests only; never join into missing halves. */
    public static final class SingleChest extends ChestBlock implements FloraFireBlocks.FireValues {
        public final String family;
        SingleChest(String family,BlockBehaviour.Properties properties) {
            super(() -> net.minecraft.world.level.block.entity.BlockEntityType.CHEST,
                    net.minecraft.sounds.SoundEvents.CHEST_OPEN,net.minecraft.sounds.SoundEvents.CHEST_CLOSE,properties);
            this.family=family;
        }
        @Override public boolean chestCanConnectTo(BlockState state) { return false; }
    }
    private AgarthaFlora() {}
}
