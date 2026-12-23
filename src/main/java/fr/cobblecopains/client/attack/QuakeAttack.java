package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Séisme et Piétisol : l'attaquant frappe le sol, et des vagues de terre courent jusqu'à la cible en soulevant les vrais blocs du terrain. */
final class QuakeAttack extends Attack {
    /** La largeur d'une vague, et l'écart entre les deux vagues, en blocs. */
    private static final double WIDTH = 1.7;
    private static final double BEHIND = 2.6;
    /** Le saut de l'attaquant avant de frapper le sol. */
    private static final float JUMP = 0.45F;

    /** Un bloc du sol que les vagues peuvent soulever. */
    private record Cell(BlockPos pos, Vec3 center, double distance, double angle, double seed) { }

    private final List<Cell> cells = new ArrayList<>();
    private final Vec3 feet;
    /** La distance jusqu'à la cible, et jusqu'où vont les vagues. */
    private final double far;
    private final double reach;
    private boolean landed;
    private boolean shaken;

    /** Piétisol : il piétine deux fois, une seule vague, plus basse. */
    private final boolean stomp;

    QuakeAttack(Setup setup, boolean stomp) {
        super(setup);
        this.stomp = stomp;
        this.feet = body(attacker, 0);
        Vec3 there = body(target, 0);
        this.far = Math.max(1, Math.hypot(there.x - feet.x, there.z - feet.z));
        this.reach = Math.min(12, far + girth(target) + (stomp ? 1.2 : 2.5));
        if (lead) {
            findCells();
        }
    }

    private void findCells() {
        int around = (int) Math.ceil(reach);
        double inside = girth(attacker) * 0.6;
        for (int x = -around; x <= around; x++) {
            for (int z = -around; z <= around; z++) {
                double cx = Math.floor(feet.x) + x + 0.5;
                double cz = Math.floor(feet.z) + z + 0.5;
                double distance = Math.hypot(cx - feet.x, cz - feet.z);
                if (distance > reach || distance < inside) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, feet.y + 2.5, cz));
                if (Math.abs(top - feet.y) > 2.5) {
                    continue;
                }
                BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                cells.add(new Cell(pos, new Vec3(cx, pos.getY() + 0.5, cz), distance, Math.atan2(cz - feet.z, cx - feet.x), random.nextDouble()));
            }
        }
    }

    /** Le bord avant de la première vague, en blocs depuis l'attaquant. */
    private double front(float time) {
        return (time - charge) * far / travel;
    }

    private float arrival() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return charge + Math.max(travel + 0.95F, (float) ((reach + WIDTH + BEHIND) * travel / far));
    }

    @Override
    protected void tick(float time) {
        if (lead) {
            if (time > charge - JUMP && time < charge) {
                double jump = (time - charge + JUMP) / JUMP;
                Nudge.move(attacker, new Vec3(0, stomp ? 0.35 * breath * Math.abs(Math.sin(2 * Math.PI * jump)) : 0.9 * breath * Math.sin(Math.PI * jump), 0));
            }
            if (!landed && time >= charge) {
                landed = true;
                Shake.at(feet, 1.5);
                burst(feet.add(0, 0.2, 0), Look.ROCK.glow, 1.6 * breath);
                dust(feet, girth(attacker), 16);
                add(new Mark(level, Ink.CRACK, null, feet, girth(attacker) + 1.2 * power, 6, 100));
            }
            if (time > charge && front(time) < reach + WIDTH) {
                Shake.at(feet, 0.7);
                // De la poussière et des cailloux le long de la vague
                for (int i = 0; i < 6; i++) {
                    double angle = between(0, Math.PI * 2);
                    double out = front(time) - between(0, WIDTH);
                    if (out < girth(attacker)) {
                        continue;
                    }
                    Vec3 spot = feet.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)), spot.z);
                    add(smoke(Look.NORMAL, spot.add(0, 0.2, 0), random.nextInt(12, 22)).speed(new Vec3(Math.cos(angle) * 0.04, 0.04, Math.sin(angle) * 0.04)).size(0.4 * power, 1.1 * power));
                    if (i < 2) {
                        add(shard(Look.ROCK, spot.add(0, 0.3, 0), 18).speed(anywhere(0.5).scale(0.15)).fall(0.035, 0.97).floor(spot.y + 0.05).size(0.15 * power, 0.06));
                    }
                }
            }
        }
        if (!shaken && time >= arrival()) {
            shaken = true;
            if (hit) {
                impact(Look.ROCK, body(target, 0.3), 1.5);
            }
        }
        if (time >= arrival() && time < arrival() + 0.5F) {
            double bump = Math.sin(Math.PI * (time - arrival()) / 0.5);
            if (hit) {
                Nudge.move(target, new Vec3(0, 0.45 * bump, 0));
                shiver(0.07);
            } else {
                // Il saute par-dessus la vague
                Nudge.move(target, new Vec3(0, 1.1 * bump, 0));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead || time < charge) {
            return;
        }
        double front = front(time);
        double height = (0.4 + 0.18 * power) * (stomp ? 0.7 : 1);
        Vec3 there = body(target, 0);
        double since = time - arrival();
        for (Cell cell : cells) {
            double lift = 0;
            double tilt = 0;
            for (int wave = 0; wave < (stomp ? 1 : 2); wave++) {
                double phase = (front - wave * BEHIND - cell.distance) / WIDTH;
                if (phase > 0 && phase < 1) {
                    double rise = Math.sin(Math.PI * phase) * (wave == 0 ? 1 : 0.55);
                    lift = Math.max(lift, rise * height * (0.75 + 0.5 * cell.seed));
                    tilt = Math.max(tilt, rise);
                }
            }
            // Sous la cible, le sol reste hérissé un moment
            if (hit && since > 0 && Math.hypot(cell.center.x - there.x, cell.center.z - there.z) < girth(target) + 0.6) {
                double stay = ease(since / 0.12) * ease((0.9 - since) / 0.3);
                lift = Math.max(lift, stay * height * (0.4 + 0.9 * cell.seed));
                tilt = Math.max(tilt, stay);
            }
            if (lift < 0.03) {
                continue;
            }
            // Chaque bloc penche un peu, vers l'extérieur ou vers l'intérieur
            double angle = Math.toRadians((cell.seed - 0.3) * 30 * tilt);
            Quaternionf rotation = new Quaternionf().rotationAxis((float) angle, (float) -Math.sin(cell.angle), 0, (float) Math.cos(cell.angle));
            brush.block(cell.pos, cell.center.add(0, lift, 0), rotation);
        }
    }
}
