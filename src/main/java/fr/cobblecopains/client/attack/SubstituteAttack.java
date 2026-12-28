package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Clonage : il donne une part de ses forces, un nuage éclate devant lui et son double en sort, puis s'efface. */
final class SubstituteAttack extends Attack {
    private static final float SHOW = 1.6F;

    private boolean popped;

    SubstituteAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + SHOW;
    }

    /** Les pieds du double, devant lui et un peu de côté. */
    private Vec3 spot() {
        Vec3 spot = body(attacker, 0).add(forward.scale(girth(attacker) + 0.9 * breath)).add(side.scale(0.5 * breath));
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            // Ses forces le quittent pour le double
            Nudge.swell(attacker, -0.06 * ease((time - 0.2) / 0.4), -0.08 * ease((time - 0.2) / 0.4));
            Vec3 from = body(attacker, between(0.2, 0.9)).add(anywhere(-1).scale(girth(attacker) * 0.6));
            add(Bit.sprite(Ink.SPARK, from, 12, random).speed(spot().add(0, 0.5 * breath, 0).subtract(from).scale(1 / 12.0)).color(random.nextBoolean() ? 0xFFFFFF : 0xFF9090, 1).size(0.3 * breath, 0.1));
        }
        if (!popped && time >= charge) {
            popped = true;
            Vec3 spot = spot();
            Shake.at(spot, 0.4);
            burst(spot.add(0, 0.4 * breath, 0), 0xFFFFFF, 1.3 * breath);
            if (lead) {
                // Le double sort du sol : il le fend sous ses pieds
                add(new Mark(level, Ink.CRACK, null, spot, 0.35 + 0.45 * breath, 4, (int) (20 * (end() - time))));
            }
            for (int i = 0; i < 9; i++) {
                add(smoke(Look.NORMAL, spot.add(anywhere(0).scale(0.4 * breath)).add(0, 0.3 * breath, 0), random.nextInt(14, 24)).speed(anywhere(0).scale(0.07)).color(0xFFFFFF, 0.85).size(0.5 * breath, 1.2 * breath));
            }
        }
        if (popped && time > end() - 0.25F && time < end() && random.nextInt(2) == 0) {
            add(smoke(Look.NORMAL, spot().add(anywhere(0).scale(0.4 * breath)).add(0, 0.4 * breath, 0), 12).color(0xFFFFFF, 0.6).size(0.3 * breath, 0.7 * breath));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = pulse(time, charge + 0.05, 0.1, end(), 0.2);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = spot();
        // Le double, entouré d'une lueur blanche qui dit que ce n'est pas lui
        brush.copy(attacker, feet);
        brush.bright().color(0xFFFFFF, 0.18 * shown).sprite(Ink.GLOW, 0, brush.closer(feet.add(0, attacker.getBbHeight() * 0.5, 0), girth(attacker) * 0.6), girth(attacker) * 2.4, 0);
        brush.color(0xE8F0FF, 0.16 * shown).band(Ink.HALO, feet.add(0, 0.05, 0), girth(attacker) * 1.1, girth(attacker) * 1.2, attacker.getBbHeight() * 1.1, 4, time);
    }
}
