package fr.cobblecopains.quest;

import net.minecraft.network.chat.Component;

/**
 * Une erreur dans une quête, souvent un nom mal écrit.
 *
 * @param key   la fin de la clé de traduction {@code cobblecopains.workshop.error.*}
 * @param value ce qui est faux
 */
public record QuestProblem(String key, String value) {
    public Component message() {
        return Component.translatable("cobblecopains.workshop.error." + key, value);
    }
}
