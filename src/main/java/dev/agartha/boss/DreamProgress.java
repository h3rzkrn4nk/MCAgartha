package dev.agartha.boss;

import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import dev.agartha.compat.ValueIOSerializable;

/** Saved with the player's Vril attachment in the same player-data transaction. */
public final class DreamProgress implements ValueIOSerializable {
    public boolean route, victory, coreClaimed;
    public int completed;
    public String faction = "";
    public long lastSleep = Long.MIN_VALUE;
    // A durable return record also identifies sessions orphaned by a restart/disconnect.
    public String session = "", originDimension = "", outcome = "";
    public String arenaStage = "";
    public double x, y, z;
    public float yaw, pitch, health;
    public int food, air;
    public float saturation;
    public boolean flying, mayfly, noGravity;
    public int slot = -1;
    /** Only tickets acquired by this encounter, never pre-existing operator-forced chunks. */
    public java.util.List<Long> forcedChunks = new java.util.ArrayList<>();
    /** Tossed stacks are held out of the arena and returned on waking; includes all components. */
    public java.util.List<net.minecraft.world.item.ItemStack> pendingDrops = new java.util.ArrayList<>();
    public java.util.List<net.minecraft.world.effect.MobEffectInstance> suspendedEffects = new java.util.ArrayList<>();
    /** A lesson dream's loan ({@link DreamLessons}): glyphs lent for the dream, and the spells put aside. */
    public java.util.List<net.minecraft.resources.ResourceLocation> lessonGranted = new java.util.ArrayList<>();
    public boolean lessonSaved;
    /** Each focus kind's prepared spell (by kind name), put aside for the lesson. */
    public java.util.Map<String, java.util.List<net.minecraft.resources.ResourceLocation>> lessonPrepared = new java.util.HashMap<>();
    /** Each focus kind's saved spells (by kind name), put aside for the lesson. */
    public java.util.Map<String, java.util.List<java.util.List<net.minecraft.resources.ResourceLocation>>> lessonSlots = new java.util.HashMap<>();

    public String next() {
        for (int i = 0; i < 4; i++) if ((completed & (1 << i)) == 0)
            return new String[]{"air", "mirror", "fire", "water"}[i];
        return "guardian";
    }
    public boolean active() { return !session.isEmpty(); }
    public boolean guardianTierUnlocked() { return victory; }
    public boolean factionTierUnlocked(String path) { return victory && !faction.isEmpty() && faction.equals(path); }

    @Override public void serialize(ValueOutput o) {
        o.putInt("version", 1); o.putBoolean("route", route); o.putBoolean("victory", victory);
        o.putBoolean("core_claimed", coreClaimed); o.putInt("completed", completed); o.putString("faction", faction);
        o.putLong("last_sleep", lastSleep); o.putString("session", session); o.putString("origin", originDimension);
        o.putString("outcome", outcome); o.putDouble("x", x); o.putDouble("y", y); o.putDouble("z", z);
        o.putString("arena_stage", arenaStage);
        o.putFloat("yaw", yaw); o.putFloat("pitch", pitch); o.putFloat("health", health);
        o.putInt("food", food); o.putFloat("saturation", saturation); o.putInt("air", air);
        o.putBoolean("flying", flying); o.putBoolean("mayfly", mayfly); o.putBoolean("no_gravity", noGravity);
        o.putInt("slot", slot);
        o.store("forced_chunks", com.mojang.serialization.Codec.LONG.listOf(), forcedChunks);
        o.store("pending_drops", net.minecraft.world.item.ItemStack.CODEC.listOf(), pendingDrops);
        o.store("suspended_effects", net.minecraft.world.effect.MobEffectInstance.CODEC.listOf(), suspendedEffects);
        o.store("lesson_granted", net.minecraft.resources.ResourceLocation.CODEC.listOf(), lessonGranted);
        o.putBoolean("lesson_saved", lessonSaved);
        o.store("lesson_prepared", com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                net.minecraft.resources.ResourceLocation.CODEC.listOf()), lessonPrepared);
        o.store("lesson_focus_slots", com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                net.minecraft.resources.ResourceLocation.CODEC.listOf().listOf()), lessonSlots);
    }
    @Override public void deserialize(ValueInput i) {
        route=i.getBooleanOr("route", false); victory=i.getBooleanOr("victory", false);
        coreClaimed=i.getBooleanOr("core_claimed", false); completed=i.getIntOr("completed", 0)&15;
        faction=i.getStringOr("faction", ""); lastSleep=i.getLongOr("last_sleep", Long.MIN_VALUE);
        session=i.getStringOr("session", ""); originDimension=i.getStringOr("origin", "");
        outcome=i.getStringOr("outcome", ""); x=i.getDoubleOr("x",0); y=i.getDoubleOr("y",80); z=i.getDoubleOr("z",0);
        arenaStage=i.getStringOr("arena_stage", "");
        yaw=i.getFloatOr("yaw",0); pitch=i.getFloatOr("pitch",0); health=i.getFloatOr("health",20);
        food=i.getIntOr("food",20); saturation=i.getFloatOr("saturation",5); air=i.getIntOr("air",300);
        flying=i.getBooleanOr("flying",false); mayfly=i.getBooleanOr("mayfly",false);
        noGravity=i.getBooleanOr("no_gravity",false); slot=i.getIntOr("slot",-1);
        forcedChunks=new java.util.ArrayList<>(i.read("forced_chunks",
                com.mojang.serialization.Codec.LONG.listOf()).orElse(java.util.List.of()));
        pendingDrops=new java.util.ArrayList<>(i.read("pending_drops",
                net.minecraft.world.item.ItemStack.CODEC.listOf()).orElse(java.util.List.of()));
        suspendedEffects=new java.util.ArrayList<>(i.read("suspended_effects",
                net.minecraft.world.effect.MobEffectInstance.CODEC.listOf()).orElse(java.util.List.of()));
        lessonGranted=new java.util.ArrayList<>(i.read("lesson_granted",
                net.minecraft.resources.ResourceLocation.CODEC.listOf()).orElse(java.util.List.of()));
        lessonSaved=i.getBooleanOr("lesson_saved", false);
        lessonPrepared=new java.util.HashMap<>(i.read("lesson_prepared", com.mojang.serialization.Codec.unboundedMap(
                com.mojang.serialization.Codec.STRING, net.minecraft.resources.ResourceLocation.CODEC.listOf()))
                .orElse(java.util.Map.of()));
        // Older saves stored the put-aside prepared spell as a plain list (the staff's).
        if (lessonPrepared.isEmpty() && lessonSaved) {
            i.read("lesson_prepared", net.minecraft.resources.ResourceLocation.CODEC.listOf())
                .ifPresent(list -> lessonPrepared.put(dev.agartha.item.VrilFocusItem.Kind.STAFF.name(),
                    new java.util.ArrayList<>(list)));
        }
        lessonSlots=new java.util.HashMap<>(i.read("lesson_focus_slots", com.mojang.serialization.Codec.unboundedMap(
                com.mojang.serialization.Codec.STRING, net.minecraft.resources.ResourceLocation.CODEC.listOf().listOf()))
                .orElse(java.util.Map.of()));
    }
}
