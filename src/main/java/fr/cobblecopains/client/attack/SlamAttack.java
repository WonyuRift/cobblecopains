package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Plaquage et Rebond : l'attaquant saute très haut et retombe de tout son poids sur la cible. */
final class SlamAttack extends RushAttack {
    private static final float STAY = 0.22F;

    private final double height;

    /** Rebond : il redescend du ciel, où il a sauté au tour d'avant. */
    private final boolean bounce;

    SlamAttack(Setup setup, boolean bounce) {
        super(setup, STAY);
        this.bounce = bounce;
        this.height = bounce ? 2.2 * breath + 1.6 + target.getBbHeight() * 0.5 : breath + target.getBbHeight() * 0.4;
        if (hit) {
            lift(target.getBbHeight() * 0.6);
        }
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        return from.lerp(to, done).add(0, 4 * height * done * (1 - done), 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time > charge) {
            // Il se cabre en montant, retombe le ventre en avant, puis se relève
            double done = (time - charge) / travel;
            double up = pulse(time, charge, travel * 0.3, charge + travel * 0.6, travel * 0.3);
            double flat = ease(done * 2 - 1) * (1 - ease((time - strike() - STAY * 0.6) / 0.3));
            Nudge.tilt(attacker, side.reverse(), 35 * flat - 30 * up);
        }
    }

    @Override
    protected void land(Vec3 at) {
        Vec3 ground = ground(at);
        if (hit) {
            impact(Look.NORMAL, body(target, 0.8), 1.8);
        } else {
            Shake.at(at, 0.7);
        }
        dust(ground, 0.8 * power + bulk * 0.3, 16);
        dust(ground, 1.5 * power + bulk * 0.3, 12);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double falling = pulse(time, charge + travel * 0.45, travel * 0.2, strike() + 0.06, 0.08);
        if (falling > 0) {
            // L'air siffle au-dessus de lui
            Vec3 back = shown(attacker, 0.7, brush);
            for (int i = 0; i < 5; i++) {
                double angle = Math.PI * 2 * i / 5 + 0.4;
                Vec3 head = back.add(Math.cos(angle) * bulk * 0.5, 0, Math.sin(angle) * bulk * 0.5);
                brush.bright().color(0xFFFFFF, 0.9 * falling).streak(Ink.BEAM, head, head.add(0, (1.4 + 0.4 * (i % 2)) * breath * falling, 0), 0.16 * breath);
            }
            brush.color(0xFFFFFF, 0.7 * falling).band(Ink.WIND, back.add(0, -0.3 * attacker.getBbHeight(), 0), bulk * 0.75, bulk * 0.25, 1.5 * breath, 3, time * 3);
        }
        if (bounce) {
            // Il prend appui comme sur un ressort
            Vec3 feet = body(attacker, 0).add(0, 0.05, 0);
            for (int i = 0; i < 3; i++) {
                double done = (time - charge - i * 0.07) / 0.35;
                if (done > 0 && done < 1) {
                    double radius = (0.3 + 1.2 * ease(done)) * bulk;
                    brush.bright().color(0xBCE8FF, 1 - done).band(Ink.WIND, feet.add(0, 0.25 * i * breath * done, 0), radius, radius * 1.1, 0.25 * breath, 4, time * 3);
                }
            }
        }
        // L'onde de choc court au ras du sol
        Vec3 ground = ground(hit ? aim() : shown(attacker, 0, brush)).add(0, 0.06, 0);
        for (int i = 0; i < 2; i++) {
            double done = (time - strike() - i * 0.1) / 0.4;
            if (done > 0 && done < 1) {
                double radius = bulk * 0.4 + (0.4 + 2 * ease(done)) * power;
                brush.bright().color(0xFFF4DC, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
            }
        }
    }
}
