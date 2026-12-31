package dev.agartha.client.compat;

import dev.agartha.Agartha;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Distant Horizons draws a column of blocks as a few slices, six by default. The Castle in the Sky and the Seeker Observatory have many more. Whatever
 * is too much, Distant Horizons merges, and lamps, stairs and glass, which it may not merge, make it close the air below them
 * instead: every hall then hangs down to the ground as a pillar. Columns with open air in them are therefore thinned out here:
 * each part above and below that air on its own. Without Distant Horizons none of this runs.
 */
public final class DistantColumns {
    /** Air this high stays open: the observatory hangs 64 blocks up, less the trees below it. Most rooms are lower. */
    static final int OPEN_AIR = 16;
    /** Where even the open air is too much, only air lower than this is closed. Above higher air, the smaller part goes. */
    private static final int SKY = 96;
    private static final int NONE = 65535;
    /** Distant Horizons keeps four bits of a colour's alpha, so that it reads air as 15. */
    private static final int VISIBLE = 16;

    /** One slice, from its lowest block to above its highest. {@code node} is what the list knows it by. */
    record Slice(int node, int bottom, int top, int alpha, boolean model) {
        int height() {
            return top - bottom;
        }

        private Slice down(int to) {
            return new Slice(node, to, top, alpha, model);
        }
    }

    /** Distant Horizons' list of a column's slices, RenderDataPointReducingList. Null if this version's is another. */
    private record Access(MethodHandle lowest, MethodHandle higher, MethodHandle bottom, MethodHandle top, MethodHandle alpha,
            MethodHandle model, MethodHandle count, MethodHandle setBottom, MethodHandle remove) {
        static Access of(Class<?> list) {
            try {
                return new Access(find(list, "getLowest", int.class), find(list, "getHigher", int.class, int.class), find(list, "getMinY", int.class, int.class),
                        find(list, "getMaxY", int.class, int.class), find(list, "getAlpha", int.class, int.class),
                        // Before 3.4, nothing was drawn as a model.
                        Arrays.stream(list.getDeclaredMethods()).anyMatch(m -> m.getName().equals("isModel")) ? find(list, "isModel", boolean.class, int.class) : null,
                        find(list, "getSizeWithoutAir", int.class), find(list, "setMinY", void.class, int.class, int.class), find(list, "remove", void.class, int.class));
            } catch (ReflectiveOperationException | RuntimeException e) {
                Agartha.LOGGER.warn("This version of Distant Horizons merges its columns in another way: floating structures may reach down to the ground in the distance ({})", e.toString());
                return null;
            }
        }

        private static MethodHandle find(Class<?> list, String name, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
            Method method = list.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            Class<?>[] all = new Class<?>[parameters.length + 1];
            all[0] = Object.class;
            System.arraycopy(parameters, 0, all, 1, parameters.length);
            return MethodHandles.lookup().unreflect(method).asType(java.lang.invoke.MethodType.methodType(result, all));
        }
    }

    private static final Object UNKNOWN = new Object();
    private static volatile Object access = UNKNOWN;

    private DistantColumns() {}

    /** Thins the list out to {@code target} slices if there is open air in the column. False: Distant Horizons is to do it. */
    public static boolean reduce(Object list, int target) {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().equals(Agartha.AGARTHA_LEVEL) && thin(list, target);
    }

    static boolean thin(Object list, int target) {
        if (target < 1) return false;
        Object known = access;
        if (known == UNKNOWN) access = known = Access.of(list.getClass());
        if (!(known instanceof Access a)) return false;
        try {
            if ((int) a.count.invokeExact(list) <= target) return false;
            int above = -1;
            boolean open = false;
            for (int node = (int) a.lowest.invokeExact(list); node != NONE && !open; node = (int) a.higher.invokeExact(list, node)) {
                if ((int) a.alpha.invokeExact(list, node) < VISIBLE) continue;
                open = above >= 0 && (int) a.bottom.invokeExact(list, node) - above >= OPEN_AIR;
                above = (int) a.top.invokeExact(list, node);
            }
            if (!open) return false;

            List<Slice> before = new ArrayList<>();
            for (int node = (int) a.lowest.invokeExact(list); node != NONE; node = (int) a.higher.invokeExact(list, node)) {
                int alpha = (int) a.alpha.invokeExact(list, node);
                if (alpha >= VISIBLE) before.add(new Slice(node, (int) a.bottom.invokeExact(list, node), (int) a.top.invokeExact(list, node), alpha,
                        a.model != null && (boolean) a.model.invokeExact(list, node)));
            }
            List<Slice> after = reduce(before, target);
            int kept = 0;
            for (Slice slice : before) {
                if (kept < after.size() && after.get(kept).node == slice.node) a.setBottom.invokeExact(list, slice.node, after.get(kept++).bottom);
                else a.remove.invokeExact(list, slice.node);
            }
            return true;
        } catch (Throwable e) {
            access = null;
            Agartha.LOGGER.warn("Could not thin out the columns of Distant Horizons", e);
            return false;
        }
    }

    /** From the lowest to the highest slice. A merged slice looks like its upper part, as in Distant Horizons. */
    static List<Slice> reduce(List<Slice> column, int target) {
        List<Slice> slices = new ArrayList<>(column);
        while (slices.size() > target) {
            int best = -1, cost = Integer.MAX_VALUE;
            boolean merge = false;
            for (int i = 0; i < slices.size(); i++) {
                Slice slice = slices.get(i);
                int below = i == 0 ? 0 : slice.bottom - slices.get(i - 1).top;
                int above = i == slices.size() - 1 ? Integer.MAX_VALUE : slices.get(i + 1).bottom - slice.top;
                if (i > 0 && below < OPEN_AIR && !slice.model) {
                    Slice lower = slices.get(i - 1);
                    int loss = below == 0 ? Math.min(slice.height(), lower.height()) : below;
                    if (lower.alpha != slice.alpha) loss *= 4;
                    if (loss < cost) {
                        cost = loss;
                        best = i;
                        merge = true;
                    }
                }
                // The last slice of a part stays, and so does its top.
                boolean alone = (i == 0 || below >= OPEN_AIR) && above >= OPEN_AIR;
                boolean loose = below > 0 && above > 0 && above < OPEN_AIR;
                if (!alone && (slice.model || loose) && slice.height() < cost) {
                    cost = slice.height();
                    best = i;
                    merge = false;
                }
            }
            if (best < 0) {
                // One slice for each part, and still too many.
                for (int i = 1; i < slices.size(); i++) {
                    int air = slices.get(i).bottom - slices.get(i - 1).top;
                    if (air >= cost) continue;
                    cost = air;
                    best = i;
                }
                merge = cost < SKY;
                if (!merge && slices.get(best).height() > slices.get(best - 1).height()) best--;
            }
            if (merge) slices.set(best, slices.get(best).down(slices.get(best - 1).bottom));
            slices.remove(merge ? best - 1 : best);
        }
        return slices;
    }
}
