package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Rapace : il monte haut, un feu bleu en forme d'oiseau géant l'enveloppe, et il pique sur la cible. Le choc le blesse aussi. */
final class BraveBirdAttack extends RushAttack {
    private static final int BLUE = 0x58B0FF;
    private static final int PALE = 0xD8F0FF;
    private static final int DEEP = 0x2060E0;
    private static final float AFTER = 1.0F;
    private static final float CLIMB = 0.2F;

    /** Jusqu'où il monte avant de piquer. */
    private final double high;
    private List<Vec3[]> cracks = List.of();
    private Vec3 impact;
    private float landed = -1;

    BraveBirdAttack(Setup setup) {
        super(setup, 0.2F);
        this.high = 1.6 + 1.4 * breath;
    }

    /** Le piqué creuse le sol sous la cible. */
    private Crater crater;

    @Override
    protected float end() {
        return super.end() + AFTER;
    }

    /** Pendant l'élan, il monte ; il reste en haut jusqu'au piqué. */
    private double rise(float time) {
        return time >= charge ? 0 : high * ease((time - CLIMB) / (charge - CLIMB - 0.25));
    }

    /** Il part d'en haut et pique droit sur la cible. */
    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        return from.add(0, high, 0).lerp(to, Math.pow(done, 1.5));
    }

    /** Son milieu, montée comprise. */
    private Vec3 where(float time) {
        return placed(time, 0.5).add(0, rise(time), 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time < charge) {
            Nudge.move(attacker, new Vec3(0, rise(time), 0));
        } else if (time < strike()) {
            // Le bec en avant pour piquer
            Nudge.tilt(attacker, side, 35);
        }
        if (landed >= 0 && time - landed < 0.35F) {
            shiver(0.05);
        }
        if (lead && landed >= 0 && time > landed + 0.4F && time < end() - 0.3F && random.nextInt(3) == 0) {
            // Le choc le blesse aussi : il chancelle, des étincelles bleues tombent de lui
            Nudge.turn(attacker, 8 * Math.sin(time * 30));
            add(Bit.sprite(Ink.SPARK, body(attacker, between(0.5, 1)), random.nextInt(10, 16), random).speed(new Vec3(0, -0.05, 0)).color(BLUE, 1).size(0.22 * breath, 0.05));
        }
    }

    @Override
    protected void windup(float time) {
        if (time < CLIMB) {
            super.windup(time);
            return;
        }
        // Des plumes et du vent sous lui pendant qu'il monte
        Vec3 center = where(time);
        if (random.nextInt(2) == 0) {
            add(Bit.flat(Ink.FEATHER, center.add(anywhere(-1).scale(girth(attacker))), random.nextInt(20, 30), random).speed(new Vec3(0, -0.04, 0)).fall(0.003, 0.95).lit().size(0.28 * breath, 0.22 * breath));
        }
        add(Bit.fire(Ink.FLAME, center.add(anywhere(-1).scale(0.6 * girth(attacker))), random.nextInt(8, 14), random).speed(new Vec3(0, 0.04, 0)).color(random.nextBoolean() ? BLUE : PALE, 1).size(0.5 * breath, 0.15 * breath));
        if (Math.abs(time - CLIMB) < 0.025F) {
            dust(body(attacker, 0), girth(attacker) * 1.5, 12);
            Shake.at(body(attacker, 0), 0.4);
        }
    }

    @Override
    protected void rush(Vec3 center) {
        for (int i = 0; i < 3; i++) {
            add(Bit.fire(Ink.FLAME, center.add(anywhere(-1).scale(0.5 * bulk)), random.nextInt(8, 14), random).color(i == 0 ? PALE : BLUE, 1).size(0.6 * bulk, 0.2 * bulk));
        }
        if (random.nextInt(2) == 0) {
            add(Bit.flat(Ink.FEATHER, center, random.nextInt(18, 28), random).speed(anywhere(0).scale(0.05)).fall(0.004, 0.94).lit().size(0.3 * bulk, 0.24 * bulk));
        }
    }

    @Override
    protected void land(Vec3 at) {
        impact = at;
        landed = strike();
        Vec3 ground = ground(at);
        Shake.at(at, hit ? 2.6 : 1.8);
        knock(0.45);
        add(Bit.sprite(Ink.FLASH, at, 7, random).color(0xFFFFFF, 1).size(2.6 * power, 0.5));
        burst(at, BLUE, 1.6 * power);
        add(new Mark(level, Ink.CRACK, null, ground, 1.6 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 110));
        debris(ground, 16, 0.35 * power);
        dust(ground, 1.8 * power, 18);
        // Une explosion de plumes
        for (int i = 0; i < 22; i++) {
            add(Bit.flat(Ink.FEATHER, at, random.nextInt(26, 42), random).speed(anywhere(0).scale(between(0.12, 0.28) * power)).fall(0.005, 0.92).lit().size(0.34 * power, 0.28 * power));
        }
        for (int i = 0; i < 10; i++) {
            add(Bit.fire(Ink.FLAME, at.add(anywhere(-0.5).scale(0.5 * power)), random.nextInt(10, 18), random).speed(anywhere(0).scale(0.08 * power)).color(i % 2 == 0 ? BLUE : PALE, 1).size(0.8 * power, 0.2 * power));
        }
        cracks = cracks(ground, 9, 2.8 * power);
        if (lead && hit) {
            double inner = girth(target) * 0.5 + 0.2;
            crater = new Crater(level, random, ground, inner, inner + 2.0 * Math.min(1.4, power), 1.1, strike(), 0.45F);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (crater != null) {
            crater.draw(brush, time);
        }
        float since = landed < 0 ? -1 : time - landed;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, 0x04101C, 0.42 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, 0xE8F4FF, 0.3 * boom);
        double fire = pulse(time, CLIMB, 0.3, strike() + 0.05, 0.1);
        if (fire > 0) {
            bird(brush, time, where(time), fire, time >= charge);
        }
        if (since < 0 || impact == null) {
            return;
        }
        Vec3 ground = ground(impact);
        double fading = pulse(since, 0, 0.03, AFTER, 0.5);
        double big = ease(since / 0.4);
        brush.bright().color(BLUE, 0.45 * fading).bubble(Ink.HALO, impact, power * (0.5 + 1.3 * big), power * (0.4 + 1.0 * big), 1, 4, time * 2);
        brush.color(PALE, 0.8 * boom).sprite(Ink.GLOW, 0, brush.closer(impact, 0.5), 5 * power, 0);
        shockwave(brush, ground, since / 0.5, 4.4 * power, PALE);
        shockwave(brush, ground, (since - 0.1) / 0.6, 5.2 * power, BLUE);
        glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, AFTER - 0.1, 0.5), BLUE, 0.2 * power);
    }

    /** L'oiseau de feu bleu : un corps de lumière et deux grandes ailes qui battent, repliées en arrière pendant le piqué. */
    private void bird(Brush brush, float time, Vec3 center, double shown, boolean diving) {
        double size = girth(attacker);
        Vec3 way = diving ? aim().subtract(center).normalize() : forward;
        brush.bright().color(BLUE, 0.5 * shown).bubble(Ink.HALO, center, size * 1.1, size * 1.0, 1, 3, time * 5);
        brush.color(PALE, 0.6 * shown).sprite(Ink.GLOW, 0, center, size * 2.6, 0);
        Vec3 up = new Vec3(0, 1, 0);
        for (int k = -1; k <= 1; k += 2) {
            int steps = 7;
            Vec3[] path = new Vec3[steps + 1];
            double[] thick = new double[steps + 1];
            // Elles battent pendant la montée, se replient pour piquer
            double flap = diving ? -0.6 : 0.5 * Math.sin(time * 14);
            double span = size * (diving ? 1.6 : 2.4);
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = center.add(side.scale(k * span * part)).add(up.scale(span * part * (flap + 0.3 * part))).subtract(way.scale(span * part * part * (diving ? 1.2 : 0.4)));
                thick[i] = size * 0.42 * (1 - 0.8 * part);
            }
            brush.color(BLUE, 0.55 * shown).tube(Ink.HALO, path, thick, 8, 1, 0);
            for (int i = 0; i <= steps; i++) {
                thick[i] *= 0.4;
            }
            brush.color(0xFFFFFF, 0.75 * shown).tube(Ink.HALO, path, thick, 6, 1, 0);
        }
        if (!diving) {
            return;
        }
        // La longue traînée de feu derrière lui
        int steps = 8;
        Vec3[] path = new Vec3[steps + 1];
        double[] outside = new double[steps + 1];
        double[] inside = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = center.subtract(way.scale(size * 3.6 * part)).add(side.scale(0.08 * size * Math.sin(time * 30 + i)));
            outside[i] = size * 0.9 * (1 - part * 0.85);
            inside[i] = outside[i] * 0.4;
        }
        brush.color(DEEP, 0.55 * shown).tube(Ink.HALO, path, outside, 10, 1, 0);
        brush.color(PALE, 0.8 * shown).tube(Ink.HALO, path, inside, 8, 1, 0);
    }
}
