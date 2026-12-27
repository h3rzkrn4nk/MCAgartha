package dev.agartha.client.dream;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The server owns harmless marker stands; only their owner sees this cosmetic player body.
 * Hidden custom names are synchronized entity data, unlike scoreboard tags. No new packets.
 */
final class DreamMirrorRenderer extends ArmorStandRenderer {
    private static final String REFLECTION = dev.agartha.boss.DreamTrials.MIRROR_REFLECTION_PREFIX;
    private static final String SHADOW = dev.agartha.boss.DreamTrials.MIRROR_SHADOW_PREFIX;
    private final SkinRenderer wide, slim, corruptWide, corruptSlim, shadowWide, shadowSlim,
            lastShadowWide, lastShadowSlim, roomShadowWide, roomShadowSlim, shaderShadowWide, shaderShadowSlim,
            shaderLastShadowWide, shaderLastShadowSlim;
    private final ItemModelResolver itemModels;
    static final int SHADOW_TINT = 0x1C2A1838;
    /**
     * The second mirror's shadow with a shader pack. Packs light entities from the block light, which
     * is 0 in that corridor, and the faint dark trace vanished. With a pack the shadow is drawn at
     * full light, in a lighter and less transparent violet.
     */
    static final int SHADER_SHADOW_TINT = 0x584A2E66;
    /** The third mirror's shadow with a shader pack: it stands behind the reflection in the closest fog. */
    static final int SHADER_LAST_SHADOW_TINT = 0x6A4A2E66;
    /** The last mirror's shadow stands behind the reflection, so it needs more presence to be seen. */
    static final int LAST_SHADOW_TINT = 0x4A22102E;
    /** Corrupted wall/roof figures: a dark violet trace. */
    static final int ROOM_SHADOW_TINT = 0x7A2A1238;
    /** Figures drawn per wall/roof marker. */
    static final int ROOM_FIGURES = 3;

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.ARMOR_STAND, DreamMirrorRenderer::new);
    }

    private DreamMirrorRenderer(EntityRendererProvider.Context context) {
        super(context);
        itemModels = context.getItemModelResolver();
        wide = new SkinRenderer(context, false, 0xFFFFFFFF, false);
        slim = new SkinRenderer(context, true, 0xFFFFFFFF, false);
        corruptWide = new SkinRenderer(context, false, 0xFF80429C, false);
        corruptSlim = new SkinRenderer(context, true, 0xFF80429C, false);
        // A faint, dark trace rather than a second figure.
        shadowWide = new SkinRenderer(context, false, SHADOW_TINT, true);
        shadowSlim = new SkinRenderer(context, true, SHADOW_TINT, true);
        lastShadowWide = new SkinRenderer(context, false, LAST_SHADOW_TINT, true);
        lastShadowSlim = new SkinRenderer(context, true, LAST_SHADOW_TINT, true);
        roomShadowWide = new SkinRenderer(context, false, ROOM_SHADOW_TINT, true);
        roomShadowSlim = new SkinRenderer(context, true, ROOM_SHADOW_TINT, true);
        shaderShadowWide = new SkinRenderer(context, false, SHADER_SHADOW_TINT, true);
        shaderShadowSlim = new SkinRenderer(context, true, SHADER_SHADOW_TINT, true);
        shaderLastShadowWide = new SkinRenderer(context, false, SHADER_LAST_SHADOW_TINT, true);
        shaderLastShadowSlim = new SkinRenderer(context, true, SHADER_LAST_SHADOW_TINT, true);
    }

    private static final class State extends ArmorStandRenderState {
        AvatarRenderState avatar, stillAvatar;
        SkinRenderer renderer;
        boolean shadow;
        boolean dreamActor;
        boolean facesNegativeX, narrow;
        double floorY, cellCenterX;
        boolean hidden;
        Marker marker;
    }

    @Override
    public ArmorStandRenderState createRenderState() { return new State(); }

    private record Marker(boolean shadow, double plane, double offsetX, boolean corrupt,
            String surface, double scale, int motionSeed) {}

    /** One strict grammar for both actor kinds, using the common server's prefix constants. */
    private static Marker marker(ArmorStand entity) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !DreamClient.inAstral() || !DreamClient.active()
                || !DreamClient.token(DreamClient.snapshot().stage()).equals("mirror") || !entity.isMarker()
                || entity.getCustomName() == null) return null;
        String name = entity.getCustomName().getString();
        String owner = mc.player.getUUID().toString() + ":";
        boolean shadow;
        String metadata;
        if (name.startsWith(REFLECTION + owner)) {
            shadow = false;
            metadata = name.substring((REFLECTION + owner).length());
        } else if (name.startsWith(SHADOW + owner)) {
            shadow = true;
            metadata = name.substring((SHADOW + owner).length());
        } else return null;
        String[] parts = metadata.split(":", -1);
        if ((parts.length != 3 && parts.length != 6) || (!parts[2].equals("0") && !parts[2].equals("1"))) return null;
        try {
            double plane = Double.parseDouble(parts[0]), offset = Double.parseDouble(parts[1]);
            if (!Double.isFinite(plane) || !Double.isFinite(offset) || Math.abs(offset) > 16) return null;
            String surface=parts.length==6 ? parts[3] : "z";
            double scale=parts.length==6 ? Double.parseDouble(parts[4]) : 1;
            int motionSeed=parts.length==6 ? Integer.parseInt(parts[5]) : 0;
            if(!surface.equals("x") && !surface.equals("y") && !surface.equals("z")) return null;
            if(!Double.isFinite(scale) || scale<.5 || scale>dev.agartha.boss.DreamTrials.ROOM_REFLECTION_MAX_SCALE+.1) return null;
            return new Marker(shadow,plane,offset,parts[2].equals("1"),surface,scale,motionSeed);
        } catch (NumberFormatException malformed) {
            return null;
        }
    }

    static double reflectedCoordinate(double plane,double position) { return 2*plane-position; }
    /**
     * The second mirror's shadow stands in the corrupted window (offset = that window's center) and
     * sways a little with the player, never further than the window's glass allows.
     */
    static double splitShadowX(double cellCenterX,double paneCenter,double ownerX) {
        return cellCenterX + paneCenter + Math.clamp((ownerX - cellCenterX) * .2, -.5, .5);
    }
    static double attachedSurfaceCoordinate(String surface,double plane,double cellCenter) {
        return surface.equals("x") && plane<cellCenter ? plane+.01 : plane-.01;
    }
    static boolean reflectionInsideFrame(double plane,double x,double y,double centerX,double floorY) {
        double localX=x-centerX,localY=y-floorY;
        boolean split=Math.abs(plane-dev.agartha.boss.DreamTrials.mirrorPlane(1))<.01;
        boolean last=Math.abs(plane-dev.agartha.boss.DreamTrials.mirrorPlane(2))<.01;
        boolean insideX=split
            ? (localX>=-3.15 && localX<=-1.85) || (localX>=.85 && localX<=2.15)
            : last ? localX>=-2.15 && localX<=1.15 : localX>=-3.15 && localX<=2.15;
        return insideX && localY>=(last?.75:1.0) && localY<=(last?4.0:3.85);
    }

    @Override
    public boolean shouldRender(ArmorStand entity, Frustum frustum, double x, double y, double z) {
        // The immediate pose may be ahead of the marker's last synchronized position.
        Marker marker = marker(entity);
        if (marker == null) return super.shouldRender(entity, frustum, x, y, z);
        if (marker.surface().equals("z")) return true;
        // Wall and roof figures are cheap to skip when off-screen or far away.
        return entity.distanceToSqr(x, y, z) < 48 * 48 && frustum.isVisible(entity.getBoundingBox().inflate(5));
    }

    @Override
    public void extractRenderState(ArmorStand entity, ArmorStandRenderState target, float partialTick) {
        super.extractRenderState(entity, target, partialTick);
        State state = (State) target;
        state.avatar = null;
        state.stillAvatar = null;
        state.renderer = null;
        Marker marker = marker(entity);
        state.marker = marker;
        state.dreamActor = marker != null;
        state.hidden = entity.isInvisible();
        if (marker == null || state.hidden) return;
        var player = Minecraft.getInstance().player;
        boolean narrow = player.getSkin().model() == PlayerModelType.SLIM;
        state.shadow = marker.shadow();
        state.narrow = narrow;
        boolean lastPane = marker.surface().equals("z")
                && Math.abs(marker.plane()-dev.agartha.boss.DreamTrials.mirrorPlane(2))<.01;
        boolean shaderPack = dev.agartha.client.compat.IrisSkyPipelines.shaderPackInUse();
        state.renderer = state.shadow ? lastPane ? shaderPack ? (narrow ? shaderLastShadowSlim : shaderLastShadowWide)
                        : (narrow ? lastShadowSlim : lastShadowWide)
                : shaderPack ? (narrow ? shaderShadowSlim : shaderShadowWide) : (narrow ? shadowSlim : shadowWide)
                : marker.corrupt() ? (narrow ? corruptSlim : corruptWide) : (narrow ? slim : wide);
        AvatarRenderState avatar = state.renderer.createRenderState();
        state.renderer.extractRenderState(player, avatar, partialTick);
        mirrorAvatar(avatar, player, marker.surface());
        if(marker.shadow() && marker.surface().equals("z")
            && Math.abs(marker.plane()-dev.agartha.boss.DreamTrials.mirrorPlane(2))<.01
                && Minecraft.getInstance().level!=null) {
            float time=(Minecraft.getInstance().level.getGameTime()+partialTick)*.055F;
            avatar.walkAnimationSpeed=.38F;
            avatar.walkAnimationPos=time*1.7F;
            avatar.bodyRot+=18F*(float)Math.sin(time*.6F);
            avatar.yRot+=14F*(float)Math.sin(time*.9F);
            avatar.xRot+=6F*(float)Math.cos(time*.7F);
            avatar.attackTime=.5F+.5F*(float)Math.sin(time*.45F);
        }
        if(marker.motionSeed()!=0 && Minecraft.getInstance().level!=null) {
            float time=(Minecraft.getInstance().level.getGameTime()+partialTick)*.045F+marker.motionSeed()*.17F;
            avatar.bodyRot+=18F*(float)Math.sin(time*.7F);
            avatar.yRot+=32F*(float)Math.sin(time*.9F);
            avatar.xRot+=13F*(float)Math.cos(time*.6F);
        }
        avatar.nameTag = null;
        avatar.scoreText = null;
        avatar.outlineColor = 0;
        avatar.displayFireAnimation = false;
        avatar.isInvisible = false;
        avatar.isInvisibleToPlayer = false;
        avatar.isSpectator = false;
        avatar.shadowRadius = 0;
        avatar.shadowPieces.clear();
        avatar.lightCoords = figureLight(state.shadow, shaderPack, DreamClient.shaderLightDim() > 0F, state.lightCoords);
        // A reflection uses the immediate local pose. A shadow uses its authoritative physical
        // position behind the player, then is reflected into the same panel rather than drawn behind us.
        var position = state.shadow ? entity.getPosition(partialTick) : player.getPosition(partialTick);
        if(marker.surface().equals("x")) {
            double cellCenterX=Math.round(player.getX()/512.0)*512.0+.5;
            state.facesNegativeX=marker.plane()>=cellCenterX;
            state.x=attachedSurfaceCoordinate("x",marker.plane(),cellCenterX);
            state.y=entity.getY();
            state.z=entity.getZ();
        } else if(marker.surface().equals("y")) {
            state.x=entity.getX();
            state.y=attachedSurfaceCoordinate("y",marker.plane(),0);
            state.z=entity.getZ();
        } else if (marker.offsetX() == 0) {
            state.x = position.x;
            state.y = position.y;
            state.z = reflectedCoordinate(marker.plane(),position.z);
        } else {
            var ownerPosition = player.getPosition(partialTick);
            double cellCenterX = Math.round(ownerPosition.x / 512.0) * 512.0 + 0.5;
            state.x = splitShadowX(cellCenterX, marker.offsetX(), ownerPosition.x);
            state.y = position.y;
            state.z = reflectedCoordinate(marker.plane(),position.z);
        }
        if(marker.motionSeed()!=0 && Minecraft.getInstance().level!=null) {
            double time=(Minecraft.getInstance().level.getGameTime()+partialTick)*.045+marker.motionSeed()*.17;
            if(!marker.surface().equals("x")) state.x+=Math.sin(time)*.16;
            if(!marker.surface().equals("y")) state.y+=Math.sin(time*.73)*.11;
            state.z+=Math.cos(time*.61)*.2;
        }
        int slot=(int)Math.round(player.getX()/512.0);
        state.cellCenterX=slot*512.0+.5;
        state.floorY=dev.agartha.boss.DreamArena.origin(slot).getY();
        if(marker.shadow() && lastPane)
            state.x=Math.clamp(state.x,state.cellCenterX-2.0,state.cellCenterX+1.0);
        if(marker.surface().equals("z") && !reflectionInsideFrame(marker.plane(),state.x,state.y,
                slot*512.0+.5,dev.agartha.boss.DreamArena.origin(slot).getY())) {
            state.hidden=true;
            return;
        }
        avatar.x = state.x;
        avatar.y = state.y;
        avatar.z = state.z;
        state.nameTag = null;
        state.scoreText = null;
        state.shadowRadius = 0;
        state.shadowPieces.clear();
        state.avatar = avatar;
        if(marker.motionSeed()!=0 && !marker.surface().equals("z")) {
            // A frozen copy for the figures that do not mimic the player.
            AvatarRenderState still = state.renderer.createRenderState();
            state.renderer.extractRenderState(player, still, partialTick);
            mirrorAvatar(still, player, marker.surface());
            freezePose(still);
            still.nameTag = null;
            still.scoreText = null;
            still.outlineColor = 0;
            still.displayFireAnimation = false;
            still.isInvisible = false;
            still.isInvisibleToPlayer = false;
            still.isSpectator = false;
            still.shadowRadius = 0;
            still.shadowPieces.clear();
            still.lightCoords = state.lightCoords;
            still.x = avatar.x;
            still.y = avatar.y;
            still.z = avatar.z;
            state.stillAvatar = still;
        }
    }

    /** A standing pose that ignores the player's walking, swinging, looking and idle sway. */
    private static void freezePose(AvatarRenderState avatar) {
        avatar.walkAnimationPos = 0;
        avatar.walkAnimationSpeed = 0;
        avatar.ageInTicks = 0;
        avatar.attackTime = 0;
        avatar.xRot = 0;
        avatar.yRot = 0;
        avatar.bodyRot = 0;
        avatar.isCrouching = false;
        avatar.swimAmount = 0;
        avatar.isUsingItem = false;
        avatar.ticksUsingItem = 0;
        avatar.capeLean = 0;
        avatar.capeLean2 = 0;
        avatar.capeFlap = 0;
    }

    /**
     * Turns the owner's pose into its reflection without negative scales: hands, arm poses, held items and
     * limb swing swap sides, and the facing is reflected (panes) or reset to face the room (walls, roof).
     */
    private void mirrorAvatar(AvatarRenderState avatar, net.minecraft.client.player.LocalPlayer player, String surface) {
        var rightPose = avatar.rightArmPose;
        avatar.rightArmPose = avatar.leftArmPose;
        avatar.leftArmPose = rightPose;
        avatar.mainArm = avatar.mainArm.getOpposite();
        avatar.attackArm = avatar.attackArm.getOpposite();
        var rightStack = avatar.rightHandItemStack;
        var leftStack = avatar.leftHandItemStack;
        avatar.rightHandItemStack = leftStack;
        avatar.leftHandItemStack = rightStack;
        itemModels.updateForLiving(avatar.rightHandItemState, leftStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, player);
        itemModels.updateForLiving(avatar.leftHandItemState, rightStack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
        boolean sleeve = avatar.showLeftSleeve;
        avatar.showLeftSleeve = avatar.showRightSleeve;
        avatar.showRightSleeve = sleeve;
        boolean pants = avatar.showLeftPants;
        avatar.showLeftPants = avatar.showRightPants;
        avatar.showRightPants = pants;
        var parrot = avatar.parrotOnLeftShoulder;
        avatar.parrotOnLeftShoulder = avatar.parrotOnRightShoulder;
        avatar.parrotOnRightShoulder = parrot;
        avatar.capeLean2 = -avatar.capeLean2;
        avatar.walkAnimationPos += (float) Math.PI / 0.6662F;
        if (surface.equals("z")) {
            avatar.bodyRot = 180F - avatar.bodyRot;
            avatar.yRot = -avatar.yRot;
        } else {
            avatar.bodyRot = 0;
            avatar.yRot = 0;
        }
    }

    @Override
    protected void finalizeRenderState(ArmorStand entity, ArmorStandRenderState target) {
        super.finalizeRenderState(entity, target);
        if (((State) target).dreamActor) {
            target.shadowRadius = 0;
            target.shadowPieces.clear();
        }
    }

    @Override
    public void submit(ArmorStandRenderState target, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        // The smithing table draws its preview stand with a plain vanilla state.
        if (!(target instanceof State state)) {
            super.submit(target, poses, collector, camera);
            return;
        }
        if (state.dreamActor && state.hidden) return;
        if (state.avatar == null) {
            super.submit(target, poses, collector, camera);
            return;
        }
        Marker marker=state.marker;
        boolean room=marker.motionSeed()!=0 && !marker.surface().equals("z");
        int figures=room ? ROOM_FIGURES : 1;
        for(int figure=0;figure<figures;figure++) {
            poses.pushPose();
            try {
                int seed=figure==0 ? marker.motionSeed() : figureSeed(marker.motionSeed(),figure);
                if(figure>0) {
                    // Extra figures share the marker's pose but sit elsewhere on the same surface.
                    double along=(figure%2==0 ? 1 : -1)*(1.1+Math.floorMod(seed,90)/100.0);
                    if(marker.surface().equals("x")) {
                        double height=state.floorY+1.4+Math.floorMod(seed>>>7,43)/10.0;
                        poses.translate(0,height-state.y,along);
                    } else {
                        double x=state.cellCenterX-4.2+Math.floorMod(seed>>>5,85)/10.0;
                        poses.translate(x-state.x,0,along);
                    }
                }
                if(room && Minecraft.getInstance().level!=null) {
                    // Each figure wanders slowly over its surface on its own path.
                    double[] drift=roomDrift(seed,Minecraft.getInstance().level.getGameTime()+state.partialTick);
                    if(marker.surface().equals("x")) poses.translate(0,drift[0],drift[1]);
                    else poses.translate(drift[0],0,drift[1]);
                }
                switch(marker.surface()) {
                    case "x" -> poses.mulPose(Axis.YP.rotationDegrees(state.facesNegativeX ? -90 : 90));
                    case "y" -> poses.mulPose(Axis.XP.rotationDegrees(90));
                    default -> { }
                }
                if(room) poses.mulPose(Axis.ZP.rotationDegrees(Math.floorMod(seed*37,360)));
                boolean mimics=!room || roomFigureMimics(seed);
                float heightScale=figure==0 ? (float)marker.scale() : (float)dev.agartha.boss.DreamTrials.roomReflectionScale(seed>>>11);
                if(mimics && marker.motionSeed()!=0 && Minecraft.getInstance().level!=null)
                    heightScale*=1+.22F*(float)Math.sin((Minecraft.getInstance().level.getGameTime()+state.partialTick)
                            *.08F+seed);
                poses.scale(1,heightScale,marker.surface().equals("z") ? 1 : .16F);
                boolean corrupted=room && roomFigureCorrupted(seed);
                if (state.shadow || corrupted) poses.scale(1.12F, 1.18F, 1.12F);
                SkinRenderer renderer=corrupted ? (state.narrow ? roomShadowSlim : roomShadowWide) : state.renderer;
                renderer.submit(mimics || state.stillAvatar==null ? state.avatar : state.stillAvatar, poses, collector, camera);
            } finally {
                poses.popPose();
            }
        }
    }

    /** In-surface drift (across, along the corridor) in blocks; slow, seeded, bounded. */
    static double[] roomDrift(int seed,double time) {
        double phase=Math.floorMod(seed,628)/100.0, speed=.006+Math.floorMod(seed>>>9,40)/10000.0;
        double t=time*speed+phase;
        return new double[]{.7*Math.sin(t*1.3)+.25*Math.sin(t*3.1+phase),
            2.2*Math.sin(t)+.6*Math.cos(t*2.3+phase)};
    }

    /** About 40% of wall/roof figures copy the player's movement; the rest hold still. */
    static boolean roomFigureMimics(int seed) {
        return Math.floorMod(figureSeed(seed,11),5)<2;
    }

    /** About 40% of wall/roof figures are drawn as the corrupted shadow. */
    static boolean roomFigureCorrupted(int seed) {
        return Math.floorMod(figureSeed(seed,7),5)<2;
    }

    /**
     * Light for a mirror figure with a shader pack. Shadows are drawn at full light, which the pack
     * would otherwise leave unlit in the dark corridor. Before the first mirror the pack's lighting
     * is dimmed hard (see DreamClient#shaderLightDim), which made the reflection nearly invisible,
     * so there every figure is drawn at full light.
     */
    static int figureLight(boolean shadow, boolean shaderPack, boolean shaderDimmed, int lightCoords) {
        return shaderPack && (shadow || shaderDimmed) ? 0xF000F0 : lightCoords;
    }

    static int figureSeed(int motionSeed,int figure) {
        int h=motionSeed*0x9E3779B9+figure*0x85EBCA6B;
        h^=h>>>16; h*=0x7FEB352D; h^=h>>>15;
        return h;
    }

    private static final class SkinRenderer extends AvatarRenderer<AbstractClientPlayer> {
        private final int tint;
        private final boolean translucent;

        SkinRenderer(EntityRendererProvider.Context context, boolean slim, int tint, boolean translucent) {
            super(context, slim);
            this.tint = tint;
            this.translucent = translucent;
        }

        @Override
        protected boolean shouldRenderLayers(AvatarRenderState state) {
            return !translucent;
        }

        @Override
        protected RenderType getRenderType(AvatarRenderState state, boolean visible, boolean translucent, boolean glowing) {
            // Reflection reverses triangle winding; culling would hide the outside of the skin.
            return this.translucent ? RenderTypes.entityTranslucent(getTextureLocation(state)) : RenderTypes.entityCutout(getTextureLocation(state));
        }

        @Override
        protected int getModelTint(AvatarRenderState state) { return tint; }
    }
}
