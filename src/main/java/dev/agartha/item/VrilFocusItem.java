package dev.agartha.item;

import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Vril focus (design §6 "Focuses"; docs/magic/Focuses and Items.md): use it to cast the
 * prepared spell, or on an Offering Bowl to begin a ritual (handled by the bowl). Casting and
 * rituals wear it. Each {@link Kind} sets how many Modifiers a spell cast with it can carry and
 * what else it may do. The {@code agartha:vril_focus} item tag marks every focus.
 */
public final class VrilFocusItem extends Item {
    /** The focuses: Modifier slots, and whether they start rituals and channel long Beams. */
    public enum Kind {
        /** The Spiritwood Staff: the all-round focus. */
        STAFF(VrilBalance.STAFF_SLOTS, true),
        /** The Vril Rod: one-handed, for the off hand; one Modifier, no rituals, Beams of 2 s. */
        ROD(VrilBalance.ROD_SLOTS, false),
        /** The Moonglass Staff: three Modifiers, Beams reach farther; joins rituals but can't lead them. */
        MOONGLASS(VrilBalance.MOONGLASS_SLOTS, false),
        /** The Bone Focus: a Hollowbone rod with two Modifiers; casts carrying two corrupt its user. */
        BONE(VrilBalance.BONE_FOCUS_SLOTS, false),
        /** The Vril Gauntlet: worn, casts its loadout; one Modifier, no Beams, Runes or rituals. */
        GAUNTLET(VrilBalance.GAUNTLET_SLOTS, false);

        private final int slots;
        private final boolean rituals;

        Kind(int slots, boolean rituals) {
            this.slots = slots;
            this.rituals = rituals;
        }

        public int slots() {
            return slots;
        }

        /** The name of this kind's item, for messages and the saved-spell lists. */
        public String nameKey() {
            return "item.agartha." + switch (this) {
                case STAFF -> "spiritwood_staff";
                case ROD -> "vril_rod";
                case MOONGLASS -> "moonglass_staff";
                case BONE -> "bone_focus";
                case GAUNTLET -> "vril_gauntlet";
            };
        }

        public boolean rituals() {
            return rituals;
        }

        /** The longest spell this focus casts: a Form, an Effect and its Modifiers. */
        public int maxLength() {
            return 2 + slots;
        }

        /** How many Beam pulses it channels at most (the Rod's 2 s). */
        public int beamPulses(int pulses) {
            return this == ROD || this == BONE ? Math.min(pulses, VrilBalance.ROD_BEAM_PULSES) : pulses;
        }

        /** How much a cast of {@code form} costs with this focus (its role: Focuses and Items.md). */
        public float costFactor(String form) {
            return switch (this) {
                case ROD -> form.equals("touch") || form.equals("projectile") ? VrilBalance.FOCUS_CHEAP : 1F;
                case MOONGLASS -> form.equals("touch") || form.equals("ring") ? VrilBalance.FOCUS_DEAR : 1F;
                case GAUNTLET -> VrilBalance.GAUNTLET_COST;
                default -> 1F;
            };
        }

        /** How strong a cast of {@code form} is with this focus. */
        public float strengthFactor(String form) {
            boolean strong = switch (this) {
                case STAFF -> form.equals("rune") || form.equals("self");
                case MOONGLASS -> form.equals("beam") || form.equals("projectile");
                case BONE -> form.equals("touch") || form.equals("ring");
                default -> false;
            };
            return strong ? VrilBalance.FOCUS_STRONG : 1F;
        }

        /** How far a Projectile or Beam carries with this focus (the Bone Focus's are short). */
        public float rangeFactor(String form) {
            return this == BONE && (form.equals("projectile") || form.equals("beam")) ? VrilBalance.BONE_FOCUS_RANGE : 1F;
        }

        /** Extra Beam reach, in blocks. */
        public double beamReach() {
            return this == MOONGLASS ? VrilBalance.MOONGLASS_BEAM_REACH : 0.0;
        }
    }

    private final Kind kind;

    public VrilFocusItem(Properties properties) {
        this(properties, Kind.STAFF);
    }

    public VrilFocusItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** The focus kind of {@code stack}, or null if it is no focus. */
    public static Kind kindOf(ItemStack stack) {
        if (stack.getItem() instanceof VrilFocusItem focus) return focus.kind;
        if (stack.getItem() instanceof VrilGauntletItem) return Kind.GAUNTLET;
        return null;
    }

    /** The focus {@code player} casts with: the main hand's, else the off hand's; null if none. */
    public static Kind held(Player player) {
        Kind main = player.getMainHandItem().getItem() instanceof VrilFocusItem f ? f.kind : null;
        if (main != null) return main;
        return player.getOffhandItem().getItem() instanceof VrilFocusItem f ? f.kind : null;
    }

    /** Whether {@code player} has a focus to hand: in either hand, or a Gauntlet worn (off hand or Curios). */
    public static boolean hasFocus(Player player) {
        return kindOf(player.getMainHandItem()) != null || kindOf(player.getOffhandItem()) != null
                || VrilGauntletItem.worn(player) != null;
    }

    /** Whether a focus (or a Vril Gauntlet) is anywhere in the hotbar or the off hand, or a Gauntlet is
     *  worn: what a lesson dream asks for instead of a focus in hand. */
    public static boolean inHotbar(Player player) {
        for (int i = 0; i < net.minecraft.world.entity.player.Inventory.getSelectionSize(); i++) {
            net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(i);
            if (kindOf(stack) != null || stack.getItem() instanceof VrilGauntletItem) return true;
        }
        return hasFocus(player);
    }

    /** Every focus kind that keeps its own saved spells (the Gauntlet has its loadout instead). */
    public static final java.util.List<Kind> SAVING = java.util.List.of(Kind.STAFF, Kind.ROD, Kind.MOONGLASS, Kind.BONE);

    /** Whose saved spells the player sees and quick casts: the held focus's, a Spiritwood Staff's if none. */
    public static Kind slotKind(Player player) {
        Kind kind = held(player);
        return kind == null || kind == Kind.GAUNTLET ? Kind.STAFF : kind;
    }

    /** The longest spell the glyph wheel lets {@code player} draw: by the held focus (a staff's if none). */
    public static int maxLength(Player player) {
        Kind kind = held(player);
        return (kind == null ? Kind.STAFF : kind).maxLength();
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return repairCandidate.is(switch (kind) {
            case STAFF -> AgarthaMagic.REPAIRS_SPIRITWOOD_STAFF;
            case ROD -> dev.agartha.registry.AgarthaVrilItems.REPAIRS_ROD;
            case MOONGLASS -> dev.agartha.registry.AgarthaVrilItems.REPAIRS_MOONGLASS;
            case BONE -> dev.agartha.registry.AgarthaVrilItems.REPAIRS_BONE_FOCUS;
            case GAUNTLET -> dev.agartha.registry.AgarthaVrilItems.REPAIRS_GAUNTLET;
        });
    }

    @Override
    public int getEnchantmentValue() {
        return switch (kind) {
            case MOONGLASS -> 18;
            case BONE -> 12;
            default -> 15;
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (!Spells.cast(serverPlayer, kind)) return InteractionResultHolder.fail(stack);
            // Each cast wears the focus; it breaks at the end of its durability.
            if (!dev.agartha.boss.DreamEncounterManager.inDream(serverPlayer))
                serverPlayer.getItemInHand(hand).hurtAndBreak(VrilBalance.STAFF_CAST_WEAR, serverPlayer, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            // The server swings the arm (for everyone, the caster included) only when the spell went off.
            return InteractionResultHolder.success(stack);
        }
        // The client can't tell whether the cast will go off, so it doesn't swing on its own.
        return InteractionResultHolder.consume(stack);
    }
}
