package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Plaquage, Rebond, Tacle Feu et Tacle Lourd : l'attaquant saute très haut et retombe de tout son poids sur la cible. */
final class SlamAttack extends RushAttack {
    private static final float STAY = 0.22F;

    enum Style {
        BODY_SLAM,
        /** Rebond : il redescend du ciel, où il a sauté au tour d'avant. */
        BOUNCE,
        /** Tacle Feu : il retombe en flammes, et le sol brûle. */
        HEAT_CRASH,
        /** Tacle Lourd : il retombe comme une enclume, le sol se fend. */
        HEAVY_SLAM
    }

    private final double height;
    private final Style style;
    private final boolean bounce;

    SlamAttack(Setup setup, Style style) {
        super(setup, STAY);
        this.style = style;
        this.bounce = style == Style.BOUNCE;
        this.height = bounce ? 2.2 * breath + 1.6 + target.getBbHeight() * 0.5 : (style == Style.HEAT_CRASH ? 1.4 : style == Style.HEAVY_SLAM ? 1.3 : 1) * (breath + target.getBbHeight() * 0.4);
        if (hit) {
            lift(target.getBbHeight() * 0.6);
        }
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        return from.lerp(to, done).add(0, 4 * height * done * (1 - done), 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time > charge) {
            // Il se cabre en montant, retombe le ventre en avant, puis se relève
            double done = (time - charge) / travel;
            double up = pulse(time, charge, travel * 0.3, charge + travel * 0.6, travel * 0.3);
            double flat = ease(done * 2 - 1) * (1 - ease((time - strike() - STAY * 0.6) / 0.3));
            Nudge.tilt(attacker, side.reverse(), 35 * flat - 30 * up);
        }
        if (style == Style.HEAT_CRASH && time > 0.2F && time < strike()) {
            // Le feu monte autour de lui, puis le suit dans sa chute
            Vec3 middle = time < charge ? body(attacker, 0.4) : placed(time, 0.5);
            for (int i = 0; i < 3; i++) {
                Vec3 spot = middle.add(anywhere(-1).scale(bulk * 0.55));
                add(puff(Look.FIRE, spot, random.nextInt(8, 14)).speed(new Vec3(0, 0.08, 0)).size(0.55 * breath, 0.15 * breath));
            }
        }
    }

    @Override
    protected void land(Vec3 at) {
        Vec3 ground = ground(at);
        if (style == Style.HEAT_CRASH) {
            if (hit) {
                impact(Look.FIRE, body(target, 0.8), 2.2);
            } else {
                Shake.at(at, 0.9);
                add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, 0.6 + 0.8 * power, 10, 90));
            }
            Shake.at(ground, 1.1);
            fires(Ink.FLAME, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + 0.8 * power, 14);
            dust(ground, 1.3 * power + bulk * 0.3, 12);
            return;
        }
        if (style == Style.HEAVY_SLAM) {
            if (hit) {
                impact(Look.STEEL, body(target, 0.8), 2.3);
            }
            Shake.at(ground, 1.5);
            add(new Mark(level, Ink.CRACK, null, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + power, 4, 90));
            dust(ground, power + bulk * 0.3, 16);
            dust(ground, 1.8 * power + bulk * 0.3, 12);
            return;
        }
        if (hit) {
            impact(Look.NORMAL, body(target, 0.8), 1.8);
        } else {
            Shake.at(at, 0.7);
        }
        dust(ground, 0.8 * power + bulk * 0.3, 16);
        dust(ground, 1.5 * power + bulk * 0.3, 12);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double falling = pulse(time, charge + travel * 0.45, travel * 0.2, strike() + 0.06, 0.08);
        boolean hot = style == Style.HEAT_CRASH;
        boolean heavy = style == Style.HEAVY_SLAM;
        if (hot) {
            aura(brush, 0xFF7A30, pulse(time, 0.25, 0.3, strike() + 0.05, 0.1), time);
        }
        if (heavy) {
            // Il devient lourd comme du fer
            aura(brush, 0xB8C8E0, pulse(time, 0.25, 0.3, strike() + 0.05, 0.1), time);
        }
        if (falling > 0) {
            // L'air siffle au-dessus de lui
            Vec3 back = shown(attacker, 0.7, brush);
            for (int i = 0; i < 5; i++) {
                double angle = Math.PI * 2 * i / 5 + 0.4;
                Vec3 head = back.add(Math.cos(angle) * bulk * 0.5, 0, Math.sin(angle) * bulk * 0.5);
                brush.bright().color(hot ? 0xFFC060 : heavy ? 0xC8D8F0 : 0xFFFFFF, 0.9 * falling).streak(Ink.BEAM, head, head.add(0, (1.4 + 0.4 * (i % 2)) * breath * falling, 0), 0.16 * breath);
            }
            brush.color(0xFFFFFF, 0.7 * falling).band(hot ? Ink.FIRE_STREAM : Ink.WIND, back.add(0, -0.3 * attacker.getBbHeight(), 0), bulk * 0.75, bulk * 0.25, 1.5 * breath, 3, time * 3);
        }
        if (bounce) {
            // Il prend appui comme sur un ressort
            Vec3 feet = body(attacker, 0).add(0, 0.05, 0);
            for (int i = 0; i < 3; i++) {
                double done = (time - charge - i * 0.07) / 0.35;
                if (done > 0 && done < 1) {
                    double radius = (0.3 + 1.2 * ease(done)) * bulk;
                    brush.bright().color(0xBCE8FF, 1 - done).band(Ink.WIND, feet.add(0, 0.25 * i * breath * done, 0), radius, radius * 1.1, 0.25 * breath, 4, time * 3);
                }
            }
        }
        // L'onde de choc court au ras du sol
        Vec3 ground = ground(hit ? aim() : shown(attacker, 0, brush)).add(0, 0.06, 0);
        for (int i = 0; i < 2; i++) {
            double done = (time - strike() - i * 0.1) / 0.4;
            if (done > 0 && done < 1) {
                double radius = bulk * 0.4 + (0.4 + 2 * ease(done)) * power;
                brush.bright().color(hot ? 0xFFA040 : heavy ? 0xD8E4F4 : 0xFFF4DC, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
            }
        }
    }
}
