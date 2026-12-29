package dev.agartha.world.cairn;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.world.PolarMawLocator;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The Whispering Cairn (design §5, "Discovery"): a Wayfarer-raised humming cairn in the snow.
 * Each touch speaks one of the Vael fragments with its meaning and says which way the nearest
 * Polar Maw lies. The first touch by each player also gives one Rimeshard, the crafting route to
 * the Polar Compass, and earns "Whispers in the Snow".
 */
public final class WhisperingCairn {
    /** How many Vael fragments the cairns know ({@code message.agartha.cairn.fragment.N} and {@code .gloss.N}). */
    public static final int FRAGMENTS = 8;
    public static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "keepers/whispering_cairn");
    private static final String[] COMPASS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    private WhisperingCairn() {}

    public static void listen(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        int fragment = player.getRandom().nextInt(FRAGMENTS);
        player.sendSystemMessage(Component.translatable("message.agartha.cairn.fragment." + fragment)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        player.sendSystemMessage(Component.translatable("message.agartha.cairn.gloss." + fragment)
                .withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(lean(level, pos));
        level.playSound(null, pos, AgarthaSounds.cue("block.whispering_cairn.answer"), SoundSource.BLOCKS, 1.2F, 1F);
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.02);

        if (level.getBlockEntity(pos) instanceof WhisperingCairnBlockEntity cairn && cairn.give(player.getUUID())) {
            ItemStack shard = new ItemStack(AgarthaVrilItems.RIMESHARD.get());
            if (!player.getInventory().add(shard)) player.drop(shard, false);
            level.playSound(null, pos, AgarthaSounds.cue("block.whispering_cairn.shard"), SoundSource.BLOCKS, 1.0F, 1F);
            player.sendSystemMessage(Component.translatable("message.agartha.cairn.shard"));
            AdvancementHolder holder = level.getServer().getAdvancements().get(ADVANCEMENT);
            if (holder != null && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
                for (String criterion : player.getAdvancements().getOrStartProgress(holder).getRemainingCriteria()) {
                    player.getAdvancements().award(holder, criterion);
                }
            }
        }
    }

    /** Which way the hum leans: toward the nearest Maw, or simply north while the Maw is unknown. */
    static Component lean(ServerLevel level, BlockPos pos) {
        Optional<BlockPos> maw = PolarMawLocator.nearest(level, pos).maw();
        if (maw.isEmpty()) return Component.translatable("message.agartha.cairn.lean.unknown");
        double dx = maw.get().getX() - pos.getX(), dz = maw.get().getZ() - pos.getZ();
        // Minecraft's compass: south is +z, west is -x; atan2 of (-dx, dz) gives 0 for south.
        double angle = Math.toDegrees(Math.atan2(-dx, dz));
        int index = Math.floorMod((int) Math.round(angle / 45.0), 8);
        String distance = Math.hypot(dx, dz) < 512 ? "near" : Math.hypot(dx, dz) < 2048 ? "far" : "very_far";
        return Component.translatable("message.agartha.cairn.lean." + distance,
                Component.translatable("message.agartha.cairn.direction." + COMPASS[index]));
    }
}
