package dev.agartha.world;

import dev.agartha.entity.SpellBolt;
import dev.agartha.registry.AgarthaFlora;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** Coconuts come down when an arrow or a spell that does damage hits them. They have no collision, so nothing stops at them. */
public final class Coconuts {
    /** The farthest a spell's sphere is searched, in blocks. */
    private static final double MAX_RADIUS = 10;

    private Coconuts() {
    }

    /** Something flies through the cluster at {@code pos}. */
    public static void struck(ServerLevel level, BlockPos pos, Entity by) {
        if ((by instanceof AbstractArrow || by instanceof SpellBolt bolt && bolt.damages())
                && ((Projectile) by).mayInteract(level, pos)) level.destroyBlock(pos.immutable(), true, by);
    }

    /** A spell that does damage fills a sphere. */
    public static void shake(ServerLevel level, Vec3 centre, double radius, Entity by) {
        shake(level, centre, radius, at -> true, by);
    }

    /** As above, but only the part of the sphere that {@code within} accepts. */
    public static void shake(ServerLevel level, Vec3 centre, double radius, Predicate<Vec3> within, Entity by) {
        double reach = Math.min(radius, MAX_RADIUS);
        var cluster = AgarthaFlora.block("coconut_cluster");
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(centre.subtract(reach, reach, reach)),
                BlockPos.containing(centre.add(reach, reach, reach)))) {
            Vec3 middle = Vec3.atCenterOf(pos);
            if (middle.distanceToSqr(centre) > reach * reach || !level.isLoaded(pos) || !level.getBlockState(pos).is(cluster)
                    || !within.test(middle) || !mayBreak(level, pos, by)) continue;
            level.destroyBlock(pos.immutable(), true, by);
        }
    }

    /** A beam that does damage passes from one point to another. */
    public static void cross(ServerLevel level, Vec3 from, Vec3 to, Entity by) {
        var cluster = AgarthaFlora.block("coconut_cluster");
        int steps = Mth.ceil(from.distanceTo(to) * 4);
        for (int i = 0; i <= steps; i++) {
            BlockPos pos = BlockPos.containing(from.lerp(to, steps == 0 ? 0 : (double) i / steps));
            if (level.isLoaded(pos) && level.getBlockState(pos).is(cluster) && mayBreak(level, pos, by)) level.destroyBlock(pos, true, by);
        }
    }

    private static boolean mayBreak(ServerLevel level, BlockPos pos, Entity by) {
        return by instanceof Projectile shot ? shot.mayInteract(level, pos) : by.mayInteract(level, pos);
    }
}
