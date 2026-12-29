package dev.agartha.client;

import dev.agartha.config.AgarthaConfig;
import dev.agartha.mixin.client.MusicManagerAccessor;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.apache.commons.lang3.StringUtils;

/** Names the music that is playing: when asked with "/agartha music current", and in chat whenever it changes if the player likes. */
final class NowPlaying {
    /** The piece named in chat last, or null after a silence. */
    private static ResourceLocation named;

    private NowPlaying() {
    }

    /** Only the client knows what is playing, so the command runs there and anyone may use it. The server's other /agartha
     *  commands still reach the server. */
    static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("agartha").then(Commands.literal("music")
                .then(Commands.literal("current").executes(context -> {
                    var track = track();
                    context.getSource().sendSuccess(() -> track == null
                            ? Component.translatable("commands.agartha.music.none") : message(track), false);
                    return 1;
                }))));
    }

    static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var track = client.player != null && AgarthaConfig.NOW_PLAYING_IN_CHAT.get() ? track() : null;
        // A theme that starts over without a pause is no change.
        if (Objects.equals(track, named)) return;
        named = track;
        if (track != null) client.getChatListener().handleSystemMessage(message(track), false);
    }

    /** The piece the player hears, or null. */
    private static ResourceLocation track() {
        var client = Minecraft.getInstance();
        var playing = ((MusicManagerAccessor) client.getMusicManager()).agartha$currentMusic();
        return playing == null || !client.getSoundManager().isActive(playing) || MusicShuffle.muted() ? null : playing.getSound().getLocation();
    }

    private static Component message(ResourceLocation track) {
        return Component.translatable("commands.agartha.music.current", title(track));
    }

    /** A track's title, or its file name for tracks without one, such as those of other mods. */
    static Component title(ResourceLocation track) {
        String name = track.getPath().substring(track.getPath().lastIndexOf('/') + 1);
        return Component.translatableWithFallback(track.toShortLanguageKey().replace('/', '.'),
                Arrays.stream(name.split("_")).map(StringUtils::capitalize).collect(Collectors.joining(" ")));
    }
}
