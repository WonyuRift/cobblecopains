package fr.cobblecopains.attack;

import com.cobblemon.mod.common.api.battles.interpreter.BattleContext;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.battles.ActiveBattlePokemon;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Chaque demi-seconde, la météo et le champ de chaque combat partent vers ceux qui se battent, et vers les spectateurs
 * à {@link #SEEN} blocs au plus. Quand un combat voisin a une autre météo (ou un autre champ), les spectateurs ne voient ni l'un ni l'autre.
 */
public final class BattleWeather {
    /** Jusqu'où un spectateur voit la météo, depuis le milieu du combat. */
    public static final double SEEN = 10;
    /** La météo d'un légendaire (Kyogre, Groudon, Rayquaza, ou une Mer Primaire, une Terre Finale) couvre bien plus large. */
    public static final double LEGEND = 14;
    /** Les Pokémon dont la météo est légendaire, même lancée par un simple talent. */
    private static final Set<String> LEGENDS = Set.of("kyogre", "groudon", "rayquaza");
    private static int clock;

    private record Zone(PokemonBattle battle, Level level, Vec3 center, double spread, String weather, String terrain) { }

    private BattleWeather() { }

    public static void register(IEventBus bus) {
        bus.addListener(BattleWeather::tick);
    }

    private static void tick(ServerTickEvent.Post event) {
        if (++clock % 10 != 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<Zone> zones = new ArrayList<>();
        Set<UUID> done = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
            if (battle != null && !battle.getEnded() && done.add(battle.getBattleId())) {
                Zone zone = zone(battle);
                if (zone != null) {
                    zones.add(zone);
                }
            }
        }
        for (Zone zone : zones) {
            if (zone.weather.isEmpty() && zone.terrain.isEmpty()) {
                continue;
            }
            SkyPayload inside = new SkyPayload(zone.battle.getBattleId(), zone.center, (float) zone.spread, zone.weather, zone.terrain);
            for (ServerPlayer player : zone.battle.getPlayers()) {
                PacketDistributor.sendToPlayer(player, inside);
            }
            String weather = clash(zone, zones, true) ? "" : zone.weather;
            String terrain = clash(zone, zones, false) ? "" : zone.terrain;
            if (weather.isEmpty() && terrain.isEmpty()) {
                continue;
            }
            SkyPayload outside = new SkyPayload(zone.battle.getBattleId(), zone.center, (float) zone.spread, weather, terrain);
            for (UUID id : List.copyOf(zone.battle.getSpectators())) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null && player.level() == zone.level && player.position().distanceTo(zone.center) <= seen(zone)) {
                    PacketDistributor.sendToPlayer(player, outside);
                }
            }
        }
    }

    /** Le milieu du combat, entre les Pokémon sur le terrain. Null s'il n'y en a aucun. */
    private static Zone zone(PokemonBattle battle) {
        List<Vec3> spots = new ArrayList<>();
        Level level = null;
        for (ActiveBattlePokemon active : battle.getActivePokemon()) {
            BattlePokemon pokemon = active.getBattlePokemon();
            PokemonEntity entity = pokemon == null ? null : pokemon.getEntity();
            if (entity != null && !entity.isRemoved()) {
                spots.add(entity.position());
                level = entity.level();
            }
        }
        if (spots.isEmpty()) {
            return null;
        }
        Vec3 center = Vec3.ZERO;
        for (Vec3 spot : spots) {
            center = center.add(spot.scale(1.0 / spots.size()));
        }
        double spread = 0;
        for (Vec3 spot : spots) {
            spread = Math.max(spread, spot.subtract(center).horizontalDistance());
        }
        return new Zone(battle, level, center, spread, first(battle, BattleContext.Type.WEATHER), first(battle, BattleContext.Type.TERRAIN));
    }

    /** Le nom de ce qui est en place, en minuscules et sans espaces, ou vide. */
    private static String first(PokemonBattle battle, BattleContext.Type type) {
        try {
            Collection<BattleContext> found = battle.getContextManager().get(type);
            if (found != null) {
                for (BattleContext context : List.copyOf(found)) {
                    String id = context.getId().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
                    return type == BattleContext.Type.WEATHER && legend(context.getOrigin()) ? id + "legend" : id;
                }
            }
        } catch (RuntimeException ignored) {
            // Le combat change pendant qu'on le lit : on verra à la prochaine demi-seconde
        }
        return "";
    }

    /** Vrai si ce Pokémon est Kyogre, Groudon ou Rayquaza (sous n'importe quelle forme). */
    private static boolean legend(BattlePokemon origin) {
        try {
            return origin != null && LEGENDS.contains(origin.getOriginalPokemon().getSpecies().getName().toLowerCase(Locale.ROOT));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** Jusqu'où cette météo se voit. */
    private static double seen(Zone zone) {
        String weather = zone.weather;
        return weather.contains("legend") || weather.contains("desolate") || weather.contains("primordial") || weather.contains("delta") ? LEGEND : SEEN;
    }

    /** Vrai si un combat voisin a une autre météo (ou un autre champ) : leurs zones se chevauchent. */
    private static boolean clash(Zone zone, List<Zone> zones, boolean weather) {
        String mine = weather ? zone.weather : zone.terrain;
        if (mine.isEmpty()) {
            return false;
        }
        for (Zone other : zones) {
            String theirs = weather ? other.weather : other.terrain;
            if (other != zone && other.level == zone.level && !theirs.isEmpty() && !theirs.equals(mine) && other.center.distanceTo(zone.center) < seen(zone) + seen(other)) {
                return true;
            }
        }
        return false;
    }
}
