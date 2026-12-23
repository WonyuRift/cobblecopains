package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** Ultralaser : toute la lumière autour de lui est aspirée dans sa bouche, puis un rayon énorme part, creuse le sol et explose sur la cible. Il doit ensuite reprendre son souffle. */
final class HyperBeamAttack extends Attack {
    private static final int GOLD = 0xFF9A30;
    private static final int PALE = 0xFFE0A0;
    /** Combien de temps le rayon reste. */
    private static final float LAST = 1.1F;
    private static final float AFTER = 1.3F;
    private static final int RINGS = 6;

    private final Vec3 end;
    /** Les traces de brûlure déjà posées le long du rayon. */
    private int burnt;
    private boolean blown;

    HyperBeamAttack(Setup setup) {
        super(setup);
        this.end = hit ? body(target, 0.5) : aim();
    }

    private float fire() {
        return charge;
    }

    private float arrive() {
        return charge + travel;
    }

    /** La fin du rayon : la grande explosion. */
    private float stop() {
        return arrive() + LAST;
    }

    @Override
    protected float end() {
        return stop() + AFTER;
    }

    /** L'épaisseur du rayon : il s'amincit avant de s'éteindre. */
    private double thick(float time) {
        return pulse(time, fire(), 0.06, stop(), 0.25);
    }

    @Override
    protected void tick(float time) {
        Vec3 mouth = mouth();
        if (lead && time > 0.1F && time < fire()) {
            // La lumière autour de lui est aspirée
            for (int i = 0; i < 3; i++) {
                Vec3 from = mouth.add(anywhere(-0.4).scale(between(1.4, 2.8) * breath));
                add(Bit.sprite(Ink.SPARK, from, 9, random).speed(mouth.subtract(from).scale(1 / 9.0)).color(i == 0 ? 0xFFFFFF : GOLD, 1).size(0.32 * breath, 0.06 * breath));
            }
            if (random.nextInt(2) == 0) {
                Vec3 feet = body(attacker, 0).add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(1.5, 2.5) * breath));
                add(smoke(Look.NORMAL, feet.add(0, 0.1, 0), 12).speed(body(attacker, 0).subtract(feet).scale(1 / 14.0).add(0, 0.02, 0)).size(0.5 * breath, 0.2 * breath));
            }
        }
        if (time > fire() - 0.4F && time < stop()) {
            // Il tremble de toute sa force, et le rayon le repousse
            Vec3 shake = side.scale(((int) (time * 20) % 2 == 0 ? 1 : -1) * 0.02 * breath);
            Nudge.move(attacker, time < fire() ? shake : shake.add(forward.scale(-0.22 * breath * thick(time))));
        }
        if (time >= fire() && time < stop()) {
            double reached = Math.min(1, (time - fire()) / Math.max(travel, 0.05));
            int count = (int) (mouth.distanceTo(end) / 0.8);
            // Le sol brûle sous le rayon, à mesure qu'il avance
            while (burnt < count * reached) {
                Vec3 at = mouth.lerp(end, (burnt + 0.5) / count);
                Vec3 below = new Vec3(at.x, groundBelow(level, at.add(0, 0.5, 0)), at.z);
                if (at.y - below.y < 3) {
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, below, 0.45 * power, 3, 120));
                }
                burnt++;
            }
            if (lead && (int) (time * 20) % 3 == 0) {
                Shake.at(end, 0.5);
            }
            if (time >= arrive()) {
                if (hit) {
                    shiver(0.06);
                }
                if (random.nextInt(2) == 0) {
                    burst(end.add(anywhere(-1).scale(0.4 * power)), GOLD, 0.6 * power);
                }
                for (int i = 0; i < 3; i++) {
                    add(Bit.sprite(Ink.SPARK, end, random.nextInt(8, 16), random).speed(anywhere(-0.3).scale(between(0.15, 0.35) * power)).fall(0.02, 0.92).color(i == 0 ? 0xFFFFFF : GOLD, 1).size(0.3 * power, 0.05));
                }
                if (random.nextInt(3) == 0) {
                    add(smoke(Look.FIRE, end.add(anywhere(0).scale(0.6 * power)), random.nextInt(16, 26)).speed(new Vec3(0, between(0.04, 0.08), 0)).fall(-0.001, 0.96).size(0.5 * power, 1.3 * power));
                }
            }
        }
        if (!blown && time >= stop()) {
            blown = true;
            Vec3 ground = ground(end);
            Shake.at(end, hit ? 2.6 : 1.8);
            knock(0.4);
            add(Bit.sprite(Ink.FLASH, end, 7, random).color(0xFFFFFF, 1).size(3 * power, 0.6));
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, 1.8 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 120));
            debris(ground, 22, 0.38 * power);
            dust(ground, 2 * power, 20);
            for (int i = 0; i < 10; i++) {
                add(smoke(Look.FIRE, end.add(anywhere(-0.3).scale(0.5 * power)), random.nextInt(24, 40)).speed(anywhere(0.2).scale(between(0.04, 0.12) * power).add(0, 0.05, 0)).fall(-0.002, 0.95).size(0.7 * power, 1.9 * power));
            }
        }
        if (lead && time > stop() + 0.1F && time < end() - 0.3F && random.nextInt(3) == 0) {
            // Il reprend son souffle
            add(Bit.sprite(Ink.PUFF, mouth.add(anywhere(0).scale(0.15)), random.nextInt(12, 20), random).speed(new Vec3(0, 0.04, 0).add(forward.scale(0.02))).color(0xF0F0F0, 0.7).lit().size(0.2 * breath, 0.5 * breath));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double beam = thick(time);
        double blast = pulse(time, stop() - 0.02, 0.03, stop() + 0.35, 0.25);
        dim(brush, 0x1A0E04, 0.45 * pulse(time, 0.1, 0.6, end(), 0.6) * (1 - 0.35 * Math.max(beam, blast)));
        flash(brush, 0xFFF0D0, 0.25 * pulse(time, fire() - 0.02, 0.03, fire() + 0.15, 0.1) + 0.35 * blast);
        Vec3 mouth = brush.closer(mouth(), 0.1);
        gather(brush, time, mouth);
        if (beam > 0) {
            double reached = ease((time - fire()) / Math.max(travel, 0.05));
            Vec3 front = mouth.lerp(end, reached);
            Vec3[] path = new Vec3[6];
            for (int i = 0; i < path.length; i++) {
                path[i] = mouth.lerp(front, (double) i / (path.length - 1));
            }
            double wobble = 1 + 0.08 * Math.sin(time * 47);
            brush.bright().color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, path, taper(0.2 * power * beam * wobble), 8, 1, 0);
            brush.color(GOLD, 0.9 * beam).tube(Ink.HALO, path, taper(0.42 * power * wobble), 10, 1, 0);
            brush.color(PALE, 0.35 * beam).tube(Ink.HALO, path, taper(0.75 * power), 12, 1, 0);
            // Des anneaux filent le long du rayon
            Vec3 axis = front.subtract(mouth);
            if (axis.lengthSqr() > 0.01) {
                Vec3 a = Brush.across(axis);
                Vec3 b = a.cross(axis.normalize());
                for (int k = 0; k < RINGS; k++) {
                    double along = ((time * 2.4 + (double) k / RINGS) % 1);
                    brush.color(PALE, 0.75 * beam * Math.sin(Math.PI * along)).hoop(Ink.HALO, mouth.lerp(front, along), a, b, 0.6 * power * beam * Math.min(1, along * 4), 0.04 * power, 1, 0);
                }
            }
            brush.color(GOLD, 0.8 * beam).sprite(Ink.GLOW, 0, mouth, 2.2 * breath, 0);
            if (time > arrive()) {
                Vec3 hitAt = brush.closer(end, 0.4);
                double swell = 1 + 0.15 * Math.sin(time * 31);
                brush.color(GOLD, 0.85 * beam).sprite(Ink.GLOW, 0, hitAt, 3.6 * power * swell, 0);
                brush.color(0xFFFFFF, beam).sprite(Ink.FLASH, 0, hitAt, 1.6 * power * swell, time * 9);
                brush.color(PALE, 0.4 * beam).bubble(Ink.HALO, end, 1.1 * power * swell, 1.1 * power * swell, 1, 4, time * 4);
            }
        }
        if (time > stop()) {
            // La grande explosion
            float since = time - stop();
            double grown = ease(since / 0.5);
            double fading = pulse(since, 0, 0.03, AFTER - 0.2, 0.6);
            brush.bright().color(GOLD, 0.5 * fading).bubble(Ink.HALO, end, power * (0.7 + 1.5 * grown), power * (0.5 + 1.2 * grown), 1, 4, time * 2);
            brush.color(0xFFF4E0, 0.8 * blast).sprite(Ink.GLOW, 0, brush.closer(end, 0.5), 6 * power, 0);
            shockwave(brush, ground(end), since / 0.55, 5 * power, PALE);
        }
    }

    /** La lumière se rassemble dans sa bouche : une boule qui grossit, des anneaux qui se referment. */
    private void gather(Brush brush, float time, Vec3 mouth) {
        double charging = pulse(time, 0.1, fire() - 0.1, fire() + 0.15, 0.1);
        if (!lead || charging <= 0) {
            return;
        }
        double size = ease((time - 0.1) / (fire() - 0.1));
        brush.bright().color(GOLD, 0.7 * charging).sprite(Ink.GLOW, 0, mouth, (0.6 + 1.8 * size) * breath, 0);
        brush.color(0xFFFFFF, charging).bubble(Ink.BEAM_CORE, mouth, (0.06 + 0.22 * size) * breath, (0.06 + 0.22 * size) * breath, 1, 2, time * 4);
        brush.color(0xFFFFFF, charging).sprite(Ink.FLASH, 0, mouth, (0.4 + 0.6 * size) * breath, time * 7);
        Vec3 a = side;
        Vec3 b = new Vec3(0, 1, 0);
        for (int k = 0; k < 2; k++) {
            double closing = (time * 3 + k * 0.5) % 1;
            brush.color(PALE, 0.7 * charging * closing).hoop(Ink.HALO, mouth, a, b, (1.5 - 1.2 * closing) * breath, 0.04 * breath, 1, 0);
        }
    }

    /** Fin à sa bouche, pour ne pas le cacher, puis de pleine taille. */
    private static double[] taper(double radius) {
        double[] around = new double[6];
        Arrays.fill(around, radius);
        around[0] = radius * 0.35;
        around[1] = radius * 0.8;
        return around;
    }
}
