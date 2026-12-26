package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/** Éruption et Giclédo : le dos de l'attaquant explose comme un volcan, et des rochers en feu ou des trombes d'eau retombent sur la cible. Grand spectacle : le monde rougit (ou bleuit), le sol se fend autour de lui, et le dernier rocher fait trembler le terrain. */
final class EruptionAttack extends VolleyAttack {
    private static final int SHOTS = 8;
    /** Combien de temps la lave jaillit. */
    private static final float FOUNTAIN = 0.9F;
    /** Le temps que le choc final se calme. */
    private static final float AFTER = 1.0F;

    /** Giclédo : de l'eau au lieu de la lave. */
    private final boolean water;
    private final Look look;
    private final Ink rock;
    private boolean erupted;
    private boolean cracked;
    private List<Vec3[]> home = List.of();
    private List<Vec3[]> struck = List.of();
    private Vec3 hitGround;
    private float now;
    private float landed = -1;

    EruptionAttack(Setup setup, boolean water) {
        super(setup, SHOTS, 0.09F);
        this.water = water;
        this.look = water ? Look.WATER : Look.FIRE;
        this.rock = water ? Ink.WATER_CUBE : Ink.MAGMA_CUBE;
    }

    @Override
    protected float end() {
        return super.end() + AFTER;
    }

    private int glow() {
        return water ? 0x60C8FF : 0xFF7A20;
    }

    private Vec3 crater() {
        return body(attacker, 0.85).subtract(forward.scale(attacker.getBbWidth() * 0.15));
    }

    @Override
    protected void tick(float time) {
        now = time;
        Vec3 crater = crater();
        if (lead && time > 0.2F && time < charge) {
            // Le sol gronde
            Shake.at(crater, 0.2 + 0.5 * time / charge);
            Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.03 * breath * time));
            add(smoke(look, crater.add(anywhere(0).scale(0.2 * breath)), 20).speed(new Vec3(0, 0.09, 0)).size(0.3 * breath, 0.9 * breath));
            gather(look, crater, breath);
            if (!cracked && time > charge * 0.5F) {
                cracked = true;
                Vec3 feet = body(attacker, 0);
                add(new Mark(level, look.mark, look.embers, feet, girth(attacker) * 1.5, 12, 90));
                dust(feet, girth(attacker), 10);
                // Le sol se fend autour de lui
                home = cracks(feet, 8, girth(attacker) * 1.6 + 0.8);
            }
        }
        if (lead && time >= charge && time < charge + FOUNTAIN) {
            if (!erupted) {
                erupted = true;
                burst(crater, look.glow, 2 * breath);
                Shake.at(crater, 1.3);
            }
            for (int i = 0; i < 4; i++) {
                add(puff(look, crater, random.nextInt(10, 16)).speed(anywhere(0.8).scale(between(0.25, 0.45) * breath)).fall(0.02, 0.94).size(0.7 * breath, 0.25 * breath));
            }
            add(Bit.cube(rock, crater, 34, random).speed(anywhere(0.7).scale(between(0.3, 0.45) * Math.sqrt(breath))).fall(0.035, 0.98)
                    .floor(groundBelow(level, crater) + 0.06).size(between(0.14, 0.26) * breath, 0.08));
            add(smoke(look, crater.add(0, 1.5 * breath, 0), 30).speed(anywhere(0.6).scale(0.12)).size(0.6 * breath, 1.6 * breath));
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        boolean last = index == SHOTS - 1;
        Vec3 from = crater();
        double wide = last ? 0 : target.getBbWidth() * 0.5 + 0.9;
        Vec3 to = aim().add(side.scale(between(-wide, wide))).add(forward.scale(between(-wide, wide) * 0.6));
        // La plupart des rochers tombent au sol, autour de la cible
        if (!last && index % 3 != 0) {
            to = new Vec3(to.x, groundBelow(level, new Vec3(to.x, body(target, 0).y + 1, to.z)) + 0.1, to.z);
        }
        return shot(index, from, to, between(0.02, 0.08), (2.4 + power + between(0, 1.2)) / from.distanceTo(to));
    }

    private double size(Shot shot) {
        return (last(shot) ? 0.85 : 0.4 + 0.12 * (shot.index % 3)) * power;
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        double size = size(shot);
        add(puff(look, at.add(anywhere(-1).scale(size * 0.3)), 9).speed(anywhere(0).scale(0.02)).size(size * 1.3, 0.15));
        add(smoke(look, at, 16).size(size * 0.7, size * 1.7));
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        Vec3 ground = ground(shot.to);
        if (last) {
            impact(look, shot.to, 2);
            // Le dernier rocher fait trembler tout le terrain
            landed = now;
            hitGround = ground;
            struck = cracks(ground, 9, 2.6 * power);
            Shake.at(shot.to, 1.6);
            if (!water) {
                debris(ground, 18, 0.35 * power);
            }
            dust(ground, 1.1 * power, 12);
            if (water) {
                add(new Mark(level, Ink.PUDDLE, null, ground, target.getBbWidth() * 0.6 + power, 8, 90));
                scatter(Look.WATER, shot.to, 18, 0.22 * power, 0.3 * power);
            } else {
                fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.6 * power, 12);
            }
        } else {
            burst(shot.to, look.glow, 0.9 * power);
            Shake.at(shot.to, 0.5);
            knock(0.08);
            if (water) {
                scatter(Look.WATER, shot.to, 6, 0.15 * power, 0.2 * power);
            } else {
                add(Bit.fire(Ink.FLAME, shot.to, random.nextInt(18, 30), random).size(0.8 * power, 0.2 * power));
            }
        }
        for (int i = 0; i < (last ? 12 : 4); i++) {
            add(Bit.cube(rock, shot.to, random.nextInt(16, 30), random).speed(anywhere(0.2).scale(between(0.1, 0.25) * power)).fall(0.035, 0.97)
                    .floor(groundBelow(level, shot.to.add(0, 0.5, 0)) + 0.06).size(between(0.12, 0.24) * power, 0.06));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        Vec3 crater = crater();
        float since = landed < 0 ? -1 : time - landed;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        double blast = pulse(time, charge - 0.02, 0.03, charge + 0.25, 0.2);
        dim(brush, water ? 0x02101E : 0x1E0700, 0.45 * pulse(time, 0.1, 0.6, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, water ? 0xE0F4FF : 0xFFE8C8, 0.25 * Math.max(boom, blast));
        glowCracks(brush, home, (time - charge * 0.5) / (charge * 0.5), pulse(time, charge * 0.5, 0.1, charge + FOUNTAIN, 0.4), glow(), 0.16 * breath);
        if (since >= 0 && hitGround != null) {
            shockwave(brush, hitGround, since / 0.5, 4.2 * power, water ? 0xE0F6FF : 0xFFE0B0);
            shockwave(brush, hitGround, (since - 0.12) / 0.6, 5 * power, glow());
            glowCracks(brush, struck, since / 0.22, pulse(since, 0, 0.05, AFTER - 0.1, 0.5), glow(), 0.2 * power);
        }
        double grown = pulse(time, 0.2, charge - 0.2, charge + FOUNTAIN, 0.3);
        if (lead) {
            brush.bright().color(look.glow, 0.6 * grown).sprite(Ink.GLOW, 0, crater, 2.2 * grown * breath, 0);
        }
        double rising = ease((time - charge + 0.05) / 0.2) * ease((charge + FOUNTAIN - time) / 0.3);
        if (lead && rising > 0) {
            // La colonne de lave
            int steps = 10;
            Vec3[] path = new Vec3[steps + 1];
            double[] core = new double[steps + 1];
            double[] jacket = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = crater.add(0.1 * Mth.sin((float) (time * 11 + part * 5)) * part * breath, part * 2.8 * breath * rising, 0.1 * Mth.cos((float) (time * 9 + part * 5)) * part * breath);
                double radius = (0.2 + 0.4 * part * part) * breath * (1 + 0.12 * Math.sin(part * 12 - time * 32)) * Math.min(1, (steps - i + 0.6) / 2) * rising;
                core[i] = radius * 0.65;
                jacket[i] = radius;
            }
            brush.bright().color(0xFFFFFF, 1).tube(water ? Ink.STREAM_CORE : Ink.FIRE_CORE, path, core, 8, 2, -time * 6);
            brush.color(0xFFFFFF, 0.8).tube(water ? Ink.STREAM : Ink.FIRE_STREAM, path, jacket, 10, 2, -time * 7, 2, time);
        }
        super.draw(brush, time);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double size = size(shot);
        brush.bright().color(look.glow, 0.6).sprite(Ink.GLOW, 0, at, size * 2.8, 0);
        brush.color(0xFFFFFF, 1).cube(rock, at, size, new Quaternionf().rotationXYZ(time * 9 + shot.index, time * 7, shot.index));
        if (water) {
            // Une traînée d'eau derrière la trombe
            brush.tube(Ink.STREAM, new Vec3[]{at.add(way.scale(size * 0.8)), at, at.subtract(way.scale(size * 2.8))}, new double[]{0.02, size * 0.75, 0}, 8, 1.5, time * 6, 1, time * 3);
            return;
        }
        brush.crossed(Ink.FLAME, (int) (time * 20) + shot.index, at.add(way.scale(size * 0.7)), at.subtract(way.scale(size * 2.6)), size * 1.7, time * 5);
    }
}
