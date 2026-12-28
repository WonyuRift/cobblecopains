package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Séisme : l'attaquant bondit et retombe de tout son poids. Le sol se soulève en une vague de vrais blocs
 * qui court tout autour de lui ; sous la cible, la terre se soulève d'un coup et la projette en l'air.
 * Grand spectacle : le monde brunit et des fissures orange courent jusqu'à la cible.
 * Piétisol : la même vague en plus petit ; il tape du pied au lieu de bondir, sans grand spectacle.
 */
final class QuakeWaveAttack extends Attack {
    /** Combien de temps un bloc met à monter puis redescendre quand la vague passe. */
    private static final float SWELL = 0.55F;
    /** Combien de temps la terre reste soulevée sous la cible. */
    private static final float HEAVE = 0.55F;
    private static final float JUMP = 0.45F;

    /** Un bloc du sol que la vague soulève. */
    private record Cell(BlockPos pos, Vec3 out, double far, float at, double lift) { }

    private final List<Cell> cells = new ArrayList<>();
    private final List<Cell> under = new ArrayList<>();
    private final Finale finale = new Finale(0x4E341C, 0xFF9A3A, 0xFFF0D0);
    private final Vec3 feet;
    private final Vec3 there;
    private List<Vec3[]> rift = List.of();
    /** Piétisol : un coup de pied, une vague plus petite. */
    private final boolean stomp;

    QuakeWaveAttack(Setup setup) {
        this(setup, false);
    }

    QuakeWaveAttack(Setup setup, boolean stomp) {
        super(setup);
        this.stomp = stomp;
        feet = floorAt(body(attacker, 0));
        there = ground(aim());
        double reach = Math.min(12, feet.distanceTo(there) + girth(target) + (stomp ? 1.2 : 2.5));
        double speed = feet.distanceTo(there) / Math.max(0.15, travel);
        if (lead) {
            int range = (int) Math.ceil(reach);
            for (int x = -range; x <= range; x++) {
                for (int z = -range; z <= range; z++) {
                    double far = Math.sqrt(x * x + z * z);
                    if (far < girth(attacker) * 0.6 || far > reach) {
                        continue;
                    }
                    Vec3 column = new Vec3(Math.floor(feet.x) + x + 0.5, feet.y, Math.floor(feet.z) + z + 0.5);
                    Vec3 out = column.subtract(feet).multiply(1, 0, 1).normalize();
                    // La vague faiblit en s'éloignant
                    double lift = (0.5 + 0.22 * power) * (1 - 0.4 * far / reach) * between(0.65, 1.35) * (stomp ? 0.75 : 1);
                    cells.add(new Cell(top(column), out, far, charge + (float) (far / speed), lift));
                }
            }
        }
        // La terre sous la cible, qui se soulève d'un coup
        double ring = girth(target) + 0.9;
        int range = (int) Math.ceil(ring);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                Vec3 column = new Vec3(Math.floor(there.x) + x + 0.5, there.y, Math.floor(there.z) + z + 0.5);
                double far = column.subtract(there).multiply(1, 0, 1).length();
                if (far > ring) {
                    continue;
                }
                Vec3 away = column.subtract(there).multiply(1, 0, 1);
                Vec3 out = away.lengthSqr() < 1.0E-4 ? forward : away.normalize();
                double lift = (0.7 + 0.3 * Math.min(2, girth(target))) * (1.2 - 0.5 * far / ring) * between(0.7, 1.3) * (stomp ? 0.5 : 1);
                under.add(new Cell(top(column), out, far, arrive() - 0.04F + (float) (far * 0.03), lift));
            }
        }
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + HEAVE + 0.5F;
    }

    private Vec3 floorAt(Vec3 spot) {
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
    }

    /** Le bloc du dessus de cette colonne. */
    private BlockPos top(Vec3 column) {
        double y = groundBelow(level, new Vec3(column.x, column.y + 2.5, column.z));
        return BlockPos.containing(column.x, y - 0.5, column.z);
    }

    @Override
    protected void tick(float time) {
        if (lead && time < end()) {
            BattleCamera.showSky((stomp ? 1.5 : 2.5) + power);
        }
        if (lead && stomp && time < charge) {
            // Il lève une patte, puis la frappe au sol
            double up = pulse(time, charge - 0.45F, 0.3, charge, 0.06);
            Nudge.tilt(attacker, side.reverse(), -8 * up);
            Nudge.move(attacker, new Vec3(0, 0.25 * breath * up, 0));
        } else if (lead && time < charge) {
            // Il se ramasse, bondit, puis retombe de tout son poids
            float up = charge - JUMP;
            double crouch = pulse(time, 0.1, 0.2, up + 0.05, 0.08);
            Nudge.swell(attacker, 0.08 * crouch, -0.12 * crouch);
            if (time > up) {
                double u = (time - up) / JUMP;
                Nudge.move(attacker, new Vec3(0, 4 * u * (1 - u) * (0.9 + 0.3 * power), 0));
            }
            Shake.at(feet, 0.08 + 0.2 * time / charge);
        }
        if (passed(charge)) {
            Shake.at(feet, stomp ? 0.9 : 1.6);
            Voice.close("boom", feet, stomp ? 0.6F : 0.9F, stomp ? 0.9F : 0.7F);
            debris(feet, 14, 0.3 * power);
            dust(feet, girth(attacker) + 0.8, 16);
            add(new Mark(level, Ink.CRACK, null, feet, girth(attacker) + 0.9, 3, (int) (20 * (end() - charge) + 30)));
            rift = rift();
        }
        if (lead && time >= charge && time < charge + 0.3F) {
            // Il s'écrase au sol
            Nudge.swell(attacker, 0.12 * (1 - ease((time - charge) / 0.3)), -0.1 * (1 - ease((time - charge) / 0.3)));
        }
        if (lead && time > charge && time < arrive() + 0.2F) {
            // Poussière et cailloux sur le front de la vague
            double front = (time - charge) * feet.distanceTo(there) / Math.max(0.15, travel);
            for (int i = 0; i < 3; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                Vec3 spot = floorAt(feet.add(Math.cos(angle) * front, 0, Math.sin(angle) * front));
                add(smoke(Look.ROCK, spot.add(0, 0.2, 0), random.nextInt(12, 20)).color(0xB8A888, 0.8).speed(new Vec3(0, 0.03, 0)).size(0.6 * power, 1.2 * power));
                if (random.nextInt(2) == 0) {
                    add(Bit.cube(Ink.ROCK_CUBE, spot.add(0, 0.2, 0), random.nextInt(14, 22), random).speed(anywhere(0.6).scale(0.18 * power)).fall(0.035, 0.97).floor(spot.y + 0.05).lit().size(between(0.1, 0.2) * power, 0.06));
                }
            }
            Shake.at(feet.lerp(there, Math.min(1, (time - charge) / travel)), 0.5);
        }
        if (passed(arrive())) {
            if (!stomp) {
                finale.strike(there, time, 20);
            }
            dust(there, girth(target) + 1.2, 18);
            if (hit) {
                impact(Look.ROCK, body(target, 0.3), 2.0);
            }
        }
        if (hit && time > arrive() && time < arrive() + HEAVE + 0.3F) {
            // La terre la projette en l'air, puis elle retombe
            double u = (time - arrive()) / (HEAVE + 0.3);
            Nudge.move(target, new Vec3(0, 4 * u * (1 - u) * (0.6 + 0.25 * Math.min(2, girth(target))) * (stomp ? 0.45 : 1), 0));
            Nudge.tilt(target, side, 10 * Math.sin(u * Math.PI));
        }
    }

    /** La faille qui file de l'attaquant à la cible. */
    private List<Vec3[]> rift() {
        Vec3[] path = new Vec3[9];
        for (int i = 0; i < path.length; i++) {
            double part = (double) i / (path.length - 1);
            Vec3 spot = feet.lerp(there, part).add(side.scale(i == 0 || i == path.length - 1 ? 0 : between(-0.35, 0.35)));
            path[i] = floorAt(spot).add(0, 0.04, 0);
        }
        List<Vec3[]> all = new ArrayList<>(cracks(feet, 7, girth(attacker) + 1.5 * power));
        all.add(path);
        return all;
    }

    private static void lift(Brush brush, Cell cell, double up, double degrees) {
        Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.toRadians(degrees), (float) -cell.out.z, 0, (float) cell.out.x);
        brush.block(cell.pos, Vec3.atCenterOf(cell.pos).add(0, up, 0), tilt);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead && !stomp) {
            finale.draw(brush, time);
            glowCracks(brush, rift, (time - charge) / travel, 0.5 * pulse(time, charge, 0.05, end() - 0.1, 0.4), 0xFF9A3A, 0.09 * power);
        }
        for (Cell cell : cells) {
            double u = (time - cell.at) / SWELL;
            if (u > 0 && u < 1) {
                double rise = Math.sin(u * Math.PI);
                // Le bloc penche vers l'extérieur en montant, vers l'intérieur en retombant
                lift(brush, cell, cell.lift * rise, 26 * Math.cos(u * Math.PI) * rise * (0.6 + 0.4 * Math.sin(cell.pos.asLong())));
            }
        }
        for (Cell cell : under) {
            double up = ease((time - cell.at) / 0.1) * (1 - ease((time - cell.at - HEAVE) / 0.3));
            if (up > 0.001) {
                double jag = 20 + 16 * Math.sin(cell.pos.asLong());
                lift(brush, cell, cell.lift * up, jag * up);
            }
        }
    }
}
