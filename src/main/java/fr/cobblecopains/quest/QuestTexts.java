package fr.cobblecopains.quest;

import fr.cobblecopains.text.LocalizedText;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Les textes des quêtes. Une quête écrite en jeu contient les siens ({@link Quest.Texts}). Pour les autres, ils sont dans
 * les fichiers de langue. Pour la quête {@code cobblecopains:exemple}, les clés de traduction sont :
 * <ul>
 *     <li>{@code quest.cobblecopains.exemple.title} : le titre</li>
 *     <li>{@code quest.cobblecopains.exemple.offer} : le PNJ propose la quête</li>
 *     <li>{@code quest.cobblecopains.exemple.progress} : la quête n'est pas finie</li>
 *     <li>{@code quest.cobblecopains.exemple.done} : le PNJ donne la récompense</li>
 *     <li>{@code quest.cobblecopains.exemple.talk.nom_du_pnj} : la réponse d'un PNJ à qui il fallait parler</li>
 * </ul>
 */
public final class QuestTexts {
    private QuestTexts() {
    }

    public static MutableComponent title(ServerPlayer player, ResourceLocation quest) {
        return text(player, quest, "title", Quest.Texts::title);
    }

    /** Le PNJ propose la quête. */
    public static MutableComponent offer(ServerPlayer player, ResourceLocation quest) {
        return text(player, quest, "offer", Quest.Texts::offer);
    }

    /** La quête n'est pas finie. */
    public static MutableComponent progress(ServerPlayer player, ResourceLocation quest) {
        return text(player, quest, "progress", Quest.Texts::progress);
    }

    /** Le PNJ donne la récompense. */
    public static MutableComponent done(ServerPlayer player, ResourceLocation quest) {
        return text(player, quest, "done", Quest.Texts::done);
    }

    /** La réponse d'un PNJ à qui il fallait parler. */
    public static MutableComponent talk(ServerPlayer player, ResourceLocation id, ResourceLocation npc) {
        return text(player, id, "talk." + npc.getPath(), texts -> QuestManager.get(id).objectives().stream()
                .filter(objective -> objective instanceof QuestObjective.Talk talk && talk.npc().equals(npc))
                .map(objective -> ((QuestObjective.Talk) objective).reply())
                .findFirst().orElse(LocalizedText.EMPTY));
    }

    private static MutableComponent text(ServerPlayer player, ResourceLocation id, String part, Function<Quest.Texts, LocalizedText> written) {
        Quest quest = QuestManager.get(id);
        if (quest == null || quest.texts().isEmpty()) {
            return Component.translatable(Util.makeDescriptionId("quest", id) + "." + part);
        }
        LocalizedText text = written.apply(quest.texts().get());
        // « talk.guide » et « talk.eleveur » ont la même phrase par défaut
        return text.isBlank() ? Component.translatable("cobblecopains.quest.default." + part.split("\\.")[0]) : text.forPlayer(player);
    }

    /** Une ligne par objectif, avec son avancement. */
    public static List<MutableComponent> objectives(ServerPlayer player, ResourceLocation id, Quest quest) {
        List<MutableComponent> lines = new ArrayList<>();
        for (QuestObjective objective : quest.objectives()) {
            int progress = QuestService.progress(player, id, objective);
            MutableComponent line = Component.translatable("cobblecopains.quest.objective.line",
                    objective.description(), progress, objective.count());
            lines.add(progress >= objective.count() ? line.withStyle(ChatFormatting.DARK_GREEN) : line);
        }
        return lines;
    }
}
