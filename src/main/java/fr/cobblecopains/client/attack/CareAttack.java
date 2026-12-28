package fr.cobblecopains.client.attack;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Les attaques qui soignent ou qui aident : Vibra Soin, Fontaine de Vie, Coup d'Main, Atterrissage, Soin, Relais, Recyclage, Régénération, Anneau Hydro, Aurore et Rayon Lune. */
final class CareAttack extends Attack {
    private static final int PINK = 0xFF9CD0;
    private static final int GREEN = 0x90F0A0;
    private static final int GOLD = 0xFFD870;

    enum Style {
        /** Vibra Soin : des ondes roses et vertes partent de lui, la cible se soigne. */
        HEAL_PULSE(1.1F),
        /** Fontaine de Vie : des gouttes claires tombent sur lui, l'eau fait des ronds, il se soigne. */
        LIFE_DEW(1.2F),
        /** Coup d'Main : il lève la main et encourage son allié, des étincelles dorées. */
        HELPING_HAND(1F),
        /** Atterrissage : il s'élève un peu, se pose doucement, des plumes tombent, il se soigne. */
        ROOST(1F),
        /** Soin : la lumière se rassemble sur lui, il se soigne. */
        RECOVER(1.1F),
        /** Relais : il lève un bâton de relais, le lance en l'air, puis rentre pour laisser sa place. */
        BATON_PASS(0.9F),
        /** Recyclage : des flèches vertes tournent au-dessus de lui, et l'objet qu'il avait utilisé revient. */
        RECYCLE(0.8F),
        /** Régénération : une eau claire le rince de bas en haut, ce qui le gênait s'envole. */
        REFRESH(0.9F),
        /** Anneau Hydro : un anneau d'eau tourne autour de lui et le soigne. */
        AQUA_RING(1.1F),
        /** Aurore : le soleil du matin se lève au-dessus de lui, ses rayons le soignent. */
        MORNING_SUN(1.2F),
        /** Rayon Lune : un croissant de lune brille au-dessus de lui, sa lumière le soigne. */
        MOONLIGHT(1.2F),
        /** Aromathérapie : un parfum de fleurs, rose et vert, monte autour de lui et le soigne. */
        AROMATHERAPY(1.2F),
        /** Racines : des racines sortent de ses pieds et s'enfoncent dans le sol, il y puise des forces. */
        INGRAIN(1.3F),
        /** Vœu : une étoile monte de ses mains jusqu'au ciel et y brille, elle reviendra le soigner. */
        WISH(1.1F),
        /** Vœu Soin : il brille en rose, s'élève un peu et se dissout en étincelles pour soigner celui qui le remplacera. */
        HEALING_WISH(1.2F);

        /** Combien de temps l'effet reste après son arrivée. */
        private final float hold;

        Style(float hold) {
            this.hold = hold;
        }
    }

    private final Style style;
    private boolean reached;
    private boolean popped;
    /** Le sol réagit au soin : fleurs, racines, eau, plumes. */
    private final Garden garden = new Garden();
    private Spread spread;
    private boolean bloomed;

    CareAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + style.hold;
    }

    /** Celui qui est soigné : la cible pour Vibra Soin, lui-même sinon. */
    private boolean other() {
        return style == Style.HEAL_PULSE;
    }

    /** Devant sa poitrine, là où naissent les ondes. */
    private Vec3 hands() {
        return body(attacker, 0.55).add(forward.scale(girth(attacker) + 0.2 * breath));
    }

    private Vec3 spot() {
        return hit ? body(target, 0.5) : aim().add(0, 0.3, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        if (lead && !bloomed && time > arrive() - 0.1F) {
            bloomed = true;
            bloom(time);
        }
        switch (style) {
            case HEAL_PULSE -> {
                if (lead && time > 0.25F && time < charge) {
                    Vec3 away = anywhere(-0.6).scale(between(0.5, 1) * breath);
                    add(Bit.sprite(Ink.SPARK, hands().add(away), 9, random).speed(away.scale(-1 / 9.5)).color(random.nextBoolean() ? PINK : GREEN, 1).size(0.25 * breath, 0.08));
                }
            }
            case LIFE_DEW -> {
                // Des gouttes claires tombent tout autour de lui
                if (time > 0.2F && time < arrive() + 0.5F) {
                    for (int i = 0; i < 2; i++) {
                        double angle = between(0, Math.PI * 2);
                        double out = far * between(0.2, 1.3);
                        Vec3 drop = feet.add(Math.cos(angle) * out, attacker.getBbHeight() + between(0.6, 1.4) * breath, Math.sin(angle) * out);
                        add(Bit.sprite(Ink.GLOW, drop, 24, random).speed(new Vec3(0, -0.08, 0)).fall(0.01, 1).floor(feet.y + 0.05).color(0x9CE0FF, 1).size(0.14 * breath, 0.1 * breath));
                    }
                }
            }
            case ROOST -> {
                // Il s'élève, puis se pose
                Nudge.move(attacker, new Vec3(0, 0.7 * breath * pulse(time, 0.15, 0.3, arrive(), 0.25), 0));
                if (time > 0.2F && time < arrive() + 0.6F && random.nextInt(2) == 0) {
                    // Des plumes tombent autour de lui
                    Vec3 at = feet.add(anywhere(-1).multiply(1, 0, 1).scale(far * 1.3)).add(0, attacker.getBbHeight() * between(0.6, 1.1), 0);
                    add(Bit.flat(Ink.FEATHER, at, 40, random).speed(new Vec3(0, -0.015, 0)).fall(0.001, 0.96).floor(feet.y + 0.03).color(0xFFFFFF, 1).lit().size(0.45 * breath, 0.35 * breath));
                }
            }
            case RECOVER -> {
                // La lumière se rassemble sur lui
                if (time > 0.2F && time < arrive()) {
                    Vec3 away = anywhere(-0.3).scale(far * 1.6);
                    add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 10, random).speed(away.scale(-1 / 10.5)).color(random.nextBoolean() ? GREEN : 0xFFFFFF, 1).size(0.28 * breath, 0.08));
                }
            }
            case BATON_PASS -> {
                if (time > 0.3F && time < arrive() + 0.5F && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, baton(time).add(anywhere(-1).scale(0.25 * breath)), 12, random).speed(new Vec3(0, 0.02, 0)).color(random.nextBoolean() ? PINK : GOLD, 1).size(0.22 * breath, 0.06));
                }
            }
            case REFRESH -> {
                // Ce qui le gênait s'en va en fumée
                if (time > 0.25F && time < arrive() + 0.1F) {
                    Vec3 way = anywhere(0.1);
                    add(smoke(Look.DARK, body(attacker, 0.5).add(way.scale(far * 0.8)), 12).speed(way.scale(0.08)).size(0.3 * breath, 0.1));
                }
            }
            case AROMATHERAPY -> {
                // Des pétales tournent autour de lui en montant
                if (time > 0.25F && time < end() - 0.3F) {
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = feet.add(Math.cos(angle) * far * 1.3, between(0.05, 0.9) * attacker.getBbHeight(), Math.sin(angle) * far * 1.3);
                    add(Bit.flat(Ink.PETAL, spot, 22, random).speed(new Vec3(0, 0.035, 0)).whirl(feet, 0.25).lit().size(0.2 * breath, 0.15 * breath));
                }
            }
            case INGRAIN -> {
                // La terre se soulève là où sortent les racines, des feuilles montent
                if (time > 0.3F && time < arrive() && random.nextInt(2) == 0) {
                    dust(feet.add(anywhere(-1).multiply(1, 0, 1).normalize().scale(far * between(0.5, 1.6))), 0.25 * breath, 2);
                }
                if (time > arrive() && time < end() - 0.3F && random.nextInt(3) == 0) {
                    add(shard(Look.GRASS, feet.add(anywhere(-1).multiply(1, 0, 1).scale(far * 1.2)).add(0, 0.1, 0), 22).speed(new Vec3(0, 0.04, 0)).size(0.2 * breath, 0.14 * breath));
                }
            }
            case WISH -> {
                // L'étoile laisse des étincelles derrière elle
                if (time > charge * 0.5F && time < end() - 0.3F) {
                    add(Bit.sprite(Ink.SPARK, wishStar(time).add(anywhere(-1).scale(0.15 * breath)), 16, random).speed(new Vec3(0, -0.03, 0)).color(random.nextBoolean() ? 0xFFFFFF : 0xFFE890, 1).size(0.25 * breath, 0.06));
                }
            }
            case HEALING_WISH -> {
                double fade = pulse(time, 0.3, charge, end(), 0.3);
                Nudge.move(attacker, new Vec3(0, 0.35 * breath * fade, 0));
                if (time > 0.3F && time < end() - 0.3F) {
                    for (int i = 0; i < 2; i++) {
                        Vec3 spot = body(attacker, between(0, 1)).add(anywhere(-1).scale(far * 0.8));
                        add(Bit.sprite(Ink.SPARK, spot, 20, random).speed(new Vec3(0, 0.05, 0)).color(i == 0 ? 0xFFFFFF : 0xFFA8D8, 1).size(0.3 * breath, 0.06));
                    }
                }
            }
            case AQUA_RING -> {
                if (time > 0.25F && time < end() - 0.3F && random.nextInt(2) == 0) {
                    double angle = between(0, Math.PI * 2);
                    add(Bit.sprite(Ink.BUBBLE, body(attacker, 0.45).add(Math.cos(angle) * far * 1.35, 0, Math.sin(angle) * far * 1.35), 16, random).speed(new Vec3(0, 0.03, 0)).size(0.16 * breath, 0.08));
                }
            }
            case MORNING_SUN, MOONLIGHT -> {
                // Des poussières de lumière descendent sur lui
                if (time > charge * 0.6F && time < end() - 0.3F) {
                    add(Bit.sprite(Ink.SPARK, star(time).add(anywhere(-1).multiply(1, 0.3, 1).scale(far)), 18, random).speed(new Vec3(0, -0.06, 0)).color(random.nextBoolean() ? tint() : 0xFFFFFF, 1).size(0.24 * breath, 0.08));
                }
            }
            case RECYCLE -> {
                if (time > 0.25F && time < end() - 0.2F && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, above().add(anywhere(-1).scale(0.6 * breath)), 12, random).speed(new Vec3(0, 0.02, 0)).color(random.nextBoolean() ? GREEN : 0xFFFFFF, 1).size(0.22 * breath, 0.06));
                }
                if (!popped && time >= arrive()) {
                    popped = true;
                    burst(above(), 0xFFF0B0, 0.9 * breath);
                }
            }
            case HELPING_HAND -> {
                // Il sautille deux fois pour encourager
                double hop = Math.abs(Math.sin((time - 0.2) * Math.PI * 2.4)) * pulse(time, 0.2, 0.1, arrive() + 0.3, 0.1);
                Nudge.move(attacker, new Vec3(0, 0.35 * breath * hop, 0));
                if (time > 0.3F && time < arrive() + 0.6F && random.nextInt(2) == 0) {
                    Vec3 hand = raised(time);
                    add(Bit.sprite(Ink.STAR, hand.add(anywhere(-1).scale(0.2 * breath)), 14, random).speed(anywhere(0).scale(0.04).add(0, 0.04, 0)).fall(0.004, 0.95).color(GOLD, 1).size(0.2 * breath, 0.05));
                }
            }
        }
        if (!reached && time >= arrive()) {
            reached = true;
            if (other()) {
                if (hit) {
                    burst(spot(), GREEN, 0.9 * power);
                }
            } else {
                burst(body(attacker, 0.6), style == Style.HELPING_HAND || style == Style.BATON_PASS ? GOLD : style == Style.ROOST || style == Style.RECOVER ? GREEN : 0x9CE0FF, 1.1 * breath);
                if (style == Style.ROOST) {
                    dust(feet, far * 1.2, 10);
                }
            }
        }
        // Les forces reviennent : des lumières vertes montent
        Entity healed = healed();
        if (healed != null && time > arrive() && time < end() - 0.2F && random.nextInt(2) == 0) {
            double angle = between(0, Math.PI * 2);
            Vec3 at = body(healed, 0).add(Math.cos(angle) * girth(healed) * 0.8, between(0, 0.6) * healed.getBbHeight(), Math.sin(angle) * girth(healed) * 0.8);
            add(Bit.sprite(Ink.SPARK, at, 16, random).speed(new Vec3(0, 0.06, 0)).color(tint(), 1).size(0.28 * power, 0.08));
        }
    }

    /** Qui reprend des forces, ou personne. */
    private Entity healed() {
        return switch (style) {
            case HEAL_PULSE -> hit ? target : null;
            case LIFE_DEW, ROOST, RECOVER, REFRESH, AQUA_RING, MORNING_SUN, MOONLIGHT, AROMATHERAPY, INGRAIN -> attacker;
            case HELPING_HAND, BATON_PASS, RECYCLE, WISH, HEALING_WISH -> null;
        };
    }

    /** La couleur de ce qui le soigne. */
    private int tint() {
        return switch (style) {
            case LIFE_DEW, REFRESH, AQUA_RING -> 0x9CE0FF;
            case MORNING_SUN -> 0xFFE070;
            case MOONLIGHT -> 0xE4DCFF;
            case AROMATHERAPY, HEALING_WISH -> 0xFFA8D8;
            case WISH -> 0xFFE890;
            default -> GREEN;
        };
    }

    /** Aurore et Rayon Lune : là où brille l'astre, qui monte au-dessus de lui. */
    private Vec3 star(float time) {
        return top().add(0, (0.2 + 0.75 * ease((time - 0.15) / (charge - 0.1))) * breath, 0).subtract(forward.scale(0.3 * breath));
    }

    /** Régénération : deux anneaux d'eau montent le long de son corps. */
    private void rinse(Brush brush, float time) {
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker) * 1.05;
        for (int k = 0; k < 2; k++) {
            double done = (time - 0.2 - k * 0.25) / 0.7;
            if (done > 0 && done < 1) {
                Vec3 at = feet.add(0, done * attacker.getBbHeight() * 1.05, 0);
                double shown = Math.min(1, 3 * Math.sin(Math.PI * done));
                brush.bright().color(0xFFFFFF, shown).band(Ink.STREAM, at, far, far * 1.06, 0.35 * breath, 5, time * 2);
                brush.color(0x80D0FF, 0.5 * shown).band(Ink.HALO, at, far * 1.03, far * 1.1, 0.5 * breath, 5, time * 2);
            }
        }
    }

    /** Vœu : l'étoile part de ses mains et monte haut au-dessus de lui. */
    private Vec3 wishStar(float time) {
        double rise = ease((time - charge * 0.5) / (charge * 0.5 + travel + 0.3));
        return hands().add(0, (0.2 + 3.2 * rise) * breath, 0);
    }

    private void wish(Brush brush, float time) {
        double shown = pulse(time, charge * 0.5, 0.2, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 at = brush.closer(wishStar(time), 0.3);
        double twinkle = 1 + 0.15 * Math.sin(time * 18);
        brush.bright().color(0xFFE890, 0.6 * shown).sprite(Ink.GLOW, 0, at, 1.6 * breath * twinkle, 0);
        brush.color(0xFFFFFF, shown).sprite(Ink.STAR, 0, at, 0.55 * breath * twinkle, time * 2);
        brush.color(0xFFFFFF, 0.7 * shown).sprite(Ink.FLASH, 0, at, 0.9 * breath * twinkle, -time * 3);
    }

    /** Vœu Soin : une lueur rose qui l'enveloppe, et des anneaux qui montent. */
    private void farewell(Brush brush, float time) {
        double shown = pulse(time, 0.3, charge, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 middle = shown(attacker, 0.5, brush);
        double far = girth(attacker);
        brush.bright().color(0xFFA8D8, 0.55 * shown).sprite(Ink.GLOW, 0, brush.closer(middle, far * 0.6), far * 3.4, 0);
        Vec3 feet = shown(attacker, 0, brush);
        for (int i = 0; i < 3; i++) {
            double rise = (time * 1.2 + i / 3.0) % 1;
            brush.color(i == 1 ? 0xFFFFFF : 0xFFA8D8, 0.8 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.6, 0), far * (1 - 0.4 * rise), far * (1 - 0.4 * rise), 0.12 * breath, 5, time);
        }
    }

    /** Aromathérapie : un parfum rose et vert monte en spirale autour de lui. */
    private void scent(Brush brush, float time) {
        double shown = pulse(time, 0.25, 0.4, end(), 0.4);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker) * 1.2;
        for (int k = 0; k < 3; k++) {
            double rise = (time * 0.9 + k / 3.0) % 1;
            double radius = far * (1.1 - 0.4 * rise);
            brush.bright().color(k == 1 ? 0xC8F0A0 : 0xFFB8E0, 0.7 * shown * Math.sin(Math.PI * rise)).band(Ink.WIND, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), radius, radius * 0.9, 0.45 * breath, 4, time * 2 + k);
        }
    }

    /** Racines : elles sortent du bas de son corps et s'étalent sur le sol tout autour. */
    private void roots(Brush brush, float time) {
        double grown = ease((time - 0.25) / (arrive() - 0.25)) * ease((end() - time) / 0.35);
        if (grown <= 0) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush);
        double floor = groundBelow(level, feet.add(0, 1, 0)) + 0.04;
        double far = girth(attacker);
        int steps = 10;
        for (int root = 0; root < 6; root++) {
            double angle = Math.PI * 2 * root / 6 + 0.3;
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps * grown;
                double bend = angle + 0.5 * Math.sin(part * 4 + root);
                double out = far * (0.3 + 1.5 * part);
                path[i] = new Vec3(feet.x + Math.cos(bend) * out, floor + 0.25 * breath * (1 - part) * (1 - part) - 0.08 * part, feet.z + Math.sin(bend) * out);
                radius[i] = 0.08 * breath * (1 - 0.8 * i / steps);
            }
            brush.litAt(path[steps / 2]).color(0xFFFFFF, 1).tube(Ink.VINE, path, radius, 5, 0.7, 0);
        }
        brush.bright();
    }

    /** Anneau Hydro : un anneau d'eau qui penche en tournant. */
    private void ring(Brush brush, float time) {
        double shown = pulse(time, 0.15, 0.4, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 middle = shown(attacker, 0.45, brush);
        Vec3 a = side.add(0, 0.25 * Math.sin(time * 3), 0).normalize();
        Vec3 b = forward.add(0, 0.25 * Math.cos(time * 3), 0).normalize();
        double radius = girth(attacker) * (1.35 + 0.6 * (1 - shown));
        brush.bright().color(0xFFFFFF, 1).hoop(Ink.STREAM_CORE, middle, a, b, radius, 0.08 * breath * shown, 1.2, time * 2);
        brush.color(0xFFFFFF, 0.8 * shown).hoop(Ink.STREAM, middle, a, b, radius, 0.15 * breath * shown, 1.6, time * 3);
    }

    /** Aurore : un petit soleil, et ses rayons qui descendent sur lui. */
    private void sun(Brush brush, float time) {
        double shown = pulse(time, 0.15, 0.4, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 at = star(time);
        double size = 0.26 * breath * shown;
        brush.bright().color(0xFFB040, 0.7 * shown).sprite(Ink.GLOW, 0, at, size * 7, 0);
        brush.color(0xFFD050, 1).bubble(Ink.BEAM_CORE, at, size, size, 1, 2, time);
        for (int i = 0; i < 8; i++) {
            // Des rayons pleins tout autour, qui se voient sur le ciel
            double angle = time * 1.5 + i * Math.PI / 4;
            Vec3 in = brush.slide(at, Math.cos(angle) * size * 1.35, Math.sin(angle) * size * 1.35);
            Vec3 out = brush.slide(at, Math.cos(angle) * size * 2, Math.sin(angle) * size * 2);
            brush.color(0xFFC040, 1).tube(Ink.BEAM_CORE, new Vec3[]{in, out}, new double[]{size * 0.17, 0}, 4, 0.5, 0);
        }
        beams(brush, at, 0xFFE8A0, shown, time);
    }

    /** Rayon Lune : un croissant de lune, et sa lumière douce. */
    private void moon(Brush brush, float time) {
        double shown = pulse(time, 0.15, 0.4, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 at = star(time);
        double size = 0.36 * breath * shown;
        // La lueur reste derrière la lune, sinon elle la noie
        brush.bright().color(0xB0A0FF, 0.35 * shown).sprite(Ink.GLOW, 0, brush.closer(at, -0.6 * breath), size * 5, 0);
        Vec3[] path = new Vec3[13];
        double[] thick = new double[13];
        for (int i = 0; i < 13; i++) {
            double angle = Math.toRadians(75 + 210 * i / 12.0);
            path[i] = brush.slide(at, Math.cos(angle) * size, Math.sin(angle) * size);
            thick[i] = size * 0.34 * Math.sin(Math.PI * i / 12);
        }
        brush.color(0xFFE48A, 1).tube(Ink.BEAM_CORE, path, thick, 6, 0.8, 0);
        beams(brush, at.subtract(0, 1.3 * size, 0), 0xA898FF, shown, time);
    }

    /** La lumière qui descend de l'astre jusqu'à lui. */
    private void beams(Brush brush, Vec3 at, int rgb, double shown, float time) {
        double down = ease((time - charge + 0.25) / 0.35) * shown;
        Vec3 feet = shown(attacker, 0, brush);
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + 0.5 * Math.sin(time + i);
            Vec3 foot = feet.add(Math.cos(angle) * girth(attacker) * 0.8, 0, Math.sin(angle) * girth(attacker) * 0.8);
            brush.bright().color(rgb, 0.55 * down * (0.75 + 0.25 * Math.sin(time * 6 + i * 2))).crossed(Ink.RAY, 0, foot, at, 0.5 * breath, i);
        }
    }

    /** Recyclage : au-dessus de sa tête. */
    private Vec3 above() {
        return top().add(0, 0.6 * breath, 0);
    }

    /** Recyclage : trois flèches vertes qui tournent en rond, puis l'objet au milieu. */
    private void recycle(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.25, end(), 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 center = brush.closer(above(), 0.3 * breath);
        double radius = 0.55 * breath;
        double spin = time * 5;
        brush.bright().color(0x48D070, 1);
        double thick = 0.05 * breath * shown;
        for (int k = 0; k < 3; k++) {
            // Le corps de la flèche, puis sa pointe : deux points au même endroit, l'un mince, l'autre large
            Vec3[] path = new Vec3[11];
            double[] width = new double[11];
            for (int s = 0; s < 11; s++) {
                double angle = spin + k * Math.PI * 2 / 3 + (s < 9 ? s * 0.16 : s == 9 ? 1.29 : 1.7);
                path[s] = brush.slide(center, Math.cos(angle) * radius, Math.sin(angle) * radius);
                width[s] = s < 9 ? thick : s == 9 ? 2.8 * thick : 0;
            }
            brush.tube(Ink.BEAM_CORE, path, width, 6, 0.5, 0);
        }
        // L'objet revient au milieu
        double back = ease((time - arrive() + 0.1) / 0.25);
        if (back > 0) {
            brush.bright().color(0xFFF0B0, 0.5 * shown).sprite(Ink.GLOW, 0, center, 0.9 * breath * back, 0);
            float turn = time * 3;
            brush.litAt(center).color(0xFFFFFF, 1).cube(Ink.BERRY, center, 0.3 * breath * back * shown, new Quaternionf().rotationXYZ(turn, turn * 0.8F, 0));
        }
    }

    /** Relais : le bâton, levé au-dessus de sa tête, puis lancé en l'air. */
    private Vec3 baton(float time) {
        double thrown = ease((time - arrive()) / 0.6);
        return top().add(forward.scale(0.1 * breath)).add(0, (0.45 + 1.8 * thrown) * breath, 0);
    }

    private void baton(Brush brush, float time) {
        double shown = pulse(time, 0.25, 0.2, end() - 0.12, 0.1);
        if (shown <= 0) {
            return;
        }
        Vec3 at = brush.closer(baton(time), 0.2 * breath);
        // Il l'agite, puis le bâton tourne sur lui-même en montant
        double spin = time > arrive() ? (time - arrive()) * 14 : 0.3 * Math.sin(time * 6);
        Vec3 front = side.scale(Math.cos(spin)).add(0, Math.sin(spin), 0);
        aura(brush, GOLD, 0.5 * shown, time);
        brush.bright().color(GOLD, 0.45 * shown).sprite(Ink.GLOW, 0, at, 1.2 * breath, 0);
        Limb.BATON.draw(brush.litAt(at), 0xFF5A8C, at, front, forward, 0.45 * breath * shown);
        brush.bright();
        double flash = pulse(time, end() - 0.3, 0.06, end() - 0.12, 0.12);
        if (flash > 0) {
            brush.color(0xFFFFFF, flash).sprite(Ink.FLASH, 0, at, 1.6 * breath * flash, time * 3);
        }
    }

    /** Coup d'Main : sa main levée, au-dessus de sa tête. */
    private Vec3 raised(float time) {
        return top().add(forward.scale(0.15 * breath)).add(side.scale(0.25 * breath * Math.sin(time * 9))).add(0, 0.45 * breath, 0);
    }

    /** Le soin fait réagir le sol autour de celui qui se soigne. */
    private void bloom(float time) {
        boolean other = other() && hit;
        Vec3 under = body(other ? target : attacker, 0);
        Vec3 floor = new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z);
        double girth = girth(other ? target : attacker);
        double inner = girth * 0.5 + 0.1;
        double wide = girth * 0.6 + 1.3 * Math.min(1.4, breath);
        double size = 0.85 * Math.min(1.4, breath);
        float gone = end() - 0.15F;
        int life = (int) (20 * (gone - time));
        switch (style) {
            // Aurore, Aromathérapie, Vibra Soin : les fleurs s'ouvrent autour de lui
            case MORNING_SUN, AROMATHERAPY, HEAL_PULSE -> garden.sprout(level, random, floor, inner, wide, 10, Garden.MEADOW, size, time, 0.45F, gone);
            case MOONLIGHT -> garden.sprout(level, random, floor, inner, wide, 9, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.LILY_OF_THE_VALLEY.defaultBlockState(), net.minecraft.world.level.block.Blocks.AZURE_BLUET.defaultBlockState(), net.minecraft.world.level.block.Blocks.OXEYE_DAISY.defaultBlockState()}, size, time, 0.45F, gone);
            case INGRAIN -> {
                // Les racines retournent la terre, l'herbe repousse
                spread = new Spread(level, random, floor, wide * 0.8, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()}, time, gone, 0.07).thin(random, 0.7);
                garden.sprout(level, random, floor, inner, wide, 7, Garden.GRASS, size, time + 0.2F, 0.4F, gone);
            }
            case LIFE_DEW, AQUA_RING, REFRESH -> add(new Mark(level, Ink.PUDDLE, null, floor, inner + 0.9 * breath, 4, life));
            case ROOST -> spread = new Spread(level, random, floor, wide * 0.8, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.WHITE_CARPET.defaultBlockState()}, time, gone, 0.06).thin(random, 0.3).above();
            default -> { }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        switch (style) {
            case HEAL_PULSE -> waves(brush, time);
            case LIFE_DEW -> dew(brush, time);
            case HELPING_HAND -> cheer(brush, time);
            case ROOST -> {
            }
            case RECOVER -> aura(brush, GREEN, 0.8 * pulse(time, 0.2, 0.3, arrive() + 0.2, 0.3), time);
            case BATON_PASS -> baton(brush, time);
            case RECYCLE -> recycle(brush, time);
            case REFRESH -> rinse(brush, time);
            case AQUA_RING -> ring(brush, time);
            case MORNING_SUN -> sun(brush, time);
            case MOONLIGHT -> moon(brush, time);
            case AROMATHERAPY -> scent(brush, time);
            case INGRAIN -> roots(brush, time);
            case WISH -> wish(brush, time);
            case HEALING_WISH -> farewell(brush, time);
        }
        Entity healed = healed();
        if (healed != null) {
            heal(brush, time, healed);
        }
    }

    /** Vibra Soin : ses mains brillent, puis des ondes roses et vertes filent vers la cible en grandissant. */
    private void waves(Brush brush, float time) {
        double glowing = pulse(time, 0.25, 0.2, arrive(), 0.15);
        if (lead && glowing > 0) {
            Vec3 hands = brush.closer(hands(), 0.2 * breath);
            brush.bright().color(PINK, 0.6 * glowing).sprite(Ink.GLOW, 0, hands, 1.2 * breath * (1 + 0.1 * Math.sin(time * 20)), 0);
            brush.color(0xFFFFFF, 0.8 * glowing).sprite(Ink.FLASH, 0, hands, 0.5 * breath, time * 3);
        }
        Vec3 from = hands();
        Vec3 to = spot();
        Vec3 way = to.subtract(from).normalize();
        Vec3 up = way.cross(side).normalize();
        for (int i = 0; i < 4; i++) {
            double done = (time - charge + 0.25 - i * 0.12) / (travel + 0.25);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double alpha = Math.min(1, (1 - done) * 4) * Math.min(1, done * 5);
            double radius = (0.2 + 0.45 * done) * power;
            brush.bright().color(i % 2 == 0 ? 0xFF70B8 : 0x60E080, 0.85 * alpha).hoop(Ink.BEAM, from.lerp(to, done), side, up, radius, 0.035 * power, 1, time * 3);
            brush.color(i % 2 == 0 ? PINK : GREEN, 0.25 * alpha).hoop(Ink.HALO, from.lerp(to, done), side, up, radius, 0.1 * power, 1, time * 3);
        }
    }

    /** Fontaine de Vie : des ronds dans l'eau à ses pieds, et une lueur claire. */
    private void dew(Brush brush, float time) {
        double shown = pulse(time, 0.25, 0.25, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush).add(0, 0.06, 0);
        double far = girth(attacker);
        brush.bright().color(0x80D8FF, 0.35 * shown).sprite(Ink.GLOW, 0, brush.closer(shown(attacker, 0.5, brush), far * 0.6), far * 3, 0);
        for (int i = 0; i < 4; i++) {
            double done = (time * 0.9 + i / 4.0) % 1;
            double radius = far * (0.4 + 1.6 * done);
            brush.color(0xFFFFFF, 0.9 * shown * (1 - done)).band(Ink.STREAM, feet, radius, radius * 1.06, 0.1 * breath * (1 - 0.5 * done), 6, time * 0.4);
        }
    }

    /** Coup d'Main : une main dorée levée, qui s'agite, et une aura dorée. */
    private void cheer(Brush brush, float time) {
        double shown = pulse(time, 0.25, 0.2, end() - 0.1, 0.25);
        if (shown <= 0) {
            return;
        }
        aura(brush, GOLD, 0.7 * shown, time);
        Vec3 hand = brush.closer(raised(time), 0.2 * breath);
        brush.bright().color(GOLD, 0.6 * shown).sprite(Ink.GLOW, 0, hand, 1.3 * breath, 0);
        Vec3 front = forward.yRot((float) (0.5 * Math.sin(time * 9))).scale(-1);
        Limb.HAND.draw(brush.bright(), GOLD, hand, front, new Vec3(0, 1, 0), 0.5 * breath * shown);
        double flash = pulse(time, arrive() - 0.05, 0.05, arrive() + 0.3, 0.15);
        if (flash > 0) {
            brush.bright().color(0xFFFFFF, flash).sprite(Ink.FLASH, 0, hand, 1.6 * breath * flash, time * 3);
        }
    }

    /** Il se soigne : une lueur verte, des croix qui montent et des anneaux. */
    private void heal(Brush brush, float time, Entity healed) {
        double shown = pulse(time, arrive(), 0.2, end(), 0.3);
        if (shown <= 0) {
            return;
        }
        int rgb = tint();
        Vec3 feet = shown(healed, 0, brush);
        double far = girth(healed);
        double size = healed == attacker ? breath : power;
        brush.bright().color(rgb, 0.4 * shown).sprite(Ink.GLOW, 0, brush.closer(shown(healed, 0.5, brush), far * 0.6), far * 3, 0);
        for (int i = 0; i < 2; i++) {
            double rise = (time * 1.4 + i / 2.0) % 1;
            brush.color(rgb, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * healed.getBbHeight() * 1.2, 0), far, far, 0.12 * size, 5, time);
        }
        // Des croix de soin, tournées vers la caméra
        Vec3 middle = shown(healed, 0.5, brush);
        for (int i = 0; i < 4; i++) {
            double rise = (time * 0.8 + i / 4.0) % 1;
            double across = ((i * 3) % 4 / 1.5 - 1) * far * 0.9;
            Vec3 at = brush.closer(brush.slide(middle, across, (rise - 0.3) * healed.getBbHeight() * 1.2), far);
            double alpha = shown * Math.sin(Math.PI * rise);
            Vec3 right = brush.slide(at, 1, 0).subtract(at);
            Vec3 up = brush.slide(at, 0, 1).subtract(at);
            Vec3 out = right.cross(up).scale(0.01);
            double arm = 0.16 * size;
            brush.color(0xFFFFFF, alpha).box(Ink.HALO, at, right.scale(arm), up.scale(arm * 0.3), out);
            brush.box(Ink.HALO, at, right.scale(arm * 0.3), up.scale(arm), out);
            brush.color(rgb, 0.7 * alpha).sprite(Ink.GLOW, 0, at, arm * 4, 0);
        }
    }
}
