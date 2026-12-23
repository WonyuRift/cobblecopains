package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Fulmifer : son corps rougit des coups reçus, des éclats de métal tournent autour de lui, puis tout repart d'un coup vers la cible. */
final class MetalBurstAttack extends VolleyAttack {
    private static final int SHARDS = 9;
    private static final int STEEL = 0xD8E6F8;
    private static final int HOT = 0xFF7048;

    private boolean burst;

    MetalBurstAttack(Setup setup) {
        super(setup, SHARDS, 0.025F);
    }

    @Override
    protected float end() {
        return super.end() + 0.2F;
    }

    /** Où tourne l'éclat {@code index} avant de partir. */
    private Vec3 around(int index, float time) {
        double angle = Math.PI * 2 * index / SHARDS + time * 5;
        double far = girth(attacker) + (0.7 - 0.35 * ease((time - charge + 0.35) / 0.3)) * breath;
        return body(attacker, 0.5 + 0.22 * Math.sin(index * 2.4)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
    }

    @Override
    protected void tick(float time) {
        if (lead && time > charge - 0.35F && time < charge) {
            // Il encaisse, tremble, puis relâche
            Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.03 * breath));
        }
        if (!burst && time >= charge) {
            burst = true;
            Shake.at(body(attacker, 0.5), 0.9);
            burst(body(attacker, 0.5), STEEL, 1.8 * breath);
            add(Bit.sprite(Ink.RING, body(attacker, 0.5), 9, random).color(0xFFFFFF, 1).size(0.6 * breath, 3.2 * breath));
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        return shot(index, around(index, charge + index * gap), 0.03, 0.05);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        add(Bit.sprite(Ink.SPARK, at, 8, random).color(shot.index % 3 == 0 ? HOT : 0xFFFFFF, 1).size(0.22 * power, 0.05));
    }

    @Override
    protected void land(Shot shot) {
        if (last(shot)) {
            impact(Look.STEEL, shot.to, 1.8);
            Shake.at(shot.to, 1);
        } else {
            burst(shot.to, STEEL, 0.6 * power);
            knock(0.05);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double hot = pulse(time, 0.15, charge - 0.3, charge, 0.15);
        aura(brush, Limb.mix(HOT, STEEL, ease((time - charge + 0.4) / 0.35)), hot, time);
        for (int i = 0; i < SHARDS && time > 0.25F; i++) {
            if (time < charge + i * gap) {
                shard(brush, around(i, time), 0.2 * breath * ease((time - 0.25 - i * 0.03) / 0.25), time * 6 + i);
            }
        }
        super.draw(brush, time);
    }

    private static void shard(Brush brush, Vec3 at, double size, float turn) {
        if (size > 0.01) {
            brush.litAt(at).color(0xFFFFFF, 1).cube(Ink.STEEL_CUBE, at, size, new Quaternionf().rotationXYZ(turn, turn * 0.7F, 0.5F));
            brush.bright().color(STEEL, 0.35).sprite(Ink.GLOW, 0, at, size * 2.6, 0);
        }
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        shard(brush, at, 0.24 * power, time * 14 + shot.index);
        brush.bright().color(shot.index % 3 == 0 ? HOT : STEEL, 0.9).streak(Ink.BEAM, at, at.subtract(way.scale(1.5 * power)), 0.2 * power);
    }
}
