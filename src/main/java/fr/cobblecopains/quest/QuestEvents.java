package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.function.Consumer;

/** Relie le moteur de quêtes à ce qui se passe en jeu. */
public final class QuestEvents {
    private QuestEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((AddReloadListenerEvent event) -> event.addListener(new QuestManager()));
        gameBus.addListener((RegisterCommandsEvent event) -> QuestCommand.register(event.getDispatcher()));
        gameBus.addListener((ServerStartedEvent event) -> QuestManager.logProblems());
        gameBus.addListener((OnDatapackSyncEvent event) -> {
            // Sans joueur précis, l'événement vient de /reload
            if (event.getPlayer() == null) {
                QuestManager.logProblems();
            }
        });

        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (Consumer<PokemonCapturedEvent>) QuestEvents::onCapture);
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) QuestEvents::onVictory);
    }

    private static void onCapture(PokemonCapturedEvent event) {
        ResourceLocation species = event.getPokemon().getSpecies().getResourceIdentifier();
        QuestService.advance(event.getPlayer(),
                objective -> objective instanceof QuestObjective.Capture capture && capture.accepts(species));
    }

    private static void onVictory(BattleVictoryEvent event) {
        // Capturer le Pokémon adverse termine aussi le combat, mais ce n'est pas une victoire
        if (event.getWasWildCapture()) {
            return;
        }
        for (BattleActor winner : event.getWinners()) {
            ServerPlayer player = winner instanceof PlayerBattleActor actor ? actor.getEntity() : null;
            if (player != null) {
                QuestService.advance(player, objective -> objective instanceof QuestObjective.Battle);
            }
        }
    }
}
