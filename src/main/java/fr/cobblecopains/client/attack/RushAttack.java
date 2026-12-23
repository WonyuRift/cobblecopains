package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Un corps à corps : l'attaquant bondit sur sa cible, frappe, puis revient à sa place. */
abstract class RushAttack extends Attack {
    private static final float WINDUP = 0.3F;
    private static final float BACK = 0.45F;

    /** La taille de l'attaquant, pour ce qui l'enveloppe. */
    protected final double bulk;
    /** Combien de temps il reste contre sa cible. */
    private final float stay;
    /** De sa place jusqu'au contact. */
    private Vec3 step;
    private boolean landed;

    protected RushAttack(Setup setup, float stay) {
        super(setup);
        this.stay = stay;
        this.bulk = Mth.clamp(Math.max(attacker.getBbWidth(), attacker.getBbHeight() * 0.8), 0.5, 2.6);
        Vec3 way = body(target, 0).subtract(body(attacker, 0));
        double contact = (attacker.getBbWidth() + target.getBbWidth()) / 2;
        Vec3 there = forward.scale(Math.max(0, way.horizontalDistance() - contact * 0.95 - 0.1)).add(0, way.y, 0);
        // Raté : il passe à côté
        this.step = hit ? there : there.add(side.scale(contact + 0.4)).add(forward.scale(target.getBbWidth() * 0.5));
    }

    /** Pour finir la course plus haut que le sol, sur le dos de la cible par exemple. */
    protected final void lift(double height) {
        step = step.add(0, height, 0);
    }

    /** Le chemin de l'aller. {@code done} va de 0 à 1, il accélère jusqu'au contact. */
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        double fast = Math.pow(done, 1.7);
        return from.lerp(to, fast).add(0, 0.5 * breath * fast * (1 - fast), 0);
    }

    /** L'instant du premier coup. */
    protected final float strike() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return strike() + stay + BACK + 0.05F;
    }

    /** De combien il s'est éloigné de sa place. */
    protected final Vec3 offset(float time) {
        Vec3 back = forward.scale(-0.35 * breath);
        if (time < charge) {
            return back.scale(ease((time - charge + WINDUP) / WINDUP));
        }
        if (time < strike()) {
            return path(back, step, (time - charge) / travel);
        }
        double done = ease((time - strike() - stay) / BACK);
        return step.scale(1 - done).add(0, 1.6 * breath * done * (1 - done), 0);
    }

    @Override
    protected void tick(float time) {
        if (time < end()) {
            Nudge.move(attacker, offset(time));
        }
        if (time < charge) {
            windup(time);
        } else if (time < strike()) {
            rush(attacker.position().add(0, attacker.getBbHeight() * 0.5, 0));
        } else if (!landed) {
            landed = true;
            land(hit ? aim() : attacker.position().add(0, attacker.getBbHeight() * 0.4, 0).add(forward.scale(attacker.getBbWidth() * 0.5)));
        }
    }

    /** Où est vraiment l'attaquant à {@code time}, à {@code part} de sa hauteur : sa place plus son déplacement. Sa position du moment peut être en retard. */
    protected final Vec3 placed(float time, double part) {
        return Nudge.home(attacker, 1).add(offset(time)).add(0, attacker.getBbHeight() * part, 0);
    }

    /** Pendant l'élan. */
    protected void windup(float time) {
        if (time > charge - WINDUP) {
            Vec3 feet = body(attacker, 0).add(side.scale(between(-0.5, 0.5) * attacker.getBbWidth()));
            add(smoke(Look.NORMAL, feet.add(0, 0.1, 0), 12).speed(forward.scale(-0.06).add(0, 0.02, 0)).size(0.2 * breath, 0.5 * breath));
        }
    }

    /** Pendant la course. {@code center} : le milieu de l'attaquant. */
    protected void rush(Vec3 center) {
        Vec3 feet = center.subtract(0, attacker.getBbHeight() * 0.5 - 0.1, 0);
        for (int i = 0; i < 2; i++) {
            add(smoke(Look.NORMAL, feet.add(side.scale(between(-0.4, 0.4) * attacker.getBbWidth())), random.nextInt(10, 18)).speed(new Vec3(0, 0.03, 0)).size(0.3 * breath, 0.8 * breath));
        }
    }

    /** Au contact, ou au bout de la course si l'attaque rate. */
    protected abstract void land(Vec3 at);

    @Override
    protected void draw(Brush brush, float time) { }
}
