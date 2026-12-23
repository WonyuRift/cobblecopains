package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Change-Côté : un cercle de lumière sous chaque camp, et les deux cercles échangent leur place en se croisant. */
final class CourtChangeAttack extends Attack {
    private static final float SWAP = 0.8F;
    private static final float HOLD = 0.4F;
    private static final int OURS = 0x70C8FF;
    private static final int THEIRS = 0xFF8060;

    private boolean swapped;

    CourtChangeAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + SWAP + HOLD;
    }

    /** Notre camp et celui d'en face : l'attaque vise tout le terrain. */
    private Vec3 home() {
        return ground(body(attacker, 0));
    }

    private Vec3 away() {
        Vec3 far = body(attacker, 0).add(forward.scale(4));
        return new Vec3(far.x, groundBelow(level, far.add(0, 2, 0)), far.z);
    }

    private double radius() {
        return girth(attacker) + 0.6;
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            gather(Look.NORMAL, body(attacker, 0.6), breath);
        }
        if (time > charge && time < charge + SWAP) {
            // Des étincelles suivent les deux cercles
            double done = ease((time - charge) / SWAP);
            for (int k = 0; k < 2; k++) {
                Vec3 at = circle(k, done);
                add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).multiply(1, 0, 1).scale(radius())), 12, random).speed(new Vec3(0, 0.05, 0)).color(k == 0 ? OURS : THEIRS, 1).size(0.3, 0.06));
            }
        }
        if (!swapped && time >= charge + SWAP) {
            swapped = true;
            burst(home().add(0, 0.5, 0), THEIRS, 1.2);
            burst(away().add(0, 0.5, 0), OURS, 1.2);
        }
    }

    /** Où est le cercle k : il part de son camp et décrit un arc jusqu'à l'autre. */
    private Vec3 circle(int k, double done) {
        Vec3 from = k == 0 ? home() : away();
        Vec3 to = k == 0 ? away() : home();
        double swing = Math.sin(Math.PI * done) * 2.2 * (k == 0 ? 1 : -1);
        return from.lerp(to, done).add(side.scale(swing)).add(0, 0.06 + 0.8 * Math.sin(Math.PI * done), 0);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = pulse(time, charge - 0.3, 0.3, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        double done = ease((time - charge) / SWAP);
        double radius = radius() * shown;
        for (int k = 0; k < 2; k++) {
            Vec3 at = circle(k, done);
            int rgb = k == 0 ? OURS : THEIRS;
            brush.bright().color(rgb, 0.8).band(Ink.BEAM, at, radius, radius * 1.06, 0.12, 12, time * (k == 0 ? 2 : -2));
            brush.color(rgb, 0.4).band(Ink.HALO, at, radius * 0.9, radius * 1.15, 0.35, 12, 0);
            brush.color(0xFFFFFF, 0.9).sprite(Ink.STAR, 0, at.add(0, 0.4, 0), 0.5 * shown, time * (k == 0 ? 6 : -6));
        }
    }
}
