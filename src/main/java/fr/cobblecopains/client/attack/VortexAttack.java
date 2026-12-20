package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Danse Flammes et Feu d'Enfer : le feu entoure la cible en tournant, ou jaillit du sol sous elle. */
final class VortexAttack extends Attack {
    private static final float DURATION = 1.15F;

    /** Feu d'Enfer : une colonne qui explose, au lieu d'anneaux. */
    private final boolean pillar;
    private Vec3 feet;
    private boolean lit;
    private boolean erupted;

    VortexAttack(Setup setup, boolean pillar) {
        super(setup);
        this.pillar = pillar;
    }

    /** Quand le feu se referme sur la cible. */
    private float start() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return start() + DURATION;
    }

    private double radius() {
        return girth(target) * 0.9 + 0.25 * power;
    }

    private double height() {
        return pillar ? target.getBbHeight() + 2.4 * power : target.getBbHeight() * 0.9 + 0.5 * power;
    }

    @Override
    protected void tick(float time) {
        if (feet == null) {
            feet = ground(aim());
        }
        if (time > 0.25F && time < charge) {
            gather(Look.FIRE, mouth(), 1.1 * breath);
        }
        if (pillar && !lit && time > charge - 0.35F) {
            // Le sol rougit avant l'éruption
            lit = true;
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, feet, radius() * 1.7, 10, 110));
        }
        if (time >= charge && time < start()) {
            // Une traînée de feu court au ras du sol jusqu'à la cible
            double done = (time - charge) / travel;
            Vec3 spot = body(attacker, 0).lerp(feet, done);
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
            for (int i = 0; i < 2; i++) {
                add(Bit.fire(Ink.FLAME, spot.add(side.scale(between(-0.25, 0.25))), random.nextInt(12, 20), random).size(between(0.6, 1) * power, 0.2 * power));
            }
        }
        if (time < start() || time >= end()) {
            return;
        }
        if (!erupted) {
            erupted = true;
            if (pillar) {
                impact(Look.FIRE, feet.add(0, 0.3, 0), 2);
                dust(feet, radius() * 1.3, 14);
            } else {
                knock(0.12);
                add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, feet, radius() * 1.4, 10, 80));
            }
            fires(Ink.FLAME, feet, radius() * 1.15, pillar ? 14 : 9);
        }
        shiver(pillar ? 0.06 : 0.035);
        Shake.at(feet, pillar ? 0.8 : 0.3);
        for (int i = 0; i < (pillar ? 6 : 4); i++) {
            double angle = between(0, Math.PI * 2);
            double far = radius() * (pillar ? between(0.3, 1) : between(0.9, 1.15));
            Vec3 spot = feet.add(Math.cos(angle) * far, between(0, pillar ? 0.4 : 1) * height(), Math.sin(angle) * far);
            add(puff(Look.FIRE, spot, random.nextInt(9, 16)).speed(new Vec3(0, pillar ? 0.22 : 0.05, 0)).whirl(feet, 0.35).size(0.8 * power, 0.2 * power));
        }
        Vec3 top = feet.add(0, height(), 0);
        add(smoke(Look.FIRE, top.add(anywhere(-0.2).scale(radius() * 0.6)), 24).speed(new Vec3(0, 0.06, 0)).whirl(feet, 0.1).size(0.6 * power, 1.4 * power));
    }

    @Override
    protected void draw(Brush brush, float time) {
        double grown = ease((time - 0.25) / (charge - 0.25)) * (1 - ease((time - charge) / 0.15));
        if (grown > 0) {
            Vec3 mouth = mouth();
            double size = grown * breath;
            brush.bright().color(Look.FIRE.glow, grown * 0.8).sprite(Ink.GLOW, 0, mouth, 1.6 * size, 0);
            brush.color(0xFFFFFF, 1).cube(Ink.FIRE_CUBE, mouth, 0.34 * size, new Quaternionf().rotationXYZ(time * 7, time * 9, 0));
            brush.crossed(Ink.FLAME, (int) (time * 14), mouth.subtract(0, 0.2 * size, 0), mouth.add(0, 0.65 * size, 0), 0.7 * size, time * 3);
        }
        double shown = feet == null ? 0 : pulse(time, start(), 0.22, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        brush.bright().color(Look.FIRE.glow, 0.45 * shown).sprite(Ink.GLOW, 0, feet.add(0, height() * 0.4, 0), radius() * (pillar ? 3.8 : 3.2), 0);
        if (pillar) {
            column(brush, time, shown);
        } else {
            rings(brush, time, shown);
        }
    }

    /** Trois anneaux de feu qui montent et descendent autour de la cible. */
    private void rings(Brush brush, float time, double shown) {
        int steps = 20;
        for (int ring = 0; ring < 3; ring++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thick = new double[steps + 1];
            double level = height() * (0.15 + 0.35 * ring);
            for (int i = 0; i <= steps; i++) {
                double angle = Math.PI * 2 * i / steps + time * (7 + ring);
                double far = radius() * (1 + 0.12 * Math.sin(angle * 2 + ring));
                path[i] = feet.add(Math.cos(angle) * far, level + 0.22 * power * Math.sin(angle + ring * 2), Math.sin(angle) * far);
                // La tête de l'anneau est épaisse, sa queue se referme dessus
                thick[i] = 0.2 * power * shown * (0.35 + 0.65 * Math.sin(Math.PI * i / steps));
            }
            brush.color(0xFFFFFF, 1).tube(Ink.FIRE_CORE, path, thick, 6, 1.6, -time * 4);
            for (int i = 0; i <= steps; i++) {
                thick[i] *= 1.6;
            }
            brush.color(0xFFFFFF, 0.8).tube(Ink.FIRE_STREAM, path, thick, 6, 1.8, -time * 5);
        }
    }

    /** Une colonne qui s'évase vers le haut. */
    private void column(Brush brush, float time, double shown) {
        int steps = 12;
        Vec3[] path = new Vec3[steps + 1];
        double[] inside = new double[steps + 1];
        double[] outside = new double[steps + 1];
        double tall = height() * ease((time - start()) / 0.25);
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = feet.add(0.12 * Mth.sin((float) (time * 9 + part * 5)) * part * power, part * tall, 0.12 * Mth.cos((float) (time * 8 + part * 5)) * part * power);
            double radius = radius() * shown * (0.85 + 0.35 * part) * (1 + 0.1 * Math.sin(part * 12 - time * 30));
            outside[i] = radius;
            inside[i] = radius * 0.72;
        }
        brush.color(0xFFFFFF, 0.9).tube(Ink.FIRE_STREAM, path, inside, 12, 2.4, -time * 5, 2, -time);
        brush.color(0xFFFFFF, 0.75).tube(Ink.FIRE_STREAM, path, outside, 12, 2.8, -time * 4, 3, time * 1.4);
        brush.color(Look.FIRE.glow, 0.35 * shown).tube(Ink.HALO, path, outside, 12, 4, -time * 6, 2, time);
    }
}
