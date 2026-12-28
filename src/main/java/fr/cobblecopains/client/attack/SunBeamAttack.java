package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Lance-Soleil : des rayons de soleil descendent du ciel sur l'attaquant, des feuilles tournent autour de lui
 * et un petit soleil grossit devant sa bouche. Puis un rayon énorme part vers la cible, et une colonne de lumière
 * tombe du ciel sur elle. Grand spectacle : le monde se dore.
 */
final class SunBeamAttack extends Attack {
    private static final float BEAM = 0.7F;
    private static final int STEPS = 20;
    private static final int GOLD = 0xFFE060;
    private static final int RAYS = 7;

    private final Finale finale = new Finale(0x5A4A10, GOLD, 0xFFFCE0);
    private final Vec3 there;
    private final double[] rayAngles = new double[RAYS];
    private Vec3 from;

    SunBeamAttack(Setup setup) {
        super(setup);
        there = ground(aim());
        for (int i = 0; i < RAYS; i++) {
            rayAngles[i] = Math.PI * 2 * i / RAYS + between(-0.3, 0.3);
        }
    }

    private float arrive() {
        return charge + travel;
    }

    private float stop() {
        return arrive() + BEAM;
    }

    @Override
    protected float end() {
        return stop() + 0.5F;
    }

    /** Le petit soleil, devant la bouche. */
    private Vec3 sun() {
        return from.add(forward.scale(0.45 * breath));
    }

    @Override
    protected void sounds() {
        streamSounds(BEAM);
    }

    @Override
    protected void tick(float time) {
        from = mouth();
        if (lead && time < end()) {
            BattleCamera.showSky(4 + power);
        }
        if (lead && time < charge) {
            // Il lève la tête vers le soleil et se gonfle de lumière
            Nudge.tilt(attacker, side.reverse(), -12 * ease(time / (0.6 * charge)));
            Nudge.swell(attacker, 0.05 * ease(time / charge), 0.05 * ease(time / charge));
            gather(Look.GRASS, body(attacker, 0.6), breath * 1.3);
            if (random.nextInt(2) == 0) {
                // Des grains de lumière tombent du ciel sur lui
                Vec3 spot = body(attacker, 0.5).add(anywhere(0.3).multiply(2, 0, 2)).add(0, between(3, 5), 0);
                add(Bit.sprite(Ink.GLOW, spot, random.nextInt(14, 20), random).color(GOLD, 0.8).size(0.22 * power, 0.05).speed(body(attacker, 0.6).subtract(spot).scale(0.06)));
            }
            if (random.nextInt(2) == 0) {
                Vec3 spot = body(attacker, 0.3).add(anywhere(0).multiply(girth(attacker) * 1.4, 0, girth(attacker) * 1.4));
                add(Bit.sprite(Ink.LEAF, spot, random.nextInt(24, 36), random).whirl(body(attacker, 0.3), 0.18).speed(new Vec3(0, between(0.03, 0.06), 0)).turn(between(-0.3, 0.3)).size(0.2 * power, 0.12 * power).lit());
            }
        }
        if (lead && time >= charge && time < stop()) {
            Nudge.tilt(attacker, side.reverse(), -12 + 18 * ease((time - charge) / 0.15));
            Nudge.move(attacker, forward.scale(-0.15 * pulse(time, charge, 0.1, stop(), 0.25)));
            Shake.at(from, 0.35);
        }
        if (passed(arrive())) {
            finale.strike(there, time, 12);
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, there, girth(target) + 1.2, 6, 90));
            if (hit) {
                impact(Look.GRASS, aim(), 2.2);
                knock(0.3);
            }
            Vec3 spot = hit ? aim() : there.add(0, 0.5, 0);
            for (int i = 0; i < 24; i++) {
                add(Bit.sprite(Ink.LEAF, spot, random.nextInt(24, 40), random).speed(anywhere(-0.2).scale(between(0.15, 0.35) * power)).fall(0.006, 0.9).turn(between(-0.4, 0.4)).size(0.24 * power, 0.18 * power).lit());
            }
        }
        if (hit && time > arrive() && time < stop()) {
            shiver(0.04);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead || from == null) {
            return;
        }
        finale.draw(brush, time);
        rays(brush, time);
        orb(brush, time);
        beam(brush, time);
        column(brush, time);
    }

    /** Les rayons de soleil qui descendent du ciel sur lui. */
    private void rays(Brush brush, float time) {
        double shown = pulse(time, 0.1, 0.4, charge + 0.2, 0.3);
        if (shown <= 0.01) {
            return;
        }
        Vec3 on = body(attacker, 0.6);
        for (int i = 0; i < RAYS; i++) {
            double angle = rayAngles[i] + time * 0.3;
            Vec3 high = on.add(Math.cos(angle) * 2.5, 7, Math.sin(angle) * 2.5);
            double flicker = 0.7 + 0.3 * Math.sin(time * 11 + i * 1.7);
            brush.bright().color(GOLD, 0.55 * shown * flicker).streak(Ink.RAY, on, high, 0.5 * power);
        }
    }

    /** Le petit soleil qui grossit devant la bouche, entouré de deux anneaux. */
    private void orb(Brush brush, float time) {
        double shown = ease(time / charge) * (1 - ease((time - stop()) / 0.2));
        if (shown <= 0.01) {
            return;
        }
        Vec3 sun = sun();
        double size = (0.7 + 0.1 * Math.sin(time * 18)) * breath * shown;
        brush.bright().color(GOLD, 0.9).sprite(Ink.GLOW, 0, brush.closer(sun, 0.3), 3.2 * size, 0);
        brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, brush.closer(sun, 0.3), 1.5 * size, time * 2);
        for (int i = 0; i < 2; i++) {
            double tilt = time * 2.5 + i * Math.PI / 2;
            Vec3 a = side.scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
            brush.color(0xFFF2A0, 0.8 * shown).hoop(Ink.BEAM, sun, a, forward, 1.1 * size, 0.06 * breath, 1, time * 4);
        }
    }

    /** Le rayon : énorme, avec des anneaux qui filent dessus. */
    private void beam(Brush brush, float time) {
        double head = Mth.clamp((time - charge) / travel, 0, 1);
        double tail = Mth.clamp((time - stop()) / 0.2, 0, 1);
        if (time < charge || tail >= 1) {
            return;
        }
        Vec3 start = sun();
        Vec3 to = aim();
        Vec3[] path = new Vec3[STEPS + 1];
        double[] core = new double[STEPS + 1];
        double[] jacket = new double[STEPS + 1];
        double[] halo = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double done = Mth.lerp((double) i / STEPS, tail, head);
            path[i] = start.lerp(to, done);
            double radius = power * (0.42 + 0.12 * done) * (1 + 0.06 * Math.sin(time * 40 + i));
            radius *= Math.min(1, (STEPS - i + 0.4) / 3) * (tail > 0 ? Math.min(1, (i + 0.4) / 3) : 1);
            core[i] = radius * 0.55;
            jacket[i] = radius;
            halo[i] = radius * 1.7;
        }
        brush.bright().color(GOLD, 0.5).tube(Ink.HALO, path, halo, 12, 3, -time * 9, 1, time * 2);
        brush.color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, path, core, 10, 2.2, -time * 8);
        brush.color(0xE8FFA0, 0.85).tube(Ink.BEAM, path, jacket, 12, 2.6, -time * 10, 1, time);
        for (int i = 0; i < 5; i++) {
            double done = Mth.lerp((time * 1.8 + i / 5.0) % 1, tail, head);
            brush.color(0xFFF6C0, 0.75).hoop(Ink.BEAM, start.lerp(to, done), side, new Vec3(0, 1, 0), 0.75 * power * (1 + 0.2 * done), 0.05 * power, 1, time * 3);
        }
    }

    /** La colonne de lumière qui tombe du ciel sur la cible. */
    private void column(Brush brush, float time) {
        double shown = pulse(time, arrive() - 0.05, 0.08, stop() + 0.3, 0.3);
        if (shown <= 0.01) {
            return;
        }
        double wide = (girth(target) * 0.9 + 0.3) * (0.7 + 0.3 * shown);
        brush.bright().color(GOLD, 0.32 * shown).band(Ink.HALO, there, wide * 1.3, wide * 1.1, 9, 8, time * 3);
        brush.color(0xFFFFFF, 0.35 * shown).band(Ink.HALO, there, wide * 0.6, wide * 0.5, 9, 6, -time * 4);
    }
}
