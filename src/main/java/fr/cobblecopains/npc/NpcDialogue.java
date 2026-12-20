package fr.cobblecopains.npc;

import com.cobblemon.mod.common.CobblemonMemories;
import com.cobblemon.mod.common.api.dialogue.ActiveDialogue;
import com.cobblemon.mod.common.api.dialogue.ArtificialDialogueFaceProvider;
import com.cobblemon.mod.common.api.dialogue.Dialogue;
import com.cobblemon.mod.common.api.dialogue.DialogueAction;
import com.cobblemon.mod.common.api.dialogue.DialogueFaceProvider;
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
import fr.cobblecopains.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.Brain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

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

    /** Le plus utile d'abord : une réponse attendue, la fin d'une étape, une nouvelle quête, puis une quête en cours. */
    private static DialoguePage choosePage(ServerPlayer player, NPCEntity npc, MutableComponent greeting) {
        ResourceLocation npcId = NpcProfiles.idOf(npc);

        Optional<MutableComponent> reply = talk(player, npcId);
        if (reply.isPresent()) {
            boolean more = !atEnd(player, npcId, QuestService.State.READY).isEmpty();
            return page(List.of(reply.get()), List.of(more
                    ? option("continue", (dialogue, value) -> dialogue.setPage(choosePage(player, npc, greeting)))
                    : option("goodbye", close())));
        }

        List<ResourceLocation> finished = atEnd(player, npcId, QuestService.State.READY);
        if (!finished.isEmpty()) {
            return endPage(player, npc, finished.getFirst());
        }

        List<ResourceLocation> available = given(player, npcId, QuestService.State.AVAILABLE);
        if (available.size() == 1) {
            return offerPage(player, npc, available.getFirst());
        }
        if (!available.isEmpty()) {
            List<DialogueOption> choices = new ArrayList<>();
            for (ResourceLocation quest : available) {
                choices.add(option(quest.toString(), QuestTexts.title(player, quest),
                        (dialogue, value) -> dialogue.setPage(offerPage(player, npc, quest))));
            }
            choices.add(option("later", close()));
            return page(List.of(Component.translatable("cobblecopains.npc.choose_quest")), choices);
        }

        Set<ResourceLocation> active = new LinkedHashSet<>(atEnd(player, npcId, QuestService.State.ACTIVE));
        active.addAll(given(player, npcId, QuestService.State.ACTIVE));
        active.addAll(given(player, npcId, QuestService.State.READY));
        if (!active.isEmpty()) {
            return progressPage(player, npc, active.iterator().next());
        }

        List<MutableComponent> lines = new ArrayList<>(List.of(greeting));
        for (ResourceLocation quest : given(player, npcId, QuestService.State.WAITING)) {
            lines.add(Component.translatable("cobblecopains.npc.come_back_" + QuestManager.get(quest).rules().repeat().getSerializedName(),
                    QuestTexts.title(player, quest)));
        }
        return page(lines, withBattle(player, npc, option("goodbye", close())));
    }

    /** Fait avancer les quêtes qui demandaient de parler à ce PNJ, et donne sa réponse. */
    private static Optional<MutableComponent> talk(ServerPlayer player, ResourceLocation npc) {
        Optional<MutableComponent> reply = Optional.empty();
        for (Map.Entry<ResourceLocation, Quest> entry : QuestManager.all().entrySet()) {
            ResourceLocation id = entry.getKey();
            if (reply.isEmpty() && QuestService.state(player, id, entry.getValue()) == QuestService.State.ACTIVE
                    && QuestService.step(player, id, entry.getValue()).objectives().stream()
                    .anyMatch(objective -> asksToSee(objective, npc) && QuestService.progress(player, id, objective) < objective.count())) {
                // Avant d'avancer : la quête peut passer toute seule à l'étape suivante
                reply = Optional.of(QuestTexts.talk(player, id, QuestService.stepIndex(player, id, entry.getValue()), npc));
            }
        }
        QuestService.advance(player, 1, objective -> asksToSee(objective, npc));
        return reply;
    }

    private static boolean asksToSee(QuestObjective objective, ResourceLocation npc) {
        return objective instanceof QuestObjective.Talk talk && talk.npc().equals(npc);
    }

    /** Les quêtes données par ce PNJ qui sont dans cet état pour ce joueur. */
    private static List<ResourceLocation> given(ServerPlayer player, ResourceLocation npc, QuestService.State state) {
        return find(player, state, (id, quest) -> quest.npc().equals(npc));
    }

    /** Les quêtes en cours dont l'étape se termine avec ce PNJ. */
    private static List<ResourceLocation> atEnd(ServerPlayer player, ResourceLocation npc, QuestService.State state) {
        return find(player, state, (id, quest) -> endsWith(player, npc, id, quest));
    }

    private static boolean endsWith(ServerPlayer player, ResourceLocation npc, ResourceLocation id, Quest quest) {
        return quest.endNpc(QuestService.step(player, id, quest)).filter(npc::equals).isPresent();
    }

    private static List<ResourceLocation> find(ServerPlayer player, QuestService.State state, BiPredicate<ResourceLocation, Quest> wanted) {
        return QuestManager.all().entrySet().stream()
                .filter(entry -> QuestService.state(player, entry.getKey(), entry.getValue()) == state && wanted.test(entry.getKey(), entry.getValue()))
                .map(Map.Entry::getKey).toList();
    }

    private static DialoguePage offerPage(ServerPlayer player, NPCEntity npc, ResourceLocation id) {
        DialogueOption accept = option("accept", (dialogue, value) -> {
            QuestService.start(player, id);
            goOn(dialogue, player, npc, id);
        });
        List<DialogueOption> options = new ArrayList<>(List.of(accept));
        options.addAll(withBattle(player, npc, option("later", close())));
        return page(titled(player, id, QuestTexts.offer(player, id)), options);
    }

    /** La fin d'une étape : le joueur répond, reçoit sa récompense ou passe à la suite. */
    private static DialoguePage endPage(ServerPlayer player, NPCEntity npc, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        int index = QuestService.stepIndex(player, id, quest);
        Quest.Step step = quest.step(index);
        List<DialogueOption> options = new ArrayList<>();
        for (int i = 0; i < step.choices().size(); i++) {
            options.add(option("choice" + i, QuestTexts.choice(player, id, index, i), finishStep(player, npc, id, i)));
        }
        if (options.isEmpty()) {
            boolean last = quest.after(index, step.next()) >= quest.steps().size();
            options.add(option(!last ? "continue" : quest.rewards().isEmpty() ? "finish" : "reward",
                    finishStep(player, npc, id, QuestService.NO_CHOICE)));
        } else {
            options.add(option("think", close()));
        }
        return page(titled(player, id, QuestTexts.done(player, id, index)), options);
    }

    private static DialogueAction finishStep(ServerPlayer player, NPCEntity npc, ResourceLocation id, int choice) {
        return (dialogue, value) -> {
            Quest quest = QuestManager.get(id);
            int index = quest == null ? 0 : QuestService.stepIndex(player, id, quest);
            if (!QuestService.finishStep(player, id, choice)) {
                dialogue.close();
                player.sendSystemMessage(Component.translatable("cobblecopains.quest.not_ready").withStyle(ChatFormatting.RED));
                return;
            }
            boolean goesOn = isActive(player, id);
            Optional<MutableComponent> reply = choice == QuestService.NO_CHOICE ? Optional.empty() : QuestTexts.choiceReply(player, id, index, choice);
            if (reply.isPresent()) {
                dialogue.setPage(page(List.of(reply.get()), List.of(goesOn
                        ? option("continue", (active, ignored) -> goOn(active, player, npc, id))
                        : option("goodbye", close()))));
            } else {
                goOn(dialogue, player, npc, id);
            }
        };
    }

    /** Montre la suite, sauf si la quête est finie ou vient d'être supprimée. */
    private static void goOn(ActiveDialogue dialogue, ServerPlayer player, NPCEntity npc, ResourceLocation id) {
        if (isActive(player, id)) {
            dialogue.setPage(nextPage(player, npc, id));
        } else {
            dialogue.close();
        }
    }

    private static boolean isActive(ServerPlayer player, ResourceLocation id) {
        return QuestManager.get(id) != null && QuestService.log(player).active().contains(id);
    }

    /** La suite d'une quête qui vient de changer d'étape. */
    private static DialoguePage nextPage(ServerPlayer player, NPCEntity npc, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        boolean endsHere = endsWith(player, NpcProfiles.idOf(npc), id, quest);
        return endsHere && QuestService.state(player, id, quest) == QuestService.State.READY ? endPage(player, npc, id) : progressPage(player, npc, id);
    }

    private static DialoguePage progressPage(ServerPlayer player, NPCEntity npc, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        Quest.Step step = QuestService.step(player, id, quest);
        List<MutableComponent> lines = new ArrayList<>(List.of(QuestTexts.title(player, id).withStyle(ChatFormatting.BOLD)));
        // Si l'étape se termine avec un autre PNJ, c'est lui qui a quelque chose à dire
        if (step.auto() || endsWith(player, NpcProfiles.idOf(npc), id, quest)) {
            lines.add(QuestTexts.progress(player, id, QuestService.stepIndex(player, id, quest)));
        }
        lines.addAll(QuestTexts.objectives(player, id, quest));
        quest.endNpc(step).filter(end -> QuestService.state(player, id, quest) == QuestService.State.READY)
                .ifPresent(end -> lines.add(Component.translatable("cobblecopains.quest.see", NpcNames.of(end))));
        return page(lines, withBattle(player, npc, option("goodbye", close())));
    }

    private static List<MutableComponent> titled(ServerPlayer player, ResourceLocation quest, MutableComponent text) {
        return List.of(QuestTexts.title(player, quest).withStyle(ChatFormatting.BOLD), text);
    }

    /** Ajoute le combat si ce PNJ a une équipe. */
    private static List<DialogueOption> withBattle(ServerPlayer player, NPCEntity npc, DialogueOption last) {
        if (npc.getParty() == null || !npc.getBattleConfiguration().getCanChallenge()) {
            return List.of(last);
        }
        return List.of(option("battle", (dialogue, value) -> {
            dialogue.close();
            battle(player, npc);
        }), last);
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

    /** Le portrait à côté du texte. Celui d'une créature de Minecraft est dessiné par le jeu du joueur, à la place de celui du PNJ. */
    private static DialogueFaceProvider face(NPCEntity npc) {
        NpcLook look = npc.getExistingDataOrNull(ModAttachments.NPC_LOOK);
        return look != null && look.kind() == NpcLook.Kind.POKEMON ? new ArtificialDialogueFaceProvider("pokemon", look.id(), look.aspects(), false)
                : new ReferenceDialogueFaceProvider(npc.getId(), false);
    }

    private static void start(ServerPlayer player, NPCEntity npc, DialoguePage page) {
        DialogueSpeaker speaker = new DialogueSpeaker(text(npc.getName().copy()), face(npc), null);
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
