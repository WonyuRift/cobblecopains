package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Vent Arrière : un grand vent se lève dans son dos et souffle vers la cible, il court plus vite. */
final class TailwindAttack extends Attack {
    private static final float SHOW = 1.5F;
    private static final int LINES = 11;
    private static final int STEPS = 14;

    /** Le vent fait onduler le sol sous lui, du dos vers la cible. */
    private Crater ripple;

    TailwindAttack(Setup setup) {
        super(setup);
    }

    /** Une vague passe dans l'herbe, rangée après rangée, dans le sens du vent. */
    private void ripple(float time) {
        ripple = new Crater();
        Vec3 start = body(attacker, 0);
        double floor = groundBelow(level, start.add(0, 1, 0));
        for (double along = -2.5; along <= 6; along += 0.9) {
            for (double lane = -2.2; lane <= 2.2; lane += 0.9) {
                Vec3 spot = start.add(forward.scale(along)).add(side.scale(lane + between(-0.2, 0.2)));
                float born = time + (float) ((along + 2.5) * 0.07);
                ripple.heave(level, random, new Vec3(spot.x, floor, spot.z), forward, 0.13 + 0.05 * random.nextDouble(), 8, born, born + 0.2F);
            }
        }
    }

    @Override
    protected float end() {
        return charge + travel + SHOW;
    }

    private double blowing(float time) {
        return pulse(time, 0.25, 0.4, end(), 0.4);
    }

    @Override
    protected void tick(float time) {
        double blowing = blowing(time);
        if (!lead || blowing <= 0) {
            return;
        }
        if (ripple == null && time > charge) {
            ripple(time);
        }
        // Le vent le pousse, il se penche en avant
        Nudge.tilt(attacker, side.reverse(), 8 * blowing + 2 * Math.sin(time * 9) * blowing);
        for (int i = 0; i < 2; i++) {
            Vec3 at = body(attacker, between(0, 1.2)).subtract(forward.scale(between(1.5, 3))).add(side.scale(between(-2, 2)));
            add(smoke(Look.WIND, at, random.nextInt(12, 18)).speed(forward.scale(between(0.3, 0.45))).color(0xF0FBFF, 0.5).size(0.25 * breath, 0.6 * breath));
        }
        if (random.nextInt(3) == 0) {
            // Des plumes et des feuilles passent dans le vent
            Vec3 at = body(attacker, between(0.1, 1.1)).subtract(forward.scale(2.5)).add(side.scale(between(-1.6, 1.6)));
            add(Bit.flat(random.nextBoolean() ? Ink.FEATHER : Ink.LEAF, at, 24, random).speed(forward.scale(between(0.25, 0.35)).add(0, between(-0.01, 0.03), 0)).lit().size(0.26 * breath, 0.2 * breath));
        }
        if (time > charge) {
            // Sa vitesse monte
            double angle = between(0, Math.PI * 2);
            add(Bit.sprite(Ink.SPARK, body(attacker, between(0, 0.4)).add(Math.cos(angle) * girth(attacker) * 0.8, 0, Math.sin(angle) * girth(attacker) * 0.8), 14, random).speed(new Vec3(0, 0.08, 0)).color(0x80D8FF, 1).size(0.3 * breath, 0.1));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (ripple != null) {
            ripple.draw(brush, time);
        }
        double blowing = blowing(time);
        if (!lead || blowing <= 0) {
            return;
        }
        double before = 3.5;
        double whole = before + 6;
        for (int i = 0; i < LINES; i++) {
            // Chaque trait traverse le terrain, et fait une boucle au milieu
            double done = (time * 0.9 + i * 0.37) % 1;
            double lane = (i % 6 - 2.5) * 0.55;
            double high = 0.25 + 0.42 * (i % 4) * Math.max(1, attacker.getBbHeight() * 0.6);
            boolean curl = i % 3 == 0;
            Vec3[] path = new Vec3[STEPS + 1];
            double[] thin = new double[STEPS + 1];
            double[] wide = new double[STEPS + 1];
            for (int k = 0; k <= STEPS; k++) {
                double at = done * 1.35 - 0.35 * (1 - (double) k / STEPS);
                double turn = curl ? Math.PI * 2 * Math.clamp((at - 0.45) / 0.18, 0, 1) : 0;
                double along = at * whole - before - (curl ? 0.5 * Math.sin(turn) : 0);
                double lift = high + 0.15 * Math.sin(at * 9 + i) + (curl ? 0.5 * (1 - Math.cos(turn)) : 0);
                path[k] = body(attacker, 0).add(forward.scale(along)).add(side.scale(lane)).add(0, lift, 0);
                double shape = Math.sin(Math.PI * k / STEPS) * blowing;
                thin[k] = 0.022 * breath * shape;
                wide[k] = 0.09 * breath * shape;
            }
            brush.bright().color(0xF4FCFF, 1).tube(Ink.BEAM_CORE, path, thin, 5, 1, -time * 6);
            brush.color(0x90D0F0, 0.5 * blowing).tube(Ink.WIND, path, wide, 6, 1.5, -time * 8);
        }
    }
}
