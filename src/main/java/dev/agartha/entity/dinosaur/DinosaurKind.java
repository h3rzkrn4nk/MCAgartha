package dev.agartha.entity.dinosaur;

import dev.agartha.Agartha;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/**
 * Every dinosaur (and the marine reptiles that go with them): its size, strength and manner. Models and
 * animations come from {@code dev/generators/generate_dinosaurs.py}; the biomes each lives in, its drops and
 * its spawn egg from {@code generate_dinosaur_data.py}.
 */
public enum DinosaurKind {
    // Small.
    COMPSOGNATHUS(Realm.LAND, Manner.TIMID, Diet.MEATS, Voice.CHIRP, 1, new Body(0.5F, 0.8F, 0.8F), new Stats(6, 0, 1, 0),
            new Gait(0.20, 1.6, 0.053F, 0.144F), new Range(5, 1)),
    HALSZKARAPTOR(Realm.SHORE, Manner.TIMID, Diet.FISH, Voice.CHIRP, 1, new Body(0.6F, 1.0F, 0.8F), new Stats(8, 0, 2, 0),
            new Gait(0.19, 1.6, 0.047F, 0.116F), new Range(4, 1)),
    ICHTHYOSAURUS(Realm.WATER, Manner.TIMID, Diet.FISH, Voice.MARINE, 1, new Body(0.9F, 0.8F, 1.0F), new Stats(14, 0, 2, 0),
            new Gait(0.17, 2.0, 0.12F, 0.30F), new Range(5, 1)),
    VELOCIRAPTOR(Realm.LAND, Manner.HUNTER, Diet.MEATS, Voice.SCREECH, 2, new Body(0.8F, 1.3F, 1.0F), new Stats(20, 2, 4, 0),
            new Gait(0.21, 1.75, 0.079F, 0.235F), new Range(4, 3)),
    PACHYCEPHALOSAURUS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 2, new Body(1.1F, 1.7F, 1.1F), new Stats(30, 2, 5, 1.5),
            new Gait(0.19, 1.85, 0.070F, 0.215F), new Range(4, 1)),
    // Great.
    TRICERATOPS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 4, new Body(2.2F, 2.6F, 1.4F), new Stats(90, 6, 10, 1.8),
            new Gait(0.18, 2.0, 0.049F, 0.162F), new Range(4, 2)),
    PACHYRHINOSAURUS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 4, new Body(2.0F, 2.4F, 1.3F), new Stats(80, 6, 9, 1.8),
            new Gait(0.18, 1.9, 0.042F, 0.131F), new Range(5, 1)),
    STEGOSAURUS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 4, new Body(2.0F, 2.6F, 1.5F), new Stats(80, 5, 10, 1.0),
            new Gait(0.18, 1.7, 0.039F, 0.109F), new Range(3, 2)),
    ANKYLOSAURUS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 4, new Body(2.0F, 1.5F, 1.5F), new Stats(80, 14, 11, 2.4),
            new Gait(0.17, 1.6, 0.034F, 0.092F), new Range(2, 1)),
    BRACHIOSAURUS(Realm.LAND, Manner.DEFENSIVE, Diet.PLANTS, Voice.BELLOW, 5, new Body(3.0F, 5.5F, 2.2F), new Stats(220, 4, 14, 1.5),
            new Gait(0.18, 1.4, 0.057F, 0.117F), new Range(3, 3)),
    TYRANNOSAURUS(Realm.LAND, Manner.HUNTER, Diet.MEATS, Voice.ROAR, 5, new Body(2.2F, 3.7F, 2.0F), new Stats(140, 6, 15, 1.2),
            new Gait(0.22, 1.65, 0.102F, 0.283F), new Range(1, 4)),
    SPINOSAURUS(Realm.SHORE, Manner.HUNTER, Diet.FISH, Voice.ROAR, 5, new Body(2.2F, 3.3F, 2.0F), new Stats(120, 5, 12, 1.0),
            new Gait(0.21, 1.6, 0.090F, 0.232F), new Range(1, 2)),
    ELASMOSAURUS(Realm.WATER, Manner.DEFENSIVE, Diet.FISH, Voice.MARINE, 4, new Body(2.0F, 1.4F, 1.6F), new Stats(60, 2, 6, 0.2),
            new Gait(0.13, 1.8, 0.10F, 0.23F), new Range(2, 1)),
    MOSASAURUS(Realm.WATER, Manner.HUNTER, Diet.FISH, Voice.ROAR, 5, new Body(2.6F, 2.0F, 2.0F), new Stats(130, 5, 13, 0.8),
            new Gait(0.16, 1.7, 0.12F, 0.27F), new Range(1, 3));

    /** How much larger every kind is than the hitbox, model and strides written above. */
    public static final float GROWTH = 1.15F;

    /** Where a kind lives: on land, along the water (it walks and swims), or in the sea. */
    public enum Realm { LAND, SHORE, WATER }

    /** Timid kinds run from people; defensive ones graze until hurt, then the herd turns; hunters hunt. */
    public enum Manner { TIMID, DEFENSIVE, HUNTER }

    public enum Voice { CHIRP, SCREECH, BELLOW, ROAR, MARINE }

    /** What a kind can be fed, and bred, with. */
    public enum Diet {
        PLANTS, MEATS, FISH;

        public final TagKey<Item> food = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dinosaur_" + name().toLowerCase(java.util.Locale.ROOT)));
    }

    /** Hitbox in blocks, and how much the model (16 pixels to a block) is enlarged. */
    public record Body(float width, float height, float scale) {}

    public record Stats(double health, double armor, double damage, double knockback) {}

    /**
     * Speed attribute, how much faster it runs, and the ground its walk and run animations cover (blocks a tick),
     * so that feet keep to the ground at any speed.
     */
    public record Gait(double speed, double run, float walkPace, float runPace) {}

    /** Largest natural group, and rarity: only one region in this many is home to the kind. */
    public record Range(int herd, int rarity) {}

    private static final Map<String, DinosaurKind> BY_ID =
            Arrays.stream(values()).collect(Collectors.toMap(DinosaurKind::id, Function.identity()));

    public final Realm realm;
    public final Manner manner;
    public final Diet diet;
    public final Voice voice;
    /** 1 (a chicken) to 5 (a tyrannosaur): hunters go for smaller kinds. */
    public final int size;
    public final Body body;
    public final Stats stats;
    public final Gait gait;
    public final Range range;

    DinosaurKind(Realm realm, Manner manner, Diet diet, Voice voice, int size, Body body, Stats stats, Gait gait, Range range) {
        this.realm = realm;
        this.manner = manner;
        this.diet = diet;
        this.voice = voice;
        this.size = size;
        this.body = new Body(body.width * GROWTH, body.height * GROWTH, body.scale * GROWTH);
        this.stats = stats;
        this.gait = new Gait(gait.speed, gait.run, gait.walkPace * GROWTH, gait.runPace * GROWTH);
        this.range = range;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static DinosaurKind of(EntityType<?> type) {
        DinosaurKind kind = BY_ID.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
        if (kind == null) throw new IllegalArgumentException("Not a dinosaur: " + EntityType.getKey(type));
        return kind;
    }

    /** Throws its head up and roars before it charges. */
    public boolean roars() {
        return voice == Voice.ROAR || voice == Voice.SCREECH;
    }

    /** Stops now and then to feed. */
    public boolean grazes() {
        return realm != Realm.WATER && manner != Manner.HUNTER;
    }

    /** Whether this kind preys on {@code other}. */
    public boolean hunts(DinosaurKind other) {
        return manner == Manner.HUNTER && other.size < size && (realm != Realm.WATER || other.realm != Realm.LAND)
                && (realm == Realm.WATER || other.realm != Realm.WATER);
    }
}
