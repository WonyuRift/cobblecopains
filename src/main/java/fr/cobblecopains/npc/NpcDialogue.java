package fr.cobblecopains.npc;

import com.cobblemon.mod.common.CobblemonMemories;
import com.cobblemon.mod.common.api.dialogue.ActiveDialogue;
import com.cobblemon.mod.common.api.dialogue.Dialogue;
import com.cobblemon.mod.common.api.dialogue.DialogueAction;
import com.cobblemon.mod.common.api.dialogue.DialogueManager;
import com.cobblemon.mod.common.api.dialogue.DialoguePage;
import com.cobblemon.mod.common.api.dialogue.DialogueSpeaker;
import com.cobblemon.mod.common.api.dialogue.DialogueText;
import com.cobblemon.mod.common.api.dialogue.ReferenceDialogueFaceProvider;
import com.cobblemon.mod.common.api.dialogue.input.DialogueOption;
import com.cobblemon.mod.common.api.dialogue.input.DialogueOptionSetInput;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.ErroredBattleStart;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.quest.QuestManager;
import fr.cobblecopains.quest.QuestObjective;
import fr.cobblecopains.quest.QuestService;
import fr.cobblecopains.quest.QuestTexts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.Brain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Affiche les quêtes d'un PNJ dans la boîte de dialogue de Cobblemon. C'est l'affichage provisoire :
 * les règles restent dans {@link QuestService}.
 */
public final class NpcDialogue {
    private static final String NPC = "npc";

    private NpcDialogue() {
    }

    public static void open(ServerPlayer player, NPCEntity npc, MutableComponent greeting) {
        start(player, npc, choosePage(player, npc, greeting));
    }

    /** Le plus utile d'abord : une réponse attendue, une récompense, une nouvelle quête, puis une quête en cours. */
    private static DialoguePage choosePage(ServerPlayer player, NPCEntity npc, MutableComponent greeting) {
        ResourceLocation npcId = NpcProfiles.idOf(npc);

        List<ResourceLocation> answered = QuestService.advance(player,
                objective -> objective instanceof QuestObjective.Talk talk && talk.npc().equals(npcId));
        if (!answered.isEmpty()) {
            return page(List.of(QuestTexts.talk(player, answered.getFirst(), npcId)), List.of(option("goodbye", close())));
        }

        List<ResourceLocation> finished = find(player, npcId, QuestService.State.READY);
        if (!finished.isEmpty()) {
            ResourceLocation ready = finished.getFirst();
            return page(titled(player, ready, QuestTexts.done(player, ready)), List.of(option("reward", (dialogue, value) -> {
                dialogue.close();
                if (!QuestService.turnIn(player, ready)) {
                    player.sendSystemMessage(Component.translatable("cobblecopains.quest.not_ready").withStyle(ChatFormatting.RED));
                }
            })));
        }

        List<ResourceLocation> available = find(player, npcId, QuestService.State.AVAILABLE);
        if (available.size() == 1) {
            return offerPage(player, available.getFirst());
        }
        if (!available.isEmpty()) {
            List<DialogueOption> choices = new ArrayList<>();
            for (ResourceLocation quest : available) {
                choices.add(option(quest.toString(), QuestTexts.title(player, quest),
                        (dialogue, value) -> dialogue.setPage(offerPage(player, quest))));
            }
            choices.add(option("later", close()));
            return page(List.of(Component.translatable("cobblecopains.npc.choose_quest")), choices);
        }

        List<ResourceLocation> active = find(player, npcId, QuestService.State.ACTIVE);
        if (!active.isEmpty()) {
            return progressPage(player, active.getFirst());
        }

        List<DialogueOption> options = new ArrayList<>();
        if (npc.getParty() != null && npc.getBattleConfiguration().getCanChallenge()) {
            options.add(option("battle", (dialogue, value) -> {
                dialogue.close();
                battle(player, npc);
            }));
        }
        options.add(option("goodbye", close()));
        return page(List.of(greeting), options);
    }

    /** Les quêtes données par ce PNJ qui sont dans cet état pour ce joueur. */
    private static List<ResourceLocation> find(ServerPlayer player, ResourceLocation npc, QuestService.State state) {
        List<ResourceLocation> found = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Quest> entry : QuestManager.all().entrySet()) {
            if (entry.getValue().npc().equals(npc) && QuestService.state(player, entry.getKey(), entry.getValue()) == state) {
                found.add(entry.getKey());
            }
        }
        return found;
    }

    private static DialoguePage offerPage(ServerPlayer player, ResourceLocation id) {
        return page(titled(player, id, QuestTexts.offer(player, id)), List.of(
                option("accept", (dialogue, value) -> {
                    if (QuestService.start(player, id)) {
                        dialogue.setPage(progressPage(player, id));
                    } else {
                        dialogue.close();
                    }
                }),
                option("later", close())));
    }

    private static DialoguePage progressPage(ServerPlayer player, ResourceLocation id) {
        List<MutableComponent> lines = new ArrayList<>(titled(player, id, QuestTexts.progress(player, id)));
        lines.addAll(QuestTexts.objectives(player, id, QuestManager.get(id)));
        return page(lines, List.of(option("goodbye", close())));
    }

    private static List<MutableComponent> titled(ServerPlayer player, ResourceLocation quest, MutableComponent text) {
        return List.of(QuestTexts.title(player, quest).withStyle(ChatFormatting.BOLD), text);
    }

    private static void battle(ServerPlayer player, NPCEntity npc) {
        if (BattleBuilder.INSTANCE.pvn(player, npc) instanceof ErroredBattleStart) {
            player.sendSystemMessage(Component.translatable("cobblecopains.npc.battle_impossible").withStyle(ChatFormatting.RED));
        }
    }

    private static DialogueAction close() {
        return (dialogue, value) -> dialogue.close();
    }

    private static DialogueOption option(String name, DialogueAction action) {
        return option(name, Component.translatable("cobblecopains.npc.option." + name), action);
    }

    private static DialogueOption option(String value, MutableComponent label, DialogueAction action) {
        DialogueOption option = new DialogueOption();
        option.setText(text(label));
        option.setValue(value);
        option.setAction(action);
        return option;
    }

    private static DialoguePage page(List<MutableComponent> lines, List<DialogueOption> options) {
        DialoguePage page = new DialoguePage();
        page.setSpeaker(NPC);
        page.setLines(new ArrayList<>(lines.stream().map(NpcDialogue::text).toList()));
        page.setInput(new DialogueOptionSetInput(new ArrayList<>(options), null, true));
        return page;
    }

    private static DialogueText text(MutableComponent component) {
        return dialogue -> component.copy();
    }

    private static void start(ServerPlayer player, NPCEntity npc, DialoguePage page) {
        DialogueSpeaker speaker = new DialogueSpeaker(text(npc.getName().copy()), new ReferenceDialogueFaceProvider(npc.getId(), false), null);
        Dialogue dialogue = new Dialogue(List.of(page), Dialogue.Companion.getDEFAULT_BACKGROUND(), close(),
                Map.of(NPC, speaker), (active, value) -> {
        });
        ActiveDialogue active = DialogueManager.startDialogue(player, npc, dialogue);

        // Pendant le dialogue, le PNJ s'arrête et regarde le joueur
        Brain<NPCEntity> brain = npc.getBrain();
        List<ActiveDialogue> speaking = new ArrayList<>(speaking(brain));
        speaking.add(active);
        brain.setMemory(CobblemonMemories.DIALOGUES, speaking);
        active.getCompletion().thenRun(() -> {
            List<ActiveDialogue> remaining = new ArrayList<>(speaking(brain));
            remaining.remove(active);
            if (remaining.isEmpty()) {
                brain.eraseMemory(CobblemonMemories.DIALOGUES);
            } else {
                brain.setMemory(CobblemonMemories.DIALOGUES, remaining);
            }
        });
    }

    private static List<ActiveDialogue> speaking(Brain<NPCEntity> brain) {
        return brain.hasMemoryValue(CobblemonMemories.DIALOGUES)
                ? brain.getMemory(CobblemonMemories.DIALOGUES).orElse(List.of())
                : List.of();
    }
}
