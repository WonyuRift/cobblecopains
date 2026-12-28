package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Les coups donnés avec rage : Frénésie, Mania, Gigotage, Attrition et Surpuissance. */
final class FuryAttack extends RushAttack {
    enum Style {
        RAGE(Look.RAGE, 0xFF4830, 1, 0.2F, 1.4),
        THRASH(Look.RAGE, 0xFF7848, 4, 0.2F, 1),
        FLAIL(Look.STAR, 0, 4, 0.18F, 1),
        CHIP_AWAY(Look.STEEL, 0, 3, 0.22F, 0.9),
        SUPERPOWER(Look.ROCK, 0xFF9440, 1, 0.2F, 1.6),
        /** Effort : il donne tout ce qui lui reste, en suant à grosses gouttes. */
        ENDEAVOR(Look.NORMAL, 0xFFF4C8, 3, 0.22F, 0.9),
        /** Grand Courroux : il se déchaîne, couvert de flammes. */
        RAGING_FURY(Look.FIRE, 0xFF7030, 4, 0.2F, 1.2),
        /** Colère : une aura de dragon rouge, et il frappe sans s'arrêter. Grand spectacle (aussi Surpuissance, Mania et Grand Courroux) : le monde rougit, et le dernier coup fend le sol. */
        OUTRAGE(Look.DRAGON, 0xFF4A3A, 4, 0.2F, 1.3);

        private final Look look;
        /** La couleur de ce qui brûle autour de lui, ou 0. */
        private final int aura;
        private final int hits;
        /** Le temps entre deux coups. */
        private final float gap;
        private final double force;

        Style(Look look, int aura, int hits, float gap, double force) {
            this.look = look;
            this.aura = aura;
            this.hits = hits;
            this.gap = gap;
            this.force = force;
        }
    }

    private final Style style;
    private int struck;
    /** Le temps que le grand choc se calme. */
    private static final float AFTER = 0.8F;
    /** Le final du grand spectacle, ou null. */
    private final Finale finale;
    private float now;
    /** Le sol creusé par le dernier coup, sans grand spectacle. */
    private Crater crater;

    FuryAttack(Setup setup, Style style) {
        super(setup, (style.hits - 1) * style.gap + 0.12F);
        this.style = style;
        this.finale = switch (style) {
            case OUTRAGE -> new Finale(0x1C0406, 0xFF5040, 0xFFD8D0);
            case SUPERPOWER -> new Finale(0x140A04, 0xFFA040, 0xFFF0D8);
            case THRASH -> new Finale(0x1A0606, 0xFF7848, 0xFFE0D0);
            case RAGING_FURY -> new Finale(0x200800, 0xFF7030, 0xFFE8C8);
            default -> null;
        };
    }

    @Override
    protected float end() {
        return super.end() + (finale != null ? AFTER : hit ? 0.5F : 0);
    }

    /** L'instant du dernier coup. */
    private float last() {
        return strike() + (style.hits - 1) * style.gap;
    }

    @Override
    protected void tick(float time) {
        now = time;
        super.tick(time);
        move(time);
        if (struck < style.hits && time >= strike() + struck * style.gap) {
            struck++;
            if (hit) {
                strike(struck == style.hits);
            }
        }
    }

    /** Ce qu'il fait de son corps. */
    private void move(float time) {
        if (time > strike() && time < last()) {
            // Entre deux coups, il recule et change de côté
            double part = (time - strike()) / style.gap;
            double away = Math.sin(Math.PI * (part % 1));
            double across = (part % 2 < 1 ? 1 : -1) * away * bulk * (style == Style.THRASH || style == Style.RAGING_FURY ? 0.9 : 0.35);
            Nudge.move(attacker, forward.scale(-0.6 * breath * away).add(side.scale(across)));
        }
        double acting = pulse(time, charge, 0.1, last() + 0.15, 0.15);
        switch (style) {
            case RAGE -> {
                if (time > 0.2F && time < charge) {
                    Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.035 * breath));
                }
                Nudge.tilt(attacker, side.reverse(), 18 * acting);
            }
            case THRASH, RAGING_FURY -> Nudge.turn(attacker, 38 * Math.sin((time - charge) * Math.PI / style.gap) * acting);
            case FLAIL -> {
                double wriggle = pulse(time, 0.15, 0.2, last() + 0.3, 0.2);
                Nudge.tilt(attacker, forward, 24 * Math.sin(time * 24) * wriggle);
                Nudge.move(attacker, new Vec3(0, Math.abs(Math.sin(time * 12)) * 0.18 * breath * wriggle, 0));
            }
            case CHIP_AWAY -> Nudge.tilt(attacker, side.reverse(), 12 * acting);
            case ENDEAVOR -> {
                Nudge.tilt(attacker, side.reverse(), 10 * acting);
                if (time > 0.3F && time < last() + 0.2F && random.nextBoolean()) {
                    Vec3 head = body(attacker, 0.95).add(anywhere(-0.2).scale(girth(attacker) * 0.5));
                    add(shard(Look.WATER, head, 16).speed(anywhere(0.3).scale(0.07 * breath)).fall(0.02, 0.97).floor(groundBelow(level, head) + 0.04).size(0.13 * breath, 0.06));
                }
            }
            case SUPERPOWER -> {
                // Il se ramasse, puis se redresse en frappant
                Nudge.tilt(attacker, side.reverse(), 16 * pulse(time, 0.3, 0.4, strike(), 0.15) - 20 * pulse(time, strike() - 0.05, 0.1, strike() + 0.4, 0.3));
                if (time > 0.3F && time < charge) {
                    Shake.at(body(attacker, 0), 0.25);
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = body(attacker, 0).add(Math.cos(angle) * girth(attacker), 0.1, Math.sin(angle) * girth(attacker));
                    add(shard(style.look, spot, 22).speed(new Vec3(0, 0.07, 0)).fall(0, 0.96).size(0.2 * breath, 0.14 * breath));
                }
            }
        }
    }

    private void strike(boolean end) {
        Vec3 at = aim().add(side.scale((struck % 2 == 0 ? -0.2 : 0.2) * target.getBbWidth())).add(0, (style.hits > 1 ? between(-0.2, 0.2) : 0) * target.getBbHeight(), 0);
        if (end && finale != null) {
            // Le dernier coup fend le sol
            finale.strike(at, now, 14);
        }
        impact(style.look, at, style.force * (end ? 1.2 : 0.75));
        if (finale == null && lead) {
            Vec3 floor = ground(at);
            double inner = girth(target) * 0.5 + 0.2;
            if (end && crater == null && style != Style.CHIP_AWAY) {
                // Le dernier coup creuse le sol
                crater = new Crater(level, random, floor, inner, inner + (style == Style.RAGE ? 1.6 : 1.2) * Math.min(1.4, power), style == Style.RAGE ? 0.9 : 0.7, now, 0.4F);
                dust(floor, 0.9 * power, 10);
            }
            add(new Mark(level, Ink.CRACK, null, floor, inner + (end ? 0.7 : 0.35) * power, 4, 70));
            if (end && style == Style.ENDEAVOR) {
                // Il a tant sué qu'une flaque reste au sol
                add(new Mark(level, Ink.PUDDLE, null, body(attacker, 0), girth(attacker) * 0.6 + 0.4, 4, 60));
            }
        }
        if (style == Style.CHIP_AWAY) {
            // La défense de la cible part en morceaux
            for (int i = 0; i < (end ? 14 : 5); i++) {
                Vec3 way = anywhere(-0.2);
                add(Bit.flat(Ink.PANE, body(target, 0.5).add(way.scale(girth(target) * 0.8)), random.nextInt(14, 26), random).speed(way.scale(between(0.08, 0.2) * power))
                        .fall(0.03, 0.96).floor(ground(at).y + 0.05).color(0xC8E4FF, 1).size(between(0.2, 0.4) * power, 0.12 * power));
            }
        } else if (style == Style.SUPERPOWER) {
            Shake.at(at, 1.4);
            dust(ground(at), 1.2 * power, 14);
        } else if (style == Style.OUTRAGE) {
            Shake.at(at, end ? 1.6 : 0.6);
        } else if (style == Style.RAGING_FURY) {
            fires(Ink.FLAME, ground(at), target.getBbWidth() * 0.6 + 0.4 * power, end ? 10 : 4);
        }
    }

    @Override
    protected void land(Vec3 at) {
        if (!hit) {
            dust(ground(at), bulk * 0.6, 8);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (finale != null) {
            finale.draw(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (style.aura != 0) {
            aura(brush, style.aura, pulse(time, 0.15, 0.25, last() + 0.35, 0.25), time);
        }
        if (style == Style.RAGE || style == Style.THRASH || style == Style.RAGING_FURY) {
            // La veine qui gonfle au coin de la tête
            double shown = pulse(time, 0.2, 0.12, last() + 0.3, 0.15);
            Vec3 head = brush.closer(brush.slide(shown(attacker, 1.02, brush), 0.4 * bulk, 0.35 * breath), 0.5 * bulk);
            brush.bright().color(0xFFFFFF, 1).sprite(Ink.ANGER, 0, head, (0.6 + 0.12 * Math.sin(time * 22)) * breath * shown, 0.15F);
        }
        if (style == Style.SUPERPOWER) {
            power(brush, time);
        }
        if (!hit) {
            return;
        }
        if (style == Style.CHIP_AWAY) {
            double shown = pulse(time, strike() - 0.1, 0.1, last() + 0.04, 0.05);
            double left = 1 - 0.25 * Mth.clamp((time - strike()) / style.gap, 0, 3);
            brush.bright().color(0xA8D0FF, 0.75 * shown * left).bubble(Ink.HEX, body(target, 0.5), girth(target) * 1.05, target.getBbHeight() * 0.6 + 0.15, 1, 3, 0);
        } else if (style == Style.FLAIL) {
            stars(brush, time);
            return;
        }
        double size = (1.1 + 0.25 * style.force) * power + target.getBbWidth() * 0.4;
        Vec3 at = brush.closer(body(target, 0.55), girth(target) * 0.9);
        for (int i = 0; i < style.hits && style != Style.SUPERPOWER; i++) {
            double since = time - strike() - i * style.gap + 0.05;
            double to = ease(since / 0.1);
            double from = ease((since - 0.1) / 0.16);
            double roll = i % 2 == 0 ? 0.5 + 0.2 * i : Math.PI - 0.7 + 0.2 * i;
            brush.bright().color(style.look.glow, 0.8).cut(Ink.HALO, at, size * 1.1, roll, from, to, 0.6 * power, time * 2);
            brush.color(0xFFFFFF, 1).cut(Ink.BEAM, at, size, roll, from, to, 0.24 * power, -time * 5);
        }
    }

    /** Gigotage : à chaque coup, une grosse étoile. */
    private void stars(Brush brush, float time) {
        for (int i = 0; i < style.hits; i++) {
            double size = pulse(time, strike() + i * style.gap - 0.02, 0.07, strike() + i * style.gap + 0.3, 0.12) * power;
            if (size > 0) {
                Vec3 at = brush.closer(body(target, 0.35 + 0.17 * (i * 2 % 4)), girth(target));
                Vec3 spot = brush.slide(at, (i % 2 == 0 ? -0.3 : 0.3) * girth(target), 0);
                brush.bright().color(0xFFE05A, 0.7).sprite(Ink.GLOW, 0, spot, 1.9 * size, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, spot, 1.7 * size, i);
                brush.sprite(Ink.STAR, 0, brush.closer(spot, 0.05), 0.95 * size, (i % 2 == 0 ? 0.3F : -0.3F) + (time - strike()) * 0.8F);
            }
        }
    }

    /** Surpuissance : la force s'amasse, puis traverse la cible. */
    private void power(Brush brush, float time) {
        double grown = pulse(time, 0.25, charge - 0.3, strike(), 0.1);
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker);
        for (int i = 0; i < 3 && grown > 0; i++) {
            double fall = 1 - (time * 1.6 + i / 3.0) % 1;
            brush.bright().color(0xFFB060, 0.85 * grown * (1 - fall)).band(Ink.BEAM, feet.add(0, 0.05, 0), far * (0.6 + 1.3 * fall), far * (0.6 + 1.3 * fall), 0.16 * breath, 6, time);
        }
        brush.bright().color(style.aura, 0.45 * grown).sprite(Ink.GLOW, 0, shown(attacker, 0.5, brush), far * 2.6, 0);
        Vec3 start = aim();
        for (int i = 0; i < 4 && hit; i++) {
            double done = (time - strike() - i * 0.06) / 0.38;
            if (done > 0 && done < 1) {
                Vec3 at = start.add(forward.scale((0.3 + 1.6 * i * 0.4 + done) * power));
                Vec3 half = forward.scale(0.1 * power);
                double radius = (0.5 + 0.35 * i + 0.9 * ease(done)) * power;
                brush.color(i % 2 == 0 ? 0xFFFFFF : 0xFFC080, 1 - done).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.1}, 16, 0.5, 0, 5, time);
            }
        }
    }
}
