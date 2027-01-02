package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.vril.VrilField;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Agartha's vanilla animals and other neutral or friendly creatures grow 1.2 to 1.4 times their
 * usual size (tag {@code agartha:enlarged}). Each rolls its size on its first tick and keeps it, unless it
 * is larger than that: they once grew up to 1.6 times. One that would end up inside blocks stays as
 * it is until the chunk is next loaded.
 */
public final class LargerCreatures {
    public static final TagKey<EntityType<?>> ENLARGED = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "enlarged"));
    private static final Identifier MODIFIER = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha_size");
    public static final double MIN = 1.2, MAX = 1.4;

    private LargerCreatures() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, event -> {
            // The first tick, not the join: the chunk is loaded by then, so blocks can be checked.
            if (event.getEntity().tickCount == 1 && event.getEntity() instanceof LivingEntity living
                    && !living.level().isClientSide() && living.level().dimension() == VrilField.AGARTHA) {
                enlarge(living);
            }
        });
    }

    /** Grows {@code creature} if it is one that grows, hasn't yet and has the room. */
    public static void enlarge(LivingEntity creature) {
        if (!creature.getType().builtInRegistryHolder().is(ENLARGED)) return;
        AttributeInstance scale = creature.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        AttributeModifier before = scale.getModifier(MODIFIER);
        if (before != null && before.amount() <= MAX - 1.0) return;
        double size = MIN + creature.getRandom().nextDouble() * (MAX - MIN);
        var grown = creature.getDimensions(creature.getPose()).scale((float) size)
                .makeBoundingBox(creature.position()).deflate(1.0E-6);
        if (before == null && !creature.level().noBlockCollision(creature, grown)) return;
        scale.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, size - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
}
