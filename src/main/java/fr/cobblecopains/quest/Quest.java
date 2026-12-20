package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Une quête, lue dans {@code data/cobblecopains/quests}. Ses textes sont dans les fichiers de langue : voir {@link QuestTexts}.
 *
 * @param npc        le PNJ qui donne la quête et la récompense
 * @param requires   les quêtes à terminer avant celle-ci
 * @param objectives ce qu'il faut faire, dans n'importe quel ordre
 * @param rewards    les objets reçus à la fin
 */
public record Quest(ResourceLocation npc, List<ResourceLocation> requires, List<QuestObjective> objectives, List<ItemStack> rewards) {
    public static final Codec<Quest> CODEC = RecordCodecBuilder.<Quest>create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("npc").forGetter(Quest::npc),
            ResourceLocation.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::requires),
            QuestObjective.CODEC.listOf().fieldOf("objectives").forGetter(Quest::objectives),
            ItemStack.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Quest::rewards)
    ).apply(instance, Quest::new)).validate(Quest::validate);

    private static DataResult<Quest> validate(Quest quest) {
        if (quest.objectives.isEmpty()) {
            return DataResult.error(() -> "Il faut au moins un objectif");
        }
        // Deux objectifs sur le même objet compteraient deux fois le même inventaire
        Set<Item> items = new HashSet<>();
        for (QuestObjective objective : quest.objectives) {
            if (objective instanceof QuestObjective.Bring bring && !items.add(bring.item())) {
                return DataResult.error(() -> "L'objet " + bring.item() + " est demandé par deux objectifs");
            }
        }
        return DataResult.success(quest);
    }
}
