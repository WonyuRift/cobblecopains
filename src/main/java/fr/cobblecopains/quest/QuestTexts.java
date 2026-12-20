package fr.cobblecopains.quest;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Les textes des quêtes. Pour la quête {@code cobblecopains:exemple}, les clés de traduction sont :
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

    public static MutableComponent title(ResourceLocation quest) {
        return text(quest, "title");
    }

    public static MutableComponent text(ResourceLocation quest, String part) {
        return Component.translatable(Util.makeDescriptionId("quest", quest) + "." + part);
    }

    public static MutableComponent talk(ResourceLocation quest, ResourceLocation npc) {
        return text(quest, "talk." + npc.getPath());
    }

    /** Une ligne par objectif, avec son avancement. */
    public static List<MutableComponent> objectives(ServerPlayer player, ResourceLocation id, Quest quest) {
        List<MutableComponent> lines = new ArrayList<>();
        for (int i = 0; i < quest.objectives().size(); i++) {
            QuestObjective objective = quest.objectives().get(i);
            int progress = QuestService.progress(player, id, quest, i);
            MutableComponent line = Component.translatable("cobblecopains.quest.objective.line",
                    objective.description(), progress, objective.count());
            lines.add(progress >= objective.count() ? line.withStyle(ChatFormatting.DARK_GREEN) : line);
        }
        return lines;
    }
}
