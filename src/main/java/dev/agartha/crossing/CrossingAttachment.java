package dev.agartha.crossing;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

public final class CrossingAttachment implements ValueIOSerializable {
    private String returnDimension = "";
    private double returnX;
    private double returnY;
    private double returnZ;
    private float returnYaw;
    private float returnPitch;
    private boolean hasReturnPoint;
    private boolean returnToMawPlatform;
    private boolean hasCrossed;
    private boolean pendingCrossDimensionTransfer;
    private boolean pendingTransferReturning;
    private String pendingTargetDimension = "";
    private double pendingDestinationX;
    private double pendingDestinationY;
    private double pendingDestinationZ;
    private float pendingDestinationYaw;
    private float pendingDestinationPitch;
    private int transitionTicks;
    private int transitionDurationTicks;
    private boolean mawCrossingActive;
    private boolean mawDescentActive;
    private int postTransferAnimationTicks;
    private double mawInitialFallSpeed;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private float anchorYaw;
    private float anchorPitch;
    private boolean originalNoGravity;
    private int session;

    /**
     * Begins a new crossing session and returns its id. The id is monotonic per player so the
     * client can ignore stale packets from a previous, superseded crossing.
     */
    public int beginSession() {
        session = session + 1;
        return session;
    }

    public int currentSession() {
        return session;
    }

    @Override
    public void serialize(ValueOutput output) {
        output.putString("return_dimension", returnDimension);
        output.putDouble("return_x", returnX);
        output.putDouble("return_y", returnY);
        output.putDouble("return_z", returnZ);
        output.putFloat("return_yaw", returnYaw);
        output.putFloat("return_pitch", returnPitch);
        output.putBoolean("has_return_point", hasReturnPoint);
        output.putBoolean("return_to_maw_platform", returnToMawPlatform);
        output.putBoolean("has_crossed", hasCrossed);
        output.putBoolean("pending_cross_dimension_transfer", pendingCrossDimensionTransfer);
        output.putBoolean("pending_transfer_returning", pendingTransferReturning);
        output.putString("pending_target_dimension", pendingTargetDimension);
        output.putDouble("pending_destination_x", pendingDestinationX);
        output.putDouble("pending_destination_y", pendingDestinationY);
        output.putDouble("pending_destination_z", pendingDestinationZ);
        output.putFloat("pending_destination_yaw", pendingDestinationYaw);
        output.putFloat("pending_destination_pitch", pendingDestinationPitch);
        output.putInt("transition_ticks", transitionTicks);
        output.putInt("transition_duration_ticks", transitionDurationTicks);
        output.putBoolean("maw_crossing_active", mawCrossingActive);
        output.putBoolean("maw_descent_active", mawDescentActive);
        output.putInt("post_transfer_animation_ticks", postTransferAnimationTicks);
        output.putDouble("maw_initial_fall_speed", mawInitialFallSpeed);
        output.putDouble("anchor_x", anchorX);
        output.putDouble("anchor_y", anchorY);
        output.putDouble("anchor_z", anchorZ);
        output.putFloat("anchor_yaw", anchorYaw);
        output.putFloat("anchor_pitch", anchorPitch);
        output.putBoolean("original_no_gravity", originalNoGravity);
        output.putInt("session", session);
    }

    @Override
    public void deserialize(ValueInput input) {
        returnDimension = input.getStringOr("return_dimension", "");
        returnX = input.getDoubleOr("return_x", 0.0);
        returnY = input.getDoubleOr("return_y", 0.0);
        returnZ = input.getDoubleOr("return_z", 0.0);
        returnYaw = input.getFloatOr("return_yaw", 0.0F);
        returnPitch = input.getFloatOr("return_pitch", 0.0F);
        hasReturnPoint = input.getBooleanOr("has_return_point", false);
        returnToMawPlatform = input.getBooleanOr("return_to_maw_platform", false);
        hasCrossed = input.getBooleanOr("has_crossed", false);
        pendingCrossDimensionTransfer = input.getBooleanOr("pending_cross_dimension_transfer", false);
        pendingTransferReturning = input.getBooleanOr("pending_transfer_returning", false);
        pendingTargetDimension = input.getStringOr("pending_target_dimension", "");
        pendingDestinationX = input.getDoubleOr("pending_destination_x", 0.0);
        pendingDestinationY = input.getDoubleOr("pending_destination_y", 0.0);
        pendingDestinationZ = input.getDoubleOr("pending_destination_z", 0.0);
        pendingDestinationYaw = input.getFloatOr("pending_destination_yaw", 0.0F);
        pendingDestinationPitch = input.getFloatOr("pending_destination_pitch", 0.0F);
        transitionTicks = Math.max(0, input.getIntOr("transition_ticks", 0));
        transitionDurationTicks = Math.max(0, input.getIntOr("transition_duration_ticks", transitionTicks));
        mawCrossingActive = input.getBooleanOr(
                "maw_crossing_active",
                input.getBooleanOr("maw_movement_locked", false)
        );
        mawDescentActive = input.getBooleanOr("maw_descent_active", false);
        postTransferAnimationTicks = Math.max(0, input.getIntOr(
                "post_transfer_animation_ticks",
                input.getIntOr("post_transfer_lock_ticks", 0)
        ));
        mawInitialFallSpeed = Math.max(0.0, input.getDoubleOr("maw_initial_fall_speed", 0.0));
        anchorX = input.getDoubleOr("anchor_x", 0.0);
        anchorY = input.getDoubleOr("anchor_y", 0.0);
        anchorZ = input.getDoubleOr("anchor_z", 0.0);
        anchorYaw = input.getFloatOr("anchor_yaw", 0.0F);
        anchorPitch = input.getFloatOr("anchor_pitch", 0.0F);
        originalNoGravity = input.getBooleanOr("original_no_gravity", false);
        session = Math.max(0, input.getIntOr("session", 0));
    }

    public void setReturnPoint(
            String dimension,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            boolean returnToMawPlatform
    ) {
        returnDimension = dimension;
        returnX = x;
        returnY = y;
        returnZ = z;
        returnYaw = yaw;
        returnPitch = pitch;
        hasReturnPoint = true;
        this.returnToMawPlatform = returnToMawPlatform;
    }

    public String returnDimension() {
        return returnDimension;
    }

    public double returnX() {
        return returnX;
    }

    public double returnY() {
        return returnY;
    }

    public double returnZ() {
        return returnZ;
    }

    public float returnYaw() {
        return returnYaw;
    }

    public float returnPitch() {
        return returnPitch;
    }

    public boolean hasReturnPoint() {
        return hasReturnPoint;
    }

    public boolean returnToMawPlatform() {
        return returnToMawPlatform;
    }

    public boolean hasCrossed() {
        return hasCrossed;
    }

    public boolean pendingCrossDimensionTransfer() {
        return pendingCrossDimensionTransfer;
    }

    public void setPendingTransfer(
            String targetDimension,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            boolean returning
    ) {
        pendingCrossDimensionTransfer = true;
        pendingTargetDimension = targetDimension;
        pendingDestinationX = x;
        pendingDestinationY = y;
        pendingDestinationZ = z;
        pendingDestinationYaw = yaw;
        pendingDestinationPitch = pitch;
        pendingTransferReturning = returning;
    }

    public String pendingTargetDimension() {
        return pendingTargetDimension;
    }

    public double pendingDestinationX() {
        return pendingDestinationX;
    }

    public double pendingDestinationY() {
        return pendingDestinationY;
    }

    public double pendingDestinationZ() {
        return pendingDestinationZ;
    }

    public float pendingDestinationYaw() {
        return pendingDestinationYaw;
    }

    public float pendingDestinationPitch() {
        return pendingDestinationPitch;
    }

    public boolean pendingTransferReturning() {
        return pendingTransferReturning;
    }

    public void clearPendingTransfer() {
        pendingCrossDimensionTransfer = false;
        pendingTargetDimension = "";
        pendingTransferReturning = false;
    }

    public void setHasCrossed(boolean hasCrossed) {
        this.hasCrossed = hasCrossed;
    }

    public int transitionTicks() {
        return transitionTicks;
    }

    public int transitionDurationTicks() {
        return transitionDurationTicks;
    }

    public boolean mawCrossingActive() {
        return mawCrossingActive;
    }

    public boolean mawDescentActive() {
        return mawDescentActive;
    }

    public void setMawDescentActive(boolean active) {
        mawDescentActive = active;
    }

    public int postTransferAnimationTicks() {
        return postTransferAnimationTicks;
    }

    public double mawInitialFallSpeed() {
        return mawInitialFallSpeed;
    }

    public void setMawCrossing(int postTransferAnimationTicks, double initialFallSpeed) {
        mawCrossingActive = true;
        this.postTransferAnimationTicks = Math.max(0, postTransferAnimationTicks);
        mawInitialFallSpeed = Math.max(0.0, initialFallSpeed);
    }

    public void clearMawCrossing() {
        mawCrossingActive = false;
        mawDescentActive = false;
        postTransferAnimationTicks = 0;
        mawInitialFallSpeed = 0.0;
    }

    public boolean originalNoGravity() {
        return originalNoGravity;
    }

    public void setTransition(
            int ticks,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            boolean originalNoGravity
    ) {
        transitionTicks = Math.max(0, ticks);
        transitionDurationTicks = transitionTicks;
        anchorX = x;
        anchorY = y;
        anchorZ = z;
        anchorYaw = yaw;
        anchorPitch = pitch;
        this.originalNoGravity = originalNoGravity;
    }

    public void tickTransition() {
        if (transitionTicks > 0) {
            transitionTicks--;
        }
    }

    public double anchorX() {
        return anchorX;
    }

    public double anchorY() {
        return anchorY;
    }

    public double anchorZ() {
        return anchorZ;
    }

    public float anchorYaw() {
        return anchorYaw;
    }

    public float anchorPitch() {
        return anchorPitch;
    }

    public void clearTransition() {
        transitionTicks = 0;
        transitionDurationTicks = 0;
        clearMawCrossing();
        clearPendingTransfer();
    }
}
