package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Télékinésie : il tord une cuillère par la pensée, et la cible n'arrive plus à se concentrer. */
final class KinesisAttack extends Attack {
    private static final float HOLD = 0.8F;
    private static final int STEPS = 14;
    private static final int PINK = 0xFF90E0;

    private boolean bent;
    private boolean reached;
    /** Les blocs du sol qui se soulèvent autour de la cible. */
    private Crater lifted;

    KinesisAttack(Setup setup) {
        super(setup);
    }

    private float close() {
        return charge + travel + HOLD;
    }

    @Override
    protected float end() {
        // Les blocs soulevés ont le temps de retomber
        return close() + (hit ? 0.5F : 0);
    }

    /** Le bas de la cuillère, qui flotte devant lui. */
    private Vec3 handle(float time) {
        return body(attacker, 0.55).add(forward.scale(attacker.getBbWidth() * 0.5 + 0.55 * breath)).add(0, 0.05 * Math.sin(time * 4), 0);
    }

    @Override
    protected void tick(float time) {
        if (lead && time > 0.25F && time < charge && random.nextInt(2) == 0) {
            Vec3 spoon = handle(time).add(0, 0.5 * breath, 0);
            Vec3 away = anywhere(-0.6).scale(0.8 * breath);
            add(Bit.sprite(Ink.SPARK, spoon.add(away), 8, random).speed(away.scale(-1 / 8.5)).color(PINK, 1).size(0.26 * breath, 0.08));
        }
        if (lead && !bent && time >= charge) {
            bent = true;
            burst(handle(time).add(0, 0.7 * breath, 0), PINK, 0.9 * breath);
        }
        if (time < charge + travel || time >= close() - 0.1F) {
            return;
        }
        if (!reached) {
            reached = true;
            burst(aim(), PINK, (hit ? 1 : 0.5) * power);
            if (hit && lead) {
                // Sa pensée soulève aussi le sol autour de la cible
                Vec3 center = body(target, 0);
                Vec3 floor = new Vec3(center.x, groundBelow(level, center.add(0, 1.5, 0)), center.z);
                lifted = new Crater();
                for (int i = 0; i < 6; i++) {
                    double angle = i * Math.PI * 2 / 6 + between(-0.25, 0.25);
                    double out = girth(target) * 0.5 + 0.4 + between(0, 1.2) * Math.min(1.3, power);
                    lifted.levitate(level, random, floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out), between(0.5, 1) * 1.1 * Math.min(1.3, power), time + (float) between(0, 0.2), close() - (float) between(0.1, 0.25));
                }
            }
        }
        if (hit) {
            // Tout tangue autour d'elle
            Nudge.tilt(target, forward, 13 * Math.sin((time - charge - travel) * 9) * pulse(time, charge + travel, 0.1, close() - 0.1, 0.25));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lifted != null) {
            lifted.draw(brush, time);
        }
        if (lead) {
            spoon(brush, time);
        }
        Vec3 from = handle(time).add(0, 0.7 * breath, 0);
        Vec3 to = hit ? shown(target, 0.55, brush) : aim();
        for (int i = 0; i < 4; i++) {
            // Des ondes vont de la cuillère à la cible
            double done = (time - charge - i * 0.07) / travel;
            if (done > 0 && done < 1) {
                brush.bright().color(i % 2 == 0 ? PINK : 0xA0B8FF, 1).hoop(Ink.BEAM_CORE, from.lerp(to, done), side, new Vec3(0, 1, 0), (0.15 + 0.55 * done) * power, 0.03 * power, 8, 0);
            }
        }
        double shown = hit ? pulse(time, charge + travel, 0.12, close(), 0.25) : 0;
        for (int i = 0; i < 2 && shown > 0; i++) {
            // Deux anneaux penchés tournent autour de sa tête
            Vec3 a = side.yRot((float) (time * 3 + i * 1.6));
            Vec3 b = a.cross(new Vec3(0, 1, 0)).scale(0.9).add(0, i == 0 ? 0.45 : -0.45, 0).normalize();
            brush.bright().color(i == 0 ? PINK : 0xA0B8FF, 1).hoop(Ink.BEAM_CORE, shown(target, 0.85, brush), a, b, girth(target) * 0.9, 0.03 * power * shown, 8, 0);
        }
    }

    /** La cuillère : un manche qui se tord, puis le cuilleron. */
    private void spoon(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.2, charge + travel + 0.45, 0.2);
        if (shown <= 0) {
            return;
        }
        double curl = 1.9 * ease((time - 0.55 * charge) / (0.45 * charge)) + 0.05 * Math.sin(time * 30) * (time < charge ? 1 : 0);
        double part = 1.25 * breath * shown / STEPS;
        Vec3[] path = new Vec3[STEPS + 1];
        double[] radius = new double[STEPS + 1];
        path[0] = handle(time);
        for (int i = 0; i <= STEPS; i++) {
            // Le manche plie au milieu, le cuilleron est au bout
            double angle = curl * ease((i - 3) / 5.0);
            if (i > 0) {
                path[i] = path[i - 1].add(side.scale(Math.sin(angle) * part)).add(0, Math.cos(angle) * part, 0);
            }
            double bowl = (i - 9) / 5.0;
            radius[i] = (bowl > 0 ? 0.035 + 0.13 * Math.sin(Math.PI * bowl) : 0.035 + (i == 0 ? 0.02 : 0)) * breath * shown;
        }
        radius[STEPS] = 0;
        Vec3 middle = path[STEPS / 2];
        brush.bright().color(PINK, 0.55 * shown).sprite(Ink.GLOW, 0, brush.closer(middle, -0.3 * breath), 1.9 * breath * shown, 0);
        brush.color(0xE0E8F4, 1).tube(Ink.KNUCKLE, path, radius, 8, 1, 0);
    }
}
