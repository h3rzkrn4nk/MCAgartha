package dev.agartha.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AgarthaReloadTest {
    @Test
    void reloadIsUnderTheExistingOperatorRoot() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        AgarthaCommands.register(new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, null));
        var root = dispatcher.getRoot().getChild("agartha");
        assertNotNull(root.getChild("reload").getCommand());
        assertNull(dispatcher.getRoot().getChild("reload"));
    }
}
