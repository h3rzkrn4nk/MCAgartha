package dev.agartha.entity.wildlife;

import dev.agartha.Agartha;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Agartha's gentler wildlife. Habitats, drops, names and sounds come from
 * {@code dev/generators/generate_wildlife.py}, which also paints the models.
 */
public enum WildlifeKind {
    /** Drifts in blooms through warm shallows, shining. */
    GLOW_JELLYFISH(Home.SEA, MobCategory.WATER_AMBIENT, 0.7F, 1.1F, 6, 0, 0.35, Tool.NONE, 6),
    /** A wide, slow glider of the open sea. */
    DREAM_RAY(Home.SEA, MobCategory.WATER_CREATURE, 2.2F, 0.6F, 18, 0, 0.7, Tool.NONE, 3),
    /** Glides between the great trees; brushed, it gives up a bright feather. */
    GREAT_CANOPY_BIRD(Home.CANOPY, MobCategory.CREATURE, 0.8F, 0.9F, 8, 0, 0.2, Tool.BRUSH, 4),
    /** A grazer with a garden on its back, which can be shorn. Its herd answers for it. */
    MOSS_BACKED_RIVER_BEAST(Home.SHORE, MobCategory.CREATURE, 1.6F, 1.5F, 34, 5, 0.18, Tool.SHEARS, 4),
    /** A pale climber of cliffs and high ground, whose silk can be shorn. */
    CLOUD_SPINNER(Home.LAND, MobCategory.CREATURE, 1.2F, 0.8F, 16, 3, 0.27, Tool.SHEARS, 2),
    /** Eats stone in the deep caves and grows crystals, which a pickaxe takes without harm. */
    GEODE_CRAWLER(Home.CAVE, MobCategory.AMBIENT, 1.1F, 0.8F, 20, 0, 0.14, Tool.PICKAXE, 2),

    // The small ones: dev/generators/generate_small_wildlife.py, coloured by biome in Plumage.
    /** Songbirds in little flocks, in nearly every open or wooded land. */
    DAWN_FINCH(Way.PERCH, 0.35F, 0.4F, 4, 0.22, 0.055F, 5),
    /** Stands in the air before a flower. */
    SUNMOTE_HUMMINGBIRD(Way.HOVER, 0.3F, 0.35F, 3, 0.2, 0.05F, 3),
    /** Eats the tropical fruits. */
    FRUIT_TOUCAN(Way.PERCH, 0.5F, 0.65F, 6, 0.2, 0.042F, 3),
    /** Circles over beaches and cliffs, and rests on the water too. */
    REEF_GULL(Way.SOAR, 0.5F, 0.55F, 6, 0.22, 0.05F, 5),
    /** Stands in the shallows and strides along the banks. */
    MIRE_HERON(Way.WADE, 0.55F, 1.25F, 10, 0.17, 0.046F, 3),
    /** Sits still by day; flies and calls at night. */
    PALE_OWL(Way.NIGHT, 0.55F, 0.8F, 8, 0.18, 0.045F, 2),
    /** At home around fire and in the dark woods. */
    CINDER_CROW(Way.PERCH, 0.45F, 0.5F, 6, 0.24, 0.05F, 4),
    /** Colonies on the ice and the coldest coasts. */
    FROST_PENGUIN(Way.WADDLE, 0.5F, 0.85F, 10, 0.16, 0, 6),
    /** Butterflies, a different one in each land. */
    GLIMMERWING(Way.HOVER, 0.4F, 0.3F, 2, 0.15, 0.022F, 4),
    /** Walks sideways, climbs palms and breaks coconuts. */
    COCONUT_CRAB(Way.SCUTTLE, 0.7F, 0.45F, 12, 0.2, 0, 3);

    public enum Home { SEA, CANOPY, SHORE, LAND, CAVE, SMALL }

    /** How a small animal gets about; NONE for the larger wildlife. */
    public enum Way {
        NONE(false), PERCH(true), HOVER(true), SOAR(true), WADE(true), NIGHT(true), WADDLE(false), SCUTTLE(false);

        final boolean flies;

        Way(boolean flies) {
            this.flies = flies;
        }
    }

    /** What takes its harvest without harm. */
    public enum Tool { NONE, BRUSH, SHEARS, PICKAXE }

    private static final Map<EntityType<?>, WildlifeKind> BY_TYPE = new HashMap<>();

    public final Home home;
    public final MobCategory category;
    public final float width, height;
    public final double health, damage, speed;
    public final Tool tool;
    /** Most that spawn together. */
    public final int group;
    public final TagKey<Item> food;
    public final Way way;
    /** Push of its wings each tick. */
    final float flight;

    /** A small animal. They have a mob category, and so a limit, of their own (enumextensions.json): bats and cave life would use up theirs. */
    WildlifeKind(Way way, float width, float height, double health, double speed, float flight, int group) {
        this(Home.SMALL, MobCategory.valueOf("AGARTHA_SMALL_WILDLIFE"), width, height, health, 0, speed, Tool.NONE, group, way, flight);
    }

    WildlifeKind(Home home, MobCategory category, float width, float height, double health, double damage, double speed,
            Tool tool, int group) {
        this(home, category, width, height, health, damage, speed, tool, group, Way.NONE, 0);
    }

    WildlifeKind(Home home, MobCategory category, float width, float height, double health, double damage, double speed,
            Tool tool, int group, Way way, float flight) {
        this.home = home;
        this.category = category;
        this.width = width;
        this.height = height;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.tool = tool;
        this.group = group;
        this.way = way;
        this.flight = flight;
        this.food = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, id() + "_food"));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Too small for the Hollowed corruption to take hold of. */
    public boolean small() {
        return way != Way.NONE;
    }

    /** What its tool brings away. */
    public ResourceKey<LootTable> harvest() {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "harvest/" + id()));
    }

    public static WildlifeKind of(EntityType<?> type) {
        return BY_TYPE.computeIfAbsent(type,
                key -> valueOf(EntityType.getKey(key).getPath().toUpperCase(Locale.ROOT)));
    }
}
