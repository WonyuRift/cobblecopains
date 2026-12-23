package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Des projectiles lancés l'un après l'autre. */
abstract class VolleyAttack extends Attack {
    /** Un projectile et sa courbe. */
    protected static final class Shot {
        final int index;
        final Vec3 from;
        final Vec3 to;
        private final Vec3 bend;
        private boolean landed;

        private Shot(int index, Vec3 from, Vec3 to, Vec3 bend) {
            this.index = index;
            this.from = from;
            this.to = to;
            this.bend = bend;
        }

        Vec3 at(double done) {
            return from.lerp(to, done).add(bend.scale(4 * done * (1 - done)));
        }
    }

    /** Le temps entre deux projectiles. */
    protected final float gap;
    private final Shot[] shots;

    protected VolleyAttack(Setup setup, int count, float gap) {
        super(setup);
        this.shots = new Shot[count];
        this.gap = gap;
    }

    @Override
    protected float end() {
        return start(shots.length) + travel;
    }

    private float start(int shot) {
        return charge + shot * gap;
    }

    protected final boolean last(Shot shot) {
        return shot.index == shots.length - 1;
    }

    @Override
    protected void tick(float time) {
        for (int i = 0; i < shots.length; i++) {
            float done = (time - start(i)) / travel;
            if (done < 0) {
                continue;
            }
            if (shots[i] == null) {
                shots[i] = launch(i);
            }
            if (done < 1) {
                trail(shots[i], shots[i].at(done));
            } else if (!shots[i].landed) {
                shots[i].landed = true;
                land(shots[i]);
            }
        }
    }

    protected abstract Shot launch(int index);

    /** Ce que le projectile laisse derrière lui à chaque tick. */
    protected abstract void trail(Shot shot, Vec3 at);

    protected abstract void land(Shot shot);

    /** {@code way} : la direction du vol. */
    protected abstract void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time);

    /**
     * Un projectile vers la cible, qui passe à gauche puis à droite.
     * {@code curve} et {@code arch} : ses écarts sur le côté et vers le haut, en part de la distance.
     */
    protected final Shot shot(int index, Vec3 from, double curve, double arch) {
        double spread = hit ? target.getBbWidth() * 0.3 : 0.5;
        Vec3 to = aim().add(side.scale(between(-spread, spread))).add(0, hit ? between(-0.2, 0.25) * target.getBbHeight() : 0, 0);
        return shot(index, from, to, curve, arch);
    }

    protected final Shot shot(int index, Vec3 from, Vec3 to, double curve, double arch) {
        double length = from.distanceTo(to);
        return new Shot(index, from, to, side.scale((index % 2 == 0 ? 1 : -1) * curve * length).add(0, arch * length, 0));
    }

    @Override
    protected void draw(Brush brush, float time) {
        for (int i = 0; i < shots.length; i++) {
            float done = (time - start(i)) / travel;
            if (shots[i] != null && done >= 0 && done < 1) {
                Vec3 way = shots[i].at(done + 0.02).subtract(shots[i].at(done - 0.02)).normalize();
                draw(brush, shots[i], shots[i].at(done), way, time);
            }
        }
    }
}
