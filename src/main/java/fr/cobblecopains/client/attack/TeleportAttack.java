package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Téléport et Interversion : il se réduit à un trait de lumière, disparaît et reparaît ailleurs. */
final class TeleportAttack extends Attack {
    private static final float GAP = 0.36F;
    /** Combien de temps il met à s'effacer, puis à revenir. */
    private static final float THIN = 0.13F;
    private static final int PINK = 0xFF9CE8;
    private static final int BLUE = 0x90B8FF;

    /** Interversion : une seule disparition, deux flèches de lumière se croisent. */
    private final boolean ally;
    private final Vec3[] spots;
    private int gone;

    TeleportAttack(Setup setup, boolean ally) {
        super(setup);
        this.ally = ally;
        double far = girth(attacker) + 0.7 * breath;
        this.spots = ally ? new Vec3[]{Vec3.ZERO, Vec3.ZERO}
                : new Vec3[]{Vec3.ZERO, side.scale(-far).add(forward.scale(-0.3 * far)), side.scale(far).add(0, 0.9 * breath, 0), Vec3.ZERO};
    }

    private float jump(int i) {
        return charge + i * GAP;
    }

    @Override
    protected float end() {
        return jump(spots.length - 2) + 0.55F;
    }

    /** De 0 à 1 : à quel point il est réduit à un trait. */
    private double thin(float time) {
        double most = 0;
        for (int i = 0; i < spots.length - 1; i++) {
            most = Math.max(most, 1 - ease((Math.abs(time - jump(i)) - 0.03) / THIN));
        }
        return most;
    }

    private Vec3 spot(float time) {
        int at = 0;
        while (at < spots.length - 1 && time >= jump(at)) {
            at++;
        }
        return spots[at];
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge && random.nextInt(2) == 0) {
            Vec3 away = anywhere(-0.3).scale(girth(attacker) * 1.4);
            add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 9, random).speed(away.scale(-1 / 9.5)).color(random.nextBoolean() ? PINK : BLUE, 1).size(0.34 * breath, 0.1));
        }
        if (time >= end()) {
            return;
        }
        double thin = thin(time);
        Nudge.move(attacker, spot(time));
        Nudge.swell(attacker, -0.97 * thin, 0.5 * thin);
        while (gone < spots.length - 1 && time >= jump(gone)) {
            for (Vec3 place : new Vec3[]{spots[gone], spots[gone + 1]}) {
                Vec3 middle = body(attacker, 0.5).add(place);
                burst(middle, gone % 2 == 0 ? PINK : BLUE, 0.9 * breath);
                for (int i = 0; i < 8; i++) {
                    add(Bit.sprite(Ink.SPARK, middle.add(anywhere(-1).scale(girth(attacker) * 0.6)), random.nextInt(10, 18), random).speed(new Vec3(0, between(0.03, 0.12), 0)).color(random.nextBoolean() ? PINK : 0xFFFFFF, 1).size(0.3 * breath, 0.08));
                }
            }
            gone++;
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double thin = thin(time);
        Vec3 feet = body(attacker, 0).add(spot(time));
        double tall = attacker.getBbHeight();
        if (thin > 0.05) {
            // Le trait de lumière
            double radius = 0.09 * breath * thin;
            Vec3[] path = {feet.subtract(0, 0.1, 0), feet.add(0, tall * 0.7, 0), feet.add(0, tall * (1 + 1.2 * thin), 0)};
            brush.bright().color(0xFFE8FF, 1).tube(Ink.BEAM_CORE, path, new double[]{radius, radius, 0}, 8, 1, time * 4);
            brush.color(PINK, 0.6 * thin).tube(Ink.BEAM, path, new double[]{radius * 3, radius * 3, 0}, 8, 1, time * 6);
        }
        double rings = pulse(time, 0.2, 0.3, end(), 0.3);
        for (int i = 0; i < 3 && rings > 0; i++) {
            // Des anneaux montent et descendent autour de lui
            double part = 0.5 + 0.5 * Math.sin(time * 7 + i * 2.1);
            double radius = girth(attacker) * (1 - 0.55 * thin);
            brush.bright().color(i == 1 ? BLUE : PINK, 0.8 * rings).band(Ink.BEAM, feet.add(0, part * tall, 0), radius, radius, 0.12 * breath, 6, time * 3);
        }
        if (ally && time > charge - 0.35F) {
            double shown = pulse(time, charge - 0.35, 0.2, end(), 0.25);
            for (int k = 0; k < 2; k++) {
                arrow(brush, feet, k * Math.PI + (time - charge) * 5, k == 0 ? PINK : BLUE, shown);
            }
        }
    }

    /** Interversion : une flèche qui tourne autour de lui. */
    private void arrow(Brush brush, Vec3 feet, double from, int rgb, double shown) {
        int steps = 9;
        Vec3[] path = new Vec3[steps + 1];
        double[] radius = new double[steps + 1];
        double far = girth(attacker) * 1.35 + 0.2;
        for (int i = 0; i <= steps; i++) {
            double angle = from + 2 * i / (double) steps;
            path[i] = feet.add(Math.cos(angle) * far, 0.3 * breath, Math.sin(angle) * far);
            // La pointe s'élargit d'un coup, puis se referme
            radius[i] = (i == steps ? 0 : i == steps - 2 ? 0.2 : i == steps - 1 ? 0.1 : 0.07 * i / steps + 0.01) * breath * shown;
        }
        brush.bright().color(rgb, 1).tube(Ink.BEAM_CORE, path, radius, 6, 1, 0);
    }
}
