package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Plaquage, Rebond, Tacle Feu, Tacle Lourd, Vol et Draco-Ascension : l'attaquant saute très haut et retombe de tout son poids sur la cible.
 * Plaquage et Tacle Lourd : il se ramasse avant de sauter, et le choc soulève un cratère de vrais blocs autour de la cible. */
final class SlamAttack extends RushAttack {
    private static final float STAY = 0.22F;
    private static final int GREEN = 0x40E890;

    enum Style {
        BODY_SLAM,
        /** Rebond : il redescend du ciel, où il a sauté au tour d'avant. */
        BOUNCE,
        /** Tacle Feu : il retombe en flammes, et le sol brûle. */
        HEAT_CRASH,
        /** Tacle Lourd : il retombe comme une enclume, le sol se fend. */
        HEAVY_SLAM,
        /** Vol : il fond sur la cible du haut du ciel, dans un nuage de plumes. */
        FLY,
        /** Draco-Ascension : il monte très haut, puis tombe comme une comète verte. */
        DRAGON_ASCENT
    }

    private final double height;
    private final Style style;
    private final boolean bounce;
    /** Draco-Ascension, grand spectacle : le temps que le choc se calme, et les fissures d'émeraude. */
    private static final float AFTER = 0.8F;
    private List<Vec3[]> cracks = List.of();
    private Vec3 hitGround;
    /** Plaquage et Tacle Lourd : le cratère, une fois retombé. */
    private Crater crater;

    SlamAttack(Setup setup, Style style) {
        super(setup, STAY);
        this.style = style;
        this.bounce = style == Style.BOUNCE;
        this.height = style == Style.FLY || style == Style.DRAGON_ASCENT ? 2.6 * breath + 2 + target.getBbHeight() * 0.5 : bounce ? 2.2 * breath + 1.6 + target.getBbHeight() * 0.5 : (style == Style.HEAT_CRASH ? 1.4 : style == Style.HEAVY_SLAM ? 1.3 : 1) * (breath + target.getBbHeight() * 0.4);
        if (hit) {
            lift(target.getBbHeight() * 0.6);
        }
    }

    @Override
    protected float end() {
        return super.end() + (style == Style.DRAGON_ASCENT ? AFTER : 0) + (crushes() ? 0.6F : 0);
    }

    /** Plaquage et Tacle Lourd : le choc soulève le sol. */
    private boolean crushes() {
        return style == Style.BODY_SLAM || style == Style.HEAVY_SLAM;
    }

    /** Le cratère autour du choc. */
    private void crater(Vec3 ground, float time) {
        boolean heavy = style == Style.HEAVY_SLAM;
        double inner = (hit ? girth(target) * 0.5 : bulk * 0.3) + 0.2;
        crater = new Crater(level, random, ground, inner, inner + (heavy ? 2.4 : 2.0) * Math.min(1.5, power), heavy ? 1.2 : 1, time, 0.6F);
    }

    /** Il pique la tête la première. */
    private boolean diving() {
        return style == Style.FLY || style == Style.DRAGON_ASCENT;
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        return from.lerp(to, done).add(0, 4 * height * done * (1 - done), 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (lead && crushes() && time < end()) {
            BattleCamera.showSky(height + attacker.getBbHeight() * 0.5);
        }
        if (crushes() && time < charge) {
            // Il se ramasse sur lui-même avant de sauter
            double crouch = pulse(time, charge - 0.45, 0.3, charge, 0.06);
            Nudge.swell(attacker, 0.08 * crouch, -0.14 * crouch);
        }
        if (time > charge) {
            // Il se cabre en montant, retombe le ventre en avant, puis se relève
            double done = (time - charge) / travel;
            double up = pulse(time, charge, travel * 0.3, charge + travel * 0.6, travel * 0.3);
            double flat = ease(done * 2 - 1) * (1 - ease((time - strike() - STAY * 0.6) / 0.3));
            Nudge.tilt(attacker, side.reverse(), (diving() ? 70 : 35) * flat - 30 * up);
        }
        if (diving() && time > charge && time < strike() && random.nextInt(2) == 0) {
            Vec3 spot = placed(time, 0.5).add(anywhere(-1).scale(bulk * 0.5));
            add(style == Style.FLY ? Bit.flat(Ink.FEATHER, spot, 26, random).speed(anywhere(0).scale(0.03)).fall(0.004, 0.94).lit().size(0.3 * breath, 0.24 * breath)
                    : Bit.sprite(Ink.SPARK, spot, 16, random).speed(anywhere(0).scale(0.04)).color(random.nextBoolean() ? GREEN : 0xFFE070, 1).size(0.4 * breath, 0.1));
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
        if (lead && crushes()) {
            crater(ground, strike());
            debris(ground, 10, 0.28 * power);
            add(new Mark(level, Ink.CRACK, null, ground, (hit ? girth(target) * 0.6 : 0.3) + 0.9 * power, 4, 90));
        }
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
        if (diving()) {
            boolean dragon = style == Style.DRAGON_ASCENT;
            if (hit) {
                impact(dragon ? Look.DRAGON : Look.WIND, body(target, 0.8), dragon ? 2.4 : 1.8);
                burst(body(target, 0.6), dragon ? GREEN : 0xE8F8FF, (dragon ? 1.6 : 1) * power);
            }
            Shake.at(ground, dragon ? 1.5 : 1);
            dust(ground, 1.2 * power + bulk * 0.3, 14);
            for (int i = 0; !dragon && i < 10; i++) {
                add(Bit.flat(Ink.FEATHER, at, random.nextInt(24, 38), random).speed(anywhere(0.1).scale(between(0.08, 0.18) * power)).fall(0.006, 0.93).lit().size(0.32 * power, 0.26 * power));
            }
            if (dragon) {
                hitGround = ground;
                cracks = cracks(ground, 9, 2.6 * power);
                debris(ground, 16, 0.35 * power);
                Shake.at(ground, 2);
                add(new Mark(level, Ink.CRACK, null, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + 1.1 * power, 4, 90));
                for (int i = 0; i < 14; i++) {
                    add(Bit.sprite(Ink.SPARK, at, random.nextInt(12, 22), random).speed(anywhere(0).scale(between(0.12, 0.28) * power)).fall(0.005, 0.9).color(i % 3 == 0 ? 0xFFE070 : GREEN, 1).size(0.45 * power, 0.1));
                }
            }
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
        boolean dragon = style == Style.DRAGON_ASCENT;
        if (dragon) {
            // Grand spectacle : le ciel s'assombrit en vert, et le choc fend le sol
            float since = time - strike();
            double boom = pulse(since, -0.02, 0.03, 0.3, 0.2);
            dim(brush, 0x02140A, 0.45 * pulse(time, 0.1, 0.5, end(), 0.5) * (1 - 0.4 * boom));
            flash(brush, 0xE8FFF0, 0.28 * boom);
            if (hitGround != null) {
                shockwave(brush, hitGround, since / 0.5, 4.4 * power, 0xE8FFF0);
                shockwave(brush, hitGround, (since - 0.12) / 0.6, 5.2 * power, GREEN);
                glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, end() - strike() - 0.1F, 0.5), GREEN, 0.2 * power);
            }
            // Une aura d'émeraude, qui le suit comme une queue de comète
            aura(brush, GREEN, pulse(time, 0.25, 0.3, strike() + 0.05, 0.1), time);
        }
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
                brush.bright().color(hot ? 0xFFC060 : dragon ? GREEN : heavy ? 0xC8D8F0 : 0xFFFFFF, 0.9 * falling).streak(Ink.BEAM, head, head.add(0, (1.4 + 0.4 * (i % 2)) * breath * falling, 0), 0.16 * breath);
            }
            brush.color(dragon ? GREEN : 0xFFFFFF, 0.7 * falling).band(hot ? Ink.FIRE_STREAM : Ink.WIND, back.add(0, -0.3 * attacker.getBbHeight(), 0), bulk * 0.75, bulk * 0.25, 1.5 * breath, 3, time * 3);
        }
        if (bounce || diving()) {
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
        if (crater != null) {
            crater.draw(brush, time);
        }
        // L'onde de choc court au ras du sol
        Vec3 ground = ground(hit ? aim() : shown(attacker, 0, brush)).add(0, 0.06, 0);
        for (int i = 0; i < 2; i++) {
            double done = (time - strike() - i * 0.1) / 0.4;
            if (done > 0 && done < 1) {
                double radius = bulk * 0.4 + (0.4 + 2 * ease(done)) * power;
                brush.bright().color(hot ? 0xFFA040 : dragon ? GREEN : heavy ? 0xD8E4F4 : 0xFFF4DC, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
            }
        }
    }
}
