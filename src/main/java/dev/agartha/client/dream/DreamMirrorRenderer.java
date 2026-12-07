package dev.agartha.client.dream;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The server owns harmless marker stands; only their owner sees this cosmetic player body.
 * Hidden custom names are synchronized entity data, unlike scoreboard tags. No new packets.
 *
 * <p>1.21.1 port: 26.1 copied the player's extracted render state and mirrored it. Here the
 * local player is drawn through {@link SkinRenderer}, whose model mirrors the animated pose
 * (left and right parts swap, reflected) and whose item layer swaps the hands, so no negative
 * scale is needed; {@link Adjust} carries the per-figure pose changes.
 */
final class DreamMirrorRenderer extends ArmorStandRenderer {
    private static final String REFLECTION = dev.agartha.boss.DreamTrials.MIRROR_REFLECTION_PREFIX;
    private static final String SHADOW = dev.agartha.boss.DreamTrials.MIRROR_SHADOW_PREFIX;
    private final SkinRenderer wide, slim, corruptWide, corruptSlim, shadowWide, shadowSlim,
            lastShadowWide, lastShadowSlim, roomShadowWide, roomShadowSlim, shaderShadowWide, shaderShadowSlim,
            shaderLastShadowWide, shaderLastShadowSlim;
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

    /** Per-figure pose changes, applied by {@link SkinRenderer} while it draws one figure. */
    private static final class Adjust {
        /** "z": a pane reflects the facing; "x"/"y": walls and roof face the room. */
        String surface = "z";
        boolean frozen;
        float bodyRotDelta, headYawDelta, headPitchDelta;
        /** NaN: the player's own walk cycle and swing. */
        float walkPos = Float.NaN, walkSpeed = Float.NaN, attackTime = Float.NaN;
    }

    @Override
    public void render(ArmorStand entity, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        Marker marker = marker(entity);
        if (marker == null) {
            super.render(entity, yaw, partialTick, poses, buffers, light);
            return;
        }
        if (entity.isInvisible()) return;
        var player = Minecraft.getInstance().player;
        var level = Minecraft.getInstance().level;
        boolean narrow = player.getSkin().model() == PlayerSkin.Model.SLIM;
        boolean shadow = marker.shadow();
        boolean lastPane = marker.surface().equals("z")
                && Math.abs(marker.plane()-dev.agartha.boss.DreamTrials.mirrorPlane(2))<.01;
        boolean shaderPack = dev.agartha.client.compat.IrisSkyPipelines.shaderPackInUse();
        SkinRenderer renderer = shadow ? lastPane ? shaderPack ? (narrow ? shaderLastShadowSlim : shaderLastShadowWide)
                        : (narrow ? lastShadowSlim : lastShadowWide)
                : shaderPack ? (narrow ? shaderShadowSlim : shaderShadowWide) : (narrow ? shadowSlim : shadowWide)
                : marker.corrupt() ? (narrow ? corruptSlim : corruptWide) : (narrow ? slim : wide);

        Adjust adjust = new Adjust();
        adjust.surface = marker.surface();
        if(shadow && lastPane && level!=null) {
            float time=(level.getGameTime()+partialTick)*.055F;
            adjust.walkSpeed=.38F;
            adjust.walkPos=time*1.7F;
            adjust.bodyRotDelta+=18F*(float)Math.sin(time*.6F);
            adjust.headYawDelta+=14F*(float)Math.sin(time*.9F);
            adjust.headPitchDelta+=6F*(float)Math.cos(time*.7F);
            adjust.attackTime=.5F+.5F*(float)Math.sin(time*.45F);
        }
        if(marker.motionSeed()!=0 && level!=null) {
            float time=(level.getGameTime()+partialTick)*.045F+marker.motionSeed()*.17F;
            adjust.bodyRotDelta+=18F*(float)Math.sin(time*.7F);
            adjust.headYawDelta+=32F*(float)Math.sin(time*.9F);
            adjust.headPitchDelta+=13F*(float)Math.cos(time*.6F);
        }
        int figureLight = figureLight(shadow, shaderPack, DreamClient.shaderLightDim() > 0F, light);

        // A reflection uses the immediate local pose. A shadow uses its authoritative physical
        // position behind the player, then is reflected into the same panel rather than drawn behind us.
        Vec3 position = shadow ? entity.getPosition(partialTick) : player.getPosition(partialTick);
        double x, y, z;
        boolean facesNegativeX = false;
        if(marker.surface().equals("x")) {
            double cellCenterX=Math.round(player.getX()/512.0)*512.0+.5;
            facesNegativeX=marker.plane()>=cellCenterX;
            x=attachedSurfaceCoordinate("x",marker.plane(),cellCenterX);
            y=entity.getY();
            z=entity.getZ();
        } else if(marker.surface().equals("y")) {
            x=entity.getX();
            y=attachedSurfaceCoordinate("y",marker.plane(),0);
            z=entity.getZ();
        } else if (marker.offsetX() == 0) {
            x = position.x;
            y = position.y;
            z = reflectedCoordinate(marker.plane(),position.z);
        } else {
            Vec3 ownerPosition = player.getPosition(partialTick);
            double cellCenterX = Math.round(ownerPosition.x / 512.0) * 512.0 + 0.5;
            x = splitShadowX(cellCenterX, marker.offsetX(), ownerPosition.x);
            y = position.y;
            z = reflectedCoordinate(marker.plane(),position.z);
        }
        if(marker.motionSeed()!=0 && level!=null) {
            double time=(level.getGameTime()+partialTick)*.045+marker.motionSeed()*.17;
            if(!marker.surface().equals("x")) x+=Math.sin(time)*.16;
            if(!marker.surface().equals("y")) y+=Math.sin(time*.73)*.11;
            z+=Math.cos(time*.61)*.2;
        }
        int slot=(int)Math.round(player.getX()/512.0);
        double cellCenterX=slot*512.0+.5;
        double floorY=dev.agartha.boss.DreamArena.origin(slot).getY();
        if(shadow && lastPane) x=Math.clamp(x,cellCenterX-2.0,cellCenterX+1.0);
        if(marker.surface().equals("z") && !reflectionInsideFrame(marker.plane(),x,y,cellCenterX,floorY)) return;

        // The pose stack stands at the marker's interpolated position.
        Vec3 stand = entity.getPosition(partialTick);
        boolean room=marker.motionSeed()!=0 && !marker.surface().equals("z");
        int figures=room ? ROOM_FIGURES : 1;
        for(int figure=0;figure<figures;figure++) {
            poses.pushPose();
            try {
                poses.translate(x-stand.x, y-stand.y, z-stand.z);
                int seed=figure==0 ? marker.motionSeed() : figureSeed(marker.motionSeed(),figure);
                if(figure>0) {
                    // Extra figures share the marker's pose but sit elsewhere on the same surface.
                    double along=(figure%2==0 ? 1 : -1)*(1.1+Math.floorMod(seed,90)/100.0);
                    if(marker.surface().equals("x")) {
                        double height=floorY+1.4+Math.floorMod(seed>>>7,43)/10.0;
                        poses.translate(0,height-y,along);
                    } else {
                        double fx=cellCenterX-4.2+Math.floorMod(seed>>>5,85)/10.0;
                        poses.translate(fx-x,0,along);
                    }
                }
                if(room && level!=null) {
                    // Each figure wanders slowly over its surface on its own path.
                    double[] drift=roomDrift(seed,level.getGameTime()+partialTick);
                    if(marker.surface().equals("x")) poses.translate(0,drift[0],drift[1]);
                    else poses.translate(drift[0],0,drift[1]);
                }
                switch(marker.surface()) {
                    case "x" -> poses.mulPose(Axis.YP.rotationDegrees(facesNegativeX ? -90 : 90));
                    case "y" -> poses.mulPose(Axis.XP.rotationDegrees(90));
                    default -> { }
                }
                if(room) poses.mulPose(Axis.ZP.rotationDegrees(Math.floorMod(seed*37,360)));
                boolean mimics=!room || roomFigureMimics(seed);
                float heightScale=figure==0 ? (float)marker.scale() : (float)dev.agartha.boss.DreamTrials.roomReflectionScale(seed>>>11);
                if(mimics && marker.motionSeed()!=0 && level!=null)
                    heightScale*=1+.22F*(float)Math.sin((level.getGameTime()+partialTick)*.08F+seed);
                poses.scale(1,heightScale,marker.surface().equals("z") ? 1 : .16F);
                boolean corrupted=room && roomFigureCorrupted(seed);
                if (shadow || corrupted) poses.scale(1.12F, 1.18F, 1.12F);
                SkinRenderer figureRenderer=corrupted ? (narrow ? roomShadowSlim : roomShadowWide) : renderer;
                // Figures that do not mimic the player hold a still, standing pose.
                adjust.frozen = room && !mimics;
                figureRenderer.draw(player, adjust, partialTick, poses, buffers, figureLight);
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

    /** Draws the local player as a mirror figure: tinted, optionally translucent and without layers. */
    private static final class SkinRenderer extends PlayerRenderer {
        private final int tint;
        private final boolean translucent;
        private Adjust adjust;

        SkinRenderer(EntityRendererProvider.Context context, boolean slim, int tint, boolean translucent) {
            super(context, slim);
            this.tint = tint;
            this.translucent = translucent;
            this.model = new MirrorModel(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim, this);
            if (translucent) layers.clear();
            else {
                layers.removeIf(layer -> layer instanceof PlayerItemInHandLayer<?, ?>);
                addLayer(new SwappedItemLayer(this, context));
            }
        }

        void draw(AbstractClientPlayer player, Adjust adjust, float partialTick, PoseStack poses, MultiBufferSource buffers,
                  int light) {
            this.adjust = adjust;
            try {
                if (!adjust.frozen) {
                    Vec3 offset = getRenderOffset(player, partialTick);
                    poses.translate(offset.x, offset.y, offset.z);
                }
                render(player, 0F, partialTick, poses, buffers, light);
            } finally {
                this.adjust = null;
            }
        }

        @Override
        protected boolean shouldShowName(AbstractClientPlayer entity) { return false; }

        @Override
        protected boolean isBodyVisible(AbstractClientPlayer entity) { return true; }

        @Override
        protected float getAttackAnim(AbstractClientPlayer entity, float partialTick) {
            if (adjust != null && adjust.frozen) return 0F;
            if (adjust != null && !Float.isNaN(adjust.attackTime)) return adjust.attackTime;
            return super.getAttackAnim(entity, partialTick);
        }

        /** Panes reflect the facing; walls and roof face the room. */
        @Override
        protected void setupRotations(AbstractClientPlayer entity, PoseStack poses, float bob, float bodyRot, float partialTick,
                                      float scale) {
            float rot = bodyRot;
            if (adjust != null) {
                rot = adjust.surface.equals("z") ? 180F - bodyRot + adjust.bodyRotDelta : adjust.bodyRotDelta;
                if (adjust.frozen) rot = 0F;
            }
            super.setupRotations(entity, poses, bob, rot, partialTick, scale);
        }

        @Override
        public RenderType getRenderType(AbstractClientPlayer entity, boolean visible, boolean translucentBody, boolean glowing) {
            var texture = getTextureLocation(entity);
            return translucent ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
        }
    }

    /** The player model, mirrored after it is animated: left and right parts trade places. */
    private static final class MirrorModel extends PlayerModel<AbstractClientPlayer> {
        private final SkinRenderer owner;

        MirrorModel(ModelPart root, boolean slim, SkinRenderer owner) {
            super(root, slim);
            this.owner = owner;
        }

        @Override
        public void prepareMobModel(AbstractClientPlayer entity, float limbSwing, float limbSwingAmount, float partialTick) {
            super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
            if (owner.adjust != null && owner.adjust.frozen) swimAmount = 0F;
        }

        @Override
        public void setupAnim(AbstractClientPlayer entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            Adjust adjust = owner.adjust;
            if (adjust != null) {
                if (adjust.frozen) {
                    // A standing pose that ignores walking, swinging, looking, idle sway and items.
                    limbSwing = limbSwingAmount = ageInTicks = netHeadYaw = headPitch = 0F;
                    crouching = false;
                    leftArmPose = rightArmPose = HumanoidModel.ArmPose.EMPTY;
                } else {
                    if (!Float.isNaN(adjust.walkPos)) limbSwing = adjust.walkPos;
                    if (!Float.isNaN(adjust.walkSpeed)) limbSwingAmount = adjust.walkSpeed;
                    netHeadYaw = (adjust.surface.equals("z") ? netHeadYaw : 0F) + adjust.headYawDelta;
                    headPitch += adjust.headPitchDelta;
                }
            }
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            mirror();
        }

        /** Reflection across the body's own left-right plane: sides swap, x and the y/z turns flip. */
        private void mirror() {
            swap(leftArm, rightArm);
            swap(leftLeg, rightLeg);
            reflect(head);
            reflect(body);
            boolean sleeve = leftSleeve.visible;
            leftSleeve.visible = rightSleeve.visible;
            rightSleeve.visible = sleeve;
            boolean pants = leftPants.visible;
            leftPants.visible = rightPants.visible;
            rightPants.visible = pants;
            hat.copyFrom(head);
            jacket.copyFrom(body);
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
            leftPants.copyFrom(leftLeg);
            rightPants.copyFrom(rightLeg);
        }

        private static void swap(ModelPart left, ModelPart right) {
            var l = left.storePose();
            var r = right.storePose();
            left.loadPose(r);
            right.loadPose(l);
            reflect(left);
            reflect(right);
        }

        private static void reflect(ModelPart part) {
            part.x = -part.x;
            part.yRot = -part.yRot;
            part.zRot = -part.zRot;
        }

        @Override
        public void renderToBuffer(PoseStack poses, VertexConsumer consumer, int light, int overlay, int color) {
            super.renderToBuffer(poses, consumer, light, overlay, FastColor.ARGB32.multiply(color, owner.tint));
        }
    }

    /** Held items follow the mirrored arms: the right arm holds what the left hand holds. */
    private static final class SwappedItemLayer extends PlayerItemInHandLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private final SkinRenderer owner;

        SwappedItemLayer(SkinRenderer renderer, EntityRendererProvider.Context context) {
            super(renderer, context.getItemInHandRenderer());
            this.owner = renderer;
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer entity, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (owner.adjust != null && owner.adjust.frozen) return;
            boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
            ItemStack left = rightMain ? entity.getOffhandItem() : entity.getMainHandItem();
            ItemStack right = rightMain ? entity.getMainHandItem() : entity.getOffhandItem();
            if (left.isEmpty() && right.isEmpty()) return;
            renderArmWithItem(entity, left, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, HumanoidArm.RIGHT, poses, buffers, light);
            renderArmWithItem(entity, right, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, HumanoidArm.LEFT, poses, buffers, light);
        }
    }
}
