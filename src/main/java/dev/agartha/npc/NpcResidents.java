package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * Who lives in a structure (datapack registry {@code agartha:npc_residents}, server only). With
 * {@code modules}, residents stand only in those Hollowed Warren rooms. A {@code hub} resident is
 * a named voice and lives only at their faction's home, the one faction passages lead to, unless
 * {@code every_site} gives them a home at each other site of the structure as well. A
 * resident with {@code posts} (positions in the first piece's template) gets one person at each,
 * who stays there; {@code min} and {@code max} then don't apply. An optional {@code name} fixes
 * the resident's name while retaining the profile's dialogue and trades.
 */
public record NpcResidents(ResourceLocation structure, List<Resident> residents, List<String> modules) {
    public static final Codec<NpcResidents> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("structure").forGetter(NpcResidents::structure),
            Resident.CODEC.listOf(1, 16).fieldOf("residents").forGetter(NpcResidents::residents),
            Codec.STRING.listOf().optionalFieldOf("modules", List.of()).forGetter(NpcResidents::modules)
    ).apply(i, NpcResidents::new));

    public record Resident(ResourceLocation profile, int min, int max, boolean hub, boolean everySite, List<BlockPos> posts,
            Optional<String> name) {
        public static final Codec<Resident> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("profile").forGetter(Resident::profile),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("min", 1).forGetter(Resident::min),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("max", 1).forGetter(Resident::max),
                Codec.BOOL.optionalFieldOf("hub", false).forGetter(Resident::hub),
                Codec.BOOL.optionalFieldOf("every_site", false).forGetter(Resident::everySite),
                BlockPos.CODEC.listOf().optionalFieldOf("posts", List.of()).forGetter(Resident::posts),
                Codec.STRING.optionalFieldOf("name").forGetter(Resident::name)
        ).apply(i, Resident::new));
    }
}
