package fr.cobblecopains.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/**
 * Bouge un Pokémon à l'écran le temps d'une attaque : il fonce, recule sous le choc, tourne sur lui-même ou roule.
 * Sa vraie place, celle du serveur, ne change pas : il y revient tout seul dès que plus personne ne le bouge.
 */
public final class Nudge {
    private static final Map<Entity, Nudge> MOVED = new HashMap<>();

    private Vec3 before = Vec3.ZERO;
    private Vec3 now = Vec3.ZERO;
    private Vec3 next = Vec3.ZERO;
    private float turn;
    /** L'axe autour duquel le modèle bascule, et de combien de degrés. */
    private Vec3 axis = Vec3.ZERO;
    private double tiltBefore;
    private double tilt;
    private double tiltNext;
    private boolean turning;
    /** De combien le modèle est gonflé en largeur et en hauteur, 0 pour rien. */
    private double wideBefore;
    private double wide;
    private double wideNext;
    private double tallBefore;
    private double tall;
    private double tallNext;
    /** Sa direction au moment où on a commencé à le bouger : il la garde jusqu'au bout. */
    private float body;
    private float head;
    private boolean held;
    private boolean asked;

    private Nudge() { }

    private static Nudge of(Entity entity) {
        Nudge nudge = MOVED.computeIfAbsent(entity, key -> new Nudge());
        nudge.asked = true;
        return nudge;
    }

    /** À redemander à chaque tick. Deux attaques peuvent bouger le même Pokémon : leurs décalages s'ajoutent. */
    static void move(Entity entity, Vec3 offset) {
        Nudge nudge = of(entity);
        nudge.next = nudge.next.add(offset);
    }

    /** Tourne le corps et la tête, en degrés. À redemander à chaque tick. */
    static void turn(Entity entity, double degrees) {
        of(entity).turn += (float) degrees;
    }

    /** Fait basculer le modèle autour de son milieu, en degrés. À redemander à chaque tick. */
    static void tilt(Entity entity, Vec3 axis, double degrees) {
        Nudge nudge = of(entity);
        nudge.axis = axis;
        nudge.tiltNext = degrees;
    }

    /** Gonfle ou écrase le modèle depuis ses pieds, en part de sa taille. À redemander à chaque tick. */
    static void swell(Entity entity, double wide, double tall) {
        Nudge nudge = of(entity);
        nudge.wideNext += wide;
        nudge.tallNext += tall;
    }

    /** Juste avant que Minecraft dessine le modèle. */
    static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        Nudge nudge = MOVED.get(event.getEntity());
        if (nudge == null || !nudge.tilted() && !nudge.swollen()) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float partial = event.getPartialTick();
        if (nudge.swollen()) {
            float wide = (float) (1 + Mth.lerp(partial, nudge.wideBefore, nudge.wide));
            pose.scale(wide, (float) (1 + Mth.lerp(partial, nudge.tallBefore, nudge.tall)), wide);
        }
        if (nudge.tilted()) {
            double middle = event.getEntity().getBbHeight() / 2;
            float angle = (float) Math.toRadians(Mth.lerp(partial, nudge.tiltBefore, nudge.tilt));
            pose.translate(0, middle, 0);
            pose.mulPose(new Quaternionf().rotationAxis(angle, (float) nudge.axis.x, (float) nudge.axis.y, (float) nudge.axis.z));
            pose.translate(0, -middle, 0);
        }
    }

    static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        Nudge nudge = MOVED.get(event.getEntity());
        if (nudge != null && (nudge.tilted() || nudge.swollen())) {
            event.getPoseStack().popPose();
        }
    }

    private boolean tilted() {
        return tilt != 0 || tiltBefore != 0;
    }

    private boolean swollen() {
        return wide != 0 || wideBefore != 0 || tall != 0 || tallBefore != 0;
    }

    /** Où se tient vraiment ce Pokémon. */
    public static Vec3 home(Entity entity, float partialTick) {
        return moved(entity) ? entity.getPositionCodec().getBase() : entity.getPosition(partialTick);
    }

    /** Vrai tant qu'une attaque le bouge. */
    public static boolean moved(Entity entity) {
        return MOVED.containsKey(entity);
    }

    static void clear() {
        MOVED.clear();
    }

    /** Après toutes les attaques, vingt fois par seconde. */
    static void apply() {
        MOVED.entrySet().removeIf(entry -> !entry.getValue().apply(entry.getKey()));
    }

    /** Renvoie faux quand le Pokémon est revenu à sa place. */
    private boolean apply(Entity entity) {
        before = now;
        now = next;
        next = Vec3.ZERO;
        entity.setPos(entity.getPositionCodec().getBase().add(now));
        if (entity instanceof LivingEntity living) {
            if (!held) {
                body = living.yBodyRot;
                head = living.yHeadRot;
                held = true;
            }
            // Minecraft croit qu'un Pokémon qu'on bouge marche, et le tourne vers là où il marchait : on lui rend sa direction
            living.yBodyRot = body + turn;
            living.yHeadRot = head + turn;
            if (turning && turn == 0) {
                // Plusieurs tours d'un coup : sans cela, il les referait à l'envers
                living.yBodyRotO = body;
                living.yHeadRotO = head;
            }
            turning = turn != 0;
        }
        turn = 0;
        // Un tour complet ramène au départ : il ne doit pas se refaire à l'envers
        tiltBefore = tiltNext == 0 ? Math.IEEEremainder(tilt, 360) : tilt;
        tilt = tiltNext;
        tiltNext = 0;
        wideBefore = wide;
        wide = wideNext;
        wideNext = 0;
        tallBefore = tall;
        tall = tallNext;
        tallNext = 0;
        boolean again = asked || !before.equals(Vec3.ZERO) || tilted() || swollen();
        asked = false;
        return again;
    }
}
