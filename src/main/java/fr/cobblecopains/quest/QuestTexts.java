package fr.cobblecopains.quest;

import fr.cobblecopains.text.LocalizedText;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Les textes des quêtes. Une quête écrite en jeu contient les siens. Pour les autres, ils sont dans les fichiers de
 * langue. Pour la quête {@code cobblecopains:exemple}, les clés de traduction sont :
 * <ul>
 *     <li>{@code quest.cobblecopains.exemple.title} : le titre</li>
 *     <li>{@code quest.cobblecopains.exemple.offer} : le PNJ propose la quête</li>
 *     <li>{@code quest.cobblecopains.exemple.progress} : l'étape n'est pas finie</li>
 *     <li>{@code quest.cobblecopains.exemple.done} : l'étape est finie</li>
 *     <li>{@code quest.cobblecopains.exemple.talk.nom_du_pnj} : la réponse d'un PNJ à qui il fallait parler</li>
 *     <li>{@code quest.cobblecopains.exemple.choice1} et {@code choice1.reply} : une réponse du joueur, et celle du PNJ</li>
 * </ul>
 * À partir de la deuxième étape, les quatre dernières commencent par son numéro : {@code quest.cobblecopains.exemple.step2.done}.
 * Seuls {@code title}, {@code offer} et {@code choice1} sont nécessaires.
 */
public final class QuestTexts {
    private static final String DEFAULT = "cobblecopains.quest.default.";

    private QuestTexts() {
    }

    public static MutableComponent title(ServerPlayer player, ResourceLocation quest) {
        return required(player, quest, "title", found -> found.texts().orElseThrow().title());
    }

    /** Le PNJ propose la quête. */
    public static MutableComponent offer(ServerPlayer player, ResourceLocation quest) {
        return required(player, quest, "offer", found -> found.texts().orElseThrow().offer());
    }

    /** L'étape n'est pas finie. */
    public static MutableComponent progress(ServerPlayer player, ResourceLocation quest, int step) {
        return optional(player, quest, part(step, "progress"), found -> found.step(step).progress())
                .orElseGet(() -> Component.translatable(DEFAULT + "progress"));
    }

    /** L'étape est finie. */
    public static MutableComponent done(ServerPlayer player, ResourceLocation quest, int step) {
        return told(player, quest, step).orElseGet(() -> {
            Quest found = QuestManager.get(quest);
            return defaultDone(found != null && !found.step(step).choices().isEmpty());
        });
    }

    /** Ce que dit le PNJ à la fin d'une étape si l'auteur n'a rien écrit. */
    public static MutableComponent defaultDone(boolean choices) {
        return Component.translatable(DEFAULT + (choices ? "choice" : "done"));
    }

    /** Comme {@link #done}, mais vide si l'auteur n'a rien écrit. */
    static Optional<MutableComponent> told(ServerPlayer player, ResourceLocation quest, int step) {
        return optional(player, quest, part(step, "done"), found -> found.step(step).done());
    }

    /** La réponse d'un PNJ à qui il fallait parler. */
    public static MutableComponent talk(ServerPlayer player, ResourceLocation id, int step, ResourceLocation npc) {
        return optional(player, id, part(step, "talk." + npc.getPath()), quest -> quest.step(step).objectives().stream()
                .filter(objective -> objective instanceof QuestObjective.Talk talk && talk.npc().equals(npc))
                .map(objective -> ((QuestObjective.Talk) objective).reply())
                .findFirst().orElse(LocalizedText.EMPTY)).orElseGet(() -> Component.translatable(DEFAULT + "talk"));
    }

    /** Une réponse que le joueur peut donner. */
    public static MutableComponent choice(ServerPlayer player, ResourceLocation id, int step, int choice) {
        return required(player, id, part(step, "choice" + (choice + 1)), quest -> quest.step(step).choices().get(choice).label());
    }

    /** Ce que dit le PNJ après la réponse du joueur. Vide si l'auteur n'a rien écrit. */
    public static Optional<MutableComponent> choiceReply(ServerPlayer player, ResourceLocation id, int step, int choice) {
        return optional(player, id, part(step, "choice" + (choice + 1) + ".reply"), quest -> {
            List<Quest.Choice> choices = quest.step(step).choices();
            return choice < choices.size() ? choices.get(choice).reply() : LocalizedText.EMPTY;
        });
    }

    /** Ce que le joueur a entendu en dernier dans cette quête, pour son journal. */
    public static MutableComponent story(ServerPlayer player, ResourceLocation quest) {
        QuestLog.Active active = QuestService.log(player).get(quest);
        Optional<MutableComponent> last = Optional.empty();
        if (active != null && active.lastStep() >= 0) {
            last = active.lastChoice() >= 0 ? choiceReply(player, quest, active.lastStep(), active.lastChoice())
                    : told(player, quest, active.lastStep());
        }
        return last.orElseGet(() -> offer(player, quest));
    }

    /** Une ligne par objectif de l'étape en cours, avec son avancement. */
    public static List<MutableComponent> objectives(ServerPlayer player, ResourceLocation id, Quest quest) {
        List<MutableComponent> lines = new ArrayList<>();
        for (QuestObjective objective : QuestService.step(player, id, quest).objectives()) {
            MutableComponent line = line(player, id, objective);
            lines.add(QuestService.progress(player, id, objective) >= objective.count() ? line.withStyle(ChatFormatting.DARK_GREEN) : line);
        }
        return lines;
    }

    static MutableComponent line(ServerPlayer player, ResourceLocation id, QuestObjective objective) {
        return Component.translatable("cobblecopains.quest.objective.line", objective.description(language(player)),
                QuestService.progress(player, id, objective), objective.count());
    }

    static String language(ServerPlayer player) {
        return player.clientInformation().language();
    }

    private static String part(int step, String name) {
        return step == 0 ? name : "step" + (step + 1) + "." + name;
    }

    private static MutableComponent required(ServerPlayer player, ResourceLocation id, String part, Function<Quest, LocalizedText> written) {
        return optional(player, id, part, written).orElseGet(() -> Component.translatable(key(id, part)));
    }

    private static Optional<MutableComponent> optional(ServerPlayer player, ResourceLocation id, String part,
                                                       Function<Quest, LocalizedText> written) {
        Quest quest = QuestManager.get(id);
        if (quest != null && quest.texts().isPresent()) {
            return Optional.of(written.apply(quest)).filter(text -> !text.isBlank()).map(text -> text.forPlayer(player));
        }
        // Le serveur connaît les textes anglais du mod : une clé absente est un texte que l'auteur n'a pas écrit
        String key = key(id, part);
        return Language.getInstance().has(key) ? Optional.of(Component.translatable(key)) : Optional.empty();
    }

    private static String key(ResourceLocation id, String part) {
        return Util.makeDescriptionId("quest", id) + "." + part;
    }
}
