package dev.agartha.item;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class AbilityWeaponItemTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources", "src/main/resources")).resolve("assets/agartha");

    @Test void sentenceArcReachesAheadNotBehind() {
        Vec3 look = new Vec3(0, 0, 1);
        double range = AbilityWeaponItem.SENTENCE_RANGE, half = AbilityWeaponItem.SENTENCE_HALF_ANGLE;
        assertTrue(AbilityWeaponItem.inArc(new Vec3(0, 0, 3), look, range, half));
        assertTrue(AbilityWeaponItem.inArc(new Vec3(1.5, 0, 1.5), look, range, half), "45 degrees off is inside");
        assertFalse(AbilityWeaponItem.inArc(new Vec3(2, 0, 0.2), look, range, half), "beside is outside");
        assertFalse(AbilityWeaponItem.inArc(new Vec3(0, 0, -2), look, range, half), "behind is outside");
        assertFalse(AbilityWeaponItem.inArc(new Vec3(0, 0, range + 0.5), look, range, half), "beyond reach");
        assertTrue(AbilityWeaponItem.inArc(Vec3.ZERO, look, range, half), "touching the wielder");
    }

    @Test void sentenceEffectFollowsTheOuterEdgeEvenWhenLookingStraightUp() {
        Vec3 right = new Vec3(-1, 0, 0);
        for (Vec3 look : new Vec3[]{new Vec3(0, 0, 1), new Vec3(0, .8, .6), new Vec3(0, 1, 0)}) {
            for (int i = -4; i <= 4; i++) {
                Vec3 edge = AbilityWeaponItem.sentenceEdge(look, right, i / 4.0);
                assertEquals(AbilityWeaponItem.SENTENCE_RANGE, edge.length(), 1e-6);
                double angle = Math.toDegrees(Math.acos(Math.clamp(look.dot(edge.normalize()), -1, 1)));
                assertEquals(Math.abs(i) * AbilityWeaponItem.SENTENCE_HALF_ANGLE / 4, angle, 1e-5);
            }
        }
    }

    @Test void sentenceExecutesOnlyTheBadlyWoundedAndNeverBosses() {
        assertTrue(AbilityWeaponItem.executes(6, 20, false));
        assertFalse(AbilityWeaponItem.executes(7, 20, false));
        assertFalse(AbilityWeaponItem.executes(1, 300, true));
        assertFalse(AbilityWeaponItem.executes(0, 0, false));
    }

    @Test void everyAbilityHasAnIconTextAndACooldown() throws Exception {
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        for (var ability : AbilityWeaponItem.Ability.values()) {
            assertTrue(ability.cooldown >= 100, ability.id);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/gui/sprites/weapon_ability/" + ability.id + ".png")), ability.id);
            assertTrue(lang.contains("\"weapon_ability.agartha." + ability.id + "\""), ability.id);
            assertTrue(lang.contains("\"weapon_ability.agartha." + ability.id + ".desc\""), ability.id);
        }
        assertTrue(lang.contains("\"item.agartha.two_handed\""));
    }
}
