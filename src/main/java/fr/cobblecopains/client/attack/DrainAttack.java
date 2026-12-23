package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Vole-Vie, Méga-Sangsue et Giga-Sangsue : l'énergie de la cible s'échappe et revient soigner l'attaquant. */
final class DrainAttack extends Attack {
    private static final int GREEN = 0x9CF070;

    enum Style {
        /** Seulement des boules d'énergie, sans torsade. */
        ABSORB(0, 6, 0.9F, 0.75),
        MEGA_DRAIN(2, 7, 1.1F, 0.9),
        GIGA_DRAIN(4, 8, 1.4F, 1);

        private final int strands;
        private final int orbs;
        private final float duration;
        private final double size;

        Style(int strands, int orbs, float duration, double size) {
            this.strands = strands;
            this.orbs = orbs;
            this.duration = duration;
            this.size = size;
        }
    }

    private final Style style;

    private boolean caught;
    private boolean healed;

    DrainAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    /** Quand l'énergie commence à sortir. Si l'attaque rate, il n'y a presque rien à prendre. */
    private float start() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return start() + (hit ? style.duration : 0.5F);
    }

    private Vec3 source() {
        return hit ? body(target, 0.5) : aim().add(0, 0.2, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 home = body(attacker, 0.55);
        if (time > 0.2F && time < charge) {
            gather(Look.GRASS, home, girth(attacker));
        }
        if (time < start() || time > end()) {
            return;
        }
        Vec3 source = source();
        if (!caught) {
            caught = true;
            burst(source, GREEN, (hit ? 1.4 : 0.7) * power);
            knock(0.14);
            scatter(Look.GRASS, source, hit ? 10 : 4, 0.16 * power, 0.28 * power);
        }
        if (!hit) {
            return;
        }
        shiver(0.04);
        // La cible perd ses forces
        Vec3 away = anywhere(-0.6).scale(girth(target) * 0.9);
        add(Bit.sprite(Ink.SPARK, source.add(away), 10, random).speed(away.scale(-1 / 10.5)).color(GREEN, 1).size(0.3 * power, 0.12 * power));
        if (time > start() + 0.4F) {
            if (!healed) {
                healed = true;
                add(Bit.sprite(Ink.RING, home, 10, random).color(0xD0FFB0, 1).size(girth(attacker), girth(attacker) * 3));
            }
            double angle = between(0, Math.PI * 2);
            double far = girth(attacker) * 0.85;
            Vec3 spot = body(attacker, between(0, 0.5)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            add(Bit.sprite(Ink.SPARK, spot, 15, random).speed(new Vec3(0, 0.07, 0)).color(random.nextBoolean() ? 0xE8FFD0 : GREEN, 1).size(0.4 * breath, 0.12));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        Vec3 home = shown(attacker, 0.55, brush);
        double charging = pulse(time, 0.2, 0.4, start(), 0.2);
        brush.bright().color(GREEN, 0.5 * charging).sprite(Ink.GLOW, 0, home, girth(attacker) * 3 * charging, 0);
        if (time < start()) {
            return;
        }
        Vec3 source = source();
        double shown = pulse(time, start(), 0.15, end(), 0.25);
        if (hit) {
            double around = girth(target) * (1.15 - 0.25 * (time - start()) / style.duration);
            brush.color(GREEN, 0.28 * shown).bubble(Ink.HALO, source, around, target.getBbHeight() * 0.6 + 0.2, 1, 3, time);
            brush.color(GREEN, 0.4 * ease((time - start() - 0.35) / 0.3) * shown).sprite(Ink.GLOW, 0, home, girth(attacker) * 3, 0);
        }
        // Elle part de la cible, puis la quitte
        double head = ease((time - start()) / 0.4) * (hit ? 1 : 0.35);
        double tail = ease((time - end() + 0.4) / 0.4) * head;
        if (head - tail < 0.03) {
            return;
        }
        int steps = 24;
        double size = style.size * power;
        for (int strand = 0; strand < style.strands; strand++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thin = new double[steps + 1];
            double[] wide = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = tail + (head - tail) * i / steps;
                path[i] = strand(source, home, strand, part, time);
                thin[i] = (0.05 + 0.02 * Math.sin(part * 20 + time * 20)) * size * Math.min(1, (steps - i + 0.5) / 4);
                wide[i] = thin[i] * 2.4;
            }
            brush.bright().color(strand % 2 == 0 ? GREEN : 0xE4FFB8, 1).tube(Ink.BEAM_CORE, path, thin, 6, 1.4, -time * 5);
            brush.color(GREEN, 0.55 * shown).tube(Ink.HALO, path, wide, 6, 2, -time * 6);
        }
        for (int i = 0; i < style.orbs; i++) {
            // Des boules d'énergie glissent le long des brins
            double part = (time * 1.1 + (double) i / style.orbs) % 1;
            if (part > tail && part < head) {
                Vec3 at = strand(source, home, i, part, time);
                double orb = (0.16 + 0.05 * (i % 3)) * size * Math.min(1, (1 - part) * 5);
                brush.color(GREEN, 0.7).sprite(Ink.GLOW, 0, at, orb * 5, 0);
                brush.color(0xB8FF80, 1).bubble(Ink.BEAM_CORE, at, orb, orb, 1, 2, time * 2);
            }
        }
    }

    /** Un point d'un brin, de la cible (0) à l'attaquant (1). */
    private Vec3 strand(Vec3 from, Vec3 to, int strand, double part, float time) {
        double angle = Math.PI * 2 * strand / Math.max(3, style.strands) + part * 7 - time * 5;
        double far = (0.5 * Math.sin(Math.PI * part) + 0.15 * (1 - part)) * style.size * power;
        return from.lerp(to, part).add(side.scale(Math.cos(angle) * far)).add(0, Math.sin(angle) * far, 0);
    }
}
