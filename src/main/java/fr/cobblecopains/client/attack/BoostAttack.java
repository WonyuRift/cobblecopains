package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Ce que le Pokémon fait pour lui-même : se soigner, grandir, accélérer, ou préparer une attaque qui prend deux tours. */
final class BoostAttack extends Attack {
    private static final float SHOW = 1.2F;

    enum Style {
        SYNTHESIS(0xFFF4A0),
        GROWTH(0xA8F070),
        AGILITY(0x8CDCFF),
        SOLAR_CHARGE(0xE8FFA0),
        SKULL_CHARGE(0xD8F0FF);

        private final int tint;

        Style(int tint) {
            this.tint = tint;
        }
    }

    private final Style style;
    private boolean started;

    BoostAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        return charge + SHOW;
    }

    private double shown(float time) {
        return pulse(time, 0.3, charge, end(), 0.35);
    }

    @Override
    protected void tick(float time) {
        if (time < 0.3F || time > end() - 0.2F) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        double angle = between(0, Math.PI * 2);
        Vec3 around = feet.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        switch (style) {
            case SYNTHESIS -> {
                add(Bit.sprite(Ink.SPARK, around.add(0, between(0, 0.8) * attacker.getBbHeight(), 0), 18, random).speed(new Vec3(0, 0.05, 0)).color(random.nextBoolean() ? 0x90F080 : style.tint, 1).size(0.4 * breath, 0.15));
                if (random.nextInt(3) == 0) {
                    add(shard(Look.GRASS, around.add(0, 0.1, 0), 24).speed(new Vec3(0, 0.05, 0)).whirl(feet, 0.12).size(0.3 * breath, 0.2 * breath));
                }
            }
            case GROWTH -> {
                for (int i = 0; i < 2; i++) {
                    add(shard(Look.GRASS, around.add(0, 0.1 + 0.2 * i, 0), 22).speed(new Vec3(0, 0.07, 0)).whirl(feet, 0.28).size(0.34 * breath, 0.24 * breath));
                }
                add(Bit.sprite(Ink.SPARK, around, 16, random).speed(new Vec3(0, 0.11, 0)).color(style.tint, 1).size(0.35 * breath, 0.1));
                if (!started && time > charge) {
                    started = true;
                    Shake.at(feet, 0.4);
                    dust(feet, far, 12);
                    add(Bit.sprite(Ink.RING, body(attacker, 0.5), 10, random).color(style.tint, 1).size(far, far * 3.6));
                }
            }
            case AGILITY -> {
                // Il file d'un côté à l'autre, si vite qu'on le voit à peine
                Nudge.move(attacker, dash(time));
                add(smoke(Look.WIND, attacker.position().add(0, 0.12, 0), 10).size(0.25 * breath, 0.6 * breath));
                add(Bit.sprite(Ink.SPARK, around, 14, random).speed(new Vec3(0, 0.13, 0)).color(0xD8F6FF, 1).size(0.35 * breath, 0.1));
            }
            case SOLAR_CHARGE -> {
                // La lumière du ciel descend jusqu'à la fleur
                Vec3 top = top();
                for (int i = 0; i < 4; i++) {
                    Vec3 away = anywhere(0.1).scale(between(1.4, 2.6) * breath);
                    add(Bit.sprite(Ink.SPARK, top.add(away), 14, random).speed(away.scale(-1 / 14.5)).color(i == 0 ? 0xFFFFFF : style.tint, 1).size(0.4 * breath, 0.14 * breath));
                }
            }
            case SKULL_CHARGE -> {
                // Il rentre la tête et prend appui
                Nudge.move(attacker, forward.scale(-0.3 * breath * shown(time)));
                Vec3 head = body(attacker, 0.75).add(forward.scale(attacker.getBbWidth() * 0.45));
                Vec3 away = anywhere(-0.7).scale(between(0.8, 1.3) * breath);
                add(Bit.sprite(Ink.SPARK, head.add(away), 9, random).speed(away.scale(-1 / 9.5)).color(style.tint, 1).size(0.35 * breath, 0.14 * breath));
                add(smoke(Look.NORMAL, feet.add(side.scale(between(-0.5, 0.5) * attacker.getBbWidth())).add(0, 0.1, 0), 12).speed(forward.scale(-0.07).add(0, 0.02, 0)).size(0.2 * breath, 0.5 * breath));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = shown(time);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        Vec3 middle = body(attacker, 0.5);
        double far = girth(attacker);
        brush.bright();
        switch (style) {
            case SYNTHESIS -> {
                // Des rais de soleil tombent du ciel
                for (int i = 0; i < 6; i++) {
                    double angle = Math.PI * 2 * i / 6 + time * 0.35;
                    Vec3 foot = feet.add(Math.cos(angle) * far * 0.6, 0, Math.sin(angle) * far * 0.6);
                    Vec3 sky = foot.add(Math.cos(angle) * 0.6, attacker.getBbHeight() + 4.5, Math.sin(angle) * 0.6);
                    brush.color(style.tint, shown * (0.55 + 0.25 * Math.sin(time * 5 + i * 2))).crossed(Ink.RAY, 0, foot, sky, 0.75 * breath, i);
                }
                brush.color(0xFFF0A0, 0.6 * shown).sprite(Ink.GLOW, 0, middle, far * 3.6, 0);
                brush.color(0xB0F090, 0.8 * shown).band(Ink.HALO, feet.add(0, 0.05, 0), far * 1.15, far * 1.2, 0.22 * breath, 5, time * 0.6);
            }
            case GROWTH -> {
                brush.color(style.tint, 0.5 * shown).sprite(Ink.GLOW, 0, middle, far * 3.4, 0);
                sprouts(brush, feet, far, shown, time);
                for (int i = 0; i < 3; i++) {
                    double rise = (time * 1.3 + i / 3.0) % 1;
                    brush.bright().color(style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.14 * breath, 5, time);
                }
            }
            case AGILITY -> {
                aura(brush, style.tint, shown, time);
                int steps = 14;
                for (int line = 0; line < 4; line++) {
                    // Ses traces, là où il était juste avant
                    Vec3[] path = new Vec3[steps + 1];
                    double[] wide = new double[steps + 1];
                    for (int i = 0; i <= steps; i++) {
                        path[i] = body(attacker, 0.15 + 0.23 * line).add(dash(time - 0.18F * (steps - i) / steps)).add(forward.scale(0.02 * i));
                        wide[i] = (0.05 + 0.02 * (line % 2)) * breath * i / steps;
                    }
                    brush.color(0xFFFFFF, 0.95 * shown).tube(Ink.BEAM, path, wide, 5, 2, -time * 8);
                    for (int i = 0; i <= steps; i++) {
                        wide[i] *= 3.5;
                    }
                    brush.color(style.tint, 0.55 * shown).tube(Ink.HALO, path, wide, 6, 2, -time * 8);
                }
                for (int i = 0; i < 3; i++) {
                    double rise = (time * 2 + i / 3.0) % 1;
                    brush.color(style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far * 1.1, far * 1.1, 0.14 * breath, 5, time * 3);
                }
            }
            case SOLAR_CHARGE -> {
                Vec3 top = top();
                double size = shown * breath;
                for (int i = 0; i < 3; i++) {
                    double angle = Math.PI * 2 * i / 3 + time * 0.5;
                    brush.color(style.tint, 0.5 * shown).crossed(Ink.RAY, 0, top, top.add(Math.cos(angle) * 1.6, 5, Math.sin(angle) * 1.6), 0.7 * breath, i);
                }
                brush.color(style.tint, 1).bubble(Ink.BEAM_CORE, top, 0.3 * size, 0.3 * size, 1, 2, time);
                Vec3 front = brush.closer(top, 0.35 * size);
                brush.color(style.tint, 0.9 * shown).sprite(Ink.GLOW, 0, front, (2 + 0.2 * Mth.sin(time * 30)) * size, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.GLOW, 0, front, 0.9 * size, 0);
                brush.color(style.tint, 1).sprite(Ink.FLASH, 0, front, 1.5 * size, time * 1.5F);
            }
            case SKULL_CHARGE -> {
                Vec3 head = shown(attacker, 0.75, brush).add(forward.scale(attacker.getBbWidth() * 0.45));
                Vec3 front = brush.closer(head, 0.5 * breath);
                brush.color(style.tint, 0.9 * shown).sprite(Ink.GLOW, 0, front, 2 * breath * shown, 0);
                brush.color(0xFFFFFF, shown).sprite(Ink.FLASH, 0, front, (1.3 + 0.2 * Mth.sin(time * 24)) * breath * shown, time * 3);
                // Sa défense monte aussi
                for (int i = 0; i < 3; i++) {
                    double rise = (time * 1.5 + i / 3.0) % 1;
                    brush.color(style.tint, 0.9 * shown * (1 - rise)).band(Ink.BEAM, shown(attacker, 1.1 * rise, brush), far, far, 0.16 * breath, 5, time * 2);
                }
            }
        }
    }

    /** Hâte : où il est, d'un côté ou de l'autre de sa place. */
    private Vec3 dash(float time) {
        double swing = Math.sin((time - 0.3) * 15);
        return side.scale(Math.signum(swing) * Math.pow(Math.abs(swing), 0.5) * 0.75 * breath * shown(time));
    }

    /** Des pousses sortent de terre tout autour. */
    private void sprouts(Brush brush, Vec3 feet, double far, double shown, float time) {
        int steps = 8;
        for (int sprout = 0; sprout < 7; sprout++) {
            double angle = Math.PI * 2 * sprout / 7 + 0.3;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 root = feet.add(out.scale(far * 1.15));
            root = new Vec3(root.x, groundBelow(level, root.add(0, 1, 0)), root.z);
            double tall = (0.7 + 0.3 * (sprout % 3)) * breath * shown;
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = root.add(out.scale(0.4 * tall * part * part + 0.04 * Math.sin(time * 4 + sprout + part * 3))).add(0, tall * part, 0);
                radius[i] = 0.055 * breath * (1 - 0.8 * part);
            }
            brush.litAt(root).color(0xFFFFFF, 1).tube(Ink.VINE, path, radius, 5, 0.6, 0);
            brush.crossed(Ink.LEAF, 0, path[steps], path[steps].add(out.scale(0.2 * tall)).add(0, 0.35 * tall, 0), 0.32 * tall, sprout);
            brush.crossed(Ink.LEAF, 0, path[4], path[4].add(out.scale(0.3 * tall)).add(0, 0.1 * tall, 0), 0.22 * tall, sprout);
        }
    }
}
