package fr.cobblecopains.integration;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import fr.cobblecopains.Cobblecopains;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Point d'entrée pour tout ce qui utilise l'API de Cobblemon. */
public final class CobblemonIntegration {
    private CobblemonIntegration() {
    }

    public static void onServerStarted(ServerStartedEvent event) {
        Cobblecopains.LOGGER.info("Cobblemon est prêt : {} espèces chargées", PokemonSpecies.getSpecies().size());
    }
}
