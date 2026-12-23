package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ActiveClientBattlePokemon;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import com.cobblemon.mod.common.client.battle.ClientBattleActor;
import com.cobblemon.mod.common.client.battle.ClientBattlePokemon;
import com.cobblemon.mod.common.client.battle.ClientBattleSide;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import fr.cobblecopains.client.attack.Nudge;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;

/**
 * Filme le combat au lieu de rester dans les yeux du joueur.
 * Seule l'image change : le joueur ne bouge pas, et le serveur n'en sait rien.
 */
public final class BattleCamera {
    /** Les vues, dans l'ordre du bouton. */
    public enum View {
        /** Les yeux du joueur, comme sans le mod. */
        NORMAL,
        /** Derrière le Pokémon du joueur. */
        BATTLE,
        /** Pareil, mais la caméra change de plan à chaque attaque. */
        CINEMA
    }

    /** Ce que la caméra doit montrer. Le joueur est caché quand il se trouve devant l'objectif. */
    public record Pose(Vec3 eye, float yaw, float pitch, boolean showPlayer) {}

    public static final ModConfigSpec CONFIG;
    static final ModConfigSpec.EnumValue<View> VIEW;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        VIEW = builder.comment("La caméra pendant les combats. Le bouton de l'interface de combat change ce réglage.")
                .defineEnum("battle_camera", View.NORMAL);
        CONFIG = builder.build();
    }

    /** Durée du passage entre les yeux du joueur et la caméra, en secondes. */
    private static final float BLEND_TIME = 0.6F;
    /** L'attaquant en gros plan. Les attaques de Cobblemon touchent au bout de 1,2 seconde. */
    private static final double CLOSE_UP_TIME = 0.9;
    /** Au-delà, l'attaque est sûrement finie. */
    private static final double ATTACK_TIME = 15;
    /** En dessous, un saut est trop petit pour que la caméra le suive : elle ne tressaute pas à chaque élan. */
    private static final double RISE_FROM = 0.6;

    /** La place que prend un camp du combat. {@code rise} : de combien il est monté dans les airs, pendant un saut par exemple. */
    private record Team(Vec3 feet, double height, double width, double rise) {
        Vec3 at(double part) {
            return feet.add(0, height * part + rise, 0);
        }

        double size() {
            return Math.clamp(Math.max(height, width * 0.8), 0.5, 8);
        }
    }

    /** Un plan : d'où part la vue pour chercher les murs, où se met la caméra et ce qu'elle regarde. */
    private record Shot(Vec3 from, Vec3 eye, Vec3 target) {}

    private enum Kind { BACK, CLOSE_UP, WIDE }

    @Nullable
    private static Team mine;
    @Nullable
    private static Team theirs;
    @Nullable
    private static Shot current;
    private static Kind kind = Kind.BACK;
    /** 1 si la caméra est à droite de l'axe du combat, -1 si elle est à gauche. */
    private static double side = 1;
    /** La place de chaque Pokémon du combat. */
    private static final List<AABB> fighters = new ArrayList<>();
    private static float blend;
    private static long lastFrame;

    private static boolean attackerIsMine;
    @Nullable
    private static UUID attackerId;
    /** L'attaquant seul, même si son camp a deux Pokémon. */
    @Nullable
    private static Team attacker;
    /** Début de l'attaque en cours, ou 0. */
    private static long attackStart;

    /** Jusqu'où l'attaque en cours monte dans le ciel, en blocs au-dessus du sol, et jusqu'à quand. */
    private static double sky;
    private static long skyUntil;

    /** Ce que le joueur a changé à la souris. */
    private static double turn;
    private static double tilt;
    private static double zoom = 1;

    private BattleCamera() {}

    static void nextView() {
        View[] views = View.values();
        VIEW.set(views[(VIEW.get().ordinal() + 1) % views.length]);
        VIEW.save();
        resetMouse();
    }

    /** Appelé à chaque image, quand Minecraft a placé sa caméra. Renvoie {@code null} s'il ne faut rien changer. */
    @Nullable
    public static Pose frame(Vec3 playerEye, float playerYaw, float playerPitch, float partialTick) {
        long now = Util.getMillis();
        if (now - lastFrame > 2000) {
            // On vient d'entrer dans un monde
            blend = 0;
            current = null;
        }
        float seconds = Math.min((now - lastFrame) / 1000F, 0.1F);
        lastFrame = now;

        ClientBattle battle = CobblemonClient.INSTANCE.getBattle();
        boolean filming = battle != null && !battle.getMinimised() && VIEW.get() != View.NORMAL && Minecraft.getInstance().screen instanceof BattleGUI;
        if (filming) {
            findTeams(battle, partialTick);
            filming = mine != null && theirs != null;
        }
        blend = Math.clamp(blend + (filming ? seconds : -seconds) / BLEND_TIME, 0, 1);
        if (battle == null) {
            mine = theirs = attacker = null;
            attackStart = 0;
            resetMouse();
        }
        if (blend == 0) {
            current = null;
            return null;
        }
        if (filming) {
            follow(battle, now, seconds);
        }

        Vec3 eye = unblocked(current);
        Vec3 look = current.target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        float part = (float) Mth.smoothstep(blend);
        Vec3 shown = playerEye.lerp(eye, part);
        return new Pose(shown, Mth.rotLerp(part, playerYaw, yaw), Mth.lerp(part, playerPitch, pitch), !playerInTheWay(shown, partialTick));
    }

    /** Une attaque commence : son message donne le nom de l'attaquant. */
    public static void onMessage(Component message) {
        ClientBattle battle = CobblemonClient.INSTANCE.getBattle();
        if (battle == null || !(message.getContents() instanceof TranslatableContents text)
                || !text.getKey().startsWith("cobblemon.battle.used_move") || text.getArgs().length == 0
                || !(text.getArgs()[0] instanceof Component name)) {
            return;
        }
        ClientBattleSide mySide = mySide(battle);
        for (ClientBattleSide each : battle.getSides()) {
            for (ActiveClientBattlePokemon pokemon : each.getActiveClientBattlePokemon()) {
                if (pokemon.getBattlePokemon() != null && nameOf(pokemon.getActor(), pokemon.getBattlePokemon()).equals(name.getString())) {
                    attackerIsMine = each == mySide;
                    attackerId = pokemon.getBattlePokemon().getUuid();
                    attacker = null;
                    attackStart = Util.getMillis();
                    return;
                }
            }
        }
    }

    /** Une attaque vient du ciel : la caméra recule et montre jusqu'à cette hauteur. À rappeler à chaque tick. */
    public static void showSky(double height) {
        sky = height;
        skyUntil = Util.getMillis() + 200;
    }

    private static double sky() {
        return Util.getMillis() < skyUntil ? sky : 0;
    }

    /** Le nom que Cobblemon écrit dans ses messages : « Dracaufeu de Wonyu », ou « Dracaufeu » s'il est sauvage. */
    private static String nameOf(ClientBattleActor actor, ClientBattlePokemon pokemon) {
        return actor.getType() == ActorType.WILD ? pokemon.getDisplayName().getString()
                : Component.translatable("cobblemon.battle.owned_pokemon", actor.getDisplayName(), pokemon.getDisplayName()).getString();
    }

    // Les plans

    private static void follow(ClientBattle battle, long now, float seconds) {
        if (battle.getMustChoose() || now - attackStart > ATTACK_TIME * 1000) {
            attackStart = 0;
        }
        boolean cinema = VIEW.get() == View.CINEMA;
        double attack = cinema && attackStart != 0 ? (now - attackStart) / 1000.0 : -1;

        Kind wanted = attack < 0 ? Kind.BACK : attack < CLOSE_UP_TIME ? Kind.CLOSE_UP : Kind.WIDE;
        Shot shot = switch (wanted) {
            case CLOSE_UP -> bestSide(s -> closeUp(s, attack), BattleCamera::hidesAttacker);
            case WIDE -> bestSide(s -> wide(s, attack), s -> false);
            case BACK -> bestSide(s -> back(s, cinema ? 8 * Math.sin(now / 4000.0) : 0), s -> false);
        };
        if (wanted == Kind.WIDE && openness(shot) < 0.5) {
            // Pas assez de place sur les côtés, par exemple dans un tunnel
            wanted = Kind.BACK;
            shot = bestSide(s -> back(s, 0), s -> false);
        }

        // On coupe au début d'un plan d'attaque, sinon la caméra glisse
        boolean cut = current == null || wanted != kind && wanted != Kind.BACK;
        // Elle suit plus vite un Pokémon qui saute
        double part = cut ? 1 : 1 - Math.exp(-(mine.rise + theirs.rise > 0 ? 11 : 6) * seconds);
        current = cut ? shot : new Shot(current.from.lerp(shot.from, part), current.eye.lerp(shot.eye, part), current.target.lerp(shot.target, part));
        kind = wanted;
    }

    /**
     * Derrière le Pokémon du joueur, face à l'adversaire. C'est le seul plan que la souris peut changer.
     * Assez haut et de côté : les ailes d'un Dracaufeu dépassent beaucoup de sa hitbox.
     */
    private static Shot back(double s, double sway) {
        Vec3 forward = direction(mine, theirs);
        double size = mine.size();
        Vec3 middle = middle();
        Vec3 offset = mine.feet.add(forward.scale(-1.1 - 1.2 * size)).add(right(forward).scale(s * (1.2 + 1.7 * size))).add(0, 1 + 1.2 * mine.height, 0)
                .subtract(middle);
        double angle = Math.toDegrees(Math.atan2(offset.y, offset.horizontalDistance()));
        double up = Math.toRadians(Math.clamp(angle + tilt, -10, 80));
        Vec3 flat = new Vec3(offset.x, 0, offset.z).normalize().yRot((float) Math.toRadians(turn + sway));
        // Plus haut il monte, plus la caméra recule pour garder les deux camps
        double distance = offset.length() * zoom + 0.5 * (mine.rise + theirs.rise) + 0.15 * sky();
        return framed(middle.add(flat.scale(Math.cos(up) * distance)).add(0, Math.sin(up) * distance, 0));
    }

    /** L'attaquant, presque de face. La caméra s'approche doucement. */
    private static Shot closeUp(double s, double seconds) {
        Team shown = attacker != null ? attacker : attackerIsMine ? mine : theirs;
        Team target = attackerIsMine ? theirs : mine;
        Vec3 forward = direction(shown, target);
        double distance = 1.7 + 1.4 * shown.size() - 0.4 * seconds;
        // Si l'adversaire est tout près, on se met plus sur le côté pour ne pas être dans lui
        double ahead = Math.min(0.9 * distance, 0.5 * shown.feet.distanceTo(target.feet));
        Vec3 eye = shown.feet.add(forward.scale(ahead)).add(right(forward).scale(s * Math.sqrt(distance * distance - ahead * ahead)))
                .add(0, 0.2 + 0.6 * shown.height + shown.rise, 0);
        return new Shot(shown.at(0.9), eye, shown.at(0.65));
    }

    /** Les deux camps de profil, pour voir l'attaque partir et toucher. */
    private static Shot wide(double s, double seconds) {
        Vec3 forward = direction(mine, theirs);
        double distance = 2.5 + 0.55 * mine.feet.distanceTo(theirs.feet) + 0.9 * (mine.size() + theirs.size()) + 0.7 * (mine.rise + theirs.rise) + 0.35 * sky();
        Vec3 offset = right(forward).scale(s * distance).yRot((float) Math.toRadians(2 * seconds));
        // Sous l'orage, elle filme de plus bas
        return framed(middle().add(offset).add(0, 0.5 + (sky() > 0 ? 0.1 : 0.2) * distance, 0));
    }

    private static Vec3 middle() {
        return mine.at(0.5).lerp(theirs.at(0.5), 0.5);
    }

    /** Regarde juste entre les deux camps, pour qu'ils soient à la même distance du centre de l'image. */
    private static Shot framed(Vec3 eye) {
        Vec3 look = mine.at(0.5).subtract(eye).normalize().add(theirs.at(0.5).subtract(eye).normalize());
        return new Shot(mine.at(0.9), eye, (look.lengthSqr() < 0.01 ? middle() : eye.add(look.normalize().scale(eye.distanceTo(middle())))).add(0, 0.12 * sky(), 0));
    }

    private static Vec3 direction(Team from, Team to) {
        Vec3 way = new Vec3(to.feet.x - from.feet.x, 0, to.feet.z - from.feet.z);
        return way.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : way.normalize();
    }

    private static Vec3 right(Vec3 forward) {
        return new Vec3(-forward.z, 0, forward.x);
    }

    // Les murs et le joueur

    /** Garde le côté actuel, sauf s'il est bouché et que l'autre est plus dégagé. */
    private static Shot bestSide(DoubleFunction<Shot> shots, Predicate<Shot> hidden) {
        Shot shot = shots.apply(side);
        double open = openness(shot) - (hidden.test(shot) ? 0.5 : 0);
        if (open < 0.75) {
            Shot other = shots.apply(-side);
            if (openness(other) - (hidden.test(other) ? 0.5 : 0) > open + 0.15) {
                side = -side;
                return other;
            }
        }
        return shot;
    }

    /** Dans un combat double, le voisin de l'attaquant peut boucher la vue. */
    private static boolean hidesAttacker(Shot shot) {
        return fighters.stream().map(body -> body.inflate(body.getXsize() * 0.5, 0.3, body.getZsize() * 0.5))
                .anyMatch(body -> !body.contains(shot.target) && (body.contains(shot.eye) || body.clip(shot.eye, shot.target).isPresent()));
    }

    /** La part du chemin sans mur entre le Pokémon et la caméra, de 0 à 1. */
    private static double openness(Shot shot) {
        Minecraft game = Minecraft.getInstance();
        double length = shot.from.distanceTo(shot.eye);
        double open = length;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 shift = new Vec3((corner & 1) * 0.3 - 0.15, (corner >> 1 & 1) * 0.3 - 0.15, (corner >> 2 & 1) * 0.3 - 0.15);
            Vec3 start = shot.from.add(shift);
            HitResult hit = game.level.clip(new ClipContext(start, shot.eye.add(shift), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, game.player));
            if (hit.getType() != HitResult.Type.MISS) {
                open = Math.min(open, hit.getLocation().distanceTo(start));
            }
        }
        return length == 0 ? 1 : open / length;
    }

    private static Vec3 unblocked(Shot shot) {
        double open = openness(shot);
        return open == 1 ? shot.eye : shot.from.lerp(shot.eye, open * 0.95);
    }

    private static boolean playerInTheWay(Vec3 eye, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        AABB body = player.getDimensions(player.getPose()).makeBoundingBox(player.getPosition(partialTick));
        return body.inflate(1).contains(eye) || mine != null && body.inflate(0.3).clip(eye, mine.at(0.5)).isPresent()
                || theirs != null && body.inflate(0.3).clip(eye, theirs.at(0.5)).isPresent();
    }

    // Les Pokémon du combat

    /** Un camp sans Pokémon garde sa dernière place : le suivant va arriver. */
    private static void findTeams(ClientBattle battle, float partialTick) {
        ClientBattleSide mySide = mySide(battle);
        Team left = null;
        Team right = null;
        fighters.clear();
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof PokemonEntity pokemon) {
                ClientBattleSide itsSide = sideOf(battle, pokemon);
                if (itsSide != null) {
                    fighters.add(pokemon.getBoundingBox());
                }
                if (itsSide != null && pokemon.getPokemon().getUuid().equals(attackerId)) {
                    attacker = with(null, pokemon, partialTick);
                }
                if (itsSide == mySide) {
                    left = with(left, pokemon, partialTick);
                } else if (itsSide != null) {
                    right = with(right, pokemon, partialTick);
                }
            }
        }
        mine = left != null ? left : mine;
        theirs = right != null ? right : theirs;
    }

    private static ClientBattleSide mySide(ClientBattle battle) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean second = player != null && battle.getSide2().getActors().stream().anyMatch(actor -> actor.getUuid().equals(player.getUUID()));
        return second ? battle.getSide2() : battle.getSide1();
    }

    @Nullable
    private static ClientBattleSide sideOf(ClientBattle battle, PokemonEntity entity) {
        for (ClientBattleSide each : battle.getSides()) {
            for (ActiveClientBattlePokemon pokemon : each.getActiveClientBattlePokemon()) {
                if (pokemon.getBattlePokemon() != null && pokemon.getBattlePokemon().getUuid().equals(entity.getPokemon().getUuid())) {
                    return each;
                }
            }
        }
        return null;
    }

    private static Team with(@Nullable Team team, PokemonEntity pokemon, float partialTick) {
        // Sa vraie place : la caméra ne suit pas un Pokémon qui fonce et revient, mais elle le suit quand il monte haut
        Vec3 feet = Nudge.home(pokemon, partialTick);
        double lift = pokemon.getPosition(partialTick).y - feet.y;
        // Un petit élan ne compte pas, pour que la caméra ne tressaute pas. Plus haut, elle suit toute la hauteur
        double rise = lift <= RISE_FROM ? 0 : lift * Math.min(1, (lift - RISE_FROM) / RISE_FROM);
        if (team == null) {
            return new Team(feet, pokemon.getBbHeight(), pokemon.getBbWidth(), rise);
        }
        double gap = team.feet.distanceTo(feet);
        return new Team(team.feet.lerp(feet, 0.5), Math.max(team.height, pokemon.getBbHeight()), gap + Math.max(team.width, pokemon.getBbWidth()), Math.max(team.rise, rise));
    }

    // La souris

    /** Clic droit et glisser : tourner autour du combat. */
    static void onDrag(ScreenEvent.MouseDragged.Pre event) {
        if (event.getScreen() instanceof BattleGUI && event.getMouseButton() == 1 && VIEW.get() != View.NORMAL) {
            turn = Mth.wrapDegrees(turn - event.getDragX() * 0.5);
            tilt = Math.clamp(tilt + event.getDragY() * 0.4, -40, 60);
            event.setCanceled(true);
        }
    }

    /** Molette : s'approcher ou s'éloigner, sauf au-dessus des messages. */
    static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof BattleGUI gui && VIEW.get() != View.NORMAL && gui.getChildAt(event.getMouseX(), event.getMouseY()).isEmpty()) {
            zoom = Math.clamp(zoom * Math.pow(0.9, event.getScrollDeltaY()), 0.5, 2.5);
            event.setCanceled(true);
        }
    }

    private static void resetMouse() {
        turn = tilt = 0;
        zoom = 1;
    }

    /** Vrai tant que l'image ne vient pas des yeux du joueur : ni main, ni viseur. */
    static boolean isFilming() {
        return blend > 0;
    }
}
