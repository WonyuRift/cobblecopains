package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Laser Glace : le froid se concentre devant la bouche, puis un rayon gèle tout sur son passage.
 * Des cristaux de glace sortent du sol derrière lui, et la cible se retrouve prise dans un bloc de glace hérissé de pointes,
 * qui vole en éclats. Grand spectacle : le monde bleuit et le sol givre.
 */
final class IceBeamAttack extends Attack {
    /** Combien de temps le rayon reste après avoir touché, puis combien de temps la glace tient. */
    private static final float BEAM = 0.5F;
    private static final float HOLD = 0.9F;
    private static final int STEPS = 18;
    private static final int TINT = 0x60C8FF;
    private static final BlockState ICE = Blocks.ICE.defaultBlockState();

    /** Un cristal de glace : il sort quand le rayon passe au-dessus. */
    private record Crystal(Vec3 base, Vec3 tip, double width, float born, double spin) { }

    private final List<Crystal> crystals = new ArrayList<>();
    private final List<Crystal> spikes = new ArrayList<>();
    private final Finale finale = new Finale(0x1A3A5E, 0x9CE8FF, 0xF0FCFF);
    private final Vec3 feet;
    private final Vec3 there;
    private Vec3 from;

    IceBeamAttack(Setup setup) {
        super(setup);
        feet = floorAt(body(attacker, 0));
        there = ground(aim());
        // Les cristaux, le long du chemin du rayon, de plus en plus grands
        Vec3 start = feet.add(forward.scale(girth(attacker) + 0.2));
        Vec3 stop = there.subtract(forward.scale(hit ? girth(target) * 0.8 + 0.2 : 0));
        int count = Math.max(3, (int) (start.distanceTo(stop) / 0.55));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            for (int k = 0; k < 2; k++) {
                Vec3 spot = floorAt(start.lerp(stop, part).add(side.scale(between(-0.6, 0.6))));
                Vec3 way = anywhere(0.55).add(forward.scale(0.3)).normalize();
                double height = (0.5 + 0.9 * part) * (0.7 + 0.3 * power) * between(0.7, 1.2);
                crystals.add(new Crystal(spot, spot.add(way.scale(height)), (0.12 + 0.12 * part) * power, charge + travel * (float) part, random.nextDouble()));
            }
        }
        // Le sol gèle autour de la cible : un champ de cristaux, sauf du côté de l'attaquant pour qu'on la voie
        for (int k = 0; k < 11; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(40 + 280.0 * (k + between(0.1, 0.9)) / 11));
            Vec3 spot = floorAt(there.add(out.scale(girth(target) * 0.9 + between(0.4, 1.9))));
            Vec3 way = out.scale(between(0.25, 0.6)).add(0, 1, 0).normalize();
            double height = (0.6 + 0.35 * power) * between(0.7, 1.4);
            crystals.add(new Crystal(spot, spot.add(way.scale(height)), (0.15 + 0.08 * power) * between(0.8, 1.2), arrive() + 0.02F * k, random.nextDouble()));
        }
        // Les pointes qui hérissent le bloc de glace
        if (hit) {
            for (int k = 0; k < 7; k++) {
                Vec3 out = anywhere(-0.2);
                Vec3 base = body(target, 0.5).add(out.multiply(girth(target) * 0.7, target.getBbHeight() * 0.45, girth(target) * 0.7));
                spikes.add(new Crystal(base, base.add(out.scale((0.5 + 0.3 * Math.min(2, girth(target))) * between(0.8, 1.3))), 0.16 + 0.08 * Math.min(2, girth(target)), arrive() + 0.1F + 0.03F * k, random.nextDouble()));
            }
        } else {
            for (int k = 0; k < 6; k++) {
                Vec3 spot = floorAt(there.add(anywhere(0).multiply(0.9, 0, 0.9)));
                Vec3 way = anywhere(0.5);
                spikes.add(new Crystal(spot, spot.add(way.scale(between(0.8, 1.4) * power)), 0.2 * power, arrive() + 0.03F * k, random.nextDouble()));
            }
        }
    }

    private float arrive() {
        return charge + travel;
    }

    /** Quand la glace vole en éclats. */
    private float shatter() {
        return arrive() + HOLD;
    }

    @Override
    protected float end() {
        return shatter() + 0.15F;
    }

    private Vec3 floorAt(Vec3 spot) {
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
    }

    @Override
    protected void sounds() {
        streamSounds(BEAM);
    }

    @Override
    protected void tick(float time) {
        from = mouth();
        if (lead && time < end()) {
            BattleCamera.showSky(2 + power);
        }
        if (lead && time < charge) {
            // Le froid se rassemble devant la bouche, et le sol givre sous lui
            gather(Look.ICE, from, breath);
            if (passed(0.1F)) {
                add(new Mark(level, Ink.FROST, null, feet, girth(attacker) + 1.2, 16, (int) (20 * end())));
            }
            if (random.nextInt(2) == 0) {
                Vec3 spot = from.add(anywhere(-1).scale(between(0.8, 1.4) * breath));
                add(Bit.cube(Ink.ICE_CUBE, spot, random.nextInt(10, 16), random).whirl(from, 0.2).speed(from.subtract(spot).scale(0.08)).fall(0, 0.95).lit().size(between(0.08, 0.14) * breath, 0.02));
            }
            Nudge.tilt(attacker, side.reverse(), -6 * ease(time / charge));
        }
        if (lead && time >= charge && time < arrive() + BEAM) {
            // Le rayon le repousse en arrière
            Nudge.tilt(attacker, side.reverse(), -6 + 4 * ease((time - charge) / 0.15));
            Nudge.move(attacker, forward.scale(-0.12 * pulse(time, charge, 0.1, arrive() + BEAM, 0.2)));
            Shake.at(from, 0.25);
        }
        for (Crystal crystal : crystals) {
            if (passed(crystal.born)) {
                add(puff(Look.ICE, crystal.base.add(0, 0.2, 0), random.nextInt(10, 16)).size(0.4 * power, 0.8 * power));
                if (random.nextInt(3) == 0) {
                    add(new Mark(level, Ink.FROST, null, crystal.base, 0.6 + crystal.width * 2, 6, (int) (20 * (end() - crystal.born)) + 20));
                }
            }
        }
        if (passed(arrive())) {
            finale.strike(there, time, 0);
            add(new Mark(level, Ink.FROST, null, there, girth(target) + 1.4, 6, (int) (20 * (end() - arrive())) + 30));
            if (hit) {
                impact(Look.ICE, aim(), 1.6);
            }
        }
        if (passed(shatter())) {
            // La glace vole en éclats
            Vec3 heart = hit ? body(target, 0.5) : there.add(0, 0.6, 0);
            for (int i = 0; i < 34; i++) {
                add(Bit.cube(Ink.ICE_CUBE, heart.add(anywhere(-1).scale(girth(target) * 0.6)), random.nextInt(20, 34), random).speed(anywhere(-0.3).scale(between(0.15, 0.4) * power))
                        .fall(0.03, 0.96).floor(there.y + 0.05).lit().size(between(0.12, 0.3) * power, 0.06));
            }
            burst(heart, 0xC8F0FF, 1.4 * power);
            Shake.at(heart, 0.9);
            Voice.close("boom", heart, 0.5F, 1.6F);
            if (hit) {
                knock(0.25);
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
            orb(brush, time);
            beam(brush, time);
        }
        for (Crystal crystal : crystals) {
            double shown = ease((time - crystal.born) / 0.12) * (1 - ease((time - shatter()) / 0.15));
            if (shown > 0.01) {
                Rocks.shard(brush, Ink.ICE_CUBE, 0x4AA4E4, crystal.base.subtract(0, 0.1, 0), crystal.base.lerp(crystal.tip, shown), crystal.width * (0.6 + 0.4 * shown), crystal.spin, 4);
            }
        }
        encase(brush, time);
        for (Crystal spike : spikes) {
            double shown = ease((time - spike.born) / 0.1) * (time < shatter() ? 1 : 0);
            if (shown > 0.01) {
                Rocks.shard(brush, Ink.ICE_CUBE, 0x62B8EE, spike.base, spike.base.lerp(spike.tip, shown), spike.width, spike.spin, 4);
            }
        }
    }

    /** Le froid qui se rassemble devant la bouche. */
    private void orb(Brush brush, float time) {
        double shown = ease(time / charge) * (1 - ease((time - arrive() - BEAM) / 0.2));
        if (shown <= 0.01 || from == null) {
            return;
        }
        double size = (0.5 + 0.25 * Math.sin(time * 20)) * breath * shown;
        brush.bright().color(TINT, 0.8).sprite(Ink.GLOW, 0, brush.closer(from, 0.2), 2.2 * size, 0);
        brush.color(0xFFFFFF, 0.9).sprite(Ink.FLASH, 0, brush.closer(from, 0.2), 1.2 * size, time * 4);
    }

    /** Le rayon : il file vers la cible, reste un moment, puis se retire. */
    private void beam(Brush brush, float time) {
        double head = Mth.clamp((time - charge) / travel, 0, 1);
        double tail = Mth.clamp((time - arrive() - BEAM) / 0.2, 0, 1);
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
            // Le rayon tourne en spirale autour de son axe
            Vec3 twist = side.scale(Math.cos(done * 14 - time * 20)).add(0, Math.sin(done * 14 - time * 20), 0).scale(0.04 * power);
            path[i] = from.lerp(to, done).add(twist);
            double radius = (0.22 + 0.06 * Math.sin(time * 40 + i)) * power * (0.7 + 0.5 * done);
            radius *= Math.min(1, (STEPS - i + 0.4) / 3) * Math.min(1, (i + 0.4) / 3);
            core[i] = radius * 0.55;
            jacket[i] = radius;
            halo[i] = radius * 1.8;
        }
        brush.bright().color(TINT, 0.45).tube(Ink.HALO, path, halo, 10, 3, -time * 9, 1, time * 2);
        brush.color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, path, core, 8, 2.2, -time * 8);
        brush.color(0x9CE4FF, 0.85).tube(Ink.BEAM, path, jacket, 10, 2.6, -time * 10, 1, time);
        // Des anneaux de givre filent le long du rayon
        for (int i = 0; i < 4; i++) {
            double done = Mth.lerp(((time * 2.2 + i / 4.0) % 1), tail, head);
            brush.bright().color(0xE0F8FF, 0.8).hoop(Ink.BEAM, from.lerp(to, done), side, new Vec3(0, 1, 0), 0.38 * power * (0.7 + 0.5 * done), 0.04 * power, 1, time * 3);
        }
    }

    /** Le bloc de glace qui enferme la cible : il pousse depuis le sol. */
    private void encase(Brush brush, float time) {
        if (!hit || time < arrive() || time >= shatter()) {
            return;
        }
        double grown = ease((time - arrive()) / 0.3);
        double wide = girth(target) * 0.8 + 0.15;
        double tall = (target.getBbHeight() + 0.4) * grown;
        Vec3 bottom = there.subtract(0, 0.05, 0);
        Vec3 x = forward.scale(wide);
        Vec3 z = side.scale(wide);
        // Un bloc de glace qui ne tient pas droit : il a l'air taillé à la hache
        brush.state(ICE, bottom.add(0, tall / 2, 0), x.yRot(0.25F), new Vec3(0, Math.max(0.01, tall / 2), 0), z.yRot(0.25F));
    }
}
