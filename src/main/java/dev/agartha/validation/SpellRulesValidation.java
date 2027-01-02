package dev.agartha.validation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.entity.SpellBolt;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** {@code -Dagartha.validate=spell_rules}: the Resonance enchantment strengthens casts with every focus by its level,
 *  the mystic and the richer chests have it, and none of Minecraft's own ways to an enchantment do; a Hollow cast corrupts
 *  less with each Hollow tier; a full sleep takes some corruption away. */
public final class SpellRulesValidation {
    private static final int ROLLS = 3000;

    private SpellRulesValidation() {}

    public static void run(MinecraftServer server) {
        JsonObject out = new JsonObject();
        JsonArray failures = new JsonArray();
        try {
            ServerLevel level = server.overworld();
            Holder<Enchantment> resonance = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(AgarthaMagic.RESONANCE);
            casts(level, resonance, out, failures);
            sources(level, resonance, out, failures);
            hollowTiers(level, out, failures);
            sleep(level, out, failures);
        } catch (Exception e) {
            Agartha.LOGGER.error("[SpellRulesValidation] failed", e);
            failures.add(e.toString());
        }
        out.add("failures", failures);
        out.addProperty("passed", failures.isEmpty());
        try {
            Files.writeString(Path.of(System.getProperty("agartha.validate.out", "agartha-validation.json")),
                    new GsonBuilder().setPrettyPrinting().create().toJson(out));
        } catch (java.io.IOException e) {
            Agartha.LOGGER.error("[SpellRulesValidation] could not write the report", e);
        }
        Agartha.LOGGER.info("[SpellRulesValidation] {}", failures.isEmpty() ? "passed" : "FAILED " + failures);
        if (Boolean.parseBoolean(System.getProperty("agartha.validate.stop", "true"))) server.halt(false);
    }

    private static void check(boolean ok, String what, JsonArray failures) {
        if (!ok) failures.add(what);
    }

    private static void casts(ServerLevel level, Holder<Enchantment> resonance, JsonObject out, JsonArray failures) {
        ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ResonanceFixture"));
        BlockPos spawn = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level.getRespawnData().pos());
        p.setPos(spawn.getX() + .5, spawn.getY() + 20, spawn.getZ() + .5);
        VrilData data = Spells.data(p);
        data.setAttunement(100);
        data.setWidenings(100);
        data.awaken(VrilPath.KEEPER);
        data.setTier(VrilPath.KEEPER, 1);
        Identifier form = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "projectile");
        Identifier effect = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "heal");
        data.learn(form);
        data.learn(effect);
        List<Identifier> spell = List.of(form, effect);
        JsonObject found = new JsonObject();
        // Caught as they are made: around the spawn no entity can be looked up yet when the server has just started.
        List<SpellBolt> bolts = new java.util.ArrayList<>();
        java.util.function.Consumer<EntityJoinLevelEvent> catcher = e -> {
            if (e.getEntity() instanceof SpellBolt bolt) {
                bolts.add(bolt);
                e.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, catcher);
        for (Item item : List.of(AgarthaMagic.SPIRITWOOD_STAFF.get(), AgarthaVrilItems.VRIL_ROD.get(),
                AgarthaVrilItems.MOONGLASS_STAFF.get(), AgarthaVrilItems.BONE_FOCUS.get(), AgarthaVrilItems.VRIL_GAUNTLET.get())) {
            VrilFocusItem.Kind kind = VrilFocusItem.kindOf(new ItemStack(item));
            check(resonance.value().canEnchant(new ItemStack(item)), kind + " takes Resonance", failures);
            float plain = 0F;
            JsonArray strengths = new JsonArray();
            for (int l = 0; l <= 3; l++) {
                ItemStack focus = new ItemStack(item);
                if (l > 0) focus.enchant(resonance, l);
                data.setVril(data.maxVril());
                data.setCooldownUntil(effect, 0L);
                boolean cast;
                if (kind == VrilFocusItem.Kind.GAUNTLET) {
                    data.setGauntletSpell(0, spell);
                    p.setItemInHand(InteractionHand.OFF_HAND, focus);
                    cast = Spells.castGauntlet(p, 0);
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                } else if (l % 2 == 0) {
                    data.setSlot(kind, 0, spell);
                    p.setItemInHand(InteractionHand.MAIN_HAND, focus);
                    cast = Spells.quickCast(p, 0);
                } else {
                    data.prepare(kind, spell);
                    p.setItemInHand(InteractionHand.MAIN_HAND, focus);
                    cast = focus.use(level, p, InteractionHand.MAIN_HAND).consumesAction();
                }
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                check(cast, kind + " casts at level " + l, failures);
                check(bolts.size() == 1, kind + " made " + bolts.size() + " bolts", failures);
                if (bolts.isEmpty()) continue;
                var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                bolts.getFirst().saveWithoutId(saved);
                float strength = saved.buildResult().getFloatOr("magnitude", 0F);
                bolts.clear();
                strengths.add(strength);
                if (l == 0) plain = strength;
                check(strength > 0F && Math.abs(strength / plain - VrilBalance.resonance(l)) < 1e-3,
                        kind + " at level " + l + ": " + strength + " against " + plain, failures);
            }
            found.add(kind.name(), strengths);
        }
        NeoForge.EVENT_BUS.unregister(catcher);
        check(!resonance.value().canEnchant(new ItemStack(Items.DIAMOND_SWORD)), "a sword doesn't take Resonance", failures);
        out.add("strength_by_level", found);
    }

    private static void hollowTiers(ServerLevel level, JsonObject out, JsonArray failures) {
        ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HollowFixture"));
        BlockPos spawn = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level.getRespawnData().pos());
        p.setPos(spawn.getX() + .5, spawn.getY() + 20, spawn.getZ() + .5);
        VrilData data = Spells.data(p);
        data.setAttunement(100);
        data.setWidenings(100);
        data.awaken(VrilPath.HOLLOW);
        Identifier form = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "projectile");
        Identifier effect = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "shadow");
        data.learn(form);
        data.learn(effect);
        data.prepare(VrilFocusItem.Kind.STAFF, List.of(form, effect));
        JsonArray gained = new JsonArray();
        float first = 0F;
        for (int tier = 1; tier <= VrilBalance.MAX_TIER; tier++) {
            data.setTier(VrilPath.HOLLOW, tier);
            data.setVril(data.maxVril());
            data.setCooldownUntil(effect, 0L);
            data.setCorruption(0F);
            check(Spells.cast(p), "Shadow casts at Hollow tier " + tier, failures);
            float corruption = data.corruption();
            if (tier == 1) first = corruption;
            gained.add(corruption);
            check(first > 0F && Math.abs(corruption / first - VrilBalance.hollowTierCorruption(tier)) < 1e-3,
                    "Hollow tier " + tier + " gains " + corruption + " against " + first, failures);
        }
        out.add("shadow_corruption_by_hollow_tier", gained);
    }

    private static void sleep(ServerLevel level, JsonObject out, JsonArray failures) {
        JsonObject left = new JsonObject();
        for (boolean longEnough : new boolean[] {true, false}) {
            for (float before : new float[] {0.8F, 0.03F}) {
                ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SleepFixture")) {
                    @Override public boolean isSleepingLongEnough() {
                        return longEnough;
                    }
                };
                Spells.data(p).setCorruption(before);
                level.players().add(p);
                try {
                    net.neoforged.neoforge.event.EventHooks.onSleepFinished(level, new net.neoforged.neoforge.common.util.ClockAdjustment.Marker(
                            net.minecraft.world.clock.ClockTimeMarkers.WAKE_UP_FROM_SLEEP));
                } finally {
                    level.players().remove(p);
                }
                float after = Spells.data(p).corruption();
                left.addProperty(before + (longEnough ? " slept through" : " awake"), after);
                check(Math.abs(after - (longEnough ? Math.max(0F, before - VrilBalance.SLEEP_CLEANSE) : before)) < 1e-4,
                        "corruption " + before + " became " + after, failures);
            }
        }
        out.add("corruption_after_sleep", left);
    }

    private static void sources(ServerLevel level, Holder<Enchantment> resonance, JsonObject out, JsonArray failures) {
        for (var tag : List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.TRADEABLE, EnchantmentTags.ON_RANDOM_LOOT,
                EnchantmentTags.ON_TRADED_EQUIPMENT, EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT)) {
            check(!resonance.is(tag), "in " + tag.location(), failures);
        }
        check(resonance.is(EnchantmentTags.TREASURE), "is a treasure enchantment", failures);
        JsonArray sold = new JsonArray();
        level.registryAccess().lookupOrThrow(NpcRegistries.TRADES)
                .getOrThrow(ResourceKey.create(NpcRegistries.TRADES, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "mystic")))
                .value().offers().forEach(o -> {
                    int l = stored(o.result().create(), resonance);
                    if (l > 0) sold.add(l + " for " + o.cost().count());
                });
        check(sold.size() == 3, "the mystic sells " + sold, failures);
        out.add("mystic", sold);
        JsonObject chests = new JsonObject();
        for (String chest : List.of("keeper_library_vault", "warren_treasury", "castle_in_the_sky/keepers_hoard",
                "heart_of_the_sun_treasury", "high_archive", "castle_in_the_sky/library", "wayfarer_camp")) {
            var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                    Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "chests/" + chest)));
            int[] levels = new int[4];
            for (int i = 0; i < ROLLS; i++) {
                LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
                for (ItemStack stack : table.getRandomItems(params, level.getRandom().nextLong())) levels[stored(stack, resonance)]++;
            }
            JsonArray share = new JsonArray();
            for (int l = 1; l <= 3; l++) share.add(Math.round(1000F * levels[l] / ROLLS) / 10F + "%");
            chests.add(chest, share);
            boolean has = levels[1] > levels[2] && levels[2] > levels[3] && levels[3] > 0;
            check(has == !chest.equals("wayfarer_camp") && (has || levels[1] == 0), chest + ": " + share, failures);
        }
        out.add("chests_by_level", chests);
    }

    private static int stored(ItemStack stack, Holder<Enchantment> enchantment) {
        return stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(enchantment);
    }
}
