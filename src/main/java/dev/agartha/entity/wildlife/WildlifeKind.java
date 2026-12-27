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
    GEODE_CRAWLER(Home.CAVE, MobCategory.AMBIENT, 1.1F, 0.8F, 20, 0, 0.14, Tool.PICKAXE, 2);

    public enum Home { SEA, CANOPY, SHORE, LAND, CAVE }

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

    WildlifeKind(Home home, MobCategory category, float width, float height, double health, double damage, double speed,
            Tool tool, int group) {
        this.home = home;
        this.category = category;
        this.width = width;
        this.height = height;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.tool = tool;
        this.group = group;
        this.food = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, id() + "_food"));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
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
