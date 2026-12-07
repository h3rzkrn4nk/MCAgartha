package dev.agartha.npc;

import dev.agartha.network.DialoguePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of NPC conversations. The server keeps each player's open conversation (NPC, node
 * and the choices it showed); the client only sends the index of a shown choice, which is
 * checked again (still near the NPC, conditions still hold) before its actions run.
 */
public final class Dialogues {
    /** How far a player may be from the NPC while talking. */
    public static final double TALK_RANGE = 8.0;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private record Session(int npcId, ResourceLocation dialogue, String node, List<Integer> shown) {
    }

    private Dialogues() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class,
                event -> SESSIONS.remove(event.getEntity().getUUID()));
    }

    /** Starts a conversation with {@code npc} at the first opening whose conditions hold. */
    public static void open(ServerPlayer player, VaelNpc npc) {
        ServerLevel level = player.serverLevel();
        Optional<NpcProfile> profile = NpcRegistries.profile(level, npc.profile());
        Optional<Dialogue> dialogue = profile.flatMap(p -> NpcRegistries.dialogue(level, p.dialogue()));
        if (profile.isEmpty() || dialogue.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.dialogue.silent"), true);
            return;
        }
        for (Dialogue.Opening opening : dialogue.get().openings()) {
            if (DialogueCondition.all(opening.when(), player)) {
                show(player, npc, profile.get(), dialogue.get(), profile.get().dialogue(), opening.node());
                return;
            }
        }
        player.displayClientMessage(Component.translatable("message.agartha.dialogue.silent"), true);
    }

    private static void show(ServerPlayer player, VaelNpc npc, NpcProfile profile, Dialogue dialogue,
            ResourceLocation dialogueId, String nodeId) {
        Dialogue.Node node = dialogue.nodes().get(nodeId);
        if (node == null) {
            close(player);
            return;
        }
        for (DialogueAction action : node.actions()) action.run(player, npc);
        List<Integer> shown = new ArrayList<>();
        List<Component> texts = new ArrayList<>();
        for (int i = 0; i < node.choices().size() && shown.size() < Dialogue.Node.MAX_CHOICES; i++) {
            Dialogue.Choice choice = node.choices().get(i);
            if (DialogueCondition.all(choice.when(), player)) {
                shown.add(i);
                texts.add(choice.text());
            }
        }
        SESSIONS.put(player.getUUID(), new Session(npc.getId(), dialogueId, nodeId, List.copyOf(shown)));
        PacketDistributor.sendToPlayer(player, new DialoguePayload(npc.getId(), profile.name(), profile.title(),
                profile.texture(), node.text(), texts));
    }

    /** The player picked shown choice {@code index}, or closed the dialogue ({@code index < 0}). */
    public static void choose(ServerPlayer player, int index) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) return;
        if (index < 0) {
            SESSIONS.remove(player.getUUID());
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!(level.getEntity(session.npcId) instanceof VaelNpc npc) || !npc.isAlive()
                || npc.distanceToSqr(player) > TALK_RANGE * TALK_RANGE || index >= session.shown.size()) {
            close(player);
            return;
        }
        Optional<NpcProfile> profile = NpcRegistries.profile(level, npc.profile());
        Optional<Dialogue> dialogue = NpcRegistries.dialogue(level, session.dialogue);
        Dialogue.Node node = dialogue.map(d -> d.nodes().get(session.node)).orElse(null);
        int choiceIndex = session.shown.get(index);
        if (profile.isEmpty() || node == null || choiceIndex >= node.choices().size()) {
            close(player);
            return;
        }
        Dialogue.Choice choice = node.choices().get(choiceIndex);
        if (!DialogueCondition.all(choice.when(), player)) {
            // Something changed since the choice was shown: show the node again as it is now.
            show(player, npc, profile.get(), dialogue.get(), session.dialogue, session.node);
            return;
        }
        // Asking about something else lowers the arm (unless the new answer points again). A
        // closing choice such as "Farewell" leaves it up, to linger after the dialogue ends.
        if (choice.next().isPresent()) npc.stopPointing();
        for (DialogueAction action : choice.actions()) action.run(player, npc);
        if (choice.next().isPresent()) {
            show(player, npc, profile.get(), dialogue.get(), session.dialogue, choice.next().get());
        } else {
            close(player);
        }
    }

    /** Whether a player is still in conversation with {@code npc}. */
    static boolean inConversation(VaelNpc npc) {
        for (Session session : SESSIONS.values()) if (session.npcId == npc.getId()) return true;
        return false;
    }

    private static void close(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
        PacketDistributor.sendToPlayer(player, DialoguePayload.CLOSE);
    }
}
