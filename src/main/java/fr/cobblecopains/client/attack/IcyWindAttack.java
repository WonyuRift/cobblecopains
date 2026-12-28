package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Vent Glace : il inspire, le froid se rassemble devant sa bouche, puis il souffle un vent glacé en spirale jusqu'à la cible.
 * Le sol se couvre de vraie neige sur le passage ; des cristaux sortent autour de la cible et la glace lui prend les pieds,
 * puis tout vole en éclats et la neige fond.
 */
final class IcyWindAttack extends Attack {
    /** Combien de temps il souffle après avoir atteint la cible, combien de temps la glace tient, puis la fonte. */
    private static final float BLOW = 0.55F;
    private static final float HOLD = 0.5F;
    private static final float MELT = 0.35F;
    private static final int STEPS = 16;
    private static final int PALE = 0xD8F4FF;
    private static final int BLUE = 0x9CDCFF;
    private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState ICE = Blocks.ICE.defaultBlockState();

    /** Une plaque de neige sur un bloc du sol : elle se pose quand le vent passe au-dessus. */
    private record Patch(Vec3 top, float born, double depth) { }

    /** Un cristal de glace qui sort du sol. */
    private record Crystal(Vec3 base, Vec3 tip, double width, float born, double spin) { }

    private final List<Patch> patches = new ArrayList<>();
    private final List<Crystal> crystals = new ArrayList<>();
    private final Vec3 there;
    private boolean shattered;

    IcyWindAttack(Setup setup) {
        super(setup);
        there = ground(aim());
        if (lead) {
            findPatches();
        }
        // Les cristaux autour de la cible, jamais entre elle et l'attaquant
        Vec3 center = hit ? there : there.add(side.scale(girth(target) * 0.5 + 0.6));
        for (int k = 0; k < 8; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(50 + 260.0 * (k + between(0.1, 0.9)) / 8));
            Vec3 spot = center.add(out.scale(girth(target) * 0.75 + between(0.3, 1.1)));
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
            Vec3 way = out.scale(between(0.3, 0.6)).add(0, 1, 0).normalize();
            double height = (0.5 + 0.3 * power) * between(0.7, 1.3);
            crystals.add(new Crystal(spot, spot.add(way.scale(height)), (0.12 + 0.06 * power) * between(0.8, 1.2), arrive() + 0.03F * k, random.nextDouble()));
        }
    }

    /** Les blocs du sol sous le vent : un couloir qui s'élargit jusqu'à la cible. */
    private void findPatches() {
        Vec3 start = body(attacker, 0);
        Vec3 way = there.subtract(start).multiply(1, 0, 1);
        double length = way.length();
        Vec3 dir = length < 0.1 ? forward : way.scale(1 / length);
        int around = (int) Math.ceil(length + 3);
        for (int x = -around; x <= around; x++) {
            for (int z = -around; z <= around; z++) {
                double cx = Math.floor(start.x) + x + 0.5;
                double cz = Math.floor(start.z) + z + 0.5;
                Vec3 here = new Vec3(cx - start.x, 0, cz - start.z);
                double along = here.dot(dir);
                if (along < girth(attacker) * 0.4 || along > length + girth(target) + 1.2) {
                    continue;
                }
                double off = here.subtract(dir.scale(along)).length();
                double part = Mth.clamp(along / Math.max(length, 0.1), 0, 1);
                double wide = 0.7 + part * (girth(target) * 0.6 + 1.0);
                if (off > wide || off > wide * 0.7 && random.nextInt(2) == 0) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, start.y + 2.5, cz));
                if (Math.abs(top - start.y) < 2.5) {
                    patches.add(new Patch(new Vec3(cx, top, cz), charge + travel * (float) part + 0.05F, between(0.03, 0.05)));
                }
            }
        }
    }

    private float arrive() {
        return charge + travel;
    }

    /** Quand la glace vole en éclats et que la neige commence à fondre. */
    private float shatter() {
        return arrive() + BLOW + HOLD;
    }

    @Override
    protected float end() {
        return shatter() + MELT + 0.1F;
    }

    @Override
    protected void sounds() {
        streamSounds(BLOW);
    }

    @Override
    protected void tick(float time) {
        Vec3 from = mouth();
        if (lead && time < charge) {
            // Il inspire en se cabrant, le froid se rassemble devant sa bouche
            double up = ease(time / (0.8 * charge));
            Nudge.tilt(attacker, side.reverse(), 9 * up);
            Nudge.swell(attacker, 0.05 * up, 0.03 * up);
            if (time > 0.15F && random.nextInt(2) == 0) {
                Vec3 spot = from.add(anywhere(-1).scale(between(0.8, 1.4) * breath));
                add(Bit.cube(Ink.ICE_CUBE, spot, random.nextInt(10, 16), random).whirl(from, 0.2).speed(from.subtract(spot).scale(0.08)).fall(0, 0.95).lit().size(between(0.06, 0.12) * breath, 0.02));
            }
        }
        if (lead && time >= charge && time < arrive() + BLOW) {
            // Il se penche en avant et souffle
            double lean = ease((time - charge) / 0.15) * (1 - ease((time - arrive() - BLOW + 0.15) / 0.15));
            Nudge.tilt(attacker, side.reverse(), 9 - 17 * lean);
            Nudge.move(attacker, forward.scale(-0.06 * breath * lean));
            for (int i = 0; i < 2; i++) {
                // Des flocons et des grains de glace emportés par le vent
                Vec3 to = body(target, between(0.2, 0.9));
                Vec3 way = to.subtract(from).normalize();
                add(Bit.sprite(Ink.SPARK, from.add(anywhere(-1).scale(0.2 * breath)), random.nextInt(12, 18), random).speed(way.scale(between(0.25, 0.4)).add(anywhere(-1).scale(0.04))).color(i == 0 ? 0xFFFFFF : PALE, 1).size(0.18 * power, 0.06));
                if (random.nextInt(2) == 0) {
                    add(Bit.cube(Ink.ICE_CUBE, from, random.nextInt(12, 18), random).speed(way.scale(between(0.2, 0.35)).add(anywhere(-1).scale(0.05))).fall(0.005, 0.98).lit().size(between(0.05, 0.1) * power, 0.03));
                }
            }
        }
        if (passed(arrive())) {
            add(new Mark(level, Ink.FROST, null, there, girth(target) + 1.4, 6, (int) (20 * (end() - arrive())) + 20));
            if (hit) {
                impact(Look.ICE, body(target, 0.4), 1.3);
                knock(0.15);
            }
        }
        if (hit && time > arrive() && time < shatter()) {
            // Elle grelotte
            shiver(0.02);
        }
        if (!shattered && time >= shatter()) {
            shattered = true;
            Vec3 feet = body(target, 0.1);
            for (int i = 0; i < 18; i++) {
                add(Bit.cube(Ink.ICE_CUBE, feet.add(anywhere(-1).multiply(girth(target), 0.3, girth(target))), random.nextInt(18, 28), random).speed(anywhere(-0.2).scale(between(0.1, 0.25) * power))
                        .fall(0.035, 0.97).floor(there.y + 0.05).lit().size(between(0.08, 0.16) * power, 0.04));
            }
            Voice.close("ice.impact", feet, 0.6F, 1.25F);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        Vec3 from = mouth();
        double gathered = pulse(time, 0.15, charge - 0.15, arrive() + BLOW, 0.2);
        if (lead && gathered > 0) {
            brush.bright().color(BLUE, 0.45 * gathered).sprite(Ink.GLOW, 0, brush.closer(from, 0.2), (0.8 + 0.3 * Math.sin(time * 30)) * breath, 0);
        }
        double blowing = pulse(time, charge, 0.05, arrive() + BLOW, 0.2);
        if (blowing > 0) {
            wind(brush, from, time, blowing);
        }
        float melt = shatter();
        for (Patch patch : patches) {
            double grow = ease((time - patch.born) / 0.15) * (1 - ease((time - melt) / MELT));
            if (grow > 0.01) {
                double h = patch.depth * grow;
                brush.state(SNOW, patch.top.add(0, 0.004 + h, 0), new Vec3(0.5, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.5));
            }
        }
        for (Crystal crystal : crystals) {
            double shown = ease((time - crystal.born) / 0.18) * (1 - ease((time - melt) / 0.12));
            if (shown > 0.01) {
                Rocks.shard(brush, Ink.ICE_CUBE, 0x62B8EE, crystal.base.subtract(0, 0.1, 0), crystal.base.lerp(crystal.tip, shown), crystal.width * (0.6 + 0.4 * shown), crystal.spin, 4);
            }
        }
        if (hit) {
            feet(brush, time, melt);
        }
    }

    /** Quatre rubans de vent qui tournent en spirale de sa bouche à la cible, autour d'un souffle pâle. */
    private void wind(Brush brush, Vec3 from, float time, double blowing) {
        Vec3 to = body(target, 0.45);
        double reach = ease((time - charge) / Math.max(travel, 0.05));
        Vec3 axis = to.subtract(from);
        Vec3 across = Brush.across(axis);
        Vec3 lift = across.cross(axis.normalize());
        double far = girth(target) * 0.5 + 0.35;
        Vec3[] core = new Vec3[STEPS + 1];
        double[] coreWidth = new double[STEPS + 1];
        for (int k = 0; k < 4; k++) {
            Vec3[] path = new Vec3[STEPS + 1];
            double[] width = new double[STEPS + 1];
            for (int i = 0; i <= STEPS; i++) {
                double part = reach * i / STEPS;
                double angle = time * 11 + k * Math.PI / 2 + part * 7;
                double spread = (0.1 + part) * far;
                path[i] = from.add(axis.scale(part)).add(across.scale(Math.cos(angle) * spread)).add(lift.scale(Math.sin(angle) * spread));
                width[i] = (0.05 + 0.09 * part) * power;
                if (k == 0) {
                    core[i] = from.add(axis.scale(part));
                    coreWidth[i] = (0.12 + 0.35 * part) * power;
                }
            }
            brush.bright().color(k % 2 == 0 ? 0xFFFFFF : PALE, 0.75 * blowing).tube(Ink.WIND, path, width, 6, 1.5, -time * 6);
        }
        brush.color(BLUE, 0.3 * blowing).tube(Ink.HALO, core, coreWidth, 8, 1, -time * 3);
    }

    /** La glace qui prend la cible aux pieds : des plaques de glace en cercle, jusqu'à mi-jambes. */
    private void feet(Brush brush, float time, float melt) {
        double grow = ease((time - arrive()) / 0.2) * (time < melt ? 1 : 0);
        if (grow <= 0.01) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        double ring = girth(target) * 0.55 + 0.1;
        double half = Math.min(0.45, target.getBbHeight() * 0.16 + 0.08) * grow;
        for (int k = 0; k < 6; k++) {
            double angle = Math.PI * 2 * k / 6 + 0.3;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 along = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            brush.state(ICE, feet.add(out.scale(ring)).add(0, half, 0), along.scale(ring * 0.58), new Vec3(0, half, 0), out.scale(0.08 + 0.04 * girth(target)));
        }
    }
}
