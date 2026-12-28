package fr.cobblecopains.attack;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** En combat, un Pokémon garde le corps tourné vers son adversaire, même quand une attaque le bouscule. */
public final class BattleFacing {
    private BattleFacing() { }

    public static void register(IEventBus bus) {
        bus.addListener(BattleFacing::tick);
    }

    private static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof PokemonEntity pokemon && !pokemon.level().isClientSide() && pokemon.isBattling()) {
            // Cobblemon tourne la tête puis le corps vers l'adversaire, mais laisse le lacet là où le Pokémon marchait avant.
            // Or un client qui le croit en mouvement remet son corps sur ce lacet : il se retrouverait de dos ou de côté.
            pokemon.setYRot(pokemon.yBodyRot);
        }
    }
}
