package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Blizzard : il se cabre, le vent glacé tourne autour de lui et le ciel bleuit. Puis il lâche une rafale énorme :
 * une tempête de neige tourbillonne autour de la cible, le sol se couvre de vraie neige tout autour,
 * de grands pics de glace sortent de terre et la glace lui monte aux genoux, avant que tout vole en éclats.
 */
final class BlizzardAttack extends Attack {
    /** Combien de temps la tempête tourne, puis la fonte. */
    private static final float STORM = 0.9F;
    private static final float MELT = 0.4F;
    private static final int STEPS = 16;
    private static final int PALE = 0xD8F4FF;
    private static final int BLUE = 0x9CDCFF;
    private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState ICE = Blocks.ICE.defaultBlockState();

    private record Patch(Vec3 top, float born, double depth) { }

    private record Crystal(Vec3 base, Vec3 tip, double width, float born, double spin) { }

    private final List<Patch> patches = new ArrayList<>();
    private final List<Crystal> crystals = new ArrayList<>();
    private final Finale finale = new Finale(0x1A3A5E, 0x9CE8FF, 0xF0FCFF);
    private final Vec3 there;
    /** Le centre de la tempête : la cible, ou à côté d'elle si l'attaque rate. */
    private final Vec3 eye;
    private final double ring;
    private boolean shattered;

    BlizzardAttack(Setup setup) {
        super(setup);
        there = ground(aim());
        eye = hit ? there : ground(there.add(side.scale(girth(target) * 0.6 + 0.8)));
        ring = girth(target) * 0.6 + 0.9;
        if (lead) {
            findPatches();
        }
        int count = lead ? 12 : 7;
        for (int k = 0; k < count; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(45 + 270.0 * (k + between(0.1, 0.9)) / count));
            Vec3 spot = eye.add(out.scale(ring + between(0.1, 1.3)));
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
            Vec3 way = out.scale(between(0.3, 0.55)).add(0, 1, 0).normalize();
            double height = (0.8 + 0.45 * power) * between(0.7, 1.4);
            crystals.add(new Crystal(spot, spot.add(way.scale(height)), (0.16 + 0.08 * power) * between(0.8, 1.2), arrive() + 0.05F + 0.035F * k, random.nextDouble()));
        }
    }

    /** La neige : un disque autour de la tempête, et un couloir depuis l'attaquant. */
    private void findPatches() {
        Vec3 start = body(attacker, 0);
        Vec3 way = eye.subtract(start).multiply(1, 0, 1);
        double length = way.length();
        Vec3 dir = length < 0.1 ? forward : way.scale(1 / length);
        double disc = ring + 1.6;
        int around = (int) Math.ceil(length + disc + 1);
        for (int x = -around; x <= around; x++) {
            for (int z = -around; z <= around; z++) {
                double cx = Math.floor(start.x) + x + 0.5;
                double cz = Math.floor(start.z) + z + 0.5;
                double fromEye = Math.hypot(cx - eye.x, cz - eye.z);
                Vec3 here = new Vec3(cx - start.x, 0, cz - start.z);
                double along = here.dot(dir);
                double off = here.subtract(dir.scale(along)).length();
                double part = Mth.clamp(along / Math.max(length, 0.1), 0, 1);
                boolean inDisc = fromEye < disc && !(fromEye > disc - 0.8 && random.nextInt(2) == 0);
                boolean inPath = along > girth(attacker) * 0.4 && along < length && off < 0.8 + part * 0.8 && !(off > 0.6 + part * 0.6 && random.nextInt(2) == 0);
                if (!inDisc && !inPath) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, eye.y + 2.5, cz));
                if (Math.abs(top - eye.y) < 2.5) {
                    float born = inDisc ? arrive() - 0.1F + (float) (fromEye / disc) * 0.4F : charge + travel * (float) part;
                    patches.add(new Patch(new Vec3(cx, top, cz), born, between(0.04, 0.07)));
                }
            }
        }
    }

    private float arrive() {
        return charge + travel;
    }

    private float shatter() {
        return arrive() + STORM;
    }

    @Override
    protected float end() {
        return shatter() + MELT + 0.1F;
    }

    @Override
    protected void tick(float time) {
        if (lead && time < end()) {
            BattleCamera.showSky(target.getBbHeight() + 3);
        }
        Vec3 middle = body(attacker, 0.5);
        if (lead && time < charge) {
            // Il se cabre, le vent glacé tourne autour de lui
            double up = ease(time / (0.8 * charge));
            Nudge.tilt(attacker, side.reverse(), 11 * up);
            Nudge.swell(attacker, 0.05 * up, 0.04 * up);
            Shake.at(body(attacker, 0), 0.1 + 0.2 * up);
            for (int i = 0; i < 2; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double far = girth(attacker) * 0.8 + between(0.3, 1);
                Vec3 spot = body(attacker, between(0, 1)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                add(Bit.sprite(Ink.SPARK, spot, random.nextInt(12, 20), random).whirl(middle, 0.25).speed(new Vec3(0, between(0.02, 0.06), 0)).color(i == 0 ? 0xFFFFFF : PALE, 1).size(0.2 * breath, 0.06));
            }
        }
        if (lead && time >= charge && time < arrive() + 0.3F) {
            // Il se penche en avant et lâche la rafale
            double lean = ease((time - charge) / 0.12) * (1 - ease((time - arrive()) / 0.3));
            Nudge.tilt(attacker, side.reverse(), 11 - 22 * lean);
            Nudge.move(attacker, forward.scale(-0.1 * breath * lean));
            Vec3 from = mouth();
            for (int i = 0; i < 3; i++) {
                Vec3 to = body(target, between(0.1, 1)).add(anywhere(-1).scale(ring * 0.6));
                add(Bit.sprite(Ink.SPARK, from.add(anywhere(-1).scale(0.3 * breath)), random.nextInt(10, 16), random).speed(to.subtract(from).normalize().scale(between(0.35, 0.5)).add(anywhere(-1).scale(0.05))).color(0xFFFFFF, 1).size(0.22 * power, 0.06));
            }
        }
        if (passed(arrive())) {
            finale.strike(eye, time, 0);
            add(new Mark(level, Ink.FROST, null, eye, ring + 2.2, 8, (int) (20 * (end() - arrive())) + 30));
            if (hit) {
                impact(Look.ICE, body(target, 0.5), 1.8);
                knock(0.2);
            }
        }
        if (time > arrive() - 0.1F && time < shatter()) {
            // La tempête : des flocons qui tournent autour de la cible
            Vec3 center = eye.add(0, target.getBbHeight() * 0.5, 0);
            for (int i = 0; i < 4; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double far = ring * between(0.7, 1.5);
                Vec3 spot = eye.add(Math.cos(angle) * far, between(0.1, target.getBbHeight() + 1.5), Math.sin(angle) * far);
                add(Bit.sprite(Ink.SPARK, spot, random.nextInt(10, 18), random).whirl(center, 0.35).speed(new Vec3(0, between(-0.03, 0.03), 0)).color(i % 2 == 0 ? 0xFFFFFF : PALE, 1).size(between(0.15, 0.28) * power, 0.06));
            }
            if (random.nextInt(2) == 0) {
                Vec3 spot = eye.add(anywhere(-1).multiply(ring, 0, ring)).add(0, between(0.2, target.getBbHeight() + 1), 0);
                add(Bit.cube(Ink.ICE_CUBE, spot, random.nextInt(12, 20), random).whirl(center, 0.3).fall(0.01, 0.97).floor(eye.y + 0.05).lit().size(between(0.06, 0.12) * power, 0.03));
            }
            if (hit) {
                shiver(0.025);
            }
        }
        if (!shattered && time >= shatter()) {
            shattered = true;
            for (int i = 0; i < 26; i++) {
                Vec3 spot = eye.add(anywhere(-1).multiply(ring + 0.8, 0, ring + 0.8)).add(0, between(0.1, 0.8), 0);
                add(Bit.cube(Ink.ICE_CUBE, spot, random.nextInt(18, 28), random).speed(anywhere(-0.2).scale(between(0.1, 0.25) * power))
                        .fall(0.035, 0.97).floor(eye.y + 0.05).lit().size(between(0.08, 0.18) * power, 0.04));
            }
            Shake.at(eye, 0.6);
            Voice.close("ice.impact", eye, 0.8F, 1.1F);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
        }
        double gathered = pulse(time, 0.15, charge - 0.15, arrive() + 0.2, 0.2);
        if (lead && gathered > 0) {
            // Le vent glacé autour de lui
            Vec3 feet = shown(attacker, 0, brush);
            double near = girth(attacker);
            for (int i = 0; i < 2; i++) {
                double radius = near * (0.8 + 0.35 * i) + 0.3;
                brush.bright().color(i == 0 ? 0xFFFFFF : PALE, 0.4 * gathered).band(Ink.WIND, feet.add(0, attacker.getBbHeight() * (0.15 + 0.4 * i), 0), radius, radius * 1.1, 0.45 * breath, (int) Math.ceil(radius * 4), time * (3 + i));
            }
            brush.color(BLUE, 0.35 * gathered).sprite(Ink.GLOW, 0, brush.closer(mouth(), 0.2), 0.9 * breath, 0);
        }
        double blowing = pulse(time, charge, 0.05, arrive() + 0.3, 0.2);
        if (blowing > 0) {
            gust(brush, time, blowing);
        }
        double storm = pulse(time, arrive() - 0.15, 0.2, shatter(), 0.25);
        if (storm > 0) {
            // Des anneaux de vent qui tournent autour de la cible, de bas en haut
            double tall = target.getBbHeight() + 1.4;
            for (int i = 0; i < 4; i++) {
                double radius = (ring + 0.25 * i) * (0.6 + 0.4 * storm);
                brush.bright().color(i % 2 == 0 ? 0xFFFFFF : PALE, 0.38 * storm).band(Ink.WIND, eye.add(0, tall * (0.05 + 0.24 * i), 0), radius, radius * 1.08, 0.5 * power, (int) Math.ceil(radius * 4), time * (4 + 0.7 * i) * (i % 2 == 0 ? 1 : -1));
            }
            brush.color(BLUE, 0.15 * storm).band(Ink.HALO, eye, ring * 1.1, ring * 1.4, tall, (int) Math.ceil(ring * 3), -time * 2);
        }
        float melt = shatter();
        for (Patch patch : patches) {
            double grow = ease((time - patch.born) / 0.15) * (1 - ease((time - melt - 0.1) / MELT));
            if (grow > 0.01) {
                double h = patch.depth * grow;
                brush.state(SNOW, patch.top.add(0, 0.004 + h, 0), new Vec3(0.5, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.5));
            }
        }
        for (Crystal crystal : crystals) {
            double shown = ease((time - crystal.born) / 0.18) * (1 - ease((time - melt) / 0.1));
            if (shown > 0.01) {
                Rocks.shard(brush, Ink.ICE_CUBE, 0x62B8EE, crystal.base.subtract(0, 0.1, 0), crystal.base.lerp(crystal.tip, shown), crystal.width * (0.6 + 0.4 * shown), crystal.spin, 4);
            }
        }
        if (hit) {
            legs(brush, time, melt);
        }
    }

    /** La rafale : six rubans de vent qui tournent en spirale jusqu'à la tempête. */
    private void gust(Brush brush, float time, double blowing) {
        Vec3 from = mouth();
        Vec3 to = eye.add(0, target.getBbHeight() * 0.5, 0);
        double reach = ease((time - charge) / Math.max(travel, 0.05));
        Vec3 axis = to.subtract(from);
        Vec3 across = Brush.across(axis);
        Vec3 lift = across.cross(axis.normalize());
        for (int k = 0; k < 6; k++) {
            Vec3[] path = new Vec3[STEPS + 1];
            double[] width = new double[STEPS + 1];
            for (int i = 0; i <= STEPS; i++) {
                double part = reach * i / STEPS;
                double angle = time * 12 + k * Math.PI / 3 + part * 8;
                double spread = (0.15 + part) * ring * 0.8;
                path[i] = from.add(axis.scale(part)).add(across.scale(Math.cos(angle) * spread)).add(lift.scale(Math.sin(angle) * spread));
                width[i] = (0.06 + 0.12 * part) * power;
            }
            brush.bright().color(k % 2 == 0 ? 0xFFFFFF : PALE, 0.75 * blowing).tube(Ink.WIND, path, width, 6, 1.5, -time * 6);
        }
    }

    /** La glace lui monte aux genoux. */
    private void legs(Brush brush, float time, float melt) {
        double grow = ease((time - arrive() - 0.1) / 0.3) * (time < melt ? 1 : 0);
        if (grow <= 0.01) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        double around = girth(target) * 0.55 + 0.12;
        double half = Math.min(0.6, target.getBbHeight() * 0.22 + 0.1) * grow;
        for (int k = 0; k < 7; k++) {
            double angle = Math.PI * 2 * k / 7 + 0.2;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 along = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            double tall = half * (0.85 + 0.3 * ((k * 37) % 5) / 4.0);
            brush.state(ICE, feet.add(out.scale(around)).add(0, tall, 0), along.scale(around * 0.5), new Vec3(0, tall, 0), out.scale(0.1 + 0.04 * girth(target)));
        }
    }
}
