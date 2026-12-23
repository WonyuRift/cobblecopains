package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les charges : l'attaquant fonce, enveloppé de vent, d'eau ou de feu comme une comète. */
final class TackleAttack extends RushAttack {
    private static final int STEPS = 12;
    /** Combien de secondes la traînée de Vive-Attaque met à s'effacer. */
    private static final float TRAIL = 0.2F;

    enum Style {
        TACKLE(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1),
        TAKE_DOWN(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1.5),
        SKULL_BASH(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1.8),
        WAVE_CRASH(Look.WATER, Ink.STREAM, 0xFFFFFF, 1.8),
        FLARE_BLITZ(Look.FIRE, Ink.FIRE_STREAM, 0xFFFFFF, 2),
        /** En zigzag, plus vite que l'œil. */
        QUICK_ATTACK(Look.NORMAL, Ink.WIND, 0xE4F6FF, 1.2),
        DOUBLE_EDGE(Look.NORMAL, Ink.WIND, 0xFFE9A8, 2),
        FLAME_CHARGE(Look.FIRE, Ink.FIRE_STREAM, 0xFFFFFF, 1.3),
        /** Une ombre qui fond sur la cible. */
        PURSUIT(Look.DARK, Ink.DARK_STREAM, 0xFFFFFF, 1.3),
        /** Il monte, puis pique sur la cible, enveloppé d'un oiseau de flammes bleues. */
        BRAVE_BIRD(Look.WIND, Ink.BEAM, 0x8CD0FF, 2.1);

        private final Look look;
        /** Ce qui enveloppe l'attaquant. */
        private final Ink jacket;
        private final int tint;
        private final double force;

        Style(Look look, Ink jacket, int tint, double force) {
            this.look = look;
            this.jacket = jacket;
            this.tint = tint;
            this.force = force;
        }
    }

    private final Style style;

    TackleAttack(Setup setup, Style style) {
        super(setup, 0.12F);
        this.style = style;
    }

    private boolean element() {
        return style.look != Look.NORMAL;
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        Vec3 straight = super.path(from, to, done);
        if (style == Style.BRAVE_BIRD) {
            return straight.add(0, 1.5 * breath * Math.sin(Math.PI * Math.min(1, done * 1.3)), 0);
        }
        return style != Style.QUICK_ATTACK ? straight
                : straight.add(side.scale(Math.sin(done * Math.PI * 3) * (1 - done * 0.7) * (0.5 + 0.5 * bulk)));
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (element() && time > 0.2F) {
            // L'eau ou le feu monte autour du corps
            Vec3 feet = body(attacker, 0);
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * bulk * 0.6, between(0, 0.6) * attacker.getBbHeight(), Math.sin(angle) * bulk * 0.6);
                add(puff(style.look, spot, 10).speed(new Vec3(0, 0.07, 0)).whirl(feet, 0.2).size(0.45 * breath, 0.2 * breath));
            }
        }
    }

    @Override
    protected void rush(Vec3 center) {
        super.rush(center);
        for (int i = 0; i < (element() ? 5 : 1); i++) {
            Vec3 at = center.add(anywhere(-1).scale(bulk * 0.45));
            add(puff(style.look, at, random.nextInt(9, 16)).speed(forward.scale(-0.05).add(anywhere(0).scale(0.03))).size(0.55 * breath, (style.look.shines() ? 0.15 : 0.8) * breath));
            add(shard(style.look, at, 16).speed(anywhere(0).scale(0.1)).fall(0.03, 0.96).size(0.12 * breath, 0.04));
        }
        if (style == Style.FLAME_CHARGE) {
            // Le sol brûle sur son passage
            Vec3 feet = center.subtract(0, attacker.getBbHeight() * 0.5, 0);
            for (int i = -1; i <= 1; i += 2) {
                Vec3 spot = feet.add(side.scale(i * bulk * 0.3));
                add(Bit.fire(Ink.FLAME, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z), random.nextInt(20, 32), random).size(between(0.5, 0.8) * power, 0.2 * power));
            }
        }
    }

    @Override
    protected void land(Vec3 at) {
        if (!hit) {
            dust(ground(at), bulk * 0.6, 8);
            return;
        }
        impact(style.look, at, style.force);
        Vec3 ground = ground(at);
        if (style.force >= 1.5) {
            dust(ground, 0.8 * power, 12);
        }
        if (style == Style.FLARE_BLITZ) {
            fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 12);
        }
        if (style == Style.DOUBLE_EDGE || style == Style.BRAVE_BIRD) {
            // Il se blesse aussi
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.SPARK, middle(), 12, random).speed(anywhere(-0.2).scale(between(0.1, 0.22) * breath)).fall(0.01, 0.9).color(0xFFD870, 1).size(0.4 * breath, 0.1));
            }
        }
    }

    private Vec3 middle() {
        return attacker.position().add(0, attacker.getBbHeight() * 0.5, 0);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = pulse(time, charge - 0.1, 0.15, strike() + 0.14, 0.14);
        Vec3 center = shown(attacker, 0.5, brush);
        if (element() && time < charge) {
            double grown = ease((time - 0.3) / (charge - 0.3));
            brush.bright().color(style.look.glow, 0.6 * grown).sprite(Ink.GLOW, 0, center, bulk * 2.4 * grown, 0);
        }
        if (style == Style.DOUBLE_EDGE) {
            aura(brush, 0xFFD870, pulse(time, 0.2, 0.3, strike() + 0.1, 0.15), time);
        }
        if (style == Style.FLAME_CHARGE) {
            rings(brush, time);
        } else if (style == Style.DOUBLE_EDGE && hit) {
            edges(brush, time);
        }
        if (style == Style.QUICK_ATTACK) {
            trail(brush, time);
            return;
        }
        if (shown <= 0) {
            return;
        }
        // Une comète : ronde devant, effilée derrière
        double length = bulk * (element() ? 3.4 : 1.9) + 0.4;
        Vec3 nose = center.add(forward.scale(bulk * 0.65 + 0.2));
        Vec3[] path = new Vec3[STEPS + 1];
        double[] outside = new double[STEPS + 1];
        double[] inside = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double part = (double) i / STEPS;
            path[i] = nose.subtract(forward.scale(part * length * shown));
            double front = Math.min(1, part / 0.22);
            double radius = (bulk * 0.56 + 0.15) * Math.sqrt(1 - (1 - front) * (1 - front)) * (1 - 0.9 * Math.max(0, (part - 0.22) / 0.78)) * shown;
            outside[i] = radius * (1 + 0.06 * Math.sin(part * 14 - time * 40));
            inside[i] = radius * 0.8;
        }
        if (element()) {
            brush.bright().color(style.look.glow, 0.3 * shown).sprite(Ink.GLOW, 0, center, bulk * 3.2, 0);
            brush.color(style.tint, 0.5 * shown).tube(style.jacket, path, inside, 12, 2, time * 6, 2, time);
            brush.color(style.tint, 0.7 * shown).tube(style.jacket, path, outside, 12, 3, time * 8, 2, -time);
            if (style == Style.BRAVE_BIRD) {
                wings(brush, center, shown, time);
            }
        } else {
            brush.bright().color(style.tint, Math.min(1, 0.45 + 0.3 * style.force) * shown).tube(style.jacket, path, outside, 12, 1.6, time * 7, 2, time * 1.5);
        }
        if (style == Style.DOUBLE_EDGE) {
            brush.color(0xFFC850, 0.4 * shown).tube(Ink.HALO, path, inside, 12, 3, time * 8, 2, -time);
        }
        if (style == Style.SKULL_BASH || style == Style.DOUBLE_EDGE) {
            brush.bright().color(style == Style.SKULL_BASH ? 0xE8F6FF : 0xFFF0C0, 0.9 * shown).sprite(Ink.FLASH, 0, nose, 1.1 * breath, time * 6);
        }
    }

    /** Rapace : deux ailes de flammes bleues, rabattues en arrière. */
    private void wings(Brush brush, Vec3 center, double shown, float time) {
        for (int way = -1; way <= 1; way += 2) {
            for (int k = 0; k < 5; k++) {
                Vec3 base = center.add(side.scale(way * (bulk * 0.3 + 0.32 * k * breath))).subtract(forward.scale(0.18 * k * breath)).add(0, 0.08 * k * breath, 0);
                Vec3 tip = base.add(0, (0.8 - 0.1 * k) * breath * shown, 0).subtract(forward.scale(0.35 * breath));
                brush.bright().color(style.tint, 0.9 * shown).crossed(Ink.AURA, (int) (time * 16) + k, base, tip, (0.65 - 0.06 * k) * breath, k);
            }
        }
        brush.color(style.tint, 0.4 * shown).sprite(Ink.GLOW, 0, center, bulk * 3.4, 0);
    }

    /** Vive-Attaque : des traits de lumière suivent le zigzag, l'attaquant est déjà plus loin. */
    private void trail(Brush brush, float time) {
        double head = Math.min(time, strike());
        double tail = Math.max(charge, time - TRAIL);
        if (time < charge || head - tail < 0.01) {
            return;
        }
        int steps = 18;
        Vec3 center = body(attacker, 0.5);
        for (int line = -1; line <= 1; line++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thin = new double[steps + 1];
            double[] wide = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = center.add(offset((float) (tail + (head - tail) * part))).add(0, line * 0.28 * attacker.getBbHeight(), 0);
                thin[i] = 0.09 * breath * part;
                wide[i] = (line == 0 ? 0.5 * bulk : 0.22 * breath) * Math.sqrt(part);
            }
            brush.bright().color(0x9CDCFF, line == 0 ? 0.35 : 0.6).tube(Ink.HALO, path, wide, 8, 2, -time * 8);
            brush.color(0xFFFFFF, 1).tube(Ink.BEAM, path, thin, 5, 2, -time * 8);
            if (line == 0) {
                brush.color(style.tint, 0.9).tube(Ink.WIND, path, wide, 10, 1.6, -time * 6, 2, time);
            }
        }
    }

    /** Nitrocharge : des anneaux de feu se resserrent sur lui. Après le choc, il est plus rapide. */
    private void rings(Brush brush, float time) {
        Vec3 feet = shown(attacker, 0, brush);
        double height = attacker.getBbHeight();
        double far = girth(attacker);
        double closing = pulse(time, 0.2, 0.3, charge + 0.1, 0.2);
        for (int i = 0; i < 3 && closing > 0; i++) {
            double open = 1.5 - 0.7 * ease((time - 0.2) / (charge - 0.2));
            Vec3 middle = feet.add(0, height * (0.15 + 0.33 * i) + 0.05 * Math.sin(time * 12 + i), 0);
            brush.bright().color(0xFFFFFF, 0.9).hoop(Ink.FIRE_STREAM, middle, forward, i == 1 ? side.reverse() : side, far * open, 0.11 * breath * closing, 1.4, -time * 5);
        }
        double after = pulse(time, strike() + 0.2, 0.15, end(), 0.2);
        for (int i = 0; i < 3 && after > 0; i++) {
            double rise = (time * 2 + i / 3.0) % 1;
            brush.bright().color(0xFFA040, 0.9 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * height * 1.2, 0), far, far, 0.15 * breath, 5, time * 2);
        }
    }

    /** Damoclès : deux grands coups croisés sur la cible. */
    private void edges(Brush brush, float time) {
        double since = time - strike() + 0.02;
        Vec3 at = brush.closer(body(target, 0.55), girth(target) * 0.9);
        double size = 2 * power + target.getBbWidth() * 0.5;
        for (int i = 0; i < 2; i++) {
            double to = ease((since - i * 0.05) / 0.12);
            double from = ease((since - i * 0.05 - 0.16) / 0.2);
            double roll = i == 0 ? 0.8 : Math.PI - 0.8;
            brush.bright().color(0xFFC850, 0.8).cut(Ink.HALO, at, size * 1.1, roll, from, to, 0.75 * power, time * 2);
            brush.color(0xFFFFFF, 1).cut(Ink.BEAM, at, size, roll, from, to, 0.34 * power, -time * 5);
        }
    }
}
