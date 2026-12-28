package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Stockage, Avale, Relâche et Éructation : ce qu'il garde dans son ventre, puis ce qui en ressort. */
final class BellyAttack extends Attack {
    private static final int GOLD = 0xFFC860;
    private static final int GREEN = 0x90F0A0;
    private static final int GAS = 0xB8C860;

    enum Style {
        /** Stockage : une boule de lumière se forme devant lui et entre dans son ventre, qui gonfle. */
        STOCKPILE,
        /** Avale : la boule remonte de son ventre, il l'avale d'un coup et reprend des forces. */
        SWALLOW,
        /** Relâche : la boule remonte, grossit dans sa bouche, puis il la crache sur la cible. */
        SPIT_UP,
        /** Éructation : il se gonfle, puis un rot énorme et verdâtre souffle la cible. */
        BELCH
    }

    private final Style style;
    private boolean done;
    private boolean reached;
    /** Le sol qui cède sous le poids ou sous le crachat, l'herbe empoisonnée par le rot. */
    private Crater crater;
    private Spread spread;

    BellyAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        // Le sol garde un moment la trace de ce qui est arrivé
        return close() + (style == Style.SWALLOW ? 0 : 0.6F);
    }

    /** La fin de ce qui se passe autour de lui. */
    private float close() {
        return arrive() + switch (style) {
            case STOCKPILE -> 0.6F;
            case SWALLOW -> 1F;
            case SPIT_UP -> 0.5F;
            case BELCH -> 0.7F;
        };
    }

    /** Devant son ventre. */
    private Vec3 belly() {
        return body(attacker, 0.4).add(forward.scale(girth(attacker) * 0.8));
    }

    /** Devant sa bouche. */
    private Vec3 lips() {
        return mouth().add(forward.scale(0.15 * breath));
    }

    /** Où est la boule, et sa taille. */
    private Vec3 orb(float time) {
        return switch (style) {
            case STOCKPILE -> {
                // Elle se forme devant lui, puis rentre dans son ventre
                Vec3 out = belly().add(forward.scale(0.6 * breath)).add(0, 0.2 * breath, 0);
                yield out.lerp(belly().subtract(forward.scale(girth(attacker) * 0.5)), ease((time - charge + 0.1) / 0.3));
            }
            case SWALLOW, SPIT_UP -> {
                Vec3 up = belly().lerp(lips(), ease((time - 0.25) / (charge - 0.35)));
                yield style == Style.SWALLOW ? up.lerp(mouth().subtract(forward.scale(girth(attacker) * 0.3)), ease((time - charge) / 0.2)) : up.lerp(spot(), ease((time - charge) / travel));
            }
            case BELCH -> lips();
        };
    }

    private double orbSize(float time) {
        return switch (style) {
            case STOCKPILE -> 0.3 * breath * ease((time - 0.2) / (charge - 0.3)) * (1 - 0.6 * ease((time - charge) / 0.3));
            case SWALLOW -> 0.28 * breath * (1 - ease((time - charge - 0.1) / 0.15));
            case SPIT_UP -> (0.28 * breath + 0.2 * power * ease((time - 0.5) / (charge - 0.5)));
            case BELCH -> 0;
        };
    }

    /** Le sol cède sous lui : un creux et des fissures. */
    private void sink(net.minecraft.world.entity.Entity who, double strength, float time) {
        Vec3 feet = body(who, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double inner = girth(who) * 0.5;
        crater = new Crater(level, random, floor, inner, inner + (0.7 + strength) * Math.min(1.3, power), strength, time, 0.5F);
        add(new Mark(level, Ink.CRACK, null, floor, inner + 0.8 * power * strength + 0.3, 4, (int) (20 * (end() - 0.1F - time))));
    }

    /** Là où va la boule crachée. */
    private Vec3 spot() {
        return hit ? body(target, 0.5) : aim().add(0, 0.4, 0);
    }

    @Override
    protected void tick(float time) {
        switch (style) {
            case STOCKPILE -> {
                if (time > 0.2F && time < charge - 0.05F) {
                    // La lumière se rassemble en boule
                    Vec3 at = orb(time);
                    Vec3 away = anywhere(-1).scale(between(0.5, 0.9) * breath);
                    add(Bit.sprite(Ink.SPARK, at.add(away), 8, random).speed(away.scale(-1 / 8.5)).color(random.nextBoolean() ? GOLD : 0xFFFFFF, 1).size(0.24 * breath, 0.06));
                }
                double full = pulse(time, charge + 0.15, 0.15, close(), 0.3);
                if (lead && full > 0) {
                    Nudge.swell(attacker, 0.14 * full, 0.05 * full);
                }
                if (!done && time >= charge + 0.2F) {
                    done = true;
                    burst(belly(), GOLD, 1.1 * breath);
                    if (lead) {
                        // Il s'alourdit : le sol cède sous lui
                        sink(attacker, 0.45, time);
                    }
                }
            }
            case SWALLOW -> {
                double gulp = pulse(time, charge + 0.05, 0.08, charge + 0.25, 0.15);
                if (lead && gulp > 0) {
                    // Il avale : la tête en arrière, le cou qui gonfle
                    Nudge.tilt(attacker, side.reverse(), -12 * gulp);
                    Nudge.swell(attacker, 0.06 * gulp, 0.04 * gulp);
                }
                if (!done && time >= charge + 0.2F) {
                    done = true;
                    burst(body(attacker, 0.5), GREEN, 1.3 * breath);
                }
                if (time > charge + 0.2F && time < close() - 0.2F && random.nextInt(2) == 0) {
                    double angle = between(0, Math.PI * 2);
                    Vec3 at = body(attacker, 0).add(Math.cos(angle) * girth(attacker) * 0.9, between(0, 0.5) * attacker.getBbHeight(), Math.sin(angle) * girth(attacker) * 0.9);
                    add(Bit.sprite(Ink.SPARK, at, 16, random).speed(new Vec3(0, 0.06, 0)).color(GREEN, 1).size(0.3 * breath, 0.08));
                }
            }
            case SPIT_UP -> {
                if (time > charge - 0.4F && time < charge) {
                    // Les joues gonflent
                    double fill = ease((time - charge + 0.4) / 0.35);
                    Nudge.swell(attacker, 0.06 * fill, 0.03 * fill);
                }
                if (lead && time >= charge && time < arrive()) {
                    add(Bit.sprite(Ink.SPARK, orb(time).add(anywhere(-1).scale(0.15 * power)), 10, random).color(random.nextBoolean() ? GOLD : 0xFFFFFF, 1).size(0.26 * power, 0.06));
                }
                if (!reached && time >= arrive()) {
                    reached = true;
                    if (hit) {
                        impact(Look.FIGHT, body(target, 0.5), 1.5);
                        burst(body(target, 0.5), GOLD, 1.5 * power);
                        if (lead) {
                            sink(target, 0.75, time);
                        }
                    } else {
                        burst(spot(), GOLD, 1 * power);
                    }
                }
            }
            case BELCH -> {
                double fill = pulse(time, 0.15, charge - 0.2, charge, 0.1);
                if (lead && fill > 0) {
                    Nudge.swell(attacker, 0.2 * fill, 0.1 * fill);
                }
                if (lead && time >= charge && time < charge + 0.4F) {
                    // Le rot : un nuage verdâtre qui file vers la cible
                    if (time < charge + 0.1F) {
                        Shake.at(mouth(), 1);
                        Nudge.tilt(attacker, side.reverse(), -15);
                    }
                    Vec3 way = spot().subtract(lips()).normalize();
                    for (int i = 0; i < 3; i++) {
                        add(Bit.sprite(Ink.PUFF, lips(), random.nextInt(14, 22), random).speed(way.scale(between(0.25, 0.45)).add(anywhere(-1).scale(0.07))).color(i == 0 ? 0xE0E8A0 : GAS, 0.8).size(0.25 * power, 1.1 * power));
                    }
                }
                if (!reached && time >= arrive()) {
                    reached = true;
                    knock(0.35);
                    if (hit && lead) {
                        // Le rot empoisonne l'herbe sous la cible
                        Vec3 feet = body(target, 0);
                        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
                        spread = new Spread(level, random, floor, girth(target) * 0.5 + 1.2 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, time, end() - 0.2F, 0.06).thin(random, 0.65);
                    }
                    if (hit) {
                        burst(body(target, 0.5), GAS, 1.4 * power);
                        for (int i = 0; i < 6; i++) {
                            add(Bit.sprite(Ink.PUFF, body(target, 0.5).add(anywhere(-1).scale(girth(target) * 0.6)), random.nextInt(18, 26), random).speed(anywhere(-0.3).scale(0.05)).color(GAS, 0.7).size(0.5 * power, 1.3 * power));
                        }
                    }
                }
                if (time >= arrive() && time < close() - 0.2F) {
                    shiver(0.05);
                }
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        switch (style) {
            case STOCKPILE -> {
                if (time > 0.2F && time < charge + 0.25F) {
                    ball(brush, orb(time), orbSize(time), GOLD, time);
                }
                // Des anneaux dorés serrent son ventre
                for (int k = 0; k < 2; k++) {
                    double ring = (time - charge - 0.2 - k * 0.12) / 0.4;
                    if (ring > 0 && ring < 1) {
                        double radius = girth(attacker) * (0.9 + 0.5 * (1 - ease(ring)));
                        brush.bright().color(GOLD, 0.85 * Math.sin(Math.PI * ring)).band(Ink.BEAM, body(attacker, 0.3 + 0.15 * k), radius, radius, 0.12 * breath, 6, time);
                    }
                }
                aura(brush, GOLD, 0.6 * pulse(time, charge + 0.1, 0.2, close(), 0.25), time);
            }
            case SWALLOW -> {
                double glow = pulse(time, 0.1, 0.2, charge, 0.1);
                if (glow > 0) {
                    brush.bright().color(GOLD, 0.45 * glow).sprite(Ink.GLOW, 0, brush.closer(belly(), 0.2 * breath), 1.4 * breath, 0);
                }
                if (time > 0.25F && time < charge + 0.25F) {
                    ball(brush, orb(time), orbSize(time), GOLD, time);
                }
                aura(brush, GREEN, 0.8 * pulse(time, charge + 0.15, 0.2, close(), 0.3), time);
            }
            case SPIT_UP -> {
                double glow = pulse(time, 0.1, 0.2, 0.4, 0.15);
                if (glow > 0) {
                    brush.bright().color(GOLD, 0.45 * glow).sprite(Ink.GLOW, 0, brush.closer(belly(), 0.2 * breath), 1.4 * breath, 0);
                }
                if (time > 0.25F && time < arrive()) {
                    Vec3 at = orb(time);
                    ball(brush, at, orbSize(time), GOLD, time);
                    if (time > charge) {
                        // Une traînée derrière la boule
                        Vec3 back = orb(Math.max(charge, time - 0.12F));
                        brush.bright().color(GOLD, 0.6).streak(Ink.HALO, at, back, orbSize(time) * 2.2);
                    }
                }
            }
            case BELCH -> {
                // L'onde du rot, au ras de sa bouche
                for (int k = 0; lead && k < 3; k++) {
                    double ring = (time - charge - k * 0.08) / (travel + 0.25);
                    if (ring > 0 && ring < 1) {
                        Vec3 from = lips();
                        Vec3 at = from.lerp(spot(), ring);
                        Vec3 half = spot().subtract(from).normalize().scale(0.08 * power);
                        double radius = (0.3 + 1.2 * ring) * power;
                        brush.bright().color(k == 1 ? 0xE8F0B0 : GAS, 0.8 * Math.min(1, (1 - ring) * 3)).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.2}, 16, 0.5, 0, 4, time);
                    }
                }
            }
        }
    }

    /** Une boule de lumière, chaude au centre. */
    private static void ball(Brush brush, Vec3 at, double size, int rgb, float time) {
        if (size <= 0.01) {
            return;
        }
        brush.bright().color(rgb, 0.8).sprite(Ink.GLOW, 0, at, size * 3.2, 0);
        brush.color(rgb, 1).bubble(Ink.BEAM, at, size, size, 1, 4, time * 2);
        brush.color(0xFFFFFF, 1).bubble(Ink.BEAM_CORE, at, size * 0.55, size * 0.55, 1, 2, time * 2);
        brush.color(0xFFFFFF, 0.9).sprite(Ink.FLASH, 0, at, size * 1.6, time * 4);
    }
}
