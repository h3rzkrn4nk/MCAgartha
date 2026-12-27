package dev.agartha.command;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;

class SunCommandsTest {
    private static boolean parses(CommandDispatcher<CommandSourceStack> dispatcher, String command) {
        var parse = dispatcher.parse(command, null);
        return parse.getExceptions().isEmpty() && parse.getReader().getRemainingLength() == 0
                && parse.getContext().getCommand() != null;
    }

    @Test
    void everyPathParses() {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(SunCommands.node());
        for (String stage : new String[] {"waning", "dimming", "eclipse", "black_noon"}) {
            assertTrue(parses(dispatcher, "sun stage " + stage), stage);
            assertTrue(parses(dispatcher, "sun stage " + stage + " announce"), stage + " announce");
        }
        for (String warden : new String[] {"sunwarden", "guardian", "hollow_king"}) {
            assertTrue(parses(dispatcher, "sun fall " + warden));
            assertTrue(parses(dispatcher, "sun rise " + warden));
        }
        for (String ending : new String[] {"mend", "wake", "release", "none"}) assertTrue(parses(dispatcher, "sun ending " + ending));
        assertTrue(parses(dispatcher, "sun status"));
        assertTrue(parses(dispatcher, "sun reset"));
        assertFalse(parses(dispatcher, "sun stage 4"));
        assertFalse(parses(dispatcher, "sun fall gale"));
    }
}
