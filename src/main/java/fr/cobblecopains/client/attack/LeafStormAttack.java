package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/** Tempête Verte : une tornade couchée part de l'attaquant, pleine de feuilles, et engloutit la cible. Grand spectacle : le monde verdit, et le choc fend le sol en lignes de sève. */
final class LeafStormAttack extends Attack {
    private static final float DURATION = 1.1F;
    private static final int LEAVES = 70;
    private static final int STEPS = 16;
    private boolean touched;
    /** Le temps que le grand choc se calme. */
    private static final float AFTER = 0.9F;
    private static final int GLOW = 0x9CFF50;
    private List<Vec3[]> struck = List.of();
    private Vec3 hitGround;
    private float struckAt = -1;
    /** Les herbes et les fleurs qui jaillissent sur le passage de la tempête, puis autour de la cible. */
    private final Garden garden = new Garden();

    LeafStormAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + DURATION + travel + AFTER;
    }

    private Vec3 start() {
        return body(attacker, 0.55).add(forward.scale(attacker.getBbWidth() * 0.5));
    }

    /** Jusqu'où la tornade est allée, et d'où elle part encore, de 0 à 1. */
    private double head(float time) {
        return Mth.clamp((time - charge) / travel, 0, 1);
    }

    private double tail(float time) {
        return Mth.clamp((time - charge - DURATION) / travel, 0, 1);
    }

    private double radius(double part) {
        return (0.2 + 0.85 * part) * power;
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        if (lead && time > 0.1F && time < charge) {
            // Les feuilles tourbillonnent autour de lui
            double far = girth(attacker);
            for (int i = 0; i < 3; i++) {
                double angle = time * 9 + i * Math.PI * 2 / 3;
                Vec3 spot = feet.add(Math.cos(angle) * far, between(0.1, 1) * attacker.getBbHeight(), Math.sin(angle) * far);
                add(shard(Look.GRASS, spot, 16).speed(new Vec3(0, 0.04, 0)).whirl(feet, 0.45).size(0.36 * breath, 0.3 * breath));
            }
        }
        if (time < charge || time > charge + DURATION + travel) {
            return;
        }
        Vec3 to = aim();
        if (head(time) >= 1 && tail(time) < 1) {
            if (!touched) {
                touched = true;
                impact(Look.GRASS, to, 1.6);
                knock(0.35);
                // Le grand choc : le sol se fend
                struckAt = time;
                hitGround = ground(to);
                struck = cracks(hitGround, 9, 2.4 * power);
                Shake.at(to, 1.3);
                debris(hitGround, 12, 0.3 * power);
                if (lead) {
                    garden.sprout(level, random, hitGround, girth(target) * 0.5, girth(target) * 0.5 + 2.2 * Math.min(1.4, power), 16, Garden.MEADOW, 1.0 * Math.min(1.4, power), time, 0.3F, end() - 0.45F);
                }
            }
            shiver(0.05);
            Shake.at(to, 0.3);
            scatter(Look.GRASS, to, 2, 0.2 * power, 0.3 * power);
        }
        Vec3 drop = start().lerp(to, between(tail(time), head(time)));
        if (lead && head(time) < 1 && random.nextInt(2) == 0) {
            // L'herbe pousse là où passe la tornade
            Vec3 under = start().lerp(to, head(time));
            garden.sprout(level, random, new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z), 0.2, 1.0 + 0.4 * power, 1, Garden.GRASS, 0.8 * Math.min(1.4, power), time, 0, end() - 0.45F);
        }
        add(shard(Look.GRASS, drop.add(anywhere(-1).scale(0.6 * power)), 18).speed(forward.scale(0.15)).fall(0.01, 0.94).size(0.3 * power, 0.2 * power));
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        float since = struckAt < 0 ? -1 : time - struckAt;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, 0x061404, 0.45 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, 0xF0FFD8, 0.25 * boom);
        if (since >= 0 && hitGround != null) {
            shockwave(brush, hitGround, since / 0.5, 4.2 * power, 0xF0FFD8);
            shockwave(brush, hitGround, (since - 0.12) / 0.6, 5 * power, GLOW);
            glowCracks(brush, struck, since / 0.22, pulse(since, 0, 0.05, end() - struckAt - 0.1F, 0.5), GLOW, 0.2 * power);
        }
        double head = head(time);
        double tail = tail(time);
        if (head - tail < 0.02) {
            return;
        }
        Vec3 from = start();
        Vec3 to = aim();
        Vec3 axis = to.subtract(from).normalize();
        Vec3 across = Brush.across(axis);
        Vec3 other = across.cross(axis);
        // Le vent : un entonnoir qui tourne
        Vec3[] path = new Vec3[STEPS + 1];
        double[] inside = new double[STEPS + 1];
        double[] outside = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double part = Mth.lerp((double) i / STEPS, tail, head);
            path[i] = from.lerp(to, part);
            double edge = Math.min(1, (STEPS - i + 0.4) / 3) * Math.min(1, tail > 0 ? (i + 0.4) / 3 : 1);
            outside[i] = radius(part) * (1 + 0.08 * Math.sin(part * 20 - time * 30)) * edge;
            inside[i] = outside[i] * 0.7;
        }
        brush.bright().color(0xDCFFB0, 0.75).tube(Ink.WIND, path, outside, 14, 1.6, -time * 3, 3, time * 4);
        brush.color(0xFFFFFF, 0.6).tube(Ink.WIND, path, inside, 12, 1.4, -time * 4, 2, -time * 5);
        brush.color(Look.GRASS.glow, 0.3).tube(Ink.HALO, path, inside, 10, 3, -time * 5);
        // Les feuilles suivent le tourbillon
        for (int i = 0; i < LEAVES; i++) {
            double part = (time * 1.3 + i * 0.618) % 1;
            if (part < tail || part > head) {
                continue;
            }
            double angle = i * 2.4 + time * 11 + part * 6;
            double far = radius(part) * (0.45 + 0.55 * ((i * 37) % 10) / 10.0);
            Vec3 at = from.lerp(to, part).add(across.scale(Math.cos(angle) * far)).add(other.scale(Math.sin(angle) * far));
            double size = (0.32 + 0.08 * (i % 3)) * power;
            Quaternionf rotation = new Quaternionf().rotationXYZ((float) (time * 9 + i), (float) (i * 1.7), (float) (time * 5));
            brush.litAt(at).color(0xFFFFFF, 1).tumbling(i % 5 == 0 ? Ink.MAGIC_LEAF : Ink.LEAF, at, size, rotation);
        }
    }
}
