package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.boss.DreamFireBlock;
import java.util.function.Supplier;
import dev.agartha.world.structure.AtlantisMuralBlock;
import dev.agartha.world.structure.HamletWallBlock;
import dev.agartha.world.structure.AtlantisStageLeverBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

public final class AgarthaBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Agartha.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Agartha.MOD_ID);

    public static final DeferredBlock<Block> VAEL_BRICKS = solid("vael_stone", 3.0F);
    public static final DeferredBlock<Block> VAEL_STONE = VAEL_BRICKS;
    public static final DeferredBlock<HamletWallBlock> HAMLET_WALL = BLOCKS.registerBlock(
            "hamlet_wall", HamletWallBlock::new, () -> Properties.ofFullCopy(VAEL_STONE.get())
                    .overrideLootTable(VAEL_STONE.get().getLootTable()).lightLevel(s -> s.getValue(HamletWallBlock.LIT) ? 13 : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final DeferredBlock<Block> VAEL_STONE_CRACKED = solid("vael_stone_cracked", 2.0F);
    public static final DeferredBlock<Block> VAEL_STONE_MOSSY = solid("vael_stone_mossy", 3.0F);
    public static final DeferredBlock<Block> VAEL_CARVED_STONE = solid("vael_carved_stone", 3.0F);
    public static final DeferredBlock<Block> AGARTHA_STONE_GREY = solid("agartha_stone_grey", 1.5F);
    public static final DeferredBlock<Block> AGARTHA_STONE_BLUE_GREY = solid("agartha_stone_blue_grey", 1.5F);
    public static final DeferredBlock<Block> AGARTHA_COBBLE_GREY = solid("agartha_cobble_grey", 2.0F);
    public static final DeferredBlock<Block> AGARTHA_COBBLE_BLUE_GREY = solid("agartha_cobble_blue_grey", 2.0F);
    public static final DeferredBlock<AtlantisMuralBlock> ATLANTIS_MURAL = BLOCKS.registerBlock(
            "atlantis_mural", AtlantisMuralBlock::new,
            properties -> properties.strength(1.5F, 6.0F).sound(AgarthaSoundTypes.BRONZE).requiresCorrectToolForDrops().noLootTable());
    public static final DeferredBlock<AtlantisStageLeverBlock> ATLANTIS_STAGE_LEVER = BLOCKS.registerBlock(
            "atlantis_stage_lever", AtlantisStageLeverBlock::new, () -> Properties.ofFullCopy(Blocks.LEVER).noLootTable());
    public static final DeferredBlock<Block> SUN_INLAY = solid("sun_inlay", 2.0F);
    /** Temple door seals: unbreakable until their puzzle is solved (see PuzzleDoors). */
    public static final DeferredBlock<dev.agartha.world.puzzle.SealBlock> VAEL_SEAL = BLOCKS.registerBlock(
            "vael_seal", dev.agartha.world.puzzle.SealBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(SoundType.STONE).noLootTable());
    /** The cradles of the Sun-Lens halves (Keeper Library vault, Sun Temple glyph vault). */
    public static final DeferredBlock<dev.agartha.world.puzzle.SunLensCradleBlock> SUN_LENS_CRADLE = BLOCKS.registerBlock(
            "sun_lens_cradle", dev.agartha.world.puzzle.SunLensCradleBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(AgarthaSoundTypes.BRONZE).noOcclusion()
                    .lightLevel(s -> 9).noLootTable());
    /** The chime frame at the heart of the Gale's Broken Ring (Castle in the Sky). */
    public static final DeferredBlock<dev.agartha.boss.ChimeStandBlock> GALE_CHIME_STAND = BLOCKS.registerBlock(
            "gale_chime_stand", dev.agartha.boss.ChimeStandBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(AgarthaSoundTypes.BRONZE).noOcclusion()
                    .lightLevel(s -> s.getValue(dev.agartha.boss.ChimeStandBlock.HUNG) ? 10 : 6).noLootTable());
    /** The Castle in the Sky's three rotating markers and the inscribed stones of its archive (see SkyArchive). */
    public static final DeferredBlock<dev.agartha.boss.SightingMarkerBlock> SIGHTING_MARKER = BLOCKS.registerBlock(
            "sighting_marker", dev.agartha.boss.SightingMarkerBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(AgarthaSoundTypes.BRONZE).noOcclusion().noLootTable());
    public static final DeferredBlock<dev.agartha.boss.SurveyTabletBlock> SURVEY_TABLET = BLOCKS.registerBlock(
            "survey_tablet", dev.agartha.boss.SurveyTabletBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(SoundType.STONE).noOcclusion()
                    .lightLevel(s -> s.getValue(dev.agartha.boss.SurveyTabletBlock.PAGE) == dev.agartha.boss.SurveyTabletBlock.SONG ? 7 : 0).noLootTable());
    /** The seat that steers a harnessed sky whale from its deck. */
    public static final DeferredBlock<dev.agartha.entity.WhaleHelmBlock> WHALE_HELM = BLOCKS.registerBlock(
            "whale_helm", dev.agartha.entity.WhaleHelmBlock::new,
            properties -> properties.strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredBlock<dev.agartha.world.puzzle.SunOpticBlock> SUN_TEMPLE_MIRROR = BLOCKS.registerBlock(
            "sun_temple_mirror", properties -> new dev.agartha.world.puzzle.SunOpticBlock(properties, true),
            properties -> properties.strength(0.65F).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredBlock<dev.agartha.world.puzzle.SunOpticBlock> DAWN_LENS = BLOCKS.registerBlock(
            "dawn_lens", properties -> new dev.agartha.world.puzzle.SunOpticBlock(properties, false),
            properties -> properties.strength(1.5F).sound(AgarthaSoundTypes.BRONZE).noOcclusion().lightLevel(state -> 12));
    /** The humming stone of a Whispering Cairn (Overworld snow): Vael fragments, the Maw's direction, a Rimeshard. */
    public static final DeferredBlock<dev.agartha.world.cairn.WhisperingCairnBlock> WHISPERING_CAIRN = BLOCKS.registerBlock(
            "whispering_cairn", dev.agartha.world.cairn.WhisperingCairnBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(SoundType.STONE).lightLevel(s -> 5).noLootTable());
    /** Climbing gear (see dev.agartha.climbing.Climbing): hanging expedition rope and its wall anchor. */
    public static final DeferredBlock<dev.agartha.climbing.ExpeditionRopeBlock> EXPEDITION_ROPE = BLOCKS.registerBlock(
            "expedition_rope", dev.agartha.climbing.ExpeditionRopeBlock::new,
            properties -> properties.noCollision().noOcclusion().strength(0.2F).sound(SoundType.WOOL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredBlock<dev.agartha.climbing.IronPitonBlock> IRON_PITON = BLOCKS.registerBlock(
            "iron_piton", dev.agartha.climbing.IronPitonBlock::new,
            // Pulled out by hand in a moment (strength 0.15): unscrewing is easy, setting takes a hold.
            properties -> properties.noCollision().noOcclusion().strength(0.15F).sound(SoundType.CHAIN)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredBlock<DreamFireBlock> DREAM_FIRE = BLOCKS.registerBlock(
            "dream_fire", DreamFireBlock::new, properties -> Properties.ofFullCopy(Blocks.FIRE));
    public static final DeferredBlock<Block> MIRROR = BLOCKS.registerSimpleBlock("mirror",
            properties -> properties.strength(0.3F).noOcclusion().sound(SoundType.GLASS));
    public static final DeferredBlock<Block> MIRROR_CORRUPTED = BLOCKS.registerSimpleBlock("mirror_corrupted",
            properties -> properties.strength(0.3F).noOcclusion().sound(SoundType.GLASS));
    public static final DeferredBlock<dev.agartha.boss.MirrorFrameBlock> MIRROR_FRAME = BLOCKS.registerBlock(
            "mirror_frame",dev.agartha.boss.MirrorFrameBlock::new,
            properties -> properties.strength(0.3F).noOcclusion().sound(SoundType.GLASS));
    public static final DeferredBlock<Block> MIRROR_FRAME_LEFT = mirrorFramePart("mirror_frame_left");
    public static final DeferredBlock<Block> MIRROR_FRAME_RIGHT = mirrorFramePart("mirror_frame_right");
    public static final DeferredBlock<Block> MIRROR_FRAME_TOP = mirrorFramePart("mirror_frame_top");
    public static final DeferredBlock<Block> MIRROR_FRAME_BOTTOM = mirrorFramePart("mirror_frame_bottom");
    public static final DeferredBlock<Block> MIRROR_FRAME_CORNER_BOTTOM_LEFT = mirrorFramePart("mirror_frame_corner_bottom_left");
    public static final DeferredBlock<Block> MIRROR_FRAME_CORNER_BOTTOM_RIGHT = mirrorFramePart("mirror_frame_corner_bottom_right");
    public static final DeferredBlock<Block> MIRROR_FRAME_CORNER_TOP_LEFT = mirrorFramePart("mirror_frame_corner_top_left");
    public static final DeferredBlock<Block> MIRROR_FRAME_CORNER_TOP_RIGHT = mirrorFramePart("mirror_frame_corner_top_right");
    public static final DeferredBlock<dev.agartha.world.GeyserVentBlock> GEYSER_VENT = BLOCKS.registerBlock(
            "geyser_vent", dev.agartha.world.GeyserVentBlock::new,
            () -> Properties.ofFullCopy(Blocks.CALCITE).overrideDescription("block.agartha.geyser_vent")
                    .overrideLootTable(java.util.Optional.of(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.LOOT_TABLE,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"blocks/geyser_vent")))));
    public static final BooleanProperty SEAM_RING_RIM_IS_PAD = BooleanProperty.create("is_pad");
    public static final DeferredBlock<Block> SEAM_RING_RIM = BLOCKS.registerBlock(
            "seam_ring_rim",
            SeamRingRimBlock::new,
            properties -> properties.strength(4.0F, 8.0F).requiresCorrectToolForDrops()
    );
    public static final DeferredBlock<Block> MAW_SKY_AGARTHA_NARROW = mawSkyView("maw_sky_agartha_narrow");
    public static final DeferredBlock<Block> MAW_SKY_AGARTHA_WIDE = mawSkyView("maw_sky_agartha_wide");
    public static final DeferredBlock<Block> MAW_SKY_OVERWORLD_NARROW = mawSkyView("maw_sky_overworld_narrow");
    public static final DeferredBlock<Block> MAW_SKY_OVERWORLD_WIDE = mawSkyView("maw_sky_overworld_wide");
    public static final DeferredBlock<Block> CELESTIAL_VAULT = BLOCKS.registerBlock("celestial_vault",
            properties -> new Block(properties) {
                @Override
                public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
                    // Local glints break up repeated sky tiles without ticking the vault on the server.
                    if (random.nextInt(64) != 0) return;
                    for (Direction side : Direction.values()) {
                        if (!level.isEmptyBlock(pos.relative(side))) continue;
                        var center = net.minecraft.world.phys.Vec3.atCenterOf(pos).relative(side, 0.6);
                        double dx = side.getStepX() == 0 ? 0.055 : 0;
                        double dz = side.getStepX() == 0 ? 0 : 0.055;
                        level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                                center.x, center.y, center.z, dx, -0.025, dz);
                        return;
                    }
                }
            },
            properties -> properties.strength(3.0F, 6.0F).requiresCorrectToolForDrops().lightLevel(state -> 9).noLootTable());
    /** For builders, from the creative menu only: Atlantis's sky drops nothing. */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CELESTIAL_VAULT_ITEM =
            ITEMS.registerSimpleBlockItem("celestial_vault", CELESTIAL_VAULT);
    public static final DeferredBlock<Block> CRUSTGLASS = BLOCKS.registerSimpleBlock(
            "crustglass",
            properties -> properties.strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 5)
                    .noOcclusion()
                    .sound(SoundType.GLASS)
    );
    public static final DeferredBlock<Block> MAW_RETURN_GLASS = BLOCKS.registerBlock(
            "maw_return_glass",
            MawReturnPlatformBlock::new,
            properties -> properties.strength(3.0F, 6.0F).requiresCorrectToolForDrops()
                    .noOcclusion().noLootTable().sound(AgarthaSoundTypes.CRYSTAL)
    );
    /** Operator-placed, invisible, non-colliding trigger for the explicit crossing route. */
    public static final DeferredBlock<Block> CROSSING_DEBUG_TRIGGER = BLOCKS.registerSimpleBlock(
            "crossing_debug_trigger",
            properties -> properties.noCollision().noOcclusion().strength(-1.0F, 3600000.0F)
    );
    public static final IntegerProperty MAW_TYPE = IntegerProperty.create("maw_type", 0, 5);
    public static final DeferredBlock<Block> MAW_STANDING_STONE = BLOCKS.registerBlock(
            "maw_standing_stone",
            MawStandingStoneBlock::new,
            properties -> properties.strength(4.0F, 8.0F).requiresCorrectToolForDrops()
    );
    public static final DeferredBlock<Block> HOLLOWED_STONE = solid("hollowed_stone", 3.0F);
    public static final DeferredBlock<Block> FLOATING_STONE = solid("floating_stone", 2.0F);
    public static final DeferredBlock<dev.agartha.world.structure.MillWheelBlock> MILL_WHEEL = BLOCKS.registerBlock(
            "mill_wheel", dev.agartha.world.structure.MillWheelBlock::new,
            p -> p.strength(1.5F).sound(SoundType.WOOD).noOcclusion());
    /** Only in the High Archive's big tower. It has no item. */
    public static final DeferredBlock<dev.agartha.world.structure.PendulumBlock> PENDULUM = BLOCKS.registerBlock(
            "pendulum", dev.agartha.world.structure.PendulumBlock::new,
            p -> p.strength(5.0F, 6.0F).sound(SoundType.CHAIN).noOcclusion().noLootTable());
    /** Wagon wheels (decorative): the Wayfarers' camps and wagon camp. */
    public static final DeferredBlock<WagonWheelBlock> WAGON_WHEEL = BLOCKS.registerBlock(
            "wagon_wheel", WagonWheelBlock::new,
            p -> p.strength(1.5F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredBlock<WagonWheelBlock> BROKEN_WAGON_WHEEL = BLOCKS.registerBlock(
            "broken_wagon_wheel", WagonWheelBlock::new,
            p -> p.strength(1.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    // ---- Hollowed stone, worked (decorative) ----
    public static final DeferredBlock<Block> POLISHED_HOLLOWED_STONE = solid("polished_hollowed_stone", 3.0F);
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> POLISHED_HOLLOWED_STONE_STAIRS =
            stairs("polished_hollowed_stone_stairs", POLISHED_HOLLOWED_STONE);
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> POLISHED_HOLLOWED_STONE_SLAB =
            slab("polished_hollowed_stone_slab");
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> POLISHED_HOLLOWED_STONE_WALL =
            wall("polished_hollowed_stone_wall");
    public static final DeferredBlock<Block> HOLLOWED_STONE_BRICKS = solid("hollowed_stone_bricks", 3.0F);
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> HOLLOWED_STONE_BRICK_STAIRS =
            stairs("hollowed_stone_brick_stairs", HOLLOWED_STONE_BRICKS);
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> HOLLOWED_STONE_BRICK_SLAB =
            slab("hollowed_stone_brick_slab");
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> HOLLOWED_STONE_BRICK_WALL =
            wall("hollowed_stone_brick_wall");
    public static final DeferredBlock<Block> CRACKED_HOLLOWED_STONE_BRICKS = solid("cracked_hollowed_stone_bricks", 3.0F);
    public static final DeferredBlock<Block> CHISELED_HOLLOWED_STONE = solid("chiseled_hollowed_stone", 3.0F);
    /** The Hollowed's seal: a {@link dev.agartha.world.puzzle.SealBlock} in hollowed stone (the Warren's throne exit). */
    public static final DeferredBlock<dev.agartha.world.puzzle.SealBlock> HOLLOWED_SEAL = BLOCKS.registerBlock(
            "hollowed_seal", dev.agartha.world.puzzle.SealBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).sound(AgarthaSoundTypes.HOLLOWED).noLootTable());
    public static final DeferredBlock<InvertedWaterfallBlock> INVERTED_WATERFALL = BLOCKS.registerBlock(
            "inverted_waterfall",
            InvertedWaterfallBlock::new,
            properties -> properties.noCollision().noOcclusion().strength(0.0F)
    );
    /** Depletes as players draw Vril from it; see {@link dev.agartha.vril.VrilCrystalBlock}. */
    public static final DeferredBlock<dev.agartha.vril.VrilCrystalBlock> VRIL_CRYSTAL = BLOCKS.registerBlock(
            "vril_crystal",
            dev.agartha.vril.VrilCrystalBlock::new,
            properties -> properties.strength(3.0F, 4.5F).sound(AgarthaSoundTypes.CRYSTAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(dev.agartha.vril.VrilCrystalBlock::light)
    );
    public static final DeferredBlock<Block> SPIRITWOOD_PLANKS = BLOCKS.registerBlock("spiritwood_planks", FloraFireBlocks.Wood::new, p -> p.strength(2,3).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> GREAT_TREE_BARK = BLOCKS.registerBlock("great_tree_bark", FloraFireBlocks.Pillar::new, p -> p.strength(2).sound(SoundType.WOOD).ignitedByLava());

    public static final DeferredBlock<RotatedPillarBlock> SPIRITWOOD_LOG = log("spiritwood_log");
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SPIRITWOOD_LOG = log("stripped_spiritwood_log");
    public static final DeferredBlock<RotatedPillarBlock> PALE_LOG = log("pale_log");

    public static final DeferredBlock<TintedParticleLeavesBlock> SPIRITWOOD_LEAVES = leaves("spiritwood_leaves");
    public static final DeferredBlock<TintedParticleLeavesBlock> GREAT_TREE_LEAVES = leaves("great_tree_leaves");
    public static final DeferredBlock<TintedParticleLeavesBlock> PALE_LEAVES = leaves("pale_leaves");

    public static final DeferredBlock<net.minecraft.world.level.block.SaplingBlock> SPIRITWOOD_SAPLING = BLOCKS.registerBlock(
            "spiritwood_sapling", p -> AgarthaFlora.sapling("spiritwood_tree",p),
            p -> p.noCollision().instabreak().randomTicks().sound(SoundType.GRASS));
    public static final DeferredBlock<BushBlock> ASH_FLOWER = plant("ash_flower");
    /** Corrupts players standing in it and crumbles; see {@link dev.agartha.vril.DeadVaelRootsBlock}. */
    public static final DeferredBlock<dev.agartha.vril.DeadVaelRootsBlock> DEAD_VAEL_ROOTS = BLOCKS.registerBlock(
            "dead_vael_roots", dev.agartha.vril.DeadVaelRootsBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.GRASS));
    public static final DeferredBlock<BushBlock> GLOW_FUNGI = BLOCKS.registerBlock(
            "glow_fungi",
            GlowFungiBlock::new,
            properties -> properties.noCollision().instabreak().lightLevel(state -> 9).sound(SoundType.FUNGUS)
    );
    public static final DeferredBlock<BushBlock> HEALING_HERBS = plant("healing_herbs");
    public static final DeferredBlock<DoublePlantBlock> GIANT_FERN = BLOCKS.registerBlock(
            "giant_fern",
            GiantFernBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.GRASS)
    );

    public static final DeferredBlock<CropBlock> DEEPWHEAT = BLOCKS.registerBlock(
            "deepwheat",
            AgeSevenCropBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.CROP)
    );
    /** Nine deepwheat bound up: the Deep's hay bale (vanilla's properties and sounds). */
    public static final DeferredBlock<DeepwheatBaleBlock> DEEPWHEAT_BALE = BLOCKS.registerBlock(
            "deepwheat_bale",
            DeepwheatBaleBlock::new,
            properties -> properties.mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                    .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BANJO)
                    .strength(0.5F).sound(SoundType.GRASS)
    );
    /** Plants deepwheat; also what a crop drops alongside the harvested deepwheat. */
    public static final DeferredItem<BlockItem> DEEPWHEAT_SEEDS = ITEMS.registerItem(
            "deepwheat_seeds",
            properties -> new FarmlandSeedItem(DEEPWHEAT.get(), properties.useItemDescriptionPrefix())
    );
    /** Grows gunpowder and bursts when handled roughly. */
    public static final DeferredBlock<BlastpodBlock> BLASTPOD = BLOCKS.registerBlock(
            "blastpod",
            BlastpodBlock::new,
            properties -> properties.noCollision().randomTicks().instabreak().sound(SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> BLASTPOD_SEEDS = ITEMS.registerItem(
            "blastpod_seeds",
            properties -> new FarmlandSeedItem(BLASTPOD.get(), properties.useItemDescriptionPrefix())
    );
    public static final DeferredBlock<CropBlock> DREAMROOT = BLOCKS.registerBlock(
            "dreamroot",
            AgeThreeCropBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.CROP)
    );
    public static final DeferredBlock<CropBlock> LANTERNFRUIT = BLOCKS.registerBlock(
            "lanternfruit",
            AgeThreeCropBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.CROP)
    );
    public static final DeferredItem<Item> TURNING_SIGIL =
            ITEMS.registerItem("turning_sigil", Item::new, properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> RISING_STAIR =
            ITEMS.registerItem("rising_stair", Item::new, properties -> properties.stacksTo(1));

    private static final String[] ORE_HOSTS = {
        "vael_stone",
        "agartha_stone_grey",
        "agartha_stone_blue_grey",
        "agartha_cobble_grey",
        "agartha_cobble_blue_grey"
    };
    private static final String[] ORE_SUFFIXES = {
        "coal_ore",
        "copper_ore",
        "iron_ore",
        "gold_ore",
        "redstone_ore",
        "lapis_ore",
        "diamond_ore",
        "emerald_ore",
        "nether_quartz_ore",
        "nether_gold_ore",
        "ancient_debris",
        "vael_ore"
    };

    static {
        registerItem("mirror",MIRROR);
        registerItem("gale_chime_stand", GALE_CHIME_STAND);
        registerItem("sighting_marker", SIGHTING_MARKER);
        registerItem("survey_tablet", SURVEY_TABLET);
        registerItem("mirror_corrupted",MIRROR_CORRUPTED);
        registerItem("mirror_frame",MIRROR_FRAME);
        registerItem("vael_stone", VAEL_BRICKS);
        registerItem("vael_stone_cracked", VAEL_STONE_CRACKED);
        registerItem("vael_stone_mossy", VAEL_STONE_MOSSY);
        registerItem("vael_carved_stone", VAEL_CARVED_STONE);
        registerItem("agartha_stone_grey", AGARTHA_STONE_GREY);
        registerItem("agartha_stone_blue_grey", AGARTHA_STONE_BLUE_GREY);
        registerItem("agartha_cobble_grey", AGARTHA_COBBLE_GREY);
        registerItem("agartha_cobble_blue_grey", AGARTHA_COBBLE_BLUE_GREY);
        registerItem("sun_inlay", SUN_INLAY);
        registerItem("vael_seal", VAEL_SEAL);
        registerItem("sun_lens_cradle", SUN_LENS_CRADLE);
        registerItem("sun_temple_mirror", SUN_TEMPLE_MIRROR);
        registerItem("dawn_lens", DAWN_LENS);
        registerItem("whispering_cairn", WHISPERING_CAIRN);
        ITEMS.registerItem("expedition_rope",
                properties -> new dev.agartha.climbing.ExpeditionRopeItem(EXPEDITION_ROPE.get(), properties.useBlockDescriptionPrefix()));
        ITEMS.registerItem("iron_piton",
                properties -> new dev.agartha.climbing.IronPitonItem(IRON_PITON.get(), properties.useBlockDescriptionPrefix()));
        registerItem("seam_ring_rim", SEAM_RING_RIM);
        registerItem("crustglass", CRUSTGLASS);
        registerItem("maw_standing_stone", MAW_STANDING_STONE);
        registerItem("hollowed_stone", HOLLOWED_STONE);
        registerItem("floating_stone", FLOATING_STONE);
        for (var block : java.util.List.of(POLISHED_HOLLOWED_STONE, POLISHED_HOLLOWED_STONE_STAIRS, POLISHED_HOLLOWED_STONE_SLAB,
                POLISHED_HOLLOWED_STONE_WALL, HOLLOWED_STONE_BRICKS, HOLLOWED_STONE_BRICK_STAIRS, HOLLOWED_STONE_BRICK_SLAB,
                HOLLOWED_STONE_BRICK_WALL, CRACKED_HOLLOWED_STONE_BRICKS, CHISELED_HOLLOWED_STONE, HOLLOWED_SEAL,
                WAGON_WHEEL, BROKEN_WAGON_WHEEL)) {
            registerItem(block.getId().getPath(), block);
        }
        registerItem("vril_crystal", VRIL_CRYSTAL);
        registerItem("spiritwood_planks", SPIRITWOOD_PLANKS);
        registerItem("great_tree_bark", GREAT_TREE_BARK);
        registerItem("spiritwood_log", SPIRITWOOD_LOG);
        registerItem("stripped_spiritwood_log", STRIPPED_SPIRITWOOD_LOG);
        registerItem("pale_log", PALE_LOG);
        registerItem("spiritwood_leaves", SPIRITWOOD_LEAVES);
        registerItem("great_tree_leaves", GREAT_TREE_LEAVES);
        registerItem("pale_leaves", PALE_LEAVES);
        registerItem("spiritwood_sapling", SPIRITWOOD_SAPLING);
        registerItem("ash_flower", ASH_FLOWER);
        registerItem("dead_vael_roots", DEAD_VAEL_ROOTS);
        registerItem("glow_fungi", GLOW_FUNGI);
        registerItem("healing_herbs", HEALING_HERBS);
        registerItem("giant_fern", GIANT_FERN);
        registerItem("dreamroot", DREAMROOT);
        registerItem("deepwheat_bale", DEEPWHEAT_BALE);
        registerItem("whale_helm", WHALE_HELM);
        // Lanternfruit is eaten as well as planted: +6 Vril on top of its food (Focuses and Items.md).
        ITEMS.registerItem("lanternfruit", p -> new net.minecraft.world.item.BlockItem(LANTERNFRUIT.get(),
                p.useBlockDescriptionPrefix().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(0.2F)
                        .alwaysEdible().build())));
        registerOreBlocks();
    }

    private AgarthaBlocks() {
    }

    private static DeferredBlock<Block> solid(String name, float hardness) {
        return BLOCKS.registerSimpleBlock(
                name,
                // Like vanilla stone: a pickaxe (minecraft:mineable/pickaxe) speeds it up, and
                // bare hands are slow and get no drop.
                properties -> properties.strength(hardness, hardness * 2.0F)
                        .sound(name.startsWith("hollowed_") ? AgarthaSoundTypes.HOLLOWED : SoundType.STONE)
                        .requiresCorrectToolForDrops()
        );
    }

    private static Properties worked(Properties properties) {
        return properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    private static DeferredBlock<net.minecraft.world.level.block.StairBlock> stairs(String name, DeferredBlock<Block> base) {
        return BLOCKS.registerBlock(name, p -> new net.minecraft.world.level.block.StairBlock(base.get().defaultBlockState(), p),
                AgarthaBlocks::worked);
    }

    private static DeferredBlock<net.minecraft.world.level.block.SlabBlock> slab(String name) {
        return BLOCKS.registerBlock(name, net.minecraft.world.level.block.SlabBlock::new, AgarthaBlocks::worked);
    }

    private static DeferredBlock<net.minecraft.world.level.block.WallBlock> wall(String name) {
        return BLOCKS.registerBlock(name, net.minecraft.world.level.block.WallBlock::new, p -> worked(p).forceSolidOn());
    }

    private static DeferredBlock<Block> mawSkyView(String name) {
        return BLOCKS.registerBlock(
                name,
                MawSkyViewBlock::new,
                properties -> properties.noCollision()
                        .noOcclusion()
                        .strength(-1.0F, 3600000.0F)
                        .lightLevel(state -> 15)
        );
    }

    private static DeferredBlock<RotatedPillarBlock> log(String name) {
        return BLOCKS.registerBlock(
                name,
                FloraFireBlocks.Pillar::new,
                properties -> properties.strength(2.0F).sound(SoundType.WOOD)
        );
    }

    private static DeferredBlock<TintedParticleLeavesBlock> leaves(String name) {
        return BLOCKS.registerBlock(
                name,
                PersistentLeavesBlock::new,
                properties -> properties.strength(0.2F).randomTicks().noOcclusion().sound(SoundType.GRASS)
        );
    }

    private static DeferredBlock<BushBlock> plant(String name) {
        return BLOCKS.registerBlock(
                name,
                BushBlock::new,
                properties -> properties.noCollision().instabreak().sound(SoundType.GRASS)
        );
    }

    private static void registerItem(String name, Supplier<? extends Block> block) {
        ITEMS.registerSimpleBlockItem(name, block);
    }
    private static DeferredBlock<Block> mirrorFramePart(String name) {
        return BLOCKS.registerSimpleBlock(name,
                properties -> properties.strength(0.3F).noOcclusion().sound(SoundType.GLASS));
    }

    private static void registerOreBlocks() {
        for (String host : ORE_HOSTS) {
            for (String ore : ORE_SUFFIXES) {
                String name = host + "_" + ore;
                float hardness = ore.equals("ancient_debris") ? 30.0F : 3.0F;
                float resistance = ore.equals("ancient_debris") ? 1200.0F : hardness * 3.0F;
                DeferredBlock<Block> block = BLOCKS.registerSimpleBlock(
                        name,
                        properties -> properties.strength(hardness, resistance).requiresCorrectToolForDrops()
                );
                ITEMS.registerSimpleBlockItem(name, block);
            }
        }
    }

    private static class MawStandingStoneBlock extends Block {
        private MawStandingStoneBlock(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(MAW_TYPE, 4));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(MAW_TYPE);
        }
    }

    private static class SeamRingRimBlock extends Block {
        private SeamRingRimBlock(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(SEAM_RING_RIM_IS_PAD, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(SEAM_RING_RIM_IS_PAD);
        }

    }

    private static class MawReturnPlatformBlock extends Block {
        private MawReturnPlatformBlock(Properties properties) {
            super(properties);
        }

        @Override
        public net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(
                BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            if (context instanceof EntityCollisionContext entityContext
                    && entityContext.getEntity() instanceof Player player
                    && ((player.isShiftKeyDown() && !player.getAbilities().flying
                            && player.getY() >= pos.getY() + 0.95
                            && player.getY() < pos.getY() + 1.05)
                            || player.isNoGravity()
                            && player.getY() >= pos.getY() - 0.05 && player.getY() < pos.getY() + 1.0)) {
                return Shapes.empty();
            }
            return super.getCollisionShape(state, level, pos, context);
        }
    }

    /** Grows a block at a time with bone meal, up to eight blocks high. */
    private static class GiantFernBlock extends DoublePlantBlock implements net.minecraft.world.level.block.BonemealableBlock {
        private static final int MAX_HEIGHT = 8;

        private GiantFernBlock(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this)
                    ? below.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                    : mayPlaceOn(below, level, pos.below());
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
                net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            if (direction == Direction.DOWN && !canSurvive(state,level,pos)) return Blocks.AIR.defaultBlockState();
            if (direction == Direction.UP) {
                return state.setValue(HALF, neighbor.is(this)
                        ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                        : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
            }
            return state;
        }

        /** The topmost block of the fern at {@code pos}, or null if it can't grow any higher. */
        private @org.jetbrains.annotations.Nullable BlockPos growsFrom(LevelReader level, BlockPos pos) {
            BlockPos base = pos;
            while (level.getBlockState(base.below()).is(this)
                    && level.getBlockState(base.below()).getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
                base = base.below();
            }
            BlockPos top = base;
            while (level.getBlockState(top).getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
                top = top.above();
                if (top.getY() - base.getY() >= MAX_HEIGHT || !level.getBlockState(top).is(this)) return null;
            }
            return top.getY() - base.getY() + 1 < MAX_HEIGHT && level.isEmptyBlock(top.above()) ? top : null;
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
            return growsFrom(level, pos) != null;
        }

        @Override
        public boolean isBonemealSuccess(Level level, net.minecraft.util.RandomSource random, BlockPos pos, BlockState state) {
            return true;
        }

        @Override
        public void performBonemeal(net.minecraft.server.level.ServerLevel level, net.minecraft.util.RandomSource random, BlockPos pos, BlockState state) {
            BlockPos top = growsFrom(level, pos);
            if (top == null) return;
            level.setBlock(top, defaultBlockState(), 3);
            level.setBlock(top.above(), defaultBlockState().setValue(HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            // Mirror the target-version destruction/drop hooks, omitting only
            // DoublePlantBlock's paired-half removal behavior.
            if (!level.isClientSide() && !player.preventsBlockDrops()) {
                Block.dropResources(state,level,pos,null,player,player.getMainHandItem());
            }
            if (!level.isClientSide() && state.getValue(DoublePlantBlock.HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
                BlockPos cursor = pos.above();
                while (level.getBlockState(cursor).is(this)) {
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 35);
                    cursor = cursor.above();
                }
            }
            spawnDestroyParticles(level,player,pos,state);
            level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY,pos,
                    net.minecraft.world.level.gameevent.GameEvent.Context.of(player,state));
            return state;
        }
    }

    private static class GlowFungiBlock extends BushBlock {
        private GlowFungiBlock(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.isFaceSturdy(level, pos, Direction.UP);
        }
    }

    private static class PersistentLeavesBlock extends TintedParticleLeavesBlock implements FloraFireBlocks.FireValues {
        private PersistentLeavesBlock(Properties properties) {
            super(0.1F, properties);
            registerDefaultState(defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
    }

    /** World generation has no light yet, so crops' light check would reject every wild crop:
     *  while generating, a crop only needs ground it can grow on. In play the light check stays. */
    private static boolean wildCropSurvives(CropBlock crop, BlockState state, LevelReader level, BlockPos pos) {
        return level instanceof net.minecraft.world.level.WorldGenLevel && !(level instanceof Level)
                && level.getBlockState(pos.below()).is(BlockTags.SUPPORTS_VEGETATION);
    }

    /** Seeds that, like wheat seeds, are only planted on farmland. */
    private static class FarmlandSeedItem extends BlockItem {
        private FarmlandSeedItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        protected boolean canPlace(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
            return context.getLevel().getBlockState(context.getClickedPos().below()).is(Blocks.FARMLAND)
                    && super.canPlace(context, state);
        }
    }

    private static class AgeThreeCropBlock extends CropBlock {
        private AgeThreeCropBlock(Properties properties) {
            super(properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.AGE_3);
        }

        @Override
        protected IntegerProperty getAgeProperty() {
            return BlockStateProperties.AGE_3;
        }

        @Override
        public int getMaxAge() {
            return 3;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            // Grass, dirt, podzol, moss and farmland: wild crops grow on grass; planted ones on farmland.
            return state.is(BlockTags.SUPPORTS_VEGETATION);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return wildCropSurvives(this, state, level, pos) || super.canSurvive(state, level, pos);
        }
    }

    private static class AgeSevenCropBlock extends CropBlock {
        private AgeSevenCropBlock(Properties properties) {
            super(properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.AGE_7);
        }

        @Override
        protected IntegerProperty getAgeProperty() {
            return BlockStateProperties.AGE_7;
        }

        @Override
        protected ItemLike getBaseSeedId() {
            return DEEPWHEAT_SEEDS.get();
        }

        /** Like vanilla wheat, deepwheat needs light and water: hydrated farmland, or (for wild
         *  plants on grass) water within four blocks or rain. On a leyline it grows up to about
         *  four times as fast. */
        @Override
        protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                net.minecraft.util.RandomSource random) {
            if (!level.isAreaLoaded(pos, 1) || level.getRawBrightness(pos, 0) < 9) return;
            int age = getAge(state);
            if (age >= getMaxAge() || !watered(level, pos.below())) return;
            float speed = getGrowthSpeed(state, level, pos) * leylineBoost(level, pos);
            if (net.neoforged.neoforge.common.CommonHooks.canCropGrow(level, pos, state,
                    random.nextInt((int) (25.0F / speed) + 1) == 0)) {
                level.setBlock(pos, getStateForAge(age + 1), 2);
                net.neoforged.neoforge.common.CommonHooks.fireCropGrowPost(level, pos, state);
            }
        }

        private static boolean watered(Level level, BlockPos soil) {
            BlockState state = level.getBlockState(soil);
            if (state.hasProperty(BlockStateProperties.MOISTURE)) return state.getValue(BlockStateProperties.MOISTURE) > 0;
            if (level.isRainingAt(soil.above())) return true;
            for (BlockPos p : BlockPos.betweenClosed(soil.offset(-4, 0, -4), soil.offset(4, 1, 4))) {
                if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return true;
            }
            return false;
        }

        private static float leylineBoost(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
            if (!level.dimension().identifier().equals(net.minecraft.resources.Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"))) return 1.0F;
            double s = dev.agartha.world.Leylines.forSeed(level.getSeed()).strength(pos.getX() + 0.5, pos.getZ() + 0.5);
            return s < dev.agartha.world.LeylineGrowth.NEAR ? 1.0F : (float) (1.0 + 3.0 * s);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            // Grass, dirt, podzol, moss and farmland: wild crops grow on grass; planted ones on farmland.
            return state.is(BlockTags.SUPPORTS_VEGETATION);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return wildCropSurvives(this, state, level, pos) || super.canSurvive(state, level, pos);
        }
    }
}
