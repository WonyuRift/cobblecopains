package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Lance-Flammes : des braises se rassemblent dans la gueule, puis un jet de feu épais part vers la cible.
 * Le sol prend feu derrière lui, avec de vraies flammes de Minecraft, et la cible disparaît dans un tourbillon de feu.
 * Grand spectacle : le monde rougeoie.
 */
final class FlameJetAttack extends Attack {
    /** Combien de temps le jet dure après avoir touché, et combien de temps le sol brûle ensuite. */
    private static final float JET = 0.75F;
    private static final float BURN = 0.6F;
    private static final int STEPS = 18;
    private static final int ORANGE = 0xFF8A2A;
    private static final BlockState FIRE = Blocks.FIRE.defaultBlockState();

    /** Une flamme posée au sol. */
    private record Flame(Vec3 spot, double size, float born) { }

    private final List<Flame> flames = new ArrayList<>();
    private final Finale finale = new Finale(0x5A1E0A, ORANGE, 0xFFF0C0);
    private final Vec3 there;
    private Vec3 from;

    FlameJetAttack(Setup setup) {
        super(setup);
        there = ground(aim());
        Vec3 feet = body(attacker, 0);
        Vec3 start = feet.add(forward.scale(girth(attacker) + 0.6));
        int count = Math.max(2, (int) (start.distanceTo(there) / 0.8));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = floorAt(start.lerp(there, part).add(side.scale(between(-0.7, 0.7))));
            flames.add(new Flame(spot, (0.6 + 0.5 * part) * between(0.8, 1.2), charge + travel * (float) part + 0.05F));
        }
        // Un cercle de feu autour de la cible
        for (int k = 0; k < 8; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(360.0 * k / 8 + between(-15, 15)));
            Vec3 spot = floorAt(there.add(out.scale(girth(target) * 0.9 + between(0.3, 1.1))));
            flames.add(new Flame(spot, (0.9 + 0.3 * Math.min(2, girth(target))) * between(0.8, 1.2), charge + travel + 0.03F * k));
        }
    }

    private float arrive() {
        return charge + travel;
    }

    /** Quand le jet s'arrête. */
    private float stop() {
        return arrive() + JET;
    }

    @Override
    protected float end() {
        return stop() + BURN;
    }

    private Vec3 floorAt(Vec3 spot) {
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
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
            // Il prend son souffle : la tête en arrière, des braises dans la gueule
            Nudge.tilt(attacker, side.reverse(), -9 * ease(time / charge));
            Nudge.swell(attacker, 0.05 * ease(time / charge), 0.03 * ease(time / charge));
            gather(Look.FIRE, from, breath);
            if (random.nextInt(2) == 0) {
                add(Bit.fire(Ink.FLAME, from.add(anywhere(-1).scale(0.15 * breath)), random.nextInt(6, 10), random).speed(new Vec3(0, 0.03, 0)).size(0.3 * breath, 0.05));
            }
        }
        if (lead && time >= charge && time < stop()) {
            // Il crache de toutes ses forces et le jet le repousse
            Nudge.tilt(attacker, side.reverse(), -9 + 15 * ease((time - charge) / 0.12));
            Nudge.move(attacker, forward.scale(-0.1 * pulse(time, charge, 0.1, stop(), 0.2)));
            Shake.at(from, 0.3);
            double head = Math.min(1, (time - charge) / travel);
            for (int i = 0; i < 3; i++) {
                Vec3 at = from.lerp(aim(), head * random.nextDouble());
                add(Bit.fire(Ink.FLAME, at.add(anywhere(-1).scale(0.3 * power)), random.nextInt(8, 14), random).speed(forward.scale(0.15).add(0, 0.04, 0)).size(0.7 * power, 0.2 * power));
                if (random.nextInt(2) == 0) {
                    add(smoke(Look.FIRE, at.add(0, 0.4 * power, 0), random.nextInt(16, 26)).speed(new Vec3(0, 0.05, 0)).size(0.5 * power, 1.2 * power));
                }
            }
        }
        for (Flame flame : flames) {
            if (passed(flame.born)) {
                add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, flame.spot, 0.5 + flame.size * 0.5, 4, (int) (20 * (end() - flame.born)) + 40));
                add(puff(Look.FIRE, flame.spot.add(0, 0.3, 0), random.nextInt(8, 12)).size(0.6 * flame.size, 0.2));
            }
        }
        if (passed(arrive())) {
            finale.strike(there, time, 0);
            if (hit) {
                impact(Look.FIRE, aim(), 1.8);
            }
        }
        if (hit && time > arrive() && time < stop() + 0.3F) {
            shiver(0.035);
            // La cible brûle : des flammes montent tout autour d'elle
            Vec3 spot = there.add(anywhere(0).multiply(girth(target) * 0.8, 0, girth(target) * 0.8));
            add(Bit.fire(Ink.FLAME, spot, random.nextInt(12, 20), random).speed(new Vec3(0, between(0.08, 0.14), 0)).size(0.8 * power, 0.3 * power));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
            jet(brush, time);
        }
        for (Flame flame : flames) {
            double shown = ease((time - flame.born) / 0.15) * (1 - ease((time - stop() - BURN * 0.4) / (BURN * 0.6)));
            if (shown > 0.01) {
                // Une vraie flamme de Minecraft, étirée vers le haut
                double size = flame.size * shown;
                double tall = size * (1.1 + 0.15 * Math.sin(time * 13 + flame.spot.x));
                brush.state(FIRE, flame.spot.add(0, tall / 2 - 0.02, 0), new Vec3(size / 2, 0, 0), new Vec3(0, tall / 2, 0), new Vec3(0, 0, size / 2));
            }
        }
        swirl(brush, time);
    }

    /** Le jet : il file vers la cible, gronde un moment, puis se retire. */
    private void jet(Brush brush, float time) {
        double head = Mth.clamp((time - charge) / travel, 0, 1);
        double tail = Mth.clamp((time - stop()) / 0.18, 0, 1);
        if (time < charge || tail >= 1 || from == null) {
            return;
        }
        Vec3 to = aim();
        Vec3[] path = new Vec3[STEPS + 1];
        double[] core = new double[STEPS + 1];
        double[] jacket = new double[STEPS + 1];
        double[] halo = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double done = Mth.lerp((double) i / STEPS, tail, head);
            // Le jet ondule et s'élargit en avançant
            Vec3 wave = side.scale(Math.sin(done * 9 - time * 16) * 0.08 * power * done).add(0, Math.cos(done * 7 - time * 13) * 0.06 * power * done, 0);
            path[i] = from.lerp(to, done).add(wave);
            double radius = power * (0.16 + 0.42 * done) * (1 + 0.12 * Math.sin(done * 20 - time * 30));
            radius *= Math.min(1, (STEPS - i + 0.4) / 3) * (tail > 0 ? Math.min(1, (i + 0.4) / 3) : 1);
            core[i] = radius * 0.5;
            jacket[i] = radius;
            halo[i] = radius * 1.5;
        }
        brush.bright().color(ORANGE, 0.45).tube(Ink.HALO, path, halo, 10, 3, -time * 8, 1, time * 2);
        brush.color(0xFFF2B0, 1).tube(Ink.FIRE_CORE, path, core, 8, 1.6, -time * 9);
        brush.color(0xFFFFFF, 0.95).tube(Ink.FIRE_STREAM, path, jacket, 10, 2, -time * 11, 2, time * 1.5);
        brush.color(0xFFB040, 1).sprite(Ink.GLOW, 0, brush.closer(from, 0.3), 1.4 * breath, 0);
    }

    /** Le tourbillon de feu qui engloutit la cible. */
    private void swirl(Brush brush, float time) {
        double shown = pulse(time, arrive(), 0.12, stop() + 0.2, 0.3);
        if (!hit || shown <= 0.01) {
            return;
        }
        Vec3 feet = there;
        double tall = (target.getBbHeight() * 1.4 + 0.8) * shown;
        double wide = girth(target) * 0.95 + 0.2;
        for (int i = 0; i < 4; i++) {
            double angle = time * 5 + i * Math.PI / 2;
            Vec3 at = feet.add(Math.cos(angle) * wide * 0.5, 0, Math.sin(angle) * wide * 0.5);
            brush.bright().color(0xFFFFFF, 1).crossed(Ink.FLAME, (int) (time * 16) + i * 2, at, at.add(0, tall, 0), wide * 1.1, angle);
        }
        brush.color(ORANGE, 0.5 * shown).sprite(Ink.GLOW, 0, feet.add(0, tall * 0.5, 0), 2.4 * wide, 0);
    }
}
