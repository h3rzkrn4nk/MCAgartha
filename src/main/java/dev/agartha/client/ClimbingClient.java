package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.climbing.Climbing;
import dev.agartha.network.ClimbingStaminaPayload;
import dev.agartha.network.IceAxeSwingPayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Climbing on the client: ice-axe swings from the attack and use keys, and the stamina bar under the
 *  crosshair (shown while on rope or an ice wall, and until stamina is full again; spent, it turns
 *  red and marks where the grip comes back). */
public final class ClimbingClient {
    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "climbing"));
    public static final KeyMapping TOGGLE_CLIMBING =
            new KeyMapping("key.agartha.toggle_climbing",
                    InputConstants.Type.KEYSYM,
                    org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    private static final int WIDTH = 40, HEIGHT = 3;
    private static int swingSequence;

    private ClimbingClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.registerCategory(CATEGORY);
            event.register(TOGGLE_CLIMBING);
        });
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event ->
                event.register(dev.agartha.network.ClimbingEnabledPayload.TYPE,
                        (payload, context) -> Climbing.clientEnabled = payload.enabled()));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event ->
                event.register(dev.agartha.network.IceAxeStatePayload.TYPE, (payload, context) -> {
                    var level = Minecraft.getInstance().level;
                    if (level == null || payload.sequence() != swingSequence || payload.accepted()) return;
                    Climbing.CLIENT_SWINGS.reconcile(payload.hand(), payload.cooldown(), level.getGameTime());
                    var player = Minecraft.getInstance().player;
                    if (player != null) {
                        var motion = player.getDeltaMovement();
                        player.setDeltaMovement(motion.x, Math.min(0, motion.y), motion.z);
                    }
                }));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event ->
                event.register(ClimbingStaminaPayload.TYPE, (payload, context) -> {
                    Climbing.clientStamina = payload.stamina();
                    Climbing.clientExhausted = payload.exhausted();
                }));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event ->
                event.register(dev.agartha.network.RopeClipPayload.TYPE,
                        (payload, context) -> {
                            var player = Minecraft.getInstance().player;
                            dev.agartha.climbing.RopeClip.receive(payload.entityId(),
                                    player != null && player.getId() == payload.entityId(), payload.anchors(), payload.active(),
                                    payload.ropeOut(), payload.chainRope());
                        }));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, RopeLineRenderer::submit);
        dev.agartha.climbing.RopeClip.clientJump = () -> {
            var player = Minecraft.getInstance().player;
            return player != null && Minecraft.getInstance().screen == null && player.input.keyPresses.jump();
        };
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "climbing_stamina"), ClimbingClient::render));
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "ice_axe_swings"), ClimbingClient::renderSwings));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post.class, event -> {
            if (event.getEntity().isLocalPlayer() && event.getEntity().onGround()) Climbing.CLIENT_SWINGS.resetHand();
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, ClimbingClient::onClick);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.Clone.class, event -> {
            Climbing.CLIENT_SWINGS.reset();
            swingSequence++;
            dev.agartha.climbing.RopeClip.clientReset();
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> {
            Climbing.CLIENT_SWINGS.reset();
            swingSequence++;
            Climbing.clientStamina = Climbing.MAX_STAMINA;
            Climbing.clientExhausted = false;
            dev.agartha.climbing.RopeClip.clientReset();
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) return;
        while (TOGGLE_CLIMBING.consumeClick()) {
            minecraft.player.connection.sendCommand("agartha toggle climbing");
        }
    }

    /** Facing ice with an axe in each hand: attack swings the main-hand axe, use the off-hand one,
     *  instead of mining or using. The swing moves the climber here and is reported to the server. */
    private static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || !(event.isAttack() || event.isUseItem())
                || !Climbing.axeClimbInput(player)) {
            return;
        }
        if (event.isUseItem() && minecraft.hitResult instanceof BlockHitResult hit) {
            var target = minecraft.level.getBlockState(hit.getBlockPos());
            if (target.is(Climbing.ropeBlock()) || target.is(dev.agartha.registry.AgarthaBlocks.IRON_PITON.get())) return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        InteractionHand hand = event.isAttack() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (Climbing.trySwing(player, hand, Climbing.CLIENT_SWINGS, minecraft.level.getGameTime())) {
            player.swing(hand);
            ClientPacketDistributor.sendToServer(new IceAxeSwingPayload(hand == InteractionHand.OFF_HAND, ++swingSequence));
        }
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        // Switched off, the server no longer restores stamina: whatever was left would stay on the screen.
        if (player == null || minecraft.options.hideGui || player.isSpectator() || !Climbing.enabled(player)) return;
        float stamina = Climbing.clientStamina;
        boolean climbing = Climbing.onRope(player) || Climbing.gripsWall(player)
                || dev.agartha.climbing.RopeClip.hanging(player);
        if (!climbing && !dev.agartha.climbing.Traverse.holding(player) && stamina >= Climbing.MAX_STAMINA) return;
        float fraction = Math.clamp(stamina / Climbing.MAX_STAMINA, 0F, 1F);
        int x = graphics.guiWidth() / 2 - WIDTH / 2, y = graphics.guiHeight() / 2 + 10;
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 0xA0000000);
        if (Climbing.gearHang(player)) {
            graphics.fill(x + WIDTH + 4, y - 1, x + WIDTH + 6, y + HEIGHT + 1, 0xFFFFD070);
            graphics.fill(x + WIDTH + 8, y - 1, x + WIDTH + 10, y + HEIGHT + 1, 0xFFFFD070);
        }
        int color;
        if (Climbing.clientExhausted) {
            // Spent: a slow red pulse until the grip comes back.
            boolean bright = (player.tickCount / 5) % 2 == 0;
            color = bright ? 0xFFE04848 : 0xFF902828;
            graphics.fill(x, y, x + WIDTH, y + HEIGHT, bright ? 0x803C1010 : 0xC0902828);
        } else {
            color = fraction > 0.5F ? 0xFFE8F4FF : fraction > 0.25F ? 0xFFF0D070 : 0xFFE07040;
        }
        graphics.fill(x, y, x + Math.round(WIDTH * fraction), y + HEIGHT, color);
        if (Climbing.clientExhausted) {
            int mark = x + Math.round(WIDTH * Climbing.RECOVERED / Climbing.MAX_STAMINA);
            graphics.fill(mark, y - 1, mark + 1, y + HEIGHT + 1, 0xFFFFFFFF);
        }
    }

    // ---- The ice axes beside the hotbar, as spells are shown ----

    private static final Identifier READY_FRAME = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "spell_state/ready_frame");
    private static final Identifier LEFT_CLICK = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "hud/left_click");
    private static final Identifier RIGHT_CLICK = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "hud/right_click");
    private static final int SLOT = 20, OFFHAND_SLOT = 29, COOLDOWN_FRAMES = 8, CLICK_HEIGHT = 10;

    /** On ice with axes or bare-handed on rough rock: left/right click in spell frames left of the
     *  hotbar. A swing's pause runs down over the one that swung; off the ground it stays dimmed
     *  until the other hand has swung; spent stamina dims both in red. */
    public static boolean showsAxeHud(net.minecraft.world.entity.player.Player player) {
        return Climbing.iceToolsActive(player)
                || Climbing.handsFree(player) && Climbing.gripsRoughWall(player);
    }

    private static void renderSwings(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui || player.isSpectator()) return;
        if (!showsAxeHud(player)) return;
        boolean offhandLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        int y = graphics.guiHeight() - 21;
        int offX = graphics.guiWidth() / 2 - 91 - SLOT - 6 - (offhandLeft ? OFFHAND_SLOT : 0);
        int mainX = offX - SLOT - 4;
        long now = minecraft.level.getGameTime();
        float partial = delta.getGameTimeDeltaPartialTick(false);
        swingSlot(graphics, player, InteractionHand.MAIN_HAND, mainX, y, now, partial);
        swingSlot(graphics, player, InteractionHand.OFF_HAND, offX, y, now, partial);
    }

    private static void swingSlot(GuiGraphicsExtractor graphics, LocalPlayer player, InteractionHand hand, int x, int y,
                                  long now, float partial) {
        graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, READY_FRAME, x, y, SLOT, SLOT);
        graphics.item(Climbing.axeStackForHand(player, hand), x + 2, y + 2);
        Climbing.Swings swings = Climbing.CLIENT_SWINGS;
        int code = hand == InteractionHand.MAIN_HAND ? 1 : 2;
        float since = now - swings.lastTick() + partial;
        if (Climbing.clientExhausted) {
            graphics.fill(x + 2, y + 2, x + SLOT - 2, y + SLOT - 2, 0x90A02020);
        } else if (swings.lastHand() == code && since < Climbing.SWING_COOLDOWN) {
            // The pause after this axe's swing, running down like a spell's cooldown.
            int frame = Math.clamp((int) (COOLDOWN_FRAMES * (Climbing.SWING_COOLDOWN - since) / Climbing.SWING_COOLDOWN),
                    0, COOLDOWN_FRAMES - 1);
            graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                    Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "spell_state/cooldown_" + frame), x + 2, y + 2, SLOT - 4, SLOT - 4);
        } else if (swings.lastHand() == code && !player.onGround()) {
            // Swung last: the other hand goes next.
            graphics.fill(x + 2, y + 2, x + SLOT - 2, y + SLOT - 2, 0x80000000);
        }
        boolean left = hand == InteractionHand.MAIN_HAND;
        graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, left ? LEFT_CLICK : RIGHT_CLICK,
                x + (SLOT - 7) / 2, y - CLICK_HEIGHT - 1, 7, CLICK_HEIGHT);
    }
}
