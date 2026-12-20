package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.api.types.ElementalTypes;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * Les Pokémon qui comptent pour un objectif. Un filtre vide les accepte tous.
 *
 * @param type  un type de Pokémon, comme {@code fire}
 * @param shiny vrai pour n'accepter que les chromatiques
 */
public record PokemonFilter(Optional<ResourceLocation> species, Optional<String> type, boolean shiny) {
    public static final PokemonFilter ANY = new PokemonFilter(Optional.empty(), Optional.empty(), false);

    static final MapCodec<PokemonFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("species").forGetter(PokemonFilter::species),
            Codec.STRING.optionalFieldOf("pokemon_type").forGetter(PokemonFilter::type),
            Codec.BOOL.optionalFieldOf("shiny", false).forGetter(PokemonFilter::shiny)
    ).apply(instance, PokemonFilter::new));

    public static PokemonFilter ofSpecies(ResourceLocation species) {
        return new PokemonFilter(Optional.of(species), Optional.empty(), false);
    }

    public boolean accepts(Pokemon pokemon) {
        if (shiny && !pokemon.getShiny() || species.isPresent() && !species.get().equals(pokemon.getSpecies().getResourceIdentifier())) {
            return false;
        }
        if (type.isEmpty()) {
            return true;
        }
        ElementalType wanted = ElementalTypes.get(type.get());
        for (ElementalType own : pokemon.getTypes()) {
            if (own == wanted) {
                return true;
            }
        }
        return false;
    }

    /** Ce qui distingue ce filtre d'un autre. Vide s'il accepte tout. */
    String key() {
        return species.map(id -> "/" + id).orElse("") + type.map(name -> "/type:" + name).orElse("") + (shiny ? "/shiny" : "");
    }

    /** Par exemple « Pikachu », « Pokémon de type Eau » ou « Pokémon chromatique ». */
    public MutableComponent describe() {
        if (species.isEmpty() && type.isEmpty()) {
            return Component.translatable(shiny ? "cobblecopains.pokemon.any_shiny" : "cobblecopains.pokemon.any");
        }
        MutableComponent name = species.map(PokemonFilter::speciesName)
                .orElseGet(() -> Component.translatable("cobblecopains.pokemon.type", typeName(type.orElseThrow())));
        return shiny ? Component.translatable("cobblecopains.pokemon.shiny", name) : name;
    }

    Optional<QuestProblem> problem() {
        if (species.isPresent() && PokemonSpecies.getByIdentifier(species.get()) == null) {
            return Optional.of(new QuestProblem("unknown_species", species.get().toString()));
        }
        if (type.isPresent() && ElementalTypes.get(type.get()) == null) {
            return Optional.of(new QuestProblem("unknown_type", type.get()));
        }
        return Optional.empty();
    }

    public static MutableComponent speciesName(ResourceLocation id) {
        Species found = PokemonSpecies.getByIdentifier(id);
        return found != null ? found.getTranslatedName() : Component.literal(id.toString());
    }

    private static MutableComponent typeName(String name) {
        ElementalType found = ElementalTypes.get(name);
        return found != null ? found.getDisplayName().copy() : Component.literal(name);
    }
}
