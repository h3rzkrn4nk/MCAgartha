package dev.agartha.quest;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.Faction;
import dev.agartha.vril.Spells;
import dev.agartha.vril.Standing;
import dev.agartha.vril.StarLensBlock;
import dev.agartha.world.puzzle.SunLensCradleBlock;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The Sun-Lens (Seekers' quest, Story Skeleton "The Sun-Lens"): one half lies in a Keeper
 * Library vault, the other in a Sun Temple's glyph vault. With both halves and the Seekers'
 * trust, the player joins them at the High Archive's Star Lens. The assembled lens is the
 * "Sun-Lens glyph", a quest key, not a castable glyph: it is the advancement
 * {@code agartha:keepers/sun_lens}, so it can't be dropped, lost or copied, and "The Question"
 * and the Wake ending's pillar read it from there.
 */
public final class SunLens {
    public static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "keepers/sun_lens");
    static final ResourceKey<Structure> ARCHIVE =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "seeker_observatory"));

    private SunLens() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SunLens::onUse);
    }

    /** Whether the player has joined the Sun-Lens. */
    public static boolean assembled(ServerPlayer player) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(ADVANCEMENT);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    static Item item(SunLensCradleBlock.Half half) {
        return half == SunLensCradleBlock.Half.KEEPER ? AgarthaVrilItems.SUN_LENS_HALF_KEEPER.get()
                : AgarthaVrilItems.SUN_LENS_HALF_TEMPLE.get();
    }

    /** A cradle was touched: give the player their half, unless they hold it or the lens is whole. */
    public static void takeHalf(ServerPlayer player, BlockPos pos, SunLensCradleBlock.Half half) {
        String name = half.getSerializedName();
        if (assembled(player)) {
            player.displayClientMessage(Component.translatable("message.agartha.sun_lens.cradle_whole"), true);
            return;
        }
        Item item = item(half);
        if (player.getInventory().contains(new ItemStack(item))) {
            player.displayClientMessage(Component.translatable("message.agartha.sun_lens.cradle_carried." + name), true);
            return;
        }
        ItemStack stack = new ItemStack(item);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        ServerLevel level = player.serverLevel();
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 1.2F);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.02);
        player.sendSystemMessage(Component.translatable("message.agartha.sun_lens.taken." + name));
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack held = event.getItemStack();
        boolean keeper = held.is(AgarthaVrilItems.SUN_LENS_HALF_KEEPER.get());
        if (!keeper && !held.is(AgarthaVrilItems.SUN_LENS_HALF_TEMPLE.get())) return;
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        if (!(level.getBlockState(pos).getBlock() instanceof StarLensBlock)) return;
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
        assemble(player, pos);
    }

    /** Join the halves on a Star Lens. Returns whether the lens was assembled. */
    public static boolean assemble(ServerPlayer player, BlockPos lens) {
        ServerLevel level = player.serverLevel();
        if (assembled(player)) {
            player.displayClientMessage(Component.translatable("message.agartha.sun_lens.already"), true);
            return false;
        }
        var archive = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ARCHIVE);
        if (archive == null || !level.structureManager().getStructureWithPieceAt(lens, archive).isValid()) {
            player.displayClientMessage(Component.translatable("message.agartha.sun_lens.not_archive"), true);
            return false;
        }
        Item keeper = item(SunLensCradleBlock.Half.KEEPER), temple = item(SunLensCradleBlock.Half.TEMPLE);
        boolean hasKeeper = player.getInventory().contains(new ItemStack(keeper));
        boolean hasTemple = player.getInventory().contains(new ItemStack(temple));
        if (!hasKeeper || !hasTemple) {
            player.displayClientMessage(Component.translatable(hasKeeper ? "message.agartha.sun_lens.missing.temple"
                    : "message.agartha.sun_lens.missing.keeper"), true);
            return false;
        }
        if (!player.getAbilities().instabuild
                && Standing.level(Spells.data(player), Faction.SEEKERS).compareTo(Faction.Level.TRUSTED) < 0) {
            player.sendSystemMessage(Component.translatable("message.agartha.sun_lens.untrusted"));
            return false;
        }
        consumeOne(player, keeper);
        consumeOne(player, temple);
        AdvancementHolder holder = level.getServer().getAdvancements().get(ADVANCEMENT);
        if (holder != null) {
            for (String criterion : player.getAdvancements().getOrStartProgress(holder).getRemainingCriteria()) {
                player.getAdvancements().award(holder, criterion);
            }
        }
        level.playSound(null, lens, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 1.2F);
        level.playSound(null, lens, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.7F);
        level.sendParticles(ParticleTypes.END_ROD, lens.getX() + 0.5, lens.getY() + 1.2, lens.getZ() + 0.5, 60, 0.4, 0.8, 0.4, 0.05);
        level.sendParticles(ParticleTypes.WAX_ON, lens.getX() + 0.5, lens.getY() + 1.2, lens.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.1);
        player.sendSystemMessage(Component.translatable("message.agartha.sun_lens.assembled"));
        return true;
    }

    private static void consumeOne(ServerPlayer player, Item item) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                return;
            }
        }
    }
}
