package fr.cobblecopains.quest;

import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Les règles des quêtes : commencer, avancer, changer d'étape, finir. Cette classe ne sait pas comment les quêtes sont
 * affichées, pour pouvoir changer l'affichage (dialogue, livre, menu) sans la modifier.
 */
public final class QuestService {
    public static final int NO_CHOICE = -1;

    /** L'heure, remplacée dans les tests. */
    static InstantSource clock = InstantSource.system();

    public enum State {
        /** Une quête demandée avant celle-ci n'est pas terminée. */
        LOCKED,
        AVAILABLE,
        ACTIVE,
        /** Les objectifs de l'étape sont remplis. */
        READY,
        /** Terminée, mais on pourra la refaire demain ou la semaine prochaine. */
        WAITING,
        COMPLETED
    }

    private QuestService() {
    }

    public static QuestLog log(ServerPlayer player) {
        return player.getData(ModAttachments.QUEST_LOG);
    }

    public static State state(ServerPlayer player, ResourceLocation id, Quest quest) {
        QuestLog log = log(player);
        QuestLog.Active active = log.get(id);
        if (active != null) {
            return isReady(player, quest, active) ? State.READY : State.ACTIVE;
        }
        if (log.completed().contains(id) && !isBack(quest.rules().repeat(), log.completedAt(id))) {
            return quest.rules().repeat() == Quest.Repeat.NEVER ? State.COMPLETED : State.WAITING;
        }
        return log.completed().containsAll(quest.requires()) ? State.AVAILABLE : State.LOCKED;
    }

    /** La position de l'étape en cours, à partir de 0. */
    public static int stepIndex(ServerPlayer player, ResourceLocation id, Quest quest) {
        QuestLog.Active active = log(player).get(id);
        return active == null ? 0 : Math.min(active.step(), quest.steps().size() - 1);
    }

    public static Quest.Step step(ServerPlayer player, ResourceLocation id, Quest quest) {
        return quest.step(stepIndex(player, id, quest));
    }

    public static int progress(ServerPlayer player, ResourceLocation id, QuestObjective objective) {
        QuestLog.Active active = log(player).get(id);
        return objective.progress(player, active == null ? 0 : active.get(objective));
    }

    /**
     * Commence une quête. Une quête de groupe commence aussi pour les autres membres connectés qui peuvent la faire.
     *
     * @return faux si le joueur ne peut pas commencer cette quête
     */
    public static boolean start(ServerPlayer player, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        if (quest == null || state(player, id, quest) != State.AVAILABLE) {
            return false;
        }
        int needed = quest.rules().group();
        List<ServerPlayer> group = needed > 0 ? QuestGroups.online(player) : List.of(player);
        List<ServerPlayer> starting = group.stream().filter(member -> state(member, id, quest) == State.AVAILABLE).toList();
        long alreadyStarted = group.stream().filter(member -> log(member).active().contains(id)).count();
        if (starting.size() + alreadyStarted < needed) {
            player.sendSystemMessage(Component.translatable("cobblecopains.quest.group_needed", needed).withStyle(ChatFormatting.RED));
            return false;
        }
        for (ServerPlayer member : starting) {
            begin(member, id, quest, member == player
                    ? Component.translatable("cobblecopains.quest.started", QuestTexts.title(member, id))
                    : Component.translatable("cobblecopains.quest.started_by", player.getDisplayName(), QuestTexts.title(member, id)));
            catchUp(member, id, quest);
        }
        continueAlone(player, id, quest);
        return true;
    }

    /** Commence ou recommence une quête sans vérifier les conditions, pour les tests. */
    public static boolean forceStart(ServerPlayer player, ResourceLocation id) {
        Quest quest = QuestManager.get(id);
        if (quest == null) {
            return false;
        }
        reset(player, id);
        begin(player, id, quest, Component.translatable("cobblecopains.quest.started", QuestTexts.title(player, id)));
        continueAlone(player, id, quest);
        return true;
    }

    public static void reset(ServerPlayer player, ResourceLocation id) {
        log(player).forget(id);
    }

    public static boolean abandon(ServerPlayer player, ResourceLocation id) {
        if (!log(player).active().contains(id)) {
            return false;
        }
        Component title = QuestTexts.title(player, id);
        log(player).stop(id);
        player.sendSystemMessage(Component.translatable("cobblecopains.quest.abandoned", title));
        return true;
    }

    /** Montre cette quête à l'écran, ou aucune. */
    public static boolean track(ServerPlayer player, Optional<ResourceLocation> id) {
        if (id.isPresent() && !log(player).active().contains(id.get())) {
            return false;
        }
        log(player).track(id.orElse(null));
        return true;
    }

    /**
     * Fait avancer tous les objectifs concernés par une action du joueur.
     *
     * @return les quêtes qui ont avancé
     */
    public static List<ResourceLocation> advance(ServerPlayer player, int amount, Predicate<QuestObjective> concerned) {
        List<ResourceLocation> advanced = new ArrayList<>();
        for (ResourceLocation id : List.copyOf(log(player).active())) {
            Quest quest = QuestManager.get(id);
            if (quest == null) {
                continue;
            }
            List<QuestObjective> done = step(player, id, quest).objectives().stream()
                    .filter(objective -> progress(player, id, objective) < objective.count() && concerned.test(objective)).toList();
            if (done.isEmpty()) {
                continue;
            }
            advanced.add(id);
            List<ServerPlayer> companions = companions(player, id, quest);
            for (ServerPlayer member : companions) {
                for (QuestObjective objective : done) {
                    QuestLog.Active active = log(member).get(id);
                    active.set(objective, Math.min(active.get(objective) + amount, objective.count()));
                    notifyProgress(member, id, objective);
                }
            }
            if (!continueAlone(player, id, quest)) {
                companions.forEach(member -> notifyReady(member, id, quest));
            }
        }
        return advanced;
    }

    /**
     * Termine l'étape en cours, avec le PNJ. Dans une quête de groupe, tout le groupe passe à la suite.
     *
     * @param choice la position de la réponse du joueur, ou {@link #NO_CHOICE}
     * @return faux si les objectifs ne sont pas tous remplis
     */
    public static boolean finishStep(ServerPlayer player, ResourceLocation id, int choice) {
        Quest quest = QuestManager.get(id);
        if (quest == null || state(player, id, quest) != State.READY) {
            return false;
        }
        int choices = step(player, id, quest).choices().size();
        if (choices == 0 ? choice != NO_CHOICE : choice < 0 || choice >= choices) {
            return false;
        }
        finish(player, id, quest, choice);
        return true;
    }

    /** À appeler chaque seconde, pour les temps limités et les endroits à atteindre. */
    public static void tick(ServerPlayer player) {
        for (ResourceLocation id : List.copyOf(log(player).active())) {
            Quest quest = QuestManager.get(id);
            QuestLog.Active active = log(player).get(id);
            if (quest == null || active == null) {
                continue;
            }
            if (active.tickSecond()) {
                log(player).stop(id);
                sound(player, SoundEvents.VILLAGER_NO);
                player.sendSystemMessage(Component.translatable("cobblecopains.quest.too_late", QuestTexts.title(player, id),
                        NpcNames.of(quest.npc())).withStyle(ChatFormatting.RED));
            } else {
                // Des objets ramassés ou un Pokémon dans l'équipe ne préviennent pas : on regarde
                continueAlone(player, id, quest);
            }
        }
        advance(player, 1, objective -> objective.isReachedBy(player));
    }

    /** À appeler quand un joueur rejoint un groupe ou se reconnecte : il retrouve l'avancement des autres. */
    public static void joinGroup(ServerPlayer player) {
        for (ResourceLocation id : log(player).active()) {
            Quest quest = QuestManager.get(id);
            if (quest != null) {
                catchUp(player, id, quest);
            }
        }
    }

    private static void catchUp(ServerPlayer player, ResourceLocation id, Quest quest) {
        if (quest.rules().group() == 0) {
            return;
        }
        for (ServerPlayer member : QuestGroups.online(player)) {
            QuestLog.Active own = log(player).get(id);
            QuestLog.Active other = log(member).get(id);
            if (member == player || other == null || other.step() < own.step()) {
                continue;
            }
            if (other.step() > own.step()) {
                log(player).start(id, other.copy());
                continue;
            }
            for (QuestObjective objective : quest.step(own.step()).objectives()) {
                own.set(objective, Math.max(own.get(objective), other.get(objective)));
            }
        }
    }

    private static void begin(ServerPlayer player, ResourceLocation id, Quest quest, Component message) {
        int minutes = quest.rules().minutes();
        log(player).start(id, new QuestLog.Active(minutes > 0 ? minutes * 60 : -1));
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GOLD));
    }

    /** Passe à la suite si l'étape est finie et n'attend pas de PNJ. */
    private static boolean continueAlone(ServerPlayer player, ResourceLocation id, Quest quest) {
        if (state(player, id, quest) != State.READY || !step(player, id, quest).auto()) {
            return false;
        }
        finish(player, id, quest, NO_CHOICE);
        return true;
    }

    private static void finish(ServerPlayer player, ResourceLocation id, Quest quest, int choice) {
        int index = stepIndex(player, id, quest);
        Quest.Step step = quest.step(index);
        Quest.Choice chosen = choice == NO_CHOICE ? null : step.choices().get(choice);
        int next = quest.after(index, chosen != null ? chosen.next() : step.next());
        List<ServerPlayer> companions = companions(player, id, quest);

        step.objectives().forEach(objective -> objective.onTurnIn(player));
        for (ServerPlayer member : companions) {
            if (step.auto()) {
                QuestTexts.told(member, id, index).ifPresent(member::sendSystemMessage);
            }
            // Les récompenses viennent après, pour ne jamais pouvoir les recevoir deux fois
            if (next < quest.steps().size()) {
                log(member).get(id).moveTo(next, choice);
                notifyStep(member, id, quest);
            } else {
                complete(member, id, quest);
            }
            if (chosen != null) {
                chosen.rewards().forEach(reward -> reward.give(member));
            }
        }
        if (next < quest.steps().size()) {
            continueAlone(player, id, quest);
        }
    }

    private static void complete(ServerPlayer player, ResourceLocation id, Quest quest) {
        log(player).complete(id, clock.millis());
        quest.rewards().forEach(reward -> reward.give(player));
        sound(player, SoundEvents.PLAYER_LEVELUP);
        player.sendSystemMessage(Component.translatable("cobblecopains.quest.completed", QuestTexts.title(player, id))
                .withStyle(ChatFormatting.GOLD));
    }

    /** Ce joueur, et les membres connectés de son groupe qui en sont à la même étape. */
    private static List<ServerPlayer> companions(ServerPlayer player, ResourceLocation id, Quest quest) {
        if (quest.rules().group() == 0) {
            return List.of(player);
        }
        int step = stepIndex(player, id, quest);
        return QuestGroups.online(player).stream()
                .filter(member -> log(member).active().contains(id) && stepIndex(member, id, quest) == step).toList();
    }

    private static boolean isReady(ServerPlayer player, Quest quest, QuestLog.Active active) {
        return quest.step(active.step()).objectives().stream()
                .allMatch(objective -> objective.progress(player, active.get(objective)) >= objective.count());
    }

    /** Vrai si une quête terminée à cette date peut être refaite. */
    private static boolean isBack(Quest.Repeat repeat, long completedAt) {
        LocalDate then = day(Instant.ofEpochMilli(completedAt));
        LocalDate today = day(clock.instant());
        return switch (repeat) {
            case NEVER -> false;
            case ALWAYS -> true;
            case DAILY -> today.isAfter(then);
            case WEEKLY -> monday(today).isAfter(monday(then));
        };
    }

    private static LocalDate day(Instant instant) {
        return LocalDate.ofInstant(instant, ZoneId.systemDefault());
    }

    private static LocalDate monday(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static void notifyProgress(ServerPlayer player, ResourceLocation id, QuestObjective objective) {
        player.displayClientMessage(Component.translatable("cobblecopains.quest.progress", QuestTexts.title(player, id),
                QuestTexts.line(player, id, objective)), true);
    }

    private static void notifyReady(ServerPlayer player, ResourceLocation id, Quest quest) {
        if (state(player, id, quest) == State.READY) {
            quest.endNpc(step(player, id, quest)).ifPresent(npc -> player.sendSystemMessage(Component.translatable(
                    "cobblecopains.quest.ready", QuestTexts.title(player, id), NpcNames.of(npc)).withStyle(ChatFormatting.GREEN)));
        }
    }

    private static void notifyStep(ServerPlayer player, ResourceLocation id, Quest quest) {
        sound(player, SoundEvents.EXPERIENCE_ORB_PICKUP);
        if (!step(player, id, quest).objectives().isEmpty()) {
            player.sendSystemMessage(Component.translatable("cobblecopains.quest.next_step", QuestTexts.title(player, id))
                    .withStyle(ChatFormatting.GOLD));
            QuestTexts.objectives(player, id, quest).forEach(player::sendSystemMessage);
        }
    }

    private static void sound(ServerPlayer player, SoundEvent sound) {
        player.playNotifySound(sound, SoundSource.PLAYERS, 0.6F, 1.0F);
    }
}
