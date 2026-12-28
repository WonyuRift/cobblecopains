package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Léchouille : une longue langue file jusqu'à la cible, la lèche de bas en haut, puis revient. La cible frissonne. */
final class LickAttack extends Attack {
    private static final float LICK = 0.45F;
    private static final float BACK = 0.25F;
    private static final int STEPS = 16;
    private static final int TONGUE = 0xFF7AA8;

    private boolean licked;

    LickAttack(Setup setup) {
        super(setup);
    }

    private float reach() {
        return charge + travel;
    }

    private float close() {
        return reach() + LICK + BACK;
    }

    @Override
    protected float end() {
        // La flaque de bave reste un peu après
        return close() + (hit ? 0.7F : 0);
    }

    /** Le bout de la langue : il monte le long de la cible pendant qu'elle lèche. */
    private Vec3 tip(float time) {
        double up = ease((time - reach()) / LICK);
        Vec3 near = hit ? body(target, 0.15 + 0.6 * up) : aim().add(0, 0.2 + 0.3 * up, 0);
        double width = hit ? target.getBbWidth() * 0.5 : 0.1;
        return near.add(near.subtract(mouth()).multiply(1, 0, 1).normalize().scale(-width));
    }

    /** Combien de la langue est sortie, de 0 à 1. */
    private double out(float time) {
        return ease((time - charge) / travel) * (1 - ease((time - reach() - LICK) / BACK));
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            Nudge.tilt(attacker, side, 10 * ease((time - 0.2) / 0.3));
        }
        if (!licked && time >= reach()) {
            licked = true;
            if (hit) {
                knock(0.05);
                burst(body(target, 0.4), 0xFFB0D0, 0.8 * power);
                if (lead) {
                    // La bave goutte et fait une flaque à ses pieds
                    Vec3 feet = body(target, 0);
                    add(new Mark(level, Ink.PUDDLE, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(target) * 0.4 + 0.45 * Math.min(1.4, power), 8, (int) (20 * (end() - 0.1F - time))));
                }
            }
        }
        if (hit && time > reach() && time < reach() + LICK) {
            // Elle frissonne et se fige : de petites étincelles jaunes
            shiver(0.05);
            Vec3 spot = body(target, between(0.2, 0.9)).add(anywhere(-1).scale(girth(target) * 0.6));
            add(Bit.sprite(Ink.SPARK, spot, 10, random).speed(anywhere(0).scale(0.04)).color(random.nextBoolean() ? 0xFFF070 : 0xD0A0FF, 1).size(0.28 * power, 0.06));
            if (random.nextInt(3) == 0) {
                add(Bit.sprite(Ink.BUBBLE, tip(time), 12, random).speed(new Vec3(0, -0.03, 0)).fall(0.01, 0.95).color(0xFFD0E0, 1).size(0.12 * power, 0.06));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double out = out(time);
        if (out <= 0.02) {
            return;
        }
        Vec3 mouth = shown(attacker, 0, brush).add(mouth().subtract(body(attacker, 0)));
        Vec3 tip = mouth.lerp(tip(time), out);
        double length = mouth.distanceTo(tip);
        Vec3 over = mouth.lerp(tip, 0.5).add(0, 0.25 * length, 0);
        Vec3[] path = new Vec3[STEPS + 1];
        double[] radius = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double u = (double) i / STEPS;
            // Une courbe, et un peu d'ondulation
            Vec3 at = mouth.lerp(over, u).lerp(over.lerp(tip, u), u);
            path[i] = at.add(side.scale(0.06 * breath * Math.sin(u * 9 - time * 18) * u));
            radius[i] = (0.11 - 0.04 * u) * breath * (i == STEPS ? 0.6 : 1);
        }
        brush.litAt(path[STEPS / 2]).color(TONGUE, 1).tube(Ink.BEAM_CORE, path, radius, 6, 1, 0);
        brush.bright().color(0xFFC0D8, 0.4).tube(Ink.HALO, path, radius.clone(), 6, 1.5, -time * 2);
    }
}
