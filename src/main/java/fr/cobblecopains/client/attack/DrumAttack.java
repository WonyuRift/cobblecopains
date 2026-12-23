package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Tambour Battant : il frappe son tambour, l'onde court sur le sol, et des racines sortent de terre sous la cible pour la fouetter. */
final class DrumAttack extends Attack {
    /** Le temps entre deux coups de tambour. */
    private static final float BEAT = 0.18F;
    /** Combien de temps les racines restent dehors. */
    private static final float ROOTS = 0.7F;
    private static final int COUNT = 5;
    private static final int GREEN = 0x9CE860;

    private int beats;
    private boolean burst;

    DrumAttack(Setup setup) {
        super(setup);
    }

    /** Quand les racines sortent. */
    private float reach() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return reach() + ROOTS;
    }

    private Vec3 feet() {
        return ground(body(attacker, 0));
    }

    @Override
    protected void tick(float time) {
        // Il frappe son tambour : un petit bond à chaque coup
        if (lead && time > 0.2F && time < reach()) {
            double beat = ((time - 0.2) % BEAT) / BEAT;
            Nudge.move(attacker, new Vec3(0, 0.12 * breath * Math.sin(Math.PI * beat), 0));
        }
        int now = (int) ((time - 0.2F) / BEAT);
        if (time > 0.2F && time < charge && now > beats) {
            beats = now;
            Shake.at(feet(), 0.35);
            dust(feet(), girth(attacker) + 0.3 * breath, 4);
            add(Bit.sprite(Ink.SPARK, body(attacker, 0.6), 10, random).speed(anywhere(0).scale(0.06)).color(GREEN, 1).size(0.3 * breath, 0.06));
        }
        if (time >= charge && time < reach()) {
            // L'onde file au ras du sol jusqu'à la cible
            Vec3 spot = feet().lerp(ground(aim()), (time - charge) / travel);
            add(Bit.sprite(Ink.SPARK, spot.add(0, 0.1, 0), 12, random).speed(new Vec3(0, 0.05, 0)).color(GREEN, 1).size(0.3 * power, 0.06));
            dust(spot, 0.4 * power, 2);
        }
        if (!burst && time >= reach()) {
            burst = true;
            Vec3 ground = ground(aim());
            Shake.at(ground, 1.1);
            dust(ground, target.getBbWidth() * 0.6 + 0.7 * power, 14);
            add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.8 * power, 4, 80));
            if (hit) {
                knock(0.2);
                impact(Look.GRASS, body(target, 0.5), 1.3);
            }
        }
        if (hit && time > reach() && time < reach() + ROOTS * 0.7F) {
            shiver(0.04);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        // Les ondes du tambour autour de lui
        Vec3 feet = shown(attacker, 0, brush).add(0, 0.06, 0);
        double far = girth(attacker);
        for (int k = 0; k <= beats && time < charge + 0.3F; k++) {
            double done = (time - 0.2 - k * BEAT) / 0.35;
            if (done > 0 && done < 1) {
                double radius = far * (0.8 + 1.4 * ease(done));
                brush.bright().color(GREEN, 0.8 * (1 - done)).band(Ink.BEAM, feet, radius, radius * 1.06, 0.2 * breath * (1 - done), 8, 0);
            }
        }
        double out = ease((time - reach()) / 0.15) * (1 - ease((time - end() + 0.25) / 0.25));
        if (out <= 0) {
            return;
        }
        // Les racines sortent autour d'elle et se courbent pour la frapper
        Vec3 ground = hit ? shown(target, 0, brush) : ground(aim());
        double wide = (hit ? target.getBbWidth() * 0.5 : 0.3) + 0.3 * power;
        double tall = (hit ? target.getBbHeight() * 0.9 : 0.8) + 0.4 * power;
        Vec3 middle = hit ? shown(target, 0.55, brush) : ground.add(0, 0.6, 0);
        int steps = 12;
        for (int root = 0; root < COUNT; root++) {
            double angle = Math.PI * 2 * root / COUNT + 0.4;
            Vec3 base = ground.add(Math.cos(angle) * wide * 1.4, -0.05, Math.sin(angle) * wide * 1.4);
            Vec3 top = base.add(0, tall, 0).lerp(middle, 0.55 + 0.1 * Mth.sin(time * 9 + root));
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps * out;
                Vec3 straight = base.add(0, tall * part, 0);
                path[i] = straight.lerp(base.lerp(top, part), part);
                radius[i] = 0.12 * power * (1 - 0.8 * i / steps);
            }
            brush.litAt(path[steps / 2]).color(0xC8A070, 1).tube(Ink.VINE, path, radius, 6, 0.6, 0);
            brush.crossed(Ink.LEAF, 0, path[steps / 2], path[steps / 2].add(0, 0.3 * power * out, 0), 0.3 * power * out, root);
        }
        brush.bright().color(GREEN, 0.35 * out).sprite(Ink.GLOW, 0, middle, wide * 3, 0);
    }
}
