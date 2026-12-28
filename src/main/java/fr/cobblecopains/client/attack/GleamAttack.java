package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Éclat Magique : il se met à briller, éclate dans un flash rose, et une vague de lumière balaie les adversaires. */
final class GleamAttack extends Attack {
    private static final int PINK = 0xFF9CD8;
    private static final int PALE = 0xFFE4F4;
    private static final float SHOW = 0.55F;
    private static final int RAYS = 9;

    private final double reach;
    private boolean shone;
    private boolean struck;
    /** La vague de lumière fait fleurir le sol de pétales roses. */
    private Spread petals;

    GleamAttack(Setup setup) {
        super(setup);
        this.reach = body(attacker, 0).distanceTo(body(target, 0)) + target.getBbWidth() * 0.5;
    }

    private float arrival() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrival() + SHOW + 0.5F;
    }

    @Override
    protected void tick(float time) {
        Vec3 middle = body(attacker, 0.55);
        if (lead && time > 0.2F && time < charge) {
            // La lumière vient à lui
            for (int i = 0; i < 2; i++) {
                Vec3 away = anywhere(-0.4).scale(between(1.2, 2) * breath);
                add(Bit.sprite(Ink.SPARK, middle.add(away), 10, random).speed(away.scale(-1 / 10.5)).color(i == 0 ? 0xFFFFFF : PINK, 1).size(0.34 * breath, 0.1));
            }
        }
        if (lead && !shone && time >= charge) {
            shone = true;
            Vec3 feet = body(attacker, 0);
            petals = new Spread(level, random, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), reach + 1, Spread.petals(), charge, arrival() + SHOW, travel / Math.max(1, reach)).above();
            burst(middle, PALE, 1.6 * breath);
            Shake.at(middle, 0.4);
            for (int i = 0; i < 16; i++) {
                add(Bit.sprite(Ink.STAR, middle, random.nextInt(14, 24), random).speed(anywhere(-0.2).scale(between(0.15, 0.3) * breath)).fall(0, 0.9).color(i % 2 == 0 ? 0xFFFFFF : PINK, 1).size(0.3 * breath, 0.08));
            }
        }
        if (!struck && time >= arrival()) {
            struck = true;
            if (hit) {
                impact(Look.MAGIC, body(target, 0.5), 1.4);
                burst(body(target, 0.5), PINK, 1.2 * power);
                knock(0.15);
            }
        }
        if (struck && hit && time < arrival() + SHOW - 0.1F) {
            shiver(0.035);
            if (random.nextInt(2) == 0) {
                add(Bit.sprite(Ink.SPARK, body(target, between(0.2, 1)).add(anywhere(-1).scale(girth(target) * 0.7)), 12, random).speed(new Vec3(0, 0.05, 0)).color(random.nextBoolean() ? 0xFFFFFF : PINK, 1).size(0.28 * power, 0.06));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (petals != null) {
            petals.draw(brush, time);
        }
        if (!lead) {
            return;
        }
        Vec3 middle = shown(attacker, 0.55, brush);
        double far = girth(attacker);
        double glow = pulse(time, 0.2, charge - 0.2, charge + 0.25, 0.3);
        if (glow > 0) {
            brush.bright().color(PINK, 0.55 * glow).sprite(Ink.GLOW, 0, brush.closer(middle, far * 0.6), far * (2.6 + 1.6 * glow), 0);
        }
        double burst = pulse(time, charge - 0.04, 0.04, charge + 0.35, 0.3);
        if (burst > 0) {
            flash(brush, PALE, 0.25 * burst);
            brush.bright().color(0xFFFFFF, burst).sprite(Ink.FLASH, 0, brush.closer(middle, far), far * 4.5 * burst, time * 2);
            // Des rayons partent de lui, vers l'avant
            for (int i = 0; i < RAYS; i++) {
                double angle = (i - (RAYS - 1) / 2.0) * 0.3;
                Vec3 way = forward.yRot((float) angle).add(0, 0.25 * Math.sin(i * 1.7), 0).normalize();
                double length = (2.2 + 0.6 * Math.sin(i * 2.3)) * breath * (0.5 + 0.5 * burst);
                brush.color(i % 2 == 0 ? 0xFFFFFF : PINK, 0.8 * burst).crossed(Ink.RAY, 0, middle, middle.add(way.scale(length)), 0.6 * breath, i);
            }
        }
        // La vague de lumière qui s'élargit jusqu'aux adversaires
        Vec3 feet = shown(attacker, 0, brush);
        for (int i = 0; i < 2; i++) {
            double done = (time - charge - i * 0.08) / (travel * 1.25);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double radius = attacker.getBbWidth() * 0.5 + done * reach * 1.15;
            double fade = Math.min(1, done * 5) * Math.min(1, (1 - done) * 3);
            double height = (1 + 0.7 * done) * power;
            brush.bright().color(i == 0 ? 0xFFFFFF : PINK, 0.8 * fade).wall(Ink.WIND, feet, forward, radius, 0.9, height, -time * 3);
            brush.color(PINK, 0.5 * fade).wall(Ink.HALO, feet, forward, radius * 0.97, 0.85, height * 1.3, -time * 2);
        }
    }
}
