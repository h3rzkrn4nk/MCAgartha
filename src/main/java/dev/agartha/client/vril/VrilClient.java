package dev.agartha.client.vril;

import com.mojang.blaze3d.platform.InputConstants;
import dev.agartha.Agartha;
import dev.agartha.client.dream.DreamClient;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.item.GoldenWhistleItem;
import dev.agartha.network.VrilActionPayload;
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
    /** The Agartha action key: special actions on Agartha things. Held in a Spirit Skiff, it dives
     *  (anyone can dive); jump rises. */
    public static final KeyMapping ACTION = new KeyMapping("key.agartha.action",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    /** Cast saved spell 2-6 straight away with the focus in hand (left click casts spell 1); unbound
     *  by default. With no focus in hand but a Vril Gauntlet worn, the first three cast the Gauntlet's
     *  loadout instead. The ids stay quick_cast_1-5 so existing bindings carry over. */
    public static final KeyMapping[] QUICK_CAST = new KeyMapping[dev.agartha.vril.VrilData.SPELL_SLOTS - 1];
    static {
        for (int i = 0; i < QUICK_CAST.length; i++) {
            QUICK_CAST[i] = new KeyMapping("key.agartha.quick_cast_" + (i + 1), InputConstants.Type.KEYSYM,
                    InputConstants.UNKNOWN.getValue(), CATEGORY);
        }
    }

    /** Whether the next left click with a focus may cast (reset when the button is let go). */
    private static boolean focusAttackArmed = true;

    /** A focus in the main hand: left click casts saved spell 1 instead of attacking or mining
     *  (right click casts the bound spell, {@link dev.agartha.item.VrilFocusItem#use}). */
    private static void focusAttack(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isAttack() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || player == null
                || player.isSpectator()) return;
        // A lesson dream casts with a focus anywhere in the hotbar, whatever is in hand.
        boolean lesson = DreamClient.lessonGlyphs() != null && dev.agartha.item.VrilFocusItem.inHotbar(player);
        if (!lesson && !player.getMainHandItem().is(AgarthaMagic.VRIL_FOCUS)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!focusAttackArmed || minecraft.screen != null) return;
        focusAttackArmed = false;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new dev.agartha.network.QuickCastPayload(0));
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
        NeoForge.EVENT_BUS.addListener(ShrineMarkRenderer::submit);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered.class,
                VrilClient::focusAttack);
        // Far Eye: looking through the eye, the mouse still turns the view (the body stays put).
        // The Seeker lesson's eye looks straight down instead, turning with the walker beneath it.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles.class, event -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null && mc.getCameraEntity() instanceof dev.agartha.entity.SpellEye eye) {
                float partial = (float) event.getPartialTick();
                event.setYaw(mc.player.getViewYRot(partial));
                event.setPitch(eye.freeBody() ? 90F : mc.player.getViewXRot(partial));
            }
        });
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(GLYPH_WHEEL);
        event.register(JOURNAL);
        event.register(ACTION);
        for (KeyMapping key : QUICK_CAST) event.register(key);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "corruption_overlay"), VrilHud::renderCorruptionOverlay);
        event.registerAbove(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "corruption_overlay"),
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "shadowstep_overlay"), VrilHud::renderShadowstepOverlay);
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vril_meters"), VrilHud::renderMeters);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "prepared_spell"), VrilHud::renderPreparedSpell);
        event.registerAbove(VanillaGuiLayers.EFFECTS,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "effect_timers"), dev.agartha.client.EffectTimers::render);
        event.registerAbove(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "prepared_spell"),
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "spell_effect_timers"), VrilHud::renderSpellEffects);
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
        event.registerEntityRenderer(AgarthaMagic.SPELL_RUNE.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.SPELL_ZONE.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.SPELL_BARRIER.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.SPELL_GATE.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.DREAM_DOOR.get(), NoopRenderer::new);
        event.registerEntityRenderer(AgarthaMagic.SPELL_EYE.get(), NoopRenderer::new);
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

    /** Hover holds the caster in the air (jump rises, sneak sinks); Waterstride walks on water. */
    private static void moveWithGlyphs(Minecraft minecraft, LocalPlayer player) {
        if (player.isSpectator() || player.getAbilities().flying) return;
        net.minecraft.world.phys.Vec3 m = player.getDeltaMovement();
        var hover = player.getEffect(AgarthaMagic.HOVER);
        var stride = player.getEffect(AgarthaMagic.WATERSTRIDE);
        if (hover != null) {
            double vy = minecraft.options.keyJump.isDown() ? 0.2 : minecraft.options.keyShift.isDown() ? -0.2 : 0.0;
            // Hover 10 (amplifier 1): quicker across, up to a sprint.
            double across = hover.getAmplifier() >= 1 && Math.hypot(m.x, m.z) < 0.28 ? 1.12 : 1.0;
            player.setDeltaMovement(m.x * across, vy, m.z * across);
            player.resetFallDistance();
        } else if (stride != null && !minecraft.options.keyShift.isDown()) {
            net.minecraft.core.BlockPos below = net.minecraft.core.BlockPos.containing(player.getX(), player.getY() - 0.1,
                    player.getZ());
            // Waterstride 10 (amplifier 1) holds on lava too.
            var fluid = minecraft.level.getFluidState(below);
            boolean water = (fluid.is(net.minecraft.tags.FluidTags.WATER)
                    || (stride.getAmplifier() >= 1 && fluid.is(net.minecraft.tags.FluidTags.LAVA)))
                    && minecraft.level.getFluidState(below.above()).isEmpty();
            if (water && m.y <= 0 && player.getY() - below.getY() < 1.2) {
                player.setDeltaMovement(m.x, 0, m.z);
                player.setPos(player.getX(), below.getY() + 1.0, player.getZ());
                player.setOnGround(true);
                player.resetFallDistance();
            }
        }
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        while (GLYPH_WHEEL.consumeClick()) {
            if (minecraft.screen == null && !player.isSpectator() && DreamClient.glyphWheelAllowed()) {
                // A focus must be to hand; a lesson dream lends its glyphs with one anywhere in the hotbar.
                if (dev.agartha.item.VrilFocusItem.hasFocus(player)
                        || DreamClient.lessonGlyphs() != null && dev.agartha.item.VrilFocusItem.inHotbar(player)) {
                    minecraft.setScreen(new GlyphWheelScreen());
                } else {
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                            "message.agartha.glyph_wheel.no_focus"));
                }
            }
        }
        while (ACTION.consumeClick()) {
            if (minecraft.screen == null && player.getVehicle() instanceof dev.agartha.entity.VrilSteed) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        new dev.agartha.network.VrilActionPayload(dev.agartha.network.VrilActionPayload.STEED, 0));
            } else if (minecraft.screen == null && !player.isSpectator()
                    && !(player.getVehicle() instanceof dev.agartha.entity.SpiritSkiff)
                    && !(player.getVehicle() instanceof dev.agartha.entity.SkyWhale)) {
                int action = GoldenWhistleItem.heldBy(player) ? VrilActionPayload.DISMISS_WHALE : VrilActionPayload.BLOODLETTING;
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new VrilActionPayload(action, 0));
            }
        }
        while (JOURNAL.consumeClick()) {
            if (minecraft.screen == null) dev.agartha.client.quest.JournalScreen.open();
        }
        for (int i = 0; i < QUICK_CAST.length; i++) {
            while (QUICK_CAST[i].consumeClick()) {
                if (minecraft.screen == null && !player.isSpectator()) {
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                            new dev.agartha.network.QuickCastPayload(i + 1));
                }
            }
        }
        // Left click with a focus casts once per press, not again each tick it is held.
        if (!minecraft.options.keyAttack.isDown()) focusAttackArmed = true;
        moveWithGlyphs(minecraft, player);
        DoubleJump.tick(minecraft, player);
        dev.agartha.entity.SpiritSkiff.clientDiveInput = !(player.getVehicle() instanceof dev.agartha.entity.SpiritSkiff) ? 0
                : ACTION.isDown() ? -1 : minecraft.options.keyJump.isDown() ? 1 : 0;
        dev.agartha.entity.VrilSteed.clientDiveInput = !(player.getVehicle() instanceof dev.agartha.entity.VrilSteed)
                || minecraft.screen != null ? 0
                : (minecraft.options.keyJump.isDown() ? 1 : 0) - (ACTION.isDown() ? 1 : 0);
        dev.agartha.entity.SkyWhale.clientFlightInput = !(player.getVehicle() instanceof dev.agartha.entity.SkyWhale)
                || minecraft.screen != null ? 0
                : (minecraft.options.keyJump.isDown() ? 1 : 0) - (ACTION.isDown() ? 1 : 0);
        if (!AgarthaConfig.corruptionEffects() || !player.hasEffect(AgarthaMagic.CORRUPTION_TOUCHED)) {
            whisperIn = 400;
            return;
        }
        if (--whisperIn <= 0) {
            // Whispers come every 30–90 s while Touched or Marked, every 15–40 s from Hollowing on.
            whisperIn = player.getData(dev.agartha.crossing.AgarthaAttachments.VRIL).stage() >= 3
                    ? 300 + player.getRandom().nextInt(500) : 600 + player.getRandom().nextInt(1200);
            minecraft.level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                    AgarthaMagic.CORRUPTION_WHISPER.get(), SoundSource.AMBIENT, 0.35F,
                    1.2F + player.getRandom().nextFloat() * 0.2F, false);
        }
    }
}
