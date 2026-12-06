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
    private final SkinRenderer wide, slim, corruptWide, corruptSlim, shadowWide, shadowSlim;
    private final ItemModelResolver itemModels;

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
        shadowWide = new SkinRenderer(context, false, 0x505D326F, true);
        shadowSlim = new SkinRenderer(context, true, 0x505D326F, true);
    }

    private static final class State extends ArmorStandRenderState {
        AvatarRenderState avatar;
        SkinRenderer renderer;
        boolean shadow;
        boolean dreamActor;
        boolean facesNegativeX;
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
            if(!Double.isFinite(scale) || scale<.5 || scale>2.3) return null;
            return new Marker(shadow,plane,offset,parts[2].equals("1"),surface,scale,motionSeed);
        } catch (NumberFormatException malformed) {
            return null;
        }
    }

    static double reflectedCoordinate(double plane,double position) { return 2*plane-position; }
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
        return entity.distanceToSqr(x, y, z) < 48 * 48 && frustum.isVisible(entity.getBoundingBox().inflate(2.5));
    }

    @Override
    public void extractRenderState(ArmorStand entity, ArmorStandRenderState target, float partialTick) {
        super.extractRenderState(entity, target, partialTick);
        State state = (State) target;
        state.avatar = null;
        state.renderer = null;
        Marker marker = marker(entity);
        state.marker = marker;
        state.dreamActor = marker != null;
        state.hidden = entity.isInvisible();
        if (marker == null || state.hidden) return;
        var player = Minecraft.getInstance().player;
        boolean narrow = player.getSkin().model() == PlayerModelType.SLIM;
        state.shadow = marker.shadow();
        state.renderer = state.shadow ? (narrow ? shadowSlim : shadowWide)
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
        avatar.lightCoords = state.lightCoords;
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
            // The side shadow stays inside its selected half of the single mirror.
            state.x = cellCenterX + marker.offsetX() + Math.clamp(ownerPosition.x - cellCenterX, -0.8, 0.8);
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
        State state = (State) target;
        if (state.dreamActor && state.hidden) return;
        if (state.avatar == null) {
            super.submit(target, poses, collector, camera);
            return;
        }
        poses.pushPose();
        try {
            Marker marker=state.marker;
            switch(marker.surface()) {
                case "x" -> poses.mulPose(Axis.YP.rotationDegrees(state.facesNegativeX ? -90 : 90));
                case "y" -> poses.mulPose(Axis.XP.rotationDegrees(90));
                default -> { }
            }
            if(marker.motionSeed()!=0 && !marker.surface().equals("z"))
                poses.mulPose(Axis.ZP.rotationDegrees(Math.floorMod(marker.motionSeed()*37,360)));
            float heightScale=(float)marker.scale();
            if(marker.motionSeed()!=0 && Minecraft.getInstance().level!=null)
                heightScale*=1+.22F*(float)Math.sin((Minecraft.getInstance().level.getGameTime()+state.partialTick)
                        *.08F+marker.motionSeed());
            poses.scale(1,heightScale,marker.surface().equals("z") ? 1 : .16F);
            if (state.shadow) poses.scale(1.12F, 1.18F, 1.12F);
            state.renderer.submit(state.avatar, poses, collector, camera);
        } finally {
            poses.popPose();
        }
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
