package dev.agartha.client.vril;

import com.mojang.blaze3d.platform.InputConstants;
import dev.agartha.Agartha;
import dev.agartha.client.dream.DreamClient;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.network.WayshrineStatusPayload;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client side of Vril magic: the glyph-wheel and journal keys, the Wayshrine dialog, HUD layers, corruption whispers, renderers, particles. */
public final class VrilClient {
    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "magic"));
    /** Hold (or tap) to open the glyph wheel. */
    public static final KeyMapping GLYPH_WHEEL = new KeyMapping("key.agartha.glyph_wheel",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);
    /** Opens the journal (chapter goals and discoveries). */
    public static final KeyMapping JOURNAL = new KeyMapping("key.agartha.journal",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);
    /** Cast saved spell 1-5 straight away with the focus in hand; unbound by default. */
    public static final KeyMapping[] QUICK_CAST = new KeyMapping[dev.agartha.vril.VrilData.SPELL_SLOTS];
    static {
        for (int i = 0; i < QUICK_CAST.length; i++) {
            QUICK_CAST[i] = new KeyMapping("key.agartha.quick_cast_" + (i + 1), InputConstants.Type.KEYSYM,
                    InputConstants.UNKNOWN.getValue(), CATEGORY);
        }
    }

    /** Ticks until the next whisper while Touched. */
    private static int whisperIn = 400;

    private VrilClient() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(VrilClient::registerKeys);
        modBus.addListener(VrilClient::registerLayers);
        modBus.addListener(VrilClient::registerRenderers);
        modBus.addListener(VrilClient::registerParticles);
        modBus.addListener(VrilClient::registerPayloadHandlers);
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent.class,
                event -> event.register(AgarthaMagic.SATCHEL_MENU.get(), SatchelScreen::new));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(GLYPH_WHEEL);
        event.register(JOURNAL);
        for (KeyMapping key : QUICK_CAST) event.register(key);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "corruption_overlay"), VrilHud::renderCorruptionOverlay);
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vril_meters"), VrilHud::renderMeters);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "prepared_spell"), VrilHud::renderPreparedSpell);
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(WayshrineStatusPayload.TYPE, (payload, context) -> WayshrineScreen.onStatus(payload));
        event.register(dev.agartha.network.JournalPayload.TYPE,
                (payload, context) -> dev.agartha.client.quest.JournalScreen.onPayload(payload));
        event.register(dev.agartha.network.DialoguePayload.TYPE,
                (payload, context) -> dev.agartha.client.npc.DialogueScreen.onPayload(payload));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AgarthaMagic.SPELL_BOLT.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.VRIL_LIGHT.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(AgarthaMagic.OFFERING_BOWL_ENTITY.get(), OfferingBowlRenderer::new);
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        spell(event, AgarthaMagic.SPELL_LIGHT.get(), 0xFFE7A8, 0xFFF6DA);
        spell(event, AgarthaMagic.SPELL_HEAL.get(), 0x9FF0B4, 0xE2FFE8);
        spell(event, AgarthaMagic.SPELL_WARD.get(), 0x7FE9FF, 0xD6F8FF);
        spell(event, AgarthaMagic.SPELL_SHADOW.get(), 0x8E7BA8, 0x2A2033);
    }

    private static void spell(RegisterParticleProvidersEvent event, SimpleParticleType type, int color, int fade) {
        event.registerSpriteSet(type, sprites -> (t, level, x, y, z, xd, yd, zd, random) ->
                new SpellParticle(level, x, y, z, xd, yd, zd, sprites, random, color, fade));
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        while (GLYPH_WHEEL.consumeClick()) {
            if (minecraft.gui.screen() == null && !player.isSpectator() && DreamClient.glyphWheelAllowed()) {
                minecraft.gui.setScreen(new GlyphWheelScreen());
            }
        }
        while (JOURNAL.consumeClick()) {
            if (minecraft.gui.screen() == null) dev.agartha.client.quest.JournalScreen.open();
        }
        for (int i = 0; i < QUICK_CAST.length; i++) {
            while (QUICK_CAST[i].consumeClick()) {
                if (minecraft.gui.screen() == null && !player.isSpectator()) {
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                            new dev.agartha.network.QuickCastPayload(i));
                }
            }
        }
        if (!AgarthaConfig.corruptionEffects() || !player.hasEffect(AgarthaMagic.CORRUPTION_TOUCHED)) {
            whisperIn = 400;
            return;
        }
        if (--whisperIn <= 0) {
            whisperIn = 600 + player.getRandom().nextInt(1200);
            minecraft.level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                    AgarthaMagic.CORRUPTION_WHISPER.get(), SoundSource.AMBIENT, 0.35F,
                    1.2F + player.getRandom().nextFloat() * 0.2F, false);
        }
    }
}
