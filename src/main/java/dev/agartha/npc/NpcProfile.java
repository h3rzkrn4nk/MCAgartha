package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * Who a {@link VaelNpc} is (datapack registry {@code agartha:npc}, server only; design §15.7):
 * the name over their head, an optional title in the dialogue panel, their skin (a 64x64
 * player-skin texture) and the dialogue they open.
 */
public record NpcProfile(Component name, Optional<Component> title, ResourceLocation texture, ResourceLocation dialogue) {
    public static final Codec<NpcProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(NpcProfile::name),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(NpcProfile::title),
            ResourceLocation.CODEC.fieldOf("texture").forGetter(NpcProfile::texture),
            ResourceLocation.CODEC.fieldOf("dialogue").forGetter(NpcProfile::dialogue)
    ).apply(i, NpcProfile::new));
}
