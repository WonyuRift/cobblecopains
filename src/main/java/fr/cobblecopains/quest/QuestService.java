package fr.cobblecopains.quest;

import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Les règles des quêtes : commencer, avancer, rendre. Cette classe ne sait pas comment les quêtes sont affichées,
 * pour pouvoir changer l'affichage (dialogue, livre, menu) sans la modifier.
 */
public final class QuestService {
    public enum State {
        /** Une quête demandée avant celle-ci n'est pas terminée. */
        LOCKED,
        AVAILABLE,
        ACTIVE,
        /** Tous les objectifs sont remplis, il reste à voir le PNJ. */
        READY,
        COMPLETED
    }

    private QuestService() {
    }

    public static QuestLog log(ServerPlayer player) {
        return player.getData(ModAttachments.QUEST_LOG);
    }

    public static State state(ServerPlayer player, ResourceLocation id, Quest quest) {
        QuestLog log = log(player);
        if (log.active().contains(id)) {
            return isReady(player, id, quest) ? State.READY : State.ACTIVE;
        }
        if (log.completed().contains(id)) {
            return State.COMPLETED;
        }
        return log.completed().containsAll(quest.requires()) ? State.AVAILABLE : State.LOCKED;
    }

    public static int progress(ServerPlayer player, ResourceLocation id, Quest quest, int objective) {
        return quest.objectives().get(objective).progress(player, log(player).get(id, objective));
    }

    /** @return faux si le joueur ne peut pas commencer cette quête */
    public static boolean start(ServerPlayer player, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        if (quest == null || state(player, id, quest) != State.AVAILABLE) {
            return false;
        }
        begin(player, id);
        return true;
    }

    /** Commence ou recommence une quête sans vérifier les conditions, pour les tests. */
    public static boolean forceStart(ServerPlayer player, ResourceLocation id) {
        if (QuestManager.get(id) == null) {
            return false;
        }
        reset(player, id);
        begin(player, id);
        return true;
    }

    public static void reset(ServerPlayer player, ResourceLocation id) {
        log(player).forget(id);
    }

    /**
     * Fait avancer d'un cran tous les objectifs concernés par une action du joueur.
     *
     * @return les quêtes qui ont avancé
     */
    public static List<ResourceLocation> advance(ServerPlayer player, Predicate<QuestObjective> concerned) {
        QuestLog log = log(player);
        List<ResourceLocation> advanced = new ArrayList<>();
        for (ResourceLocation id : List.copyOf(log.active())) {
            Quest quest = QuestManager.get(id);
            if (quest == null) {
                continue;
            }
            for (int i = 0; i < quest.objectives().size(); i++) {
                QuestObjective objective = quest.objectives().get(i);
                int saved = log.get(id, i);
                if (saved < objective.count() && concerned.test(objective)) {
                    log.set(id, i, saved + 1);
                    if (!advanced.contains(id)) {
                        advanced.add(id);
                    }
                    notifyProgress(player, id, objective, saved + 1);
                }
            }
            if (advanced.contains(id) && isReady(player, id, quest)) {
                player.sendSystemMessage(Component.translatable("cobblecopains.quest.ready",
                        QuestTexts.title(id), NpcNames.of(quest.npc())).withStyle(ChatFormatting.GREEN));
            }
        }
        return advanced;
    }

    /** @return faux si les objectifs ne sont pas tous remplis */
    public static boolean turnIn(ServerPlayer player, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        if (quest == null || state(player, id, quest) != State.READY) {
            return false;
        }
        quest.objectives().forEach(objective -> objective.onTurnIn(player));
        // Avant la récompense, pour ne jamais pouvoir la recevoir deux fois
        log(player).complete(id);
        for (ItemStack reward : quest.rewards()) {
            player.getInventory().placeItemBackInInventory(reward.copy());
        }
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.0F);
        player.sendSystemMessage(Component.translatable("cobblecopains.quest.completed", QuestTexts.title(id))
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static void begin(ServerPlayer player, ResourceLocation id) {
        log(player).start(id);
        player.sendSystemMessage(Component.translatable("cobblecopains.quest.started", QuestTexts.title(id))
                .withStyle(ChatFormatting.GOLD));
    }

    private static boolean isReady(ServerPlayer player, ResourceLocation id, Quest quest) {
        for (int i = 0; i < quest.objectives().size(); i++) {
            if (progress(player, id, quest, i) < quest.objectives().get(i).count()) {
                return false;
            }
        }
        return true;
    }

    private static void notifyProgress(ServerPlayer player, ResourceLocation id, QuestObjective objective, int progress) {
        player.displayClientMessage(Component.translatable("cobblecopains.quest.progress", QuestTexts.title(id),
                Component.translatable("cobblecopains.quest.objective.line", objective.description(), progress, objective.count())), true);
    }
}
