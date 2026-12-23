package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import fr.cobblecopains.npc.NpcLook;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Une proposition de {@link SuggestBox}. On la trouve par son nom dans la langue du jeu ou par son identifiant. */
record Choice(ResourceLocation id, String label, ItemStack icon, String search) {
    static Choice of(ResourceLocation id, String label) {
        return new Choice(id, label, ItemStack.EMPTY, simplify(label));
    }

    static List<Choice> items() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(item -> {
            String label = item.getDescription().getString();
            return new Choice(BuiltInRegistries.ITEM.getKey(item), label, new ItemStack(item), simplify(label));
        }).sorted(Comparator.comparing(Choice::search)).toList();
    }

    static List<Choice> creatures() {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(NpcLook::isCreature).map(type -> {
            String label = type.getDescription().getString();
            SpawnEggItem egg = SpawnEggItem.byId(type);
            return new Choice(EntityType.getKey(type), label, egg == null ? ItemStack.EMPTY : new ItemStack(egg), simplify(label));
        }).sorted(Comparator.comparing(Choice::search)).toList();
    }

    static List<Choice> species() {
        return PokemonSpecies.getImplemented().stream()
                .map(species -> of(species.getResourceIdentifier(), species.getTranslatedName().getString()))
                .sorted(Comparator.comparing(Choice::search)).toList();
    }

    /** Sans majuscule ni accent : « elekid » trouve « Élekid ». */
    static String simplify(String text) {
        return Normalizer.normalize(text.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    boolean isNamed(String simplified) {
        return search.equals(simplified) || id.getPath().equals(simplified) || id.toString().equals(simplified);
    }

    boolean contains(String simplified) {
        return search.contains(simplified) || id.toString().contains(simplified);
    }

    boolean startsWith(String simplified) {
        return search.startsWith(simplified) || id.getPath().startsWith(simplified);
    }
}
