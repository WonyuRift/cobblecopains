package fr.cobblecopains.client.attack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tunnel : il s'enfonce dans le sol, une bosse de terre court jusqu'à la cible, puis il jaillit sous elle
 * et de vrais blocs du sol volent tout autour.
 * Plongée : pareil dans une flaque, une vague court et il jaillit dans un geyser. */
final class DigAttack extends RushAttack {
    /** La demi-largeur de la bosse, en blocs. */
    private static final double HUMP = 1.3;

    /** Un bloc du sol que la bosse soulève en passant. */
    private record Cell(BlockPos pos, Vec3 center, double seed) { }

    private final List<Cell> cells = new ArrayList<>();
    /** Un bloc projeté quand il jaillit : d'où il part, vers où, à quelle vitesse il monte, comment il tourne. */
    private record Burst(BlockPos pos, Vec3 home, Vec3 out, double up, Vec3 axis, double spin) { }

    private static final double GRAVITY = 16;
    private final List<Burst> bursts = new ArrayList<>();
    /** Jusqu'où il s'enfonce. */
    private final double deep;
    private boolean opened;
    /** Plongée : de l'eau au lieu de la terre. */
    private final boolean water;

    DigAttack(Setup setup) {
        this(setup, false);
    }

    DigAttack(Setup setup, boolean water) {
        super(setup, 0.25F);
        this.water = water;
        this.deep = attacker.getBbHeight() + 0.4;
        if (lead) {
            findCells();
            if (!water) {
                findBursts();
            }
        }
    }

    /** Les blocs autour de la cible, qu'il projette en jaillissant. */
    private void findBursts() {
        Vec3 there = body(target, 0);
        double ring = girth(target) * 0.8 + 1.1;
        int range = (int) Math.ceil(ring);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(there.x) + x + 0.5;
                double cz = Math.floor(there.z) + z + 0.5;
                double far = Math.hypot(cx - there.x, cz - there.z);
                double top = groundBelow(level, new Vec3(cx, there.y + 2.5, cz));
                if (far > ring || Math.abs(top - there.y) >= 2.5) {
                    continue;
                }
                BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                Vec3 away = new Vec3(cx - there.x, 0, cz - there.z);
                Vec3 out = away.lengthSqr() < 1.0E-4 ? forward : away.normalize();
                double up = between(4.5, 6.5) * (1.1 - 0.4 * far / ring) * (0.8 + 0.2 * power);
                bursts.add(new Burst(pos, new Vec3(cx, pos.getY() + 0.5, cz), out.scale(between(0.8, 2.0)), up, anywhere(-1).normalize(), between(4, 9)));
            }
        }
    }

    @Override
    protected float end() {
        // Les blocs projetés doivent avoir le temps de retomber
        return Math.max(super.end(), strike() + 1.0F);
    }

    /** Combien de temps un bloc projeté reste en l'air. */
    private static double flight(Burst burst) {
        return 2 * burst.up / GRAVITY;
    }

    private Vec3 flown(Burst burst, double since) {
        return burst.home.add(burst.out.scale(since)).add(0, burst.up * since - 0.5 * GRAVITY * since * since, 0);
    }

    /** Les blocs sous le trajet, du trou jusqu'à la cible. */
    private void findCells() {
        Vec3 from = body(attacker, 0);
        Vec3 way = body(target, 0).subtract(from).multiply(1, 0, 1);
        double length = way.length();
        int around = (int) Math.ceil(length + 2);
        for (int x = -around; x <= around; x++) {
            for (int z = -around; z <= around; z++) {
                double cx = Math.floor(from.x) + x + 0.5;
                double cz = Math.floor(from.z) + z + 0.5;
                Vec3 here = new Vec3(cx - from.x, 0, cz - from.z);
                double along = here.dot(way) / Math.max(length, 0.1);
                if (along < 0 || along > length + 0.8 || here.subtract(way.normalize().scale(along)).length() > HUMP) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, from.y + 2.5, cz));
                if (Math.abs(top - from.y) < 2.5) {
                    BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                    cells.add(new Cell(pos, new Vec3(cx, pos.getY() + 0.5, cz), random.nextDouble()));
                }
            }
        }
    }

    /** À quel point il est sous terre, de 0 à 1. */
    private double sunk(float time) {
        return ease((time - 0.2) / (charge - 0.45)) * (1 - ease((time - strike() + 0.12) / 0.12));
    }

    /** Où est la bosse, au ras du sol. */
    private Vec3 hump(float time) {
        Vec3 at = placed(Math.min(time, strike()), 0).add(0, deep * sunk(time), 0);
        return new Vec3(at.x, groundBelow(level, at.add(0, 1.5, 0)), at.z);
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        return from.lerp(to, done);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        double sunk = sunk(time);
        if (time < strike() && sunk > 0) {
            Nudge.move(attacker, new Vec3(0, -deep * sunk, 0));
        }
        if (time > 0.2F && time < charge - 0.2F) {
            // Il tourne sur lui-même en creusant, la terre gicle
            Nudge.turn(attacker, 900 * (time - 0.2));
            spray(body(attacker, 0), 2, 0.2);
            if (!opened) {
                opened = true;
                Vec3 feet = body(attacker, 0);
                add(new Mark(level, water ? Ink.PUDDLE : Ink.MUD, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(attacker) * 1.4, 8, 90));
            }
        }
        if (time > charge && time < strike()) {
            Vec3 at = hump(time);
            Shake.at(at, 0.35);
            spray(at, 1, 0.12);
            add(smoke(water ? Look.WATER : Look.MUD, at.add(anywhere(-1).multiply(1, 0, 1).scale(0.5)).add(0, 0.2, 0), 16).speed(new Vec3(0, 0.03, 0)).size(0.3 * power, 0.9 * power));
        }
        if (hit && time > strike()) {
            // La cible est projetée en l'air
            Nudge.move(target, new Vec3(0, (0.4 + 0.3 * power) * pulse(time, strike(), 0.12, strike() + 0.4, 0.25), 0));
        }
        if (time > strike()) {
            Nudge.move(attacker, new Vec3(0, 0.7 * breath * pulse(time, strike(), 0.1, strike() + 0.35, 0.25), 0));
        }
        for (Burst burst : bursts) {
            if (passed(strike() + (float) flight(burst))) {
                // Le bloc retombe : un peu de terre gicle
                Vec3 spot = flown(burst, flight(burst));
                add(Bit.cube(Ink.MUD_CUBE, spot, random.nextInt(14, 20), random).speed(anywhere(0.5).scale(0.12)).fall(0.035, 0.97).floor(spot.y - 0.45).lit().size(between(0.1, 0.18) * breath, 0.05));
                if (random.nextInt(3) == 0) {
                    add(puff(Look.MUD, spot, random.nextInt(10, 16)).size(0.4 * power, 0.9 * power));
                }
            }
        }
    }

    /** Des mottes de terre qui sautent. */
    private void spray(Vec3 at, int count, double speed) {
        double floor = groundBelow(level, at.add(0, 1.5, 0));
        for (int i = 0; i < count; i++) {
            if (water) {
                // Des gouttes et des bulles au lieu des mottes
                add(Bit.sprite(Ink.BUBBLE, new Vec3(at.x, floor + 0.1, at.z).add(anywhere(-1).multiply(1, 0, 1).scale(0.4)), random.nextInt(14, 22), random).speed(anywhere(0.5).scale(between(0.6, 1.2) * speed).add(0, speed, 0))
                        .fall(0.03, 0.97).color(0xB8E8FF, 0.95).size(between(0.14, 0.26) * breath, 0.08));
                continue;
            }
            add(Bit.cube(Ink.MUD_CUBE, new Vec3(at.x, floor + 0.1, at.z).add(anywhere(-1).multiply(1, 0, 1).scale(0.4)), random.nextInt(18, 28), random).speed(anywhere(0.5).scale(between(0.6, 1.2) * speed).add(0, speed, 0))
                    .fall(0.035, 0.97).floor(floor + 0.05).lit().size(between(0.12, 0.26) * breath, 0.06));
        }
    }

    @Override
    protected void windup(float time) {
        // Pas d'élan : il creuse
    }

    @Override
    protected void rush(Vec3 center) {
        // Il court sous la terre : rien ne se voit au-dessus, sauf la bosse
    }

    @Override
    protected void land(Vec3 at) {
        Vec3 ground = hump(strike());
        Shake.at(ground, 1.2);
        spray(ground, 14, 0.24);
        dust(ground, 0.9 * power, 14);
        add(new Mark(level, water ? Ink.PUDDLE : Ink.CRACK, null, ground, 0.7 + 0.8 * power, 4, 80));
        if (water) {
            // Le geyser : une colonne d'eau qui monte
            for (int i = 0; i < 18; i++) {
                // De l'eau opaque : elle sort du sol et y retombe
                add(Bit.cube(Ink.WATER_CUBE, ground.add(anywhere(-1).multiply(1, 0, 1).scale(0.35 * power)).add(0, 0.1, 0), random.nextInt(26, 34), random).speed(new Vec3(0, between(0.25, 0.4) * power, 0).add(anywhere(-1).multiply(1, 0, 1).scale(0.05)))
                        .fall(0.035, 0.97).floor(ground.y + 0.05).lit().size(between(0.14, 0.26) * breath, 0.06));
            }
        }
        if (hit) {
            impact(water ? Look.WATER : Look.MUD, body(target, 0.3), 1.8);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double since = time - strike();
        if (lead && since > 0) {
            for (Burst burst : bursts) {
                if (since < flight(burst)) {
                    brush.block(burst.pos, flown(burst, since), new Quaternionf().rotationAxis((float) (since * burst.spin), (float) burst.axis.x, (float) burst.axis.y, (float) burst.axis.z));
                }
            }
        }
        if (!lead || water || time < charge - 0.15F || time > strike() + 0.3F) {
            // Plongée : pas de bosse de terre, la vague d'eau suffit
            return;
        }
        Vec3 at = hump(time);
        double fade = 1 - ease((time - strike()) / 0.3);
        for (Cell cell : cells) {
            double far = Math.hypot(cell.center.x - at.x, cell.center.z - at.z) / HUMP;
            if (far >= 1) {
                continue;
            }
            // Une bosse ronde, chaque bloc un peu de travers
            double lift = Math.cos(far * Math.PI / 2) * (0.35 + 0.2 * cell.seed) * fade;
            if (lift > 0.03) {
                brush.block(cell.pos, cell.center.add(0, lift, 0), new Quaternionf().rotationXYZ((float) ((cell.seed - 0.5) * 0.5 * lift), 0, (float) ((0.5 - cell.seed) * 0.6 * lift)));
            }
        }
    }
}
