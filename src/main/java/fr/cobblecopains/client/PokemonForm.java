package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.render.VaryingRenderableResolver;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Une forme d'un Pokémon : d'Alola, femelle, une lettre de Zarbi...
 *
 * @param aspects ce qui la distingue pour Cobblemon, vide pour la forme normale
 */
record PokemonForm(Component name, Set<String> aspects) {
    static final PokemonForm NORMAL = new PokemonForm(ClientWorkshop.text("look.normal"), Set.of());
    private static final String FEMALE = "female";

    /** Les formes que Cobblemon sait dessiner, la normale en premier. Les autres auraient la même image qu'elle. */
    static List<PokemonForm> of(Species species) {
        VaryingRenderableResolver models = VaryingModelRepository.INSTANCE.getVariations().get(species.getResourceIdentifier());
        Set<String> drawn = models == null ? Set.of()
                : models.getVariations().stream().flatMap(variation -> variation.getAspects().stream()).collect(Collectors.toSet());
        List<FormData> forms = species.getForms().stream().filter(form -> !form.getAspects().isEmpty() && drawn.containsAll(form.getAspects())).toList();
        List<String> names = forms.stream().map(form -> name(species, form)).toList();
        // Cobblemon donne le même nom à toutes les lettres de Zarbi
        boolean distinct = names.stream().distinct().count() == names.size();

        List<PokemonForm> found = new ArrayList<>(List.of(NORMAL));
        for (int i = 0; i < forms.size(); i++) {
            found.add(new PokemonForm(Component.literal(distinct ? names.get(i) : forms.get(i).getName()), Set.copyOf(forms.get(i).getAspects())));
        }
        if (drawn.contains(FEMALE) && forms.stream().map(FormData::getAspects).flatMap(Collection::stream).noneMatch(FEMALE::equals)) {
            found.add(new PokemonForm(ClientWorkshop.text("look.female"), Set.of(FEMALE)));
        }
        return found;
    }

    /** Le nom écrit dans le Pokédex de Cobblemon, s'il y en a un. */
    private static String name(Species species, FormData form) {
        Language language = Language.getInstance();
        String id = form.getName().toLowerCase(Locale.ROOT).replace("-", "");
        return Stream.of(species.getName().toLowerCase(Locale.ROOT) + "-" + id, id).map(key -> "cobblemon.ui.pokedex.info.form." + key)
                .filter(language::has).map(language::getOrDefault).filter(name -> !name.isBlank()).findFirst().orElse(form.getName());
    }
}
