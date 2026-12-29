package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaVrilItems;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the phase 6 items do over time (Focuses and Items.md): Vril foods and their shared
 * cooldown, the Vril and Hollowbone Lanterns as batteries, Mist tea, and the Hollowbone Charm's
 * price.
 */
public final class VrilItemEvents {
    private static final int INTERVAL = 20;
    /** Fractions of a lantern step drawn or filled but not yet whole, per player. */
    private static final Map<UUID, float[]> PARTIAL = new java.util.concurrent.ConcurrentHashMap<>();
    /** Vril each charge of a crystal holds; a lantern filling beside one drains it at this rate. */
    private static final float CRYSTAL_CHARGE_VRIL = 25F;

    private VrilItemEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VrilItemEvents::onFinishUsing);
        NeoForge.EVENT_BUS.addListener(VrilItemEvents::onPlayerTick);
    }

    // ---- Vril foods ----

    /** Vril a food gives on top of its food value; 0 for none. */
    public static float foodVril(ItemStack stack) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals(dev.agartha.Agartha.MOD_ID)) return 0F;
        return switch (id.getPath()) {
            case "lanternfruit" -> VrilBalance.LANTERNFRUIT_VRIL;
            case "dried_lanternfruit" -> VrilBalance.DRIED_LANTERNFRUIT_VRIL;
            case "choir_bread" -> VrilBalance.CHOIR_BREAD_VRIL;
            default -> 0F;
        };
    }

    private static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        float vril = foodVril(event.getItem());
        if (vril > 0F) vrilFood(player, vril);
    }

    /** Gives {@code amount} Vril if the shared Vril-food cooldown allows; says so if not. */
    public static boolean vrilFood(ServerPlayer player, float amount) {
        VrilData data = Spells.data(player);
        long now = player.serverLevel().getGameTime();
        if (now < data.vrilFoodReadyAt()) {
            player.displayClientMessage(Component.translatable("message.agartha.vril_food.cooldown",
                    (data.vrilFoodReadyAt() - now + 19) / 20), true);
            return false;
        }
        data.setVrilFoodReadyAt(now + VrilBalance.VRIL_FOOD_COOLDOWN);
        data.setVril(Math.min(data.maxVril(), data.vril() + amount));
        Spells.sync(player);
        return true;
    }

    // ---- Once a second ----

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0
                || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        VrilData data = Spells.data(player);
        boolean changed = lanterns(player, level, data);
        long now = level.getGameTime();
        // Mist tea: −1% corruption every 30 s, short of Hollowing.
        if (player.hasEffect(AgarthaVrilItems.MIST_TEA) && now % VrilBalance.MIST_TEA_INTERVAL < INTERVAL
                && data.stage() < 3 && data.corruption() > 0F) {
            data.addCorruption(-VrilBalance.MIST_TEA_CLEANSE);
            changed = true;
        }
        // The Hollowbone Charm takes its price while it is worn.
        int held = data.charmHeld(HollowItems.charmWorn(player));
        if (held > 0 && held % (VrilBalance.CHARM_INTERVAL / INTERVAL) == 0) {
            data.addCorruption(VrilBalance.CHARM_CORRUPTION);
            changed = true;
        }
        if (changed) Spells.sync(player);
    }

    /** One second of lanterns: the first carried lantern with Vril gives it while the player is
     *  short; otherwise the first one not full fills, at a lit shrine or beside a charged crystal. */
    private static boolean lanterns(ServerPlayer player, ServerLevel level, VrilData data) {
        float[] partial = PARTIAL.computeIfAbsent(player.getUUID(), id -> new float[2]);
        boolean shortOfVril = data.vril() < data.maxVril() - 0.01F && !data.burntOut();
        if (shortOfVril) {
            for (ItemStack stack : carried(player)) {
                VrilLanternBlock lantern = VrilLanternBlock.of(stack);
                int steps = lantern == null ? 0 : VrilLanternBlock.steps(stack);
                if (steps <= 0) continue;
                float give = Math.min(VrilBalance.LANTERN_DRAW_PER_SECOND, data.maxVril() - data.vril());
                give = Math.min(give, steps * lantern.unit() - partial[0]);
                data.setVril(data.vril() + give);
                partial[0] += give;
                int used = (int) Math.floor(partial[0] / lantern.unit());
                partial[0] -= used * lantern.unit();
                if (used > 0) {
                    VrilLanternBlock.setSteps(stack, steps - used);
                    if (steps - used <= 0) {
                        partial[0] = 0F;
                        if (lantern.hollow()) {
                            data.addCorruption(VrilBalance.HOLLOW_LANTERN_EMPTY_CORRUPTION);
                            player.displayClientMessage(Component.translatable("message.agartha.lantern.hollow_empty"), true);
                        }
                    }
                }
                return true;
            }
            return false;
        }
        if (!VrilField.regenerates(level)) return false;
        boolean shrine = VrilField.shrineRegenerates(level, player.blockPosition(), data.active(VrilPath.HOLLOW));
        BlockPos crystal = shrine ? null : VrilCrystalBlock.nearestCharged(level, player.blockPosition());
        if (!shrine && crystal == null) return false;
        for (ItemStack stack : carried(player)) {
            VrilLanternBlock lantern = VrilLanternBlock.of(stack);
            if (lantern == null || VrilLanternBlock.steps(stack) >= VrilLanternBlock.STEPS) continue;
            partial[1] += VrilBalance.LANTERN_REFILL_PER_SECOND;
            int add = (int) Math.floor(partial[1] / lantern.unit());
            partial[1] -= add * lantern.unit();
            if (add > 0) VrilLanternBlock.setSteps(stack, VrilLanternBlock.steps(stack) + add);
            // A crystal pays for it: one charge per 25 Vril, on average.
            if (crystal != null && player.getRandom().nextFloat() < VrilBalance.LANTERN_REFILL_PER_SECOND / CRYSTAL_CHARGE_VRIL) {
                VrilCrystalBlock.drain(level, crystal);
            }
            return false;
        }
        return false;
    }

    /** The hotbar and off hand, where a carried lantern works. */
    private static java.util.List<ItemStack> carried(ServerPlayer player) {
        java.util.List<ItemStack> list = new java.util.ArrayList<>(10);
        for (int i = 0; i < 9; i++) list.add(player.getInventory().getItem(i));
        list.add(player.getOffhandItem());
        return list;
    }

    /** Devour also fills a carried Hollowbone Lantern, by half what it gave the caster. */
    public static void devoured(ServerPlayer player, float gain) {
        for (ItemStack stack : carried(player)) {
            VrilLanternBlock lantern = VrilLanternBlock.of(stack);
            if (lantern == null || !lantern.hollow()) continue;
            int steps = VrilLanternBlock.steps(stack);
            if (steps >= VrilLanternBlock.STEPS) continue;
            int add = Math.max(1, Math.round(gain * 0.5F / lantern.unit()));
            VrilLanternBlock.setSteps(stack, steps + add);
            player.serverLevel().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.blood"), SoundSource.PLAYERS, 0.4F, 1F);
            return;
        }
    }
}
