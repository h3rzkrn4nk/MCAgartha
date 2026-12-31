package dev.agartha.client;

import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPhaseMusic;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.config.MusicSettings;
import dev.agartha.mixin.client.BossHealthOverlayAccessor;
import dev.agartha.registry.AgarthaSounds;
import dev.agartha.world.WorldgenProfiler;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

/** Client-only entrypoint (sky, camera, lightmap). Keep client classes behind this. */
@Mod(value = Agartha.MOD_ID, dist = Dist.CLIENT)
public class AgarthaClient {
    private static final float MAX_BIOME_FOG_DISTANCE = 192.0F;
    private static final float CLEAR_SIGHT_FOG = 3.0F;
    /** Where the fog of an open biome starts on curved land, as a share of the view distance. */
    private static final float OPEN_FOG_START = 0.92F;
    private static final Music COMBAT = new Music(AgarthaSounds.COMBAT, 0, 0, true);
    private static final Map<String, Music> PHASE_MUSIC = BossPhaseMusic.PHASES.stream().collect(Collectors.toUnmodifiableMap(
            phase -> phase, phase -> new Music(AgarthaSounds.holder(BossPhaseMusic.PREFIX + phase), 0, 0, true)));
    /** The same quiet between pieces as in the cave biomes (dev/generators/biome_music.py). */
    private static final Music CAVES = new Music(AgarthaSounds.CAVE_MUSIC, 3600, 8400, false);

    private static final BossSilence SILENCE = new BossSilence();

    private static void selectMusic(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        boolean listening = mc.level != null && mc.level.dimension().equals(Agartha.AGARTHA_LEVEL)
                && dev.agartha.config.AgarthaConfig.BOSS_MUSIC.get();
        boolean boss = listening
                && mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && mc.gui.getBossOverlay().shouldPlayMusic();
        Music theme = null;
        if (boss) {
            var bars = ((BossHealthOverlayAccessor) mc.gui.getBossOverlay()).agartha$events().values();
            theme = PHASE_MUSIC.getOrDefault(BossPhaseMusic.select(bars), COMBAT);
            if (!MusicSettings.anyPlays(path(theme))) theme = null;
        }
        // While a theme that is turned off would play, the area's music goes on, as with Boss Music off.
        boolean silent = SILENCE.tick(listening && (theme != null || !boss), theme != null);
        if (theme != null) {
            event.setMusic(theme);
        } else if (silent || event.getPlayingMusic() != null
                && (event.getPlayingMusic().getLocation().equals(AgarthaSounds.COMBAT.getId())
                    || BossPhaseMusic.isLoop(event.getPlayingMusic().getLocation()))) {
            // End the loop on victory, retreat, death, dimension change or disabling boss music.
            // After a fight it stays quiet for a while.
            event.setMusic(null);
        } else if (mc.level != null && mc.level.dimension().equals(Agartha.AGARTHA_LEVEL)
                && event.getOriginalMusic() != null) {
            Music original = event.getOriginalMusic();
            // 1.21.1 has music of its own for creative mode and under water. Agartha keeps the biome's.
            if ((original == Musics.CREATIVE || original == Musics.UNDER_WATER) && mc.player != null) {
                original = mc.level.getBiome(mc.player.blockPosition()).value().getBackgroundMusic().orElse(original);
                event.setMusic(original);
            }
            // The caves under the land share the cave biomes' music. A piece that has begun still plays to its end.
            if (original.getEvent().value().getLocation().equals(AgarthaSounds.LAND_MUSIC.getId())
                    && mc.player != null && dev.agartha.client.biome.Underground.isIn(mc.player)) {
                event.setMusic(CAVES);
            }
        }
        if (theme == null) skipTurnedOff(event);
        // 1.21.1 takes a piece that was muted for still playing, and never starts another one.
        if (MusicShuffle.muted()) event.setMusic(null);
    }

    /** Ends a piece the moment it is turned off, and keeps quiet where a whole playlist is. */
    private static void skipTurnedOff(SelectMusicEvent event) {
        var playing = event.getPlayingMusic();
        if (playing != null) {
            var piece = playing.getSound();
            if (piece != null && playing.getLocation().getNamespace().equals(Agartha.MOD_ID)
                    && !MusicSettings.plays(playing.getLocation().getPath(), piece.getLocation().getPath())) event.setMusic(null);
        } else if (event.getMusic() != null && !MusicSettings.anyPlays(path(event.getMusic()))) {
            event.setMusic(null);
        }
    }

    /** The path of an Agartha music event, or an empty text for any other. */
    private static String path(Music music) {
        var id = music.getEvent().value().getLocation();
        return id.getNamespace().equals(Agartha.MOD_ID) ? id.getPath() : "";
    }

    public AgarthaClient(IEventBus modBus, ModContainer container) {
        WorldgenScreenshotCapture.register();
        ItemRenderCheck.register();
        WhaleDeckCheck.register();
        RecipePictureCapture.register();
        CrossingCameraCheck.register();
        MawCrossingLiveCheck.register();
        ClimbingLiveCheck.register();
        ClimbingAxesFeatureCheck.register();
        NeoForge.EVENT_BUS.addListener(RopeLineRenderer::render);
        dev.agartha.client.vril.GlyphWheelRenderCheck.register();
        container.registerConfig(ModConfig.Type.CLIENT, AgarthaConfig.SPEC);
        // Mods menu → Agartha → Config: NeoForge's settings screen for the client and server configs.
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod, parent) -> new net.neoforged.neoforge.client.gui.ConfigurationScreen(mod, parent,
                        (screen, type, config, title) -> new AgarthaConfigSection(screen, type, config, title)));
        modBus.addListener(AgarthaSkyboxRenderer::registerShaders);
        modBus.addListener(AgarthaSkyboxRenderer::registerEffects);
        modBus.addListener(dev.agartha.client.seam.SeamPortalRenderer::registerShaders);
        modBus.addListener(dev.agartha.client.seam.SeamPortalRenderer::registerReloadListener);
        modBus.addListener(dev.agartha.client.sky.AstralSkyRenderer::registerEffects);
        modBus.addListener(dev.agartha.client.dream.DreamFireParticle::register);
        modBus.addListener(CrossingParticleProvider::register);
        modBus.addListener(EnclosedLeaves::wrap);
        modBus.addListener(PlantLook::register);
        modBus.addListener(LacedLeafTints::register);
        modBus.addListener(LacedLeafTints::registerItems);
        modBus.addListener(PitonTurnLook::register);
        modBus.addListener(ExecutionerSwing::register);
        modBus.addListener(DivingGearLook::register);
        NeoForge.EVENT_BUS.addListener(ExecutionerSwing::tick);
        NeoForge.EVENT_BUS.addListener(PlantLook::tick);
        NeoForge.EVENT_BUS.addListener(AgarthaClient::selectMusic);
        NeoForge.EVENT_BUS.addListener(NowPlaying::register);
        NeoForge.EVENT_BUS.addListener(NowPlaying::tick);
        NeoForge.EVENT_BUS.addListener(SoundEffectSwitch::onPlaySound);
        NeoForge.EVENT_BUS.addListener(dev.agartha.client.biome.BiomeAmbience::onPlaySound);
        NeoForge.EVENT_BUS.addListener(dev.agartha.client.biome.BiomeAmbience::tick);
        NeoForge.EVENT_BUS.addListener(EntityLoops::onJoin);
        modBus.addListener(BiomeAtmosphere::registerParticles);
        ClimbingClient.register(modBus);
        WhaleDeckClient.register(modBus);
        DangerZoneRenderer.register();
        VolcanoFog.register();
        NeoForge.EVENT_BUS.addListener(AgarthaClient::hideDiscoveries);
        modBus.addListener(this::registerIconResourceCheck);
        dev.agartha.client.vril.VrilClient.register(modBus);
        dev.agartha.client.dream.DreamClient.register(modBus);
        dev.agartha.client.entity.AgarthaEntityRenderers.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            modBus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class,
                    event -> event.enqueueWork(() -> {
                        dev.agartha.client.compat.CrownRenderer.register();
                        dev.agartha.client.compat.DivingGearRenderer.register();
                    }));
        }
        modBus.addListener(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.CHEST, AgarthaChestRenderer::new);
            event.registerBlockEntityRenderer(dev.agartha.registry.AgarthaMagic.MILL_WHEEL_ENTITY.get(), MillWheelRenderer::new);
            event.registerBlockEntityRenderer(dev.agartha.registry.AgarthaMagic.PENDULUM_ENTITY.get(), PendulumRenderer::new);
            event.registerBlockEntityRenderer(dev.agartha.registry.AgarthaMills.MILL_SHAFT_ENTITY.get(), MillPartRenderer::new);
            event.registerBlockEntityRenderer(dev.agartha.registry.AgarthaMills.MILL_GRINDSTONE_ENTITY.get(), MillPartRenderer::new);
        });
        if (Boolean.getBoolean("agartha.devMuted")) {
            // Set only by build.gradle's runClient: development clients start muted. Players' launches never set it.
            modBus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class,
                    event -> event.enqueueWork(() -> net.minecraft.client.Minecraft.getInstance().options
                            .getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0)));
        }
        modBus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class,
                event -> event.enqueueWork(() -> {
                    dev.agartha.registry.AgarthaFlora.WOOD_TYPES.values()
                            .forEach(net.minecraft.client.renderer.Sheets::addWoodType);
                    AgarthaItemProperties.register();
                    // 1.21.1: the dream fire reuses vanilla fire models, which carry no render_type;
                    // only vanilla's own fire block is registered as cutout.
                    net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
                            dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get(),
                            net.minecraft.client.renderer.RenderType.cutout());
                }));
        modBus.addListener(AgarthaChestItemRenderer::register);
        modBus.addListener(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers.class, VaelWingsLayer::addLayers);
        NeoForge.EVENT_BUS.addListener(this::adjustBiomeFog);
        NeoForge.EVENT_BUS.addListener(this::colorBiomeFog);
        dev.agartha.client.sky.SkyFogOcclusion.register();
        dev.agartha.client.hollow.HollowCurve.register();
        NeoForge.EVENT_BUS.addListener(BiomeAtmosphere::tickPlayer);
        NeoForge.EVENT_BUS.addListener(CrossingAnimation::adjustCamera);
        NeoForge.EVENT_BUS.addListener(CrossingAnimation::renderOverlay);
        NeoForge.EVENT_BUS.addListener(CrossingAnimation::tickPlayer);
        NeoForge.EVENT_BUS.addListener(CrossingAnimation::onKey);
        NeoForge.EVENT_BUS.addListener(CrossingAnimation::updateMawMovementInput);
        NeoForge.EVENT_BUS.addListener(dev.agartha.client.seam.SeamPortalRenderer::tick);
        NeoForge.EVENT_BUS.addListener(dev.agartha.client.seam.SeamPortalRenderer::render);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            CrossingAnimation.tickLifecycle();
            MillTurning.tick();
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.levelRenderer == null || minecraft.level == null) return;
            var dispatcher = minecraft.levelRenderer.getSectionRenderDispatcher();
            int queue = dispatcher == null ? 0 : dispatcher.getToBatchCount();
            int freeBuffers = dispatcher == null ? -1 : dispatcher.getFreeBufferCount();
            // Minecraft already returns a percentage, not a 0..1 fraction.
            int gpuTenths = (int) Math.round(minecraft.getGpuUtilization() * 10.0);
            WorldgenProfiler.recordClientFrameSnapshot(
                minecraft.getFps(), minecraft.getFrameTimeNs(), queue, freeBuffers, gpuTenths);
        });
    }

    /** Drops the "New in your journal" line when it is turned off; the journal itself still fills. */
    private static void hideDiscoveries(net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System event) {
        if (event.isOverlay() && !AgarthaConfig.showDiscoveries()
                && event.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && text.getKey().equals(dev.agartha.quest.FieldGuide.FOUND_MESSAGE)) {
            event.setCanceled(true);
        }
    }

    private void registerIconResourceCheck(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(
                new SimplePreparableReloadListener<Void>() {
                    @Override
                    protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                        return null;
                    }

                    @Override
                    protected void apply(Void ignored, ResourceManager resourceManager, ProfilerFiller profiler) {
                        String[] required = {
                                "models/item/agartha_icon.json",
                                "textures/item/agartha_icon.png"
                        };
                        for (String path : required) {
                            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
                            if (resourceManager.getResourceStack(id).isEmpty()) {
                                Agartha.LOGGER.error("Missing Agartha creative-tab icon resource: {}", id);
                            }
                        }
                    }
                });
    }

    public static AgarthaBiomeVisuals visualsFor(String biomeId) {
        return AgarthaBiomeVisuals.forBiomeId(biomeId);
    }


    private static final boolean DISTANT_HORIZONS =
            net.neoforged.fml.ModList.get().isLoaded("distanthorizons");

    private void adjustBiomeFog(ViewportEvent.RenderFog event) {
        float near = event.getNearPlaneDistance();
        float far = event.getFarPlaneDistance();
        applyBiomeFog(event);
        // 1.21.1 ignores plane overrides unless RenderFog is cancelled; 26.1 applies
        // the modified fog data directly. Keep vanilla handling when nothing changed.
        if (event.getNearPlaneDistance() != near || event.getFarPlaneDistance() != far) {
            event.setCanceled(true);
        }
    }

    private void applyBiomeFog(ViewportEvent.RenderFog event) {
        boolean crossing = AgarthaConfig.crossingEffects();
        if (crossing && CrossingAnimation.isInMawInterior()) {
            float fogStart = (Minecraft.getInstance().options.renderDistance().get() + 1) * 16.0F;
            event.setNearPlaneDistance(fogStart);
            event.setFarPlaneDistance(Math.max(event.getFarPlaneDistance(), fogStart + 16.0F));
            return;
        }
        if (event.getType() == FogType.WATER) {
            if (AtlantisView.inside()) {
                // Atlantis is read across its streets: clear water, whatever the sea outside.
                event.setNearPlaneDistance(AtlantisView.FOG_START);
                event.setFarPlaneDistance(Math.max(event.getFarPlaneDistance(), AtlantisView.FOG_END));
                return;
            }
            if (AgarthaConfig.biomeFog()) {
                AgarthaBiomeVisuals visuals = visualsAt(event);
                if (visuals != null && visuals.id().equals("deep_ocean")) {
                    event.setNearPlaneDistance(0.0F);
                    event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), 36.0F));
                }
            }
            return;
        }
        if (event.getType() != FogType.NONE) {
            return;
        }
        if (crossing && CrossingAnimation.isActive()) {
            boolean mawCrossing = CrossingAnimation.isMawCrossing();
            float crossingFog = CrossingAnimation.fogStrength();
            float fogAmount = mawCrossing
                    ? crossingFog * 0.999F
                    : crossingFog * 0.78F;
            float minimumFar = mawCrossing ? 1.5F : 24.0F;
            float far = Math.max(minimumFar, event.getFarPlaneDistance() * (1.0F - fogAmount));
            event.setNearPlaneDistance(0.0F);
            event.setFarPlaneDistance(far);
            return;
        }
        // Maw fog belongs to the crossing only: walking a Maw's shaft, near its seam or its top,
        // stays clear until a crossing starts.
        boolean crossingNow = crossing && CrossingAnimation.isActive();
        float mawFog = crossingNow ? CrossingAnimation.mawFogStrength() : 0.0F;
        if (mawFog > 0.0F) {
            float far = Math.max(1.5F, event.getFarPlaneDistance() * (1.0F - mawFog * 0.9995F));
            event.setNearPlaneDistance(0.0F);
            event.setFarPlaneDistance(far);
            return;
        }
        float mawTopFog = crossingNow ? CrossingAnimation.mawTopFogStrength() : 0.0F;
        if (mawTopFog > 0.0F) {
            float targetFar = 128.0F + (1.0F - mawTopFog) * 128.0F;
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), targetFar * 0.2F));
            event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), targetFar));
            return;
        }
        // Distant Horizons draws terrain far past the vanilla render distance and manages
        // fog itself; biome fog pulled in to the vanilla distance hid its LODs behind a wall
        // of fog. With DH the biome fog keeps its colour but not its distance.
        // Hazy biomes are the exception: their fog is the biome, so it keeps its distance
        // under DH too (shader packs read these as fogStart/fogEnd).
        if (!AgarthaConfig.biomeFog()) {
            return;
        }
        AgarthaBiomeVisuals visuals = visualsAt(event);
        if (visuals == null || (DISTANT_HORIZONS && !dev.agartha.client.compat.ShaderBiomeFog.foggy(visuals))) {
            return;
        }

        float fogRange = Math.min(event.getFarPlaneDistance(), MAX_BIOME_FOG_DISTANCE);
        float scale = dev.agartha.client.compat.IrisSkyPipelines.shaderPackInUse()
                ? dev.agartha.client.compat.ShaderBiomeFog.distanceScale(visuals.id()) : 1.0F;
        float far = Math.min(fogRange * visuals.fogFar() * scale, event.getFarPlaneDistance());
        float near = Math.min(fogRange * visuals.fogNear() * scale, far - 1.0F);
        // Where the land curves up, its far edge is the view: open biomes keep only a thin band of
        // fog there. Hazy biomes keep theirs.
        if (dev.agartha.client.hollow.HollowCurve.active()) {
            float open = 1.0F - dev.agartha.client.sky.SkyFogOcclusion.target(visuals);
            far += (event.getFarPlaneDistance() - far) * open;
            near += (far * OPEN_FOG_START - near) * open;
        }
        // A fog bank closes the view in.
        float thick = 1.0F - 0.55F * dev.agartha.client.biome.RegionalWeatherView.haze();
        far *= thick;
        near *= thick;
        // Leylines and the Heart of the Sun are clear air: the biome fog lifts back to the normal render-distance fog.
        float clear = LeylineClearing.fogLift();
        if (clear > 0.0F) {
            far += (event.getFarPlaneDistance() - far) * clear;
            near += (event.getNearPlaneDistance() - near) * clear;
        }
        // Clear Sight (Seeker's salve, Moonglass armour): biome fog stands three times as far off.
        var player = Minecraft.getInstance().player;
        if (player != null && player.hasEffect(dev.agartha.registry.AgarthaVrilItems.CLEAR_SIGHT)) {
            far = Math.min(far * CLEAR_SIGHT_FOG, event.getFarPlaneDistance());
            near *= CLEAR_SIGHT_FOG;
        }
        event.setNearPlaneDistance(Math.min(near, far - 1.0F));
        event.setFarPlaneDistance(far);
    }

    private void colorBiomeFog(ViewportEvent.ComputeFogColor event) {
        if (CrossingAnimation.isInMawInterior()) {
            return;
        }
        FogType fluid = event.getCamera().getFluidInCamera();
        if (fluid != FogType.NONE) {
            if (fluid == FogType.WATER && AgarthaConfig.biomeFog()) {
                AgarthaBiomeVisuals visuals = visualsAt(event);
                if (visuals != null && visuals.id().equals("deep_ocean")) {
                    setFogColor(event, visuals.waterFog());
                }
            }
            return;
        }
        boolean crossing = AgarthaConfig.crossingEffects();
        if (crossing && CrossingAnimation.isActive()) {
            int color = CrossingAnimation.crossingFogColor();
            event.setRed(((color >> 16) & 0xFF) / 255.0F);
            event.setGreen(((color >> 8) & 0xFF) / 255.0F);
            event.setBlue((color & 0xFF) / 255.0F);
            return;
        }
        boolean crossingNow = crossing && CrossingAnimation.isActive();
        if (crossingNow && CrossingAnimation.mawFogStrength() > 0.0F) {
            int color = CrossingAnimation.mawFogColor();
            event.setRed(((color >> 16) & 0xFF) / 255.0F);
            event.setGreen(((color >> 8) & 0xFF) / 255.0F);
            event.setBlue((color & 0xFF) / 255.0F);
            return;
        }
        float mawTopFog = crossingNow ? CrossingAnimation.mawTopFogStrength() : 0.0F;
        if (mawTopFog > 0.0F) {
            int color = CrossingAnimation.mawTopFogColor();
            float blend = mawTopFog * 0.65F;
            event.setRed(event.getRed() * (1.0F - blend) + ((color >> 16) & 0xFF) / 255.0F * blend);
            event.setGreen(event.getGreen() * (1.0F - blend) + ((color >> 8) & 0xFF) / 255.0F * blend);
            event.setBlue(event.getBlue() * (1.0F - blend) + (color & 0xFF) / 255.0F * blend);
            return;
        }
        if (!AgarthaConfig.biomeFog()) {
            return;
        }
        AgarthaBiomeVisuals visuals = visualsAt(event);
        if (visuals == null) {
            return;
        }

        // The biome's colour is its daytime one: dusk and night darken it, as they do the land.
        float[] time = dev.agartha.world.AgarthaTimeline.fogColor(((ClientLevel) event.getCamera().getEntity().level()).getDayTime());
        int color = net.minecraft.util.FastColor.ARGB32.colorFromFloat(1.0F, (visuals.fog() >> 16 & 0xFF) / 255.0F * time[0],
                (visuals.fog() >> 8 & 0xFF) / 255.0F * time[1], (visuals.fog() & 0xFF) / 255.0F * time[2]);
        // Open biomes: the land fades into the far shore's land instead of into a bank of fog.
        if (AgarthaConfig.customSkybox()) {
            float open = 1.0F - dev.agartha.client.sky.SkyFogOcclusion.target(visuals);
            color = dev.agartha.client.sky.AgarthaSkyboxRenderer.lerpColor(open, color, dev.agartha.client.sky.AgarthaSkyboxRenderer.landColor());
        }
        setFogColor(event, color);
    }

    private static void setFogColor(ViewportEvent.ComputeFogColor event, int color) {
        event.setRed(((color >> 16) & 0xFF) / 255.0F);
        event.setGreen(((color >> 8) & 0xFF) / 255.0F);
        event.setBlue((color & 0xFF) / 255.0F);
    }

    private AgarthaBiomeVisuals visualsAt(ViewportEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !Agartha.MOD_ID.equals(level.dimension().location().getNamespace())) {
            return null;
        }

        return AgarthaBiomeVisuals.forPosition(level, event.getCamera().getBlockPosition());
    }
}
