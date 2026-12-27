package dev.agartha.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.agartha.quest.QuestLog;
import dev.agartha.quest.Quests;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** {@code /agartha quest}: jump into any quest for testing. */
final class QuestCommands {
    private QuestCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("quest")
                .then(Commands.literal("start").then(quest().executes(c -> run(c, false))))
                .then(Commands.literal("advance").then(quest().executes(c -> run(c, true))))
                .then(Commands.literal("reset").executes(c -> {
                    QuestLog log = Quests.log(c.getSource().getPlayerOrException());
                    log.active.clear();
                    log.done.clear();
                    log.flags.clear();
                    c.getSource().sendSuccess(() -> Component.literal("Quest progress cleared."), false);
                    return 1;
                }));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> quest() {
        return Commands.argument("quest", ResourceLocationArgument.id()).suggests((c, builder) ->
                SharedSuggestionProvider.suggestResource(Quests.all(c.getSource().getPlayerOrException()).keySet(), builder));
    }

    private static int run(CommandContext<CommandSourceStack> context, boolean advance) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!Quests.enabled()) {
            context.getSource().sendFailure(Component.literal("Quests are disabled in this build."));
            return 0;
        }
        ResourceLocation id = ResourceLocationArgument.getId(context, "quest");
        if (Quests.get(player, id).isEmpty()) {
            context.getSource().sendFailure(Component.literal("No quest " + id));
            return 0;
        }
        if (advance && Quests.log(player).active.containsKey(id)) Quests.advance(player, id);
        else if (!advance) Quests.start(player, id);
        else context.getSource().sendFailure(Component.literal("Not under way: " + id));
        return 1;
    }
}
