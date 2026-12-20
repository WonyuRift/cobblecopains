package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.text.LocalizedText;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Une quête. Elle vient d'un fichier du mod, dans {@code data/cobblecopains/quests}, ou de l'atelier, en jeu.
 *
 * @param npc        le PNJ qui donne la quête et la récompense
 * @param requires   les quêtes à terminer avant celle-ci
 * @param objectives ce qu'il faut faire, dans n'importe quel ordre
 * @param rewards    les objets reçus à la fin
 * @param texts      les textes écrits en jeu. Sans eux, ils viennent des fichiers de langue : voir {@link QuestTexts}
 */
public record Quest(ResourceLocation npc, List<ResourceLocation> requires, List<QuestObjective> objectives,
                    List<ItemStack> rewards, Optional<Texts> texts) {
    private static final Codec<Quest> UNCHECKED_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("npc").forGetter(Quest::npc),
            ResourceLocation.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::requires),
            QuestObjective.CODEC.listOf().fieldOf("objectives").forGetter(Quest::objectives),
            ItemStack.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Quest::rewards),
            Texts.CODEC.optionalFieldOf("texts").forGetter(Quest::texts)
    ).apply(instance, Quest::new));
    public static final Codec<Quest> CODEC = UNCHECKED_CODEC.validate(Quest::validate);
    /** Sans vérification : une quête mal remplie doit donner un message à son auteur, pas le déconnecter. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Quest> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(UNCHECKED_CODEC);

    /** Seuls {@code title} et {@code offer} sont nécessaires, les autres ont une phrase par défaut. */
    public record Texts(LocalizedText title, LocalizedText offer, LocalizedText progress, LocalizedText done) {
        static final Codec<Texts> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LocalizedText.CODEC.fieldOf("title").forGetter(Texts::title),
                LocalizedText.CODEC.fieldOf("offer").forGetter(Texts::offer),
                LocalizedText.CODEC.optionalFieldOf("progress", LocalizedText.EMPTY).forGetter(Texts::progress),
                LocalizedText.CODEC.optionalFieldOf("done", LocalizedText.EMPTY).forGetter(Texts::done)
        ).apply(instance, Texts::new));
    }

    /** Deux objectifs identiques avanceraient toujours ensemble, et compteraient deux fois les mêmes objets. */
    public boolean hasSameObjectiveTwice() {
        Set<String> keys = new HashSet<>();
        return !objectives.stream().allMatch(objective -> keys.add(objective.key()));
    }

    private static DataResult<Quest> validate(Quest quest) {
        if (quest.objectives.isEmpty()) {
            return DataResult.error(() -> "Il faut au moins un objectif");
        }
        if (quest.hasSameObjectiveTwice()) {
            return DataResult.error(() -> "Le même objectif est demandé deux fois");
        }
        return DataResult.success(quest);
    }
}
