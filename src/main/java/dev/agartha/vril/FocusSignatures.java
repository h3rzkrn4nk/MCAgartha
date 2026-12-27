package dev.agartha.vril;

import dev.agartha.item.VrilFocusItem;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Each focus's signature (Focuses and Items.md "A role for each focus"): Rooted (Spiritwood Staff),
 * Charge (Vril Rod), Weave (Moonglass Staff), Overcast (Bone Focus) and Reflex (Vril Gauntlet).
 * The rules here are pure, taking the player's {@link State} and the game time, so they can be
 * tested without a world; {@link Spells} and {@link FocusEvents} call them.
 */
public final class FocusSignatures {
    private FocusSignatures() {
    }

    /** One player's signature state. Synced for the HUD ({@link #write}); never saved. */
    public static final class State {
        // Synced.
        boolean rooted;
        int charges;
        long chargesUntil;
        long weaveUntil;
        long overcastReadyAt;
        long reflexUntil;
        long reflexReadyAt;
        // Server only.
        int stillTicks;
        double lastX, lastY, lastZ;
        String lastForm;
        long lastFormAt = Long.MIN_VALUE / 2;

        public boolean rooted() { return rooted; }
        public int charges(long now) { return now < chargesUntil ? charges : 0; }
        public boolean weaveReady(long now) { return now < weaveUntil; }
        public boolean overcastReady(long now) { return now >= overcastReadyAt; }
        public long overcastReadyAt() { return overcastReadyAt; }
        public boolean reflexOpen(long now) { return now < reflexUntil; }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeBoolean(rooted);
            buf.writeVarInt(charges);
            buf.writeVarLong(chargesUntil);
            buf.writeVarLong(weaveUntil);
            buf.writeVarLong(overcastReadyAt);
            buf.writeVarLong(reflexUntil);
            buf.writeVarLong(reflexReadyAt);
        }

        void read(RegistryFriendlyByteBuf buf) {
            rooted = buf.readBoolean();
            charges = Math.clamp(buf.readVarInt(), 0, VrilBalance.ROD_MAX_CHARGES);
            chargesUntil = buf.readVarLong();
            weaveUntil = buf.readVarLong();
            overcastReadyAt = buf.readVarLong();
            reflexUntil = buf.readVarLong();
            reflexReadyAt = buf.readVarLong();
        }
    }

    /** Whether the player stood still since the last tick (a hair of drift allowed); remembers where they are. */
    public static boolean still(State s, double x, double y, double z) {
        boolean still = Math.abs(x - s.lastX) < 0.01 && Math.abs(y - s.lastY) < 0.01 && Math.abs(z - s.lastZ) < 0.01;
        s.lastX = x;
        s.lastY = y;
        s.lastZ = z;
        return still;
    }

    /** Rooted: one tick of holding a Spiritwood Staff; returns whether {@code rooted} changed. */
    public static boolean tickRooted(State s, boolean holdingStaff, boolean still) {
        boolean was = s.rooted;
        s.stillTicks = holdingStaff && still ? s.stillTicks + 1 : 0;
        if (s.stillTicks == 0) s.rooted = false;
        else if (s.stillTicks >= VrilBalance.ROOTED_TICKS) s.rooted = true;
        return was != s.rooted;
    }

    /** Charge: a weapon hit with a Rod to hand stores a charge. */
    public static void addCharge(State s, long now) {
        s.charges = Math.min(VrilBalance.ROD_MAX_CHARGES, s.charges(now) + 1);
        s.chargesUntil = now + VrilBalance.ROD_CHARGE_TICKS;
    }

    /** Reflex: the Gauntlet's wearer was hit. Returns whether a window opened. */
    public static boolean onHurt(State s, long now) {
        if (now < s.reflexReadyAt) return false;
        s.reflexUntil = now + VrilBalance.REFLEX_WINDOW;
        s.reflexReadyAt = now + VrilBalance.REFLEX_COOLDOWN;
        return true;
    }

    /** May a cast with {@code focus} go off while its Effect is still on cooldown? (Overcast, Reflex) */
    public static boolean bypassesCooldown(State s, VrilFocusItem.Kind focus, long now) {
        return switch (focus) {
            case BONE -> s.overcastReady(now);
            case GAUNTLET -> s.reflexOpen(now);
            default -> false;
        };
    }

    /** What a cast's signature changes, worked out before anything is spent ({@link #plan}). */
    public record Plan(float cost, float strength, boolean overcast, boolean reflex, boolean rooted, int charges,
                       boolean weave) {
        public static final Plan NONE = new Plan(1F, 1F, false, false, false, 0, false);
    }

    /** The signature's effect on a cast of {@code form} with {@code focus}; {@code onCooldown}
     *  says the Effect is still cooling (only Overcast and Reflex then let it through). */
    public static Plan plan(State s, VrilFocusItem.Kind focus, String form, boolean onCooldown, long now) {
        return switch (focus) {
            case STAFF -> s.rooted ? new Plan(VrilBalance.ROOTED_COST, 1F, false, false, true, 0, false) : Plan.NONE;
            case ROD -> {
                int n = s.charges(now);
                yield n > 0 ? new Plan(1F, 1F + VrilBalance.ROD_CHARGE_STRENGTH * n, false, false, false, n, false) : Plan.NONE;
            }
            case MOONGLASS -> s.weaveReady(now) && !form.equals(s.lastForm)
                    ? new Plan(VrilBalance.WEAVE_COST, VrilBalance.WEAVE_STRENGTH, false, false, false, 0, true) : Plan.NONE;
            case BONE -> onCooldown && s.overcastReady(now)
                    ? new Plan(VrilBalance.OVERCAST_COST, 1F, true, false, false, 0, false) : Plan.NONE;
            case GAUNTLET -> onCooldown && s.reflexOpen(now) ? new Plan(1F, 1F, false, true, false, 0, false) : Plan.NONE;
        };
    }

    /** A cast with {@code focus} went off under {@code plan}: spend what it used and arm what follows. */
    public static void commit(State s, VrilFocusItem.Kind focus, String form, Plan plan, long now) {
        if (plan.rooted()) {
            s.rooted = false;
            s.stillTicks = 0;
        }
        if (plan.charges() > 0) s.charges = 0;
        if (plan.overcast()) s.overcastReadyAt = now + VrilBalance.OVERCAST_COOLDOWN;
        if (plan.reflex()) s.reflexUntil = 0L;
        if (focus == VrilFocusItem.Kind.MOONGLASS) {
            if (plan.weave()) {
                s.weaveUntil = 0L;
            } else if (s.lastForm != null && !form.equals(s.lastForm) && now - s.lastFormAt <= VrilBalance.WEAVE_WINDOW) {
                s.weaveUntil = now + VrilBalance.WEAVE_TICKS;
            }
            s.lastForm = form;
            s.lastFormAt = now;
        }
    }
}
