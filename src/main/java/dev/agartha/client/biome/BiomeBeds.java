package dev.agartha.client.biome;

import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Most of Agartha is never silent: wind in the grass, leaves, surf, crickets at night. A biome's own loop would start within two
 * seconds at its border and play in the caves below, so these run here: they grow over the last blocks before the biome, take
 * eight seconds for every change, and fade under cover and under water like the rest of the ambience. A biome's bed goes by the
 * name of its occasional sounds, without "additions". Biomes with one of the Nether's loops have none.
 */
public final class BiomeBeds {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String SUFFIX = ".additions";
    private static final int REACH = 20;
    private static final float STEP = 1 / 160F, SILENT = 0.02F;
    /** Each runs from its file, of which the game plays only eight at once, music included. */
    private static final int MOST = 4;

    private static final Map<String, Bed> PLAYING = new HashMap<>();
    private static Map<String, Float> wanted = Map.of();

    private BiomeBeds() {}

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            PLAYING.clear();
            wanted = Map.of();
            return;
        }
        if (mc.isPaused()) return;
        if (mc.level.getGameTime() % 10 == 0) wanted = loudest(around(mc), MOST);
        PLAYING.values().removeIf(bed -> bed.isStopped() || bed.started && !mc.getSoundManager().isActive(bed));
        PLAYING.forEach((name, bed) -> bed.target = wanted.getOrDefault(name, 0F));
        if (mc.level.getGameTime() % 10 != 0) return;
        wanted.forEach((name, loudness) -> {
            if (PLAYING.size() >= MOST || PLAYING.containsKey(name)) return;
            Bed bed = new Bed(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name)));
            bed.target = loudness;
            // One that finds no free channel, or the sound engine still loading, gets another chance.
            if (mc.getSoundManager().play(bed) == SoundEngine.PlayResult.NOT_STARTED) return;
            PLAYING.put(name, bed);
            LOGGER.debug("{} at {}", name, loudness);
        });
    }

    /** The beds of the land around, each as loud as its share of it. */
    private static Map<String, Float> around(Minecraft mc) {
        BlockPos at = mc.player.blockPosition();
        int sky = mc.level.getBrightness(LightLayer.SKY, BlockPos.containing(mc.player.getEyePosition()));
        float night = BiomeAmbience.night(mc.level.getOverworldClockTime());
        Map<String, Float> beds = new HashMap<>();
        for (int x = -REACH; x <= REACH; x += REACH) for (int z = -REACH; z <= REACH; z += REACH)
            for (String name : beds(mc.level.getBiome(at.offset(x, 0, z)).value()))
                beds.merge(name, BiomeAmbience.loudness(name + ".", sky, mc.player.getEyeY(), mc.player.isUnderWater())
                        * BiomeAmbience.hour(name, night) / 9, Float::sum);
        return beds;
    }

    private static List<String> beds(Biome biome) {
        var entry = biome.getAttributes().get(EnvironmentAttributes.AMBIENT_SOUNDS);
        if (entry == null || !(entry.argument() instanceof net.minecraft.world.attribute.AmbientSounds sounds) || sounds.loop().isPresent()) return List.of();
        List<String> names = new ArrayList<>(2);
        for (var addition : sounds.additions()) {
            Identifier sound = addition.soundEvent().value().location();
            if (sound.getNamespace().equals(Agartha.MOD_ID) && sound.getPath().endsWith(SUFFIX))
                names.add(sound.getPath().substring(0, sound.getPath().length() - SUFFIX.length()));
        }
        return names;
    }

    static Map<String, Float> loudest(Map<String, Float> beds, int most) {
        Map<String, Float> out = new HashMap<>();
        beds.entrySet().stream().filter(bed -> bed.getValue() >= SILENT)
                .sorted(Map.Entry.<String, Float>comparingByValue().reversed()).limit(most)
                .forEach(bed -> out.put(bed.getKey(), bed.getValue()));
        return out;
    }

    private static final class Bed extends AbstractTickableSoundInstance {
        private float target;
        private boolean started;

        Bed(SoundEvent sound) {
            super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            started = true;
            volume = Mth.approach(volume, target, STEP);
            if (volume == 0 && target < SILENT) {
                stop();
                LOGGER.debug("{} faded out", identifier);
            }
        }
    }
}
