package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Hydrocanon : l'attaquant se cale sur ses pattes, l'eau se rassemble, puis deux colonnes d'eau énormes
 * partent en s'enroulant l'une autour de l'autre. Elles écrasent la cible, qui recule, et l'eau jaillit
 * tout autour d'elle en une couronne. Grand spectacle : le monde bleuit.
 */
final class HydroCannonAttack extends Attack {
    /** Combien de temps l'eau coule après avoir touché. */
    private static final float JET = 0.7F;
    private static final int STEPS = 20;
    private static final int BLUE = 0x58B8FF;

    private final Finale finale = new Finale(0x0E2E5A, BLUE, 0xE8F8FF);
    private final Vec3 there;
    private Vec3 from;

    HydroCannonAttack(Setup setup) {
        super(setup);
        there = ground(aim());
    }

    private float arrive() {
        return charge + travel;
    }

    private float stop() {
        return arrive() + JET;
    }

    @Override
    protected float end() {
        return stop() + 0.7F;
    }

    /** Les deux bouches d'où sort l'eau, de part et d'autre de la tête. */
    private Vec3 cannon(int which) {
        return from.add(side.scale((which == 0 ? 1 : -1) * 0.28 * breath)).add(0, 0.1 * breath, 0);
    }

    @Override
    protected void sounds() {
        streamSounds(JET);
    }

    @Override
    protected void tick(float time) {
        from = mouth();
        if (lead && time < end()) {
            BattleCamera.showSky(target.getBbHeight() + 2);
        }
        if (lead && time < charge) {
            // Il se cale sur ses pattes et l'eau se rassemble
            double brace = ease(time / (0.5 * charge));
            Nudge.swell(attacker, 0.07 * brace, -0.06 * brace);
            Nudge.tilt(attacker, side.reverse(), -5 * brace);
            for (int k = 0; k < 2; k++) {
                gather(Look.WATER, cannon(k), 0.7 * breath);
            }
            if (random.nextInt(2) == 0) {
                add(Bit.sprite(Ink.BUBBLE, body(attacker, 0).add(anywhere(0).multiply(girth(attacker), 0.2, girth(attacker))), random.nextInt(14, 22), random).speed(new Vec3(0, between(0.03, 0.07), 0)).size(0.18 * power, 0.25 * power));
            }
        }
        if (lead && time >= charge && time < stop()) {
            // L'eau le repousse en arrière
            Nudge.move(attacker, forward.scale(-0.22 * pulse(time, charge, 0.08, stop(), 0.25)));
            Nudge.tilt(attacker, side.reverse(), -5 + 3 * Math.sin(time * 40));
            Shake.at(from, 0.4);
            double head = Math.min(1, (time - charge) / travel);
            for (int i = 0; i < 3; i++) {
                Vec3 at = from.lerp(aim(), head * random.nextDouble());
                add(Bit.cube(Ink.WATER_CUBE, at.add(anywhere(-1).scale(0.35 * power)), random.nextInt(10, 18), random).speed(anywhere(-0.3).scale(0.12 * power).add(forward.scale(0.1))).fall(0.03, 0.96).lit().size(between(0.06, 0.13) * power, 0.03));
            }
        }
        if (passed(arrive())) {
            finale.strike(there, time, 0);
            add(new Mark(level, Ink.PUDDLE, null, there, girth(target) + 1.5, 8, (int) (20 * (end() - arrive())) + 60));
            if (hit) {
                impact(Look.WATER, aim(), 2.0);
                knock(0.55);
            }
        }
        if (time > arrive() && time < stop()) {
            // L'eau rejaillit de tous côtés
            Vec3 spot = hit ? aim() : there.add(0, 0.3, 0);
            for (int i = 0; i < 4; i++) {
                add(Bit.cube(Ink.WATER_CUBE, spot, random.nextInt(18, 30), random).speed(anywhere(0.2).scale(between(0.2, 0.45) * power)).fall(0.035, 0.97).floor(there.y + 0.05).lit().size(between(0.08, 0.16) * power, 0.04));
            }
            add(puff(Look.WATER, spot.add(anywhere(-1).scale(0.4)), random.nextInt(10, 16)).speed(anywhere(0).scale(0.08 * power)).size(0.6 * power, 1.4 * power));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
            if (from != null) {
                for (int k = 0; k < 2; k++) {
                    jet(brush, time, k);
                }
            }
        }
        crown(brush, time);
    }

    /** Une colonne d'eau : elle s'enroule autour de l'autre et grossit en avançant. */
    private void jet(Brush brush, float time, int which) {
        double head = Mth.clamp((time - charge) / travel, 0, 1);
        double tail = Mth.clamp((time - stop()) / 0.2, 0, 1);
        Vec3 start = cannon(which);
        if (time < charge) {
            // Une boule d'eau qui tourne au bout de chaque canon
            double grown = ease(time / charge);
            brush.color(0xFFFFFF, 0.9).bubble(Ink.BUBBLE, start, 0.22 * breath * grown, 0.22 * breath * grown, 1, 2, time * 3);
            return;
        }
        if (tail >= 1) {
            return;
        }
        Vec3 to = aim();
        Vec3[] path = new Vec3[STEPS + 1];
        double[] core = new double[STEPS + 1];
        double[] jacket = new double[STEPS + 1];
        double[] halo = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double done = Mth.lerp((double) i / STEPS, tail, head);
            double angle = done * 10 - time * 14 + which * Math.PI;
            Vec3 twist = side.scale(Math.cos(angle)).add(0, Math.sin(angle), 0).scale(0.28 * breath * (1 - done));
            path[i] = start.lerp(to, done).add(twist);
            double radius = power * (0.17 + 0.25 * done) * (1 + 0.1 * Math.sin(done * 24 - time * 36));
            radius *= Math.min(1, (STEPS - i + 0.4) / 3) * (tail > 0 ? Math.min(1, (i + 0.4) / 3) : 1);
            core[i] = radius * 0.55;
            jacket[i] = radius;
            halo[i] = radius * 1.45;
        }
        brush.bright().color(BLUE, 0.35).tube(Ink.HALO, path, halo, 10, 3, -time * 9, 1, time * 2);
        brush.litAt(start).color(0xE8F8FF, 1).tube(Ink.STREAM_CORE, path, core, 8, 1.4, -time * 12);
        brush.color(0xFFFFFF, 0.9).tube(Ink.STREAM, path, jacket, 10, 1.8, -time * 14, 2, time * 2);
        // L'écume tourne à la sortie du canon
        brush.color(0xFFFFFF, 0.8).hoop(Ink.STREAM, start.add(forward.scale(0.15 * breath)), side, new Vec3(0, 1, 0), 0.26 * power * (1 + 0.15 * Math.sin(time * 30)), 0.06 * power, 1, time * 4);
    }

    /** La couronne d'eau qui jaillit autour de la cible, puis retombe. */
    private void crown(Brush brush, float time) {
        double since = time - arrive();
        if (since < 0 || since > JET + 0.5) {
            return;
        }
        double up = Math.sin(Math.min(1, since / (JET + 0.5)) * Math.PI);
        double wide = girth(target) + 0.4 + 0.5 * since;
        double tall = (target.getBbHeight() * 0.9 + 0.8) * up;
        brush.color(0xFFFFFF, 0.8 * up).band(Ink.STREAM, there.add(0, 0.02, 0), wide * 0.85, wide * 1.15, tall, 6, time * 2);
        brush.color(0xFFFFFF, 0.5 * up).band(Ink.STREAM, there.add(0, 0.02, 0), wide * 1.2, wide * 1.6, tall * 0.55, 8, -time * 2);
    }
}
