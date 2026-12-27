package dev.agartha.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.agartha.quest.Endings;
import dev.agartha.quest.SunStages;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * /agartha sun: debug control of the Sun Stages ({@link SunStages}) and the ending sky ({@link Endings}).
 * <ul>
 *   <li>{@code status}: the stage, the fallen wardens and the ending.</li>
 *   <li>{@code stage <waning|dimming|eclipse|black_noon> [announce]}: sets the stage (the first wardens in
 *       Sunwarden, Guardian, Hollow King order count as fallen); {@code announce} also plays the stage's title.</li>
 *   <li>{@code fall|rise <sunwarden|guardian|hollow_king>}: marks one warden fallen or standing again.</li>
 *   <li>{@code ending <mend|wake|release|none>}: sets the ending sky without the ending's events.</li>
 *   <li>{@code reset}: Waning, no wardens fallen, no ending.</li>
 * </ul>
 */
final class SunCommands {
    private SunCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        var stage = Commands.literal("stage");
        for (int n = 0; n < SunStages.NAMES.length; n++) {
            int chosen = n;
            stage.then(run(Commands.literal(SunStages.NAMES[n]), server -> {
                        SunStages.set(server, chosen);
                        return "Sun stage set to " + SunStages.NAMES[chosen] + ".";
                    })
                    .then(run(Commands.literal("announce"), server -> {
                        SunStages.set(server, chosen);
                        SunStages.announce(server);
                        return "Sun stage set to " + SunStages.NAMES[chosen] + " and announced.";
                    })));
        }
        var fall = Commands.literal("fall");
        var rise = Commands.literal("rise");
        for (String warden : SunStages.WARDEN_NAMES) {
            fall.then(run(Commands.literal(warden), server -> {
                List<String> fallen = SunStages.fallen(server);
                if (!fallen.contains(warden)) fallen.add(warden);
                SunStages.setFallen(server, fallen);
                return status(server);
            }));
            rise.then(run(Commands.literal(warden), server -> {
                List<String> fallen = new ArrayList<>(SunStages.fallen(server));
                fallen.remove(warden);
                SunStages.setFallen(server, fallen);
                return status(server);
            }));
        }
        var ending = Commands.literal("ending");
        for (String name : List.of("mend", "wake", "release", "none")) {
            ending.then(run(Commands.literal(name), server -> {
                Endings.debugSet(server, name.equals("none") ? "" : name);
                return status(server);
            }));
        }
        return Commands.literal("sun")
                .then(run(Commands.literal("status"), SunCommands::status))
                .then(stage).then(fall).then(rise).then(ending)
                .then(run(Commands.literal("reset"), server -> {
                    SunStages.set(server, SunStages.WANING);
                    Endings.debugSet(server, "");
                    return status(server);
                }));
    }

    private static String status(MinecraftServer server) {
        List<String> fallen = SunStages.fallen(server);
        String ending = Endings.sun(server);
        return "Sun stage " + SunStages.stage(server) + " (" + SunStages.NAMES[SunStages.stage(server)] + "), fallen: "
                + (fallen.isEmpty() ? "none" : String.join(", ", fallen)) + ", ending: " + (ending.isEmpty() ? "none" : ending) + ".";
    }

    private static LiteralArgumentBuilder<CommandSourceStack> run(LiteralArgumentBuilder<CommandSourceStack> node,
            Function<MinecraftServer, String> action) {
        return node.executes(context -> {
            String message = action.apply(context.getSource().getServer());
            context.getSource().sendSuccess(() -> Component.literal(message), true);
            return 1;
        });
    }
}
