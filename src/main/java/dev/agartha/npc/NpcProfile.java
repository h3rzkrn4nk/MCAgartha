package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.vril.Faction;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;

/**
 * Who a {@link VaelNpc} is (datapack registry {@code agartha:npc}, server only; design §15.7):
 * the name over their head, an optional title in the dialogue panel, their skin (a 64x64
 * player-skin texture) and the dialogue they open.
 *
 * <p>Generic people also list {@code textures} and {@code names}: each NPC takes one of each when
 * it is created, and stands a little taller or shorter than the next. {@code faction} decides who
 * will deal with a player, and {@code trades} names an {@link NpcTrades} table. An {@code essential}
 * person, a named voice, can't be harmed; everyone else can be. Killing one also costs standing with
 * each faction in {@code mourned_by}, whoever's person they are.
 *
 * <p>Messages about an NPC say "he" or "she": {@code female} marks a named woman, and
 * {@code female_names} the women among a generic profile's {@code names}, including older names
 * retained so people already saved in a world keep the right pronouns.
 */
public record NpcProfile(Component name, Optional<Component> title, Identifier texture, Identifier dialogue,
        Optional<Faction> faction, Optional<Identifier> trades, List<Identifier> textures, List<String> names, boolean essential, List<Faction> mournedBy,
        boolean female, List<String> femaleNames) {
    public static final Codec<NpcProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(NpcProfile::name),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(NpcProfile::title),
            Identifier.CODEC.fieldOf("texture").forGetter(NpcProfile::texture),
            Identifier.CODEC.fieldOf("dialogue").forGetter(NpcProfile::dialogue),
            Faction.CODEC.optionalFieldOf("faction").forGetter(NpcProfile::faction),
            Identifier.CODEC.optionalFieldOf("trades").forGetter(NpcProfile::trades),
            Identifier.CODEC.listOf().optionalFieldOf("textures", List.of()).forGetter(NpcProfile::textures),
            Codec.STRING.listOf().optionalFieldOf("names", List.of()).forGetter(NpcProfile::names),
            Codec.BOOL.optionalFieldOf("essential", false).forGetter(NpcProfile::essential),
            Faction.CODEC.listOf().optionalFieldOf("mourned_by", List.of()).forGetter(NpcProfile::mournedBy),
            Codec.BOOL.optionalFieldOf("female", false).forGetter(NpcProfile::female),
            Codec.STRING.listOf().optionalFieldOf("female_names", List.of()).forGetter(NpcProfile::femaleNames)
    ).apply(i, NpcProfile::new));
}
