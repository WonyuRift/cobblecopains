package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.types.ElementalTypes;
import fr.cobblecopains.quest.Crops;
import fr.cobblecopains.quest.QuestObjective;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Tout ce qu'on peut choisir dans les formulaires d'une quête.
 *
 * @param pokemon les espèces, puis les types : voir {@link #TYPE}
 */
record Catalog(List<Choice> npcs, List<Choice> quests, List<Choice> items, List<Choice> species, List<Choice> pokemon,
               List<Choice> blocks, List<Choice> crops, List<Choice> biomes, List<Choice> dimensions) {
    /** Un type de Pokémon est proposé dans la même liste que les espèces, avec un identifiant comme {@code pokemon_type:fire}. */
    static final String TYPE = "pokemon_type";

    static Catalog of(List<Choice> npcs, List<Choice> quests) {
        List<Choice> species = Choice.species();
        Stream<Choice> types = ElementalTypes.all().stream().map(type -> Choice.of(typeId(type.getName().toLowerCase(Locale.ROOT)),
                Component.translatable("cobblecopains.pokemon.type", type.getDisplayName()).getString()));
        Minecraft minecraft = Minecraft.getInstance();
        return new Catalog(npcs, quests, Choice.items(), species, Stream.concat(species.stream(), types).toList(),
                blocks(block -> block != Blocks.AIR && !Crops.isCrop(block)), blocks(Crops::isCrop),
                sorted(minecraft.level.registryAccess().registryOrThrow(Registries.BIOME).keySet().stream()
                        .map(biome -> Choice.of(biome, QuestObjective.biomeName(biome).getString()))),
                sorted(minecraft.player.connection.levels().stream().map(ResourceKey::location)
                        .map(dimension -> Choice.of(dimension, QuestObjective.dimensionName(dimension).getString()))));
    }

    static ResourceLocation typeId(String type) {
        return ResourceLocation.fromNamespaceAndPath(TYPE, type);
    }

    /** Ce qu'un objectif de ce type peut viser. Vide s'il n'y a rien à choisir. */
    List<Choice> of(QuestObjective.Type type) {
        return switch (type) {
            case TALK, BATTLE -> npcs;
            case CAPTURE, EVOLVE, SHOW, DEFEAT -> pokemon;
            case ITEM, CRAFT -> items;
            case MINE -> blocks;
            case HARVEST -> crops;
            case BIOME -> biomes;
            case DIMENSION, PLACE -> dimensions;
            case FISH -> List.of();
        };
    }

    private static List<Choice> blocks(Predicate<Block> wanted) {
        return sorted(BuiltInRegistries.BLOCK.stream().filter(wanted).map(block -> {
            String label = block.getName().getString();
            return new Choice(BuiltInRegistries.BLOCK.getKey(block), label, new ItemStack(block), Choice.simplify(label));
        }));
    }

    private static List<Choice> sorted(Stream<Choice> choices) {
        return choices.sorted(Comparator.comparing(Choice::search)).toList();
    }
}
