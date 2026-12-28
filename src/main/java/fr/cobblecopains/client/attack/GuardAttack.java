package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Les défenses : une bulle, des plaques, des runes ou son propre corps en boule protègent le Pokémon. */
final class GuardAttack extends Attack {
    private static final float HOLD = 0.9F;
    private static final int PLATES = 10;

    enum Style {
        PROTECT(0x8CF4D0, 0xC8FFE8, null),
        WITHDRAW(0xE0A860, 0xFFE0A8, Ink.SHELL),
        IRON_DEFENSE(0x7FA8D8, 0xE4F0FF, Ink.STEEL_CUBE),
        /** Des signes magiques tournent autour de lui. */
        SAFEGUARD(0x8CE8FF, 0xFFF0B0, null),
        /** Il se roule en boule. */
        DEFENSE_CURL(0xFFD8A0, 0xFFFFFF, null),
        /** Les plaques éclatent au lieu de protéger. */
        SHELL_SMASH(0xFF7050, 0xFFD0B0, Ink.SHELL),
        /** Pico-Défense : une bulle hérissée d'épines. */
        SPIKY_SHIELD(0x9CE060, 0xE8FFC0, null),
        /** Air Veinard : des signes dorés tournent autour de lui, des étoiles tombent. */
        LUCKY_CHANT(0xFFD860, 0xFFF4B0, null),
        /** Acidarmure : il fond en flaque, puis se reforme sous une couche liquide. */
        ACID_ARMOR(0xB070E8, 0xE8D0FF, null),
        /** Armure : il se raidit, une couche dure et grise se referme sur lui, et des éclats de pierre tombent. */
        HARDEN(0xA8A094, 0xFFFFFF, null),
        /** Cotogarde : un épais manteau de coton blanc l'enveloppe. */
        COTTON_GUARD(0xF8F6F0, 0xFFFFFF, null),
        /** Garde Florale : des pétales roses se collent à lui et forment un bouclier. */
        FLOWER_SHIELD(0xFFB0D8, 0xFFE4F0, null),
        /** Blockhaus : la bulle hérissée, en violet poison. */
        BANEFUL_BUNKER(0xB070E8, 0xE8D0FF, null),
        /** Brasier Ultime : la bulle hérissée, en feu, et des flammes montent autour. */
        BURNING_BULWARK(0xFF7030, 0xFFD8A8, null),
        /** Gardomax : la bulle rouge du Dynamax. */
        MAX_GUARD(0xFF2A5A, 0xFFC8D8, null);

        private final int tint;
        private final int shine;
        private final Ink plate;

        Style(int tint, int shine, Ink plate) {
            this.tint = tint;
            this.shine = shine;
            this.plate = plate;
        }
    }

    private final Style style;
    private final double radius;
    private boolean shut;
    /** Le sol sous la protection : épines, fleurs, poison, feu, coton, sol qui cède. */
    private final Garden garden = new Garden();
    private Spread spread;
    private Crater crater;

    GuardAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.radius = girth(attacker) * 1.1;
    }

    /** Quand la défense est complète. */
    private float ready() {
        return charge + travel;
    }

    /** La fin de la protection elle-même. */
    private float close() {
        return ready() + HOLD;
    }

    @Override
    protected float end() {
        // Ce qu'elle a laissé au sol reste un peu après elle
        boolean marks = switch (style) {
            case SPIKY_SHIELD, FLOWER_SHIELD, BANEFUL_BUNKER, BURNING_BULWARK, COTTON_GUARD, ACID_ARMOR, IRON_DEFENSE, HARDEN, WITHDRAW, SHELL_SMASH -> true;
            default -> false;
        };
        return close() + (marks ? 0.6F : 0);
    }

    private Vec3 middle() {
        return body(attacker, 0.5);
    }

    private double tall() {
        return attacker.getBbHeight() * 0.5 + 0.3 * breath;
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        if (!shut && time >= ready()) {
            shut = true;
            if (lead) {
                base(time);
            }
            Shake.at(middle(), 0.6);
            if (style == Style.SHELL_SMASH) {
                smash();
            } else {
                add(Bit.sprite(Ink.FLASH, middle(), 6, random).color(style.shine, 1).size(radius * 3, radius * 1.5));
                add(Bit.sprite(Ink.RING, middle(), 9, random).color(style.shine, 1).size(radius * 1.8, radius * 3.6));
                if (style.plate != null || style == Style.DEFENSE_CURL) {
                    dust(feet, radius, 12);
                }
                for (int i = 0; i < 12; i++) {
                    Vec3 way = anywhere(-0.2);
                    add(Bit.sprite(Ink.SPARK, middle().add(way.scale(radius)), 14, random).speed(way.scale(0.06)).color(style.shine, 1).size(0.35 * breath, 0.1));
                }
            }
        }
        if (style == Style.ACID_ARMOR) {
            double melted = pulse(time, 0.2, 0.35, ready() + 0.15, 0.3);
            Nudge.swell(attacker, 0.55 * melted, -0.72 * melted);
            if (melted > 0.2 && time < ready() + 0.1F) {
                Vec3 at = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)) + 0.03, feet.z);
                add(Bit.flat(Ink.PUDDLE, at, 10, random).color(0x9050D0, 0.8).size(radius * 2.6 * melted, radius * 2.2 * melted));
                double angle = between(0, Math.PI * 2);
                add(Bit.sprite(Ink.BUBBLE, at.add(Math.cos(angle) * radius * 0.9, 0.05, Math.sin(angle) * radius * 0.9), 14, random).speed(new Vec3(0, 0.04, 0)).color(0xD0A0FF, 1).size(0.2 * breath, 0.08));
            }
        }
        if (style == Style.HARDEN && time > 0.25F && time < ready() + 0.1F) {
            // Il se raidit et tremble de l'effort
            double tense = pulse(time, 0.25, 0.3, ready(), 0.1);
            Nudge.swell(attacker, 0.06 * tense, -0.05 * tense);
            Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.025 * tense * breath));
        }
        if (style == Style.HARDEN && shut && time < close() - 0.3F && random.nextInt(2) == 0) {
            // La couche durcie s'écaille un peu
            add(shard(Look.ROCK, middle().add(anywhere(-0.4).scale(radius)), 18).fall(0.03, 0.97).floor(groundBelow(level, middle()) + 0.05).lit().size(0.09 * breath, 0.05));
        }
        if (style == Style.FLOWER_SHIELD && time > 0.25F && time < ready() + 0.2F) {
            // Des pétales viennent se coller à lui
            Vec3 away = anywhere(-0.3).scale(radius * between(1.6, 2.4));
            add(shard(Look.PETAL, middle().add(away), 15).speed(away.scale(-1 / 16.0)).size(0.3 * breath, 0.2 * breath));
        }
        if (style == Style.COTTON_GUARD && time > 0.25F && time < ready() + 0.2F) {
            // Des flocons de coton viennent se coller à lui
            Vec3 away = anywhere(-0.3).scale(radius * between(1.6, 2.4));
            add(Bit.sprite(Ink.PUFF, middle().add(away), 14, random).speed(away.scale(-1 / 15.0)).color(0xFFFFFF, 0.95).lit().size(0.35 * breath, 0.22 * breath));
        }
        if (style == Style.DEFENSE_CURL) {
            Nudge.tilt(attacker, side.reverse(), 360 * ease((time - 0.25) / (ready() - 0.25)));
            Nudge.move(attacker, new Vec3(0, 0.5 * breath * Math.sin(Math.PI * Math.clamp((time - 0.25) / (ready() - 0.25), 0, 1)), 0));
        }
        if (style == Style.SHELL_SMASH && time < ready() && time > 0.3F) {
            // La carapace tremble avant de céder
            Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.05 * time * breath));
            add(shard(Look.NORMAL, middle().add(anywhere(-0.5).scale(radius * 0.8)), 14).fall(0.03, 0.97).size(0.1 * breath, 0.05));
        }
        if (style == Style.BURNING_BULWARK && shut && time < close() - 0.2F) {
            Vec3 spot = middle().add(anywhere(-0.3).multiply(1, 0, 1).normalize().scale(radius * 1.2)).add(0, between(-0.4, 0.3) * radius, 0);
            add(Bit.sprite(Ink.FLAME, spot, random.nextInt(8, 14), random).speed(new Vec3(0, between(0.03, 0.06), 0)).fall(-0.002, 0.9).size(0.35 * breath, 0.1));
        }
        if (style == Style.LUCKY_CHANT && shut && time < close() - 0.2F && random.nextInt(2) == 0) {
            add(Bit.sprite(Ink.STAR, middle().add(anywhere(-0.3).scale(radius * 1.3)), 18, random).speed(new Vec3(0, -0.02, 0)).color(style.tint, 1).size(0.25 * breath, 0.08));
        }
        if (style == Style.SHELL_SMASH && shut && time < close() - 0.2F) {
            // Plus léger et plus fort : l'énergie monte
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * radius * 0.9, between(0, 0.4), Math.sin(angle) * radius * 0.9);
                add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.14, 0)).whirl(feet, 0.2).color(style.tint, 1).size(0.4 * breath, 0.15));
            }
        }
    }

    private void smash() {
        Vec3 middle = middle();
        double floor = groundBelow(level, middle) + 0.08;
        burst(middle, style.tint, 2 * breath);
        Shake.at(middle, 1);
        for (int i = 0; i < 22; i++) {
            Vec3 way = anywhere(-0.1);
            add(Bit.flat(Ink.SHELL, middle.add(way.scale(radius * 0.7)), random.nextInt(24, 40), random).speed(way.scale(between(0.12, 0.28) * breath)).fall(0.035, 0.97).floor(floor).lit().size(between(0.3, 0.6) * breath, 0.15 * breath));
        }
        dust(body(attacker, 0), radius, 14);
    }

    /** La protection se referme : le sol autour de lui réagit. */
    private void base(float time) {
        Vec3 feet = body(attacker, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double inner = girth(attacker) * 0.5 + 0.1;
        double wide = radius + 0.8;
        float gone = end() - 0.2F;
        int life = (int) (20 * (gone - time));
        switch (style) {
            case SPIKY_SHIELD -> garden.sprout(level, random, floor, radius * 0.8, wide, 10, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.FERN.defaultBlockState(), net.minecraft.world.level.block.Blocks.DEAD_BUSH.defaultBlockState(), net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState()}, 0.9 * Math.min(1.4, breath), time, 0.2F, gone);
            case FLOWER_SHIELD -> garden.sprout(level, random, floor, radius * 0.7, wide, 12, Garden.MEADOW, 0.9 * Math.min(1.4, breath), time, 0.3F, gone);
            case BANEFUL_BUNKER -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, time, gone, 0.06).thin(random, 0.75);
            case BURNING_BULWARK -> fires(Ink.FLAME, floor, wide, 12);
            case COTTON_GUARD -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.WHITE_CARPET.defaultBlockState()}, time, gone, 0.06).thin(random, 0.45).above();
            case ACID_ARMOR -> add(new Mark(level, Ink.PUDDLE, null, floor, inner + 0.9 * breath, 4, life));
            // Il se fait lourd : le sol cède sous lui
            case IRON_DEFENSE, HARDEN, WITHDRAW -> {
                crater = new Crater(level, random, floor, inner, inner + 1.0 * Math.min(1.3, breath), style == Style.IRON_DEFENSE ? 0.6 : 0.4, time, 0.5F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * breath, 4, life));
            }
            case SHELL_SMASH -> {
                crater = new Crater(level, random, floor, inner, inner + 1.6 * Math.min(1.3, breath), 0.9, time, 0.6F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 1.2 * breath, 4, life));
            }
            default -> { }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        Vec3 middle = middle();
        double coming = ease((time - charge + 0.35) / (travel + 0.35));
        double gone = ease((close() - time) / 0.3);
        boolean smash = style == Style.SHELL_SMASH;
        if (style.plate != null && coming > 0 && (!smash || !shut)) {
            for (int i = 0; i < PLATES; i++) {
                // Les plaques arrivent de loin en tournant et se posent en rang
                double angle = Math.PI * 2 * i / PLATES + (1 - coming) * 4;
                double far = radius * (1 + 1.6 * (1 - coming));
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 spot = middle.add(out.scale(far)).add(0, (i % 2 == 0 ? 0.35 : -0.35) * tall(), 0);
                double size = Math.min(1.15 * breath, radius * 0.85) * Math.min(1, coming * 2) * gone;
                brush.litAt(middle).color(style == Style.IRON_DEFENSE ? 0xA4B8D0 : 0xFFFFFF, 1).plate(style.plate, spot, out.add(0, (i % 2 == 0 ? 0.35 : -0.35), 0), size);
            }
        }
        if (style == Style.SAFEGUARD || style == Style.LUCKY_CHANT) {
            runes(brush, middle, ease((time - 0.3) / (ready() - 0.3)) * gone, time);
        } else if (style == Style.DEFENSE_CURL) {
            curl(brush, shown(attacker, 0.5, brush), time, gone);
        }
        double dome = smash ? 0 : ease((time - charge - travel * 0.3) / (travel * 0.9));
        if (dome > 0) {
            double pop = 1 + 0.12 * Math.sin(Math.min(1, dome) * Math.PI);
            double flicker = 0.85 + 0.15 * Math.sin(time * 18);
            double tall = tall() * 1.3 * pop;
            brush.bright();
            if (style != Style.SAFEGUARD && style != Style.DEFENSE_CURL && style != Style.LUCKY_CHANT) {
                double hug = style == Style.HARDEN ? 0.95 : 1.25;
                brush.color(style.tint, 0.85 * gone * flicker).bubble(style == Style.ACID_ARMOR ? Ink.STREAM : style == Style.COTTON_GUARD || style == Style.FLOWER_SHIELD ? Ink.WIND : Ink.HEX, middle, radius * hug * pop, tall * (style == Style.HARDEN ? 0.85 : 1), dome, 4, time * 0.15);
            }
            brush.color(style.tint, 0.28 * gone).bubble(Ink.HALO, middle, radius * 1.2 * pop, tall * 0.96, dome, 2, -time * 0.3);
            if (style == Style.SPIKY_SHIELD || style == Style.BANEFUL_BUNKER || style == Style.BURNING_BULWARK) {
                // Des épines sortent de la bulle
                double length = 0.45 * breath * Math.min(1, dome) * gone;
                for (int i = 0; i < 16; i++) {
                    double angle = Math.PI * 2 * (i % 8) / 8 + (i / 8) * 0.4;
                    Vec3 out = new Vec3(Math.cos(angle), i < 8 ? 0.45 : -0.2, Math.sin(angle)).normalize();
                    Vec3 base = middle.add(out.x * radius * 1.2 * pop, out.y * tall, out.z * radius * 1.2 * pop);
                    brush.color(style == Style.SPIKY_SHIELD ? 0xB8F070 : style == Style.BANEFUL_BUNKER ? 0xD8A8FF : 0xFFC070, 0.95).tube(Ink.BEAM_CORE, new Vec3[]{base, base.add(out.scale(length))}, new double[]{0.08 * breath, 0.005}, 5, 0.5, 0);
                }
            }
            // Un reflet parcourt la défense de bas en haut
            double sweep = (time - ready() + 0.1) / 0.55;
            if (sweep > 0 && sweep < 1) {
                double around = Math.sin(Math.PI * Math.clamp(sweep, 0.05, 0.95)) * radius * 1.3;
                Vec3 bottom = middle.add(0, -Math.cos(Math.PI * sweep) * tall, 0);
                brush.color(style.shine, 0.9).band(Ink.HALO, bottom, around, around, 0.28 * breath, 4, 0);
            }
        }
        if (smash && shut) {
            double shown = pulse(time, ready(), 0.15, close(), 0.35);
            for (int i = 0; i < 3; i++) {
                double rise = (time * 1.8 + i / 3.0) % 1;
                Vec3 bottom = body(attacker, 0).add(0, rise * attacker.getBbHeight() * 1.2, 0);
                brush.bright().color(i == 1 ? 0xFFFFFF : style.tint, 0.9 * shown * (1 - rise)).band(Ink.WIND, bottom, radius, radius * 0.9, 0.7 * breath, 4, time * 2.5 + i);
            }
            brush.color(style.tint, 0.55 * shown).sprite(Ink.GLOW, 0, middle, radius * 3.6, 0);
        }
    }

    /** Trois bandes de runes, qui tournent chacune dans leur sens. */
    private void runes(Brush brush, Vec3 middle, double shown, float time) {
        double height = 0.36 * breath;
        for (int i = -1; i <= 1; i++) {
            double around = radius * (i == 0 ? 1.4 : 1.15) * (1.5 - 0.5 * shown);
            Vec3 bottom = middle.add(0, i * tall() * 0.85 - height / 2, 0);
            int tiles = Math.max(2, (int) Math.round(Math.PI * around / height));
            brush.bright().color(i == 0 ? style.shine : style == Style.LUCKY_CHANT ? 0xFFF0A0 : 0xC8F8FF, shown).band(Ink.RUNE, bottom, around, around, height, tiles, (i == 0 ? -0.5 : 0.35) * time * tiles / 4);
            brush.color(style.tint, 0.3 * shown).band(Ink.HALO, bottom, around, around, height, tiles, 0);
        }
    }

    /** Des cerceaux se resserrent sur lui jusqu'à le serrer en boule. */
    private void curl(Brush brush, Vec3 middle, float time, double gone) {
        double closing = ease((time - 0.25) / (ready() - 0.25));
        for (int i = 0; i < 3; i++) {
            Quaternionf turn = new Quaternionf().rotationXYZ(time * 5 + i * 2.1F, i * 1.05F, time * 4);
            Vec3 a = new Vec3(turn.transform(new Vector3f(1, 0, 0)));
            Vec3 b = new Vec3(turn.transform(new Vector3f(0, 1, 0)));
            double around = radius * (2 - 0.95 * closing);
            brush.bright().color(0xFFFFFF, 0.9 * closing * gone).hoop(Ink.BEAM, middle, a, b, around, 0.05 * breath, 1.5, time * 4);
            brush.color(style.tint, 0.5 * closing * gone).hoop(Ink.HALO, middle, a, b, around, 0.13 * breath, 2, time * 4);
        }
    }
}
