package fr.cobblecopains.client;

import fr.cobblecopains.quest.Journal;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Les quêtes du joueur, côté jeu du joueur. Le serveur les envoie à chaque changement. */
public final class ClientJournal {
    private static Journal journal = Journal.EMPTY;
    /** Les secondes passées depuis la dernière réception, pour décompter les temps limités. */
    private static int ticks;

    private ClientJournal() {
    }

    public static void receive(Journal received) {
        journal = received;
        ticks = 0;
        if (Minecraft.getInstance().screen instanceof JournalScreen screen) {
            screen.refresh();
        }
    }

    static void clear() {
        journal = Journal.EMPTY;
    }

    static void tick() {
        // En solo, le temps de la quête s'arrête aussi quand le jeu est en pause
        if (!Minecraft.getInstance().isPaused()) {
            ticks++;
        }
    }

    static Journal get() {
        return journal;
    }

    static Optional<Journal.Entry> tracked() {
        return journal.tracked().flatMap(ClientJournal::find);
    }

    static Optional<Journal.Entry> find(@Nullable ResourceLocation quest) {
        return journal.active().stream().filter(entry -> entry.id().equals(quest)).findFirst();
    }

    /** « 4:05 », ou rien si le temps n'est pas limité. */
    static Optional<Component> timeLeft(Journal.Entry entry) {
        if (entry.secondsLeft() < 0) {
            return Optional.empty();
        }
        int seconds = Math.max(entry.secondsLeft() - ticks / 20, 0);
        return Optional.of(Component.literal(String.format("%d:%02d", seconds / 60, seconds % 60)));
    }
}
