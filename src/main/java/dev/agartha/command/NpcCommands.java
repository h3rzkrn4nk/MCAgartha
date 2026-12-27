package dev.agartha.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.agartha.npc.KeeperCamp;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.VrilField;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;

/**
 * {@code /agartha npc ...}: debug placement of Vael NPCs. {@code place <profile>} puts one at
 * your feet; {@code ilsa} moves Elder Ilsa's home there (in Agartha) and places her.
 */
final class NpcCommands {
    private static final SuggestionProvider<CommandSourceStack> PROFILES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(context.getSource().registryAccess()
                    .registryOrThrow(NpcRegistries.PROFILE).keySet(), builder);

    private NpcCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("npc")
                .then(Commands.literal("place")
                        .then(Commands.argument("profile", ResourceLocationArgument.id()).suggests(PROFILES)
                                .executes(c -> place(c.getSource(), ResourceLocationArgument.getId(c, "profile")))))
                .then(Commands.literal("ilsa").executes(c -> ilsa(c.getSource())));
    }

    private static int place(CommandSourceStack source, ResourceLocation profile) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        if (NpcRegistries.profile(level, profile).isEmpty()) {
            source.sendFailure(Component.translatable("commands.agartha.npc.unknown", profile.toString()));
            return 0;
        }
        VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level);
        if (npc == null) return 0;
        npc.setProfile(profile);
        npc.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot() + 180F, 0F);
        npc.restrictTo(player.blockPosition(), VaelNpc.HOME_RADIUS);
        level.addFreshEntity(npc);
        source.sendSuccess(() -> Component.translatable("commands.agartha.npc.placed", profile.toString()), true);
        return 1;
    }

    private static int ilsa(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.level().dimension() != VrilField.AGARTHA) {
            source.sendFailure(Component.translatable("commands.agartha.npc.ilsa.not_agartha"));
            return 0;
        }
        dev.agartha.npc.NpcSpawner.moveHome(player.serverLevel(), KeeperCamp.ILSA, player.blockPosition());
        source.sendSuccess(() -> Component.translatable("commands.agartha.npc.ilsa"), true);
        return 1;
    }
}
