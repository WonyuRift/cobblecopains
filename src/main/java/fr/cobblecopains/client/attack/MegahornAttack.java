package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Mégacorne : sa corne devient une immense pointe de lumière verte, il fonce, et la pointe transperce la cible de part en part. */
final class MegahornAttack extends RushAttack {
    private static final int LIME = 0xA8FF48;
    private static final int GREEN = 0x48C828;
    private static final int PALE = 0xF0FFD0;
    private static final float AFTER = 1.0F;

    private List<Vec3[]> cracks = List.of();
    private Vec3 impact;
    private float landed = -1;

    MegahornAttack(Setup setup) {
        super(setup, 0.25F);
    }

    @Override
    protected float end() {
        return super.end() + AFTER;
    }

    /** La base de la corne, devant sa tête. */
    private Vec3 horn(float time) {
        return placed(time, 0.8).add(forward.scale(girth(attacker) * 0.55));
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (landed >= 0 && time - landed < 0.35F) {
            shiver(0.05);
        }
        if (lead && landed >= 0 && time > landed + 0.2F && time < end() - 0.3F && random.nextInt(2) == 0) {
            // Des éclats verts retombent doucement
            Vec3 at = impact.add(anywhere(-0.5).scale(1.2 * power));
            add(Bit.sprite(Ink.SPARK, at, random.nextInt(14, 24), random).speed(new Vec3(0, -0.02, 0)).color(random.nextBoolean() ? LIME : PALE, 1).size(0.25 * power, 0.05));
        }
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (time < 0.1F) {
            return;
        }
        // L'énergie verte vient se concentrer dans la corne
        Vec3 tip = horn(time);
        for (int i = 0; i < 2; i++) {
            Vec3 from = tip.add(anywhere(-1).scale(between(1.2, 2.2) * breath));
            add(Bit.sprite(Ink.SPARK, from, 10, random).speed(tip.subtract(from).scale(0.1)).color(i == 0 ? LIME : PALE, 1).size(0.28 * breath, 0.05));
        }
        if (Math.abs(time - (charge - 0.3F)) < 0.025F) {
            Shake.at(body(attacker, 0), 0.5);
            add(new Mark(level, Ink.CRACK, null, body(attacker, 0), bulk * 0.8, 6, 80));
        }
    }

    @Override
    protected void rush(Vec3 center) {
        super.rush(center);
        Vec3 feet = new Vec3(center.x, groundBelow(level, center), center.z);
        add(new Mark(level, Ink.SCORCH, null, feet, 0.35 * bulk, 2, 60));
        for (int i = 0; i < 2; i++) {
            add(Bit.sprite(Ink.SPARK, center.add(anywhere(-1).scale(0.5 * bulk)), random.nextInt(8, 14), random).speed(forward.scale(-0.12)).color(LIME, 1).size(0.25 * bulk, 0.05));
        }
    }

    @Override
    protected void land(Vec3 at) {
        impact = at;
        landed = strike();
        Vec3 ground = ground(at);
        Shake.at(at, hit ? 2.6 : 1.8);
        knock(0.4);
        add(Bit.sprite(Ink.FLASH, at, 7, random).color(0xFFFFFF, 1).size(2.4 * power, 0.5));
        burst(at, LIME, 1.5 * power);
        add(new Mark(level, Ink.CRACK, null, ground, 1.6 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 110));
        debris(ground, 18, 0.35 * power);
        dust(ground, 1.6 * power, 18);
        // Des éclats jaillissent derrière la cible, là où la pointe ressort
        Vec3 behind = at.add(forward.scale((hit ? girth(target) : 0.5) + 0.3));
        for (int i = 0; i < 16; i++) {
            add(Bit.sprite(Ink.SPARK, behind, random.nextInt(12, 22), random).speed(forward.scale(between(0.2, 0.45)).add(anywhere(-1).scale(0.15)).scale(power)).fall(0.003, 0.9).color(i % 3 == 0 ? PALE : LIME, 1).size(0.3 * power, 0.05));
        }
        cracks = cracks(ground, 9, 2.8 * power);
    }

    @Override
    protected void draw(Brush brush, float time) {
        float since = landed < 0 ? -1 : time - landed;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, 0x061404, 0.42 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, 0xF0FFE0, 0.28 * boom);
        double glow = pulse(time, 0.1, 0.4, strike() + 0.15, 0.15);
        aura(brush, GREEN, 0.8 * glow, time);
        // La corne de lumière grandit pendant l'élan et reste pendant la course
        double grown = ease((time - 0.15) / (charge - 0.15));
        if (glow > 0) {
            spear(brush, time, horn(time), (0.6 + 1.6 * grown) * breath, 0.22 * breath, glow);
        }
        if (since < 0 || impact == null) {
            return;
        }
        Vec3 ground = ground(impact);
        // La pointe transperce la cible et ressort derrière elle
        double pierce = pulse(since, 0, 0.06, 0.55, 0.3);
        if (pierce > 0) {
            double out = (hit ? 2 * girth(target) : 0.5) + (1.2 + 1.6 * ease(since / 0.2)) * power;
            spear(brush, time, impact.subtract(forward.scale(0.4 * power)), out, 0.3 * power, pierce);
        }
        double fading = pulse(since, 0, 0.03, AFTER, 0.5);
        double big = ease(since / 0.4);
        brush.bright().color(LIME, 0.45 * fading).bubble(Ink.HALO, impact, power * (0.5 + 1.2 * big), power * (0.4 + 0.9 * big), 1, 4, time * 2);
        brush.color(PALE, 0.8 * boom).sprite(Ink.GLOW, 0, brush.closer(impact, 0.5), 5 * power, 0);
        shockwave(brush, ground, since / 0.5, 4.2 * power, PALE);
        shockwave(brush, ground, (since - 0.1) / 0.6, 5 * power, GREEN);
        glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, AFTER - 0.1, 0.5), LIME, 0.2 * power);
    }

    /** Une pointe de lumière, large à la base et fine au bout, avec une étoile au bout. */
    private void spear(Brush brush, float time, Vec3 base, double length, double wide, double shown) {
        int steps = 8;
        Vec3[] path = new Vec3[steps + 1];
        double[] outside = new double[steps + 1];
        double[] inside = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = base.add(forward.scale(length * part));
            outside[i] = wide * (1 - part) + 0.01;
            inside[i] = outside[i] * 0.45;
        }
        brush.bright().color(LIME, 0.65 * shown).tube(Ink.HALO, path, outside, 10, 1, 0);
        brush.color(0xFFFFFF, 0.9 * shown).tube(Ink.HALO, path, inside, 8, 1, 0);
        brush.color(GREEN, 0.45 * shown).sprite(Ink.GLOW, 0, base, wide * 6, 0);
        brush.color(PALE, shown).sprite(Ink.FLASH, 0, path[steps], wide * 3, time * 6);
    }
}
