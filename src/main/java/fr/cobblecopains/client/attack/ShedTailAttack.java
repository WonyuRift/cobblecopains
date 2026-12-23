package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Queulonage : il se détache la queue, qui gigote au sol, puis disparaît dans un nuage d'où sort son clone. */
final class ShedTailAttack extends Attack {
    private static final float SHOW = 1.4F;
    private static final float FLIGHT = 0.35F;
    private static final int PIECES = 7;
    private static final int[] GREENS = {0xB4F07C, 0x88D45C};

    /** D'où part la queue, et où elle retombe. */
    private Vec3 start;
    private Vec3 rest;
    private boolean popped;

    ShedTailAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + SHOW;
    }

    private Vec3 tail() {
        Vec3 tail = locator("tail_tip", "tail");
        return tail != null ? tail : body(attacker, 0.35).subtract(forward.scale(attacker.getBbWidth() * 0.6));
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            // Il remue la queue de plus en plus fort
            Nudge.turn(attacker, 25 * Math.sin((time - 0.2) * 16) * ease((time - 0.2) / (charge - 0.2)));
            add(Bit.sprite(Ink.SPARK, tail().add(anywhere(-1).scale(0.3 * breath)), 10, random).color(0xD8FFB0, 1).size(0.3 * breath, 0.1));
        }
        if (start == null && time >= charge) {
            start = tail();
            Vec3 spot = body(attacker, 0).add(side.scale(attacker.getBbWidth() * 0.6 + 1.3 * breath)).add(forward.scale(0.5 * breath));
            rest = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) + 0.16 * breath, spot.z);
            Shake.at(start, 0.3);
            for (int i = 0; i < 8; i++) {
                add(smoke(Look.NORMAL, start, random.nextInt(10, 18)).speed(anywhere(-0.3).scale(0.06)).color(0xFFFFFF, 0.8).size(0.3 * breath, 0.8 * breath));
            }
        }
        if (time > charge && time < charge + 0.5F) {
            // Il saute en arrière
            Nudge.move(attacker, side.scale(-0.5 * breath * pulse(time, charge, 0.1, charge + 0.5, 0.2)).add(0, 0.4 * breath * Math.sin(Math.PI * (time - charge) / 0.5), 0));
        }
        if (!popped && time >= end() - 0.3F && rest != null) {
            // La queue devient un clone
            popped = true;
            burst(rest.add(0, 0.3 * breath, 0), 0xFFFFFF, 1.2 * breath);
            for (int i = 0; i < 12; i++) {
                add(smoke(Look.NORMAL, rest.add(anywhere(0).scale(0.3 * breath)), random.nextInt(14, 24)).speed(anywhere(0).scale(0.06)).color(0xFFFFFF, 0.85).size(0.4 * breath, 1.1 * breath));
            }
            for (int i = 0; i < 8; i++) {
                add(Bit.sprite(Ink.SPARK, rest, 16, random).speed(anywhere(0.2).scale(0.12 * breath)).fall(0.005, 0.92).color(0xD8FFB0, 1).size(0.4 * breath, 0.1));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (start == null || popped) {
            return;
        }
        double flight = ease((time - charge) / FLIGHT);
        Vec3 base = start.lerp(rest, flight).add(0, 0.9 * breath * 4 * flight * (1 - flight), 0);
        double shrink = ease((end() - 0.3 - time) / 0.15);
        // En l'air, elle tournoie. Au sol, elle gigote
        double turn = (1 - flight) * time * 12;
        Vec3 along = side.yRot((float) (0.6 + turn));
        Vec3 across = Brush.across(along);
        double wiggle = flight;
        brush.bright();
        for (int k = 0; k < PIECES; k++) {
            double part = (double) k / (PIECES - 1);
            Vec3 at = base.add(along.scale((part - 0.3) * 1.5 * breath)).add(across.scale(Math.sin(time * 16 - k * 1.1) * 0.12 * breath * wiggle))
                    .add(0, (1 - flight) * Math.sin(turn + part * 3) * 0.2 * breath, 0);
            double size = (0.3 - 0.026 * k) * breath * shrink;
            brush.color(GREENS[k % 2], 1).box(Ink.KNUCKLE, at, along.scale(size * 0.9), new Vec3(0, size, 0), across.scale(size));
        }
        double glow = Mth.clamp(1 - (time - charge) / 0.3, 0, 1);
        if (glow > 0) {
            brush.bright().color(0xD8FFB0, 0.7 * glow).sprite(Ink.GLOW, 0, start, 1.6 * breath, 0);
        }
    }
}
