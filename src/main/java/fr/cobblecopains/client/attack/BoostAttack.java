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
        SKULL_CHARGE(0xD8F0FF),
        /** Puissance : toute son énergie se concentre. */
        FOCUS_ENERGY(0xFFF2A8),
        /** Gonflette : il gonfle ses muscles, trois fois. */
        BULK_UP(0xFF8A50),
        /** Amnésie : il oublie tout, des points d'interrogation plein la tête. */
        AMNESIA(0xF0A8FF),
        /** Patience : il se ramasse et encaisse, l'énergie monte en lui. */
        BIDE(0xFF6048),
        /** Le premier tour de Rebond : il saute très haut dans le ciel. */
        BOUNCE_CHARGE(0xBCE8FF),
        /** Le premier tour de Hantise : il s'enfonce dans son ombre et disparaît. */
        PHANTOM_CHARGE(0x9070D0),
        /** Tunnel, premier tour : il s'enfonce dans le sol en tournant sur lui-même. */
        DIG_CHARGE(0xC8A070),
        /** Plongée, premier tour : il s'enfonce dans une flaque en tournant. */
        DIVE_CHARGE(0x80C8FF),
        /** Coupe-Vent, premier tour : le vent se lève autour de lui. */
        RAZOR_CHARGE(0xD8F4FF),
        /** Vol, premier tour : il s'envole très haut. */
        FLY_CHARGE(0xD8F4FF),
        /** Piqué, premier tour : une lumière l'enveloppe. */
        SKY_CHARGE(0xFFE8B0),
        /** Chargeur : l'électricité s'accumule sur lui. */
        CHARGE(0xFFE040),
        /** Magné-Contrôle : des lignes d'aimant, rouges et bleues, l'entourent. */
        MAGNETIC_FLUX(0xA0C8FF),
        /** Vol Magnétik : des anneaux d'aimant, rouges et bleus, le soulèvent du sol. */
        MAGNET_RISE(0xB0D0FF),
        /** Poliroche : son corps de pierre brille comme poli, puis il file d'un côté à l'autre. */
        ROCK_POLISH(0xF0DCA8),
        /** Allègement : des morceaux de métal tombent de son corps, puis il file d'un côté à l'autre, plus léger. */
        AUTOTOMIZE(0xD0D8E8),
        /** Lilliput : il rapetisse d'un coup dans un éclair rose, des étincelles tournent autour de lui. */
        MINIMIZE(0xFFC8E8);

        private final int tint;

        Style(int tint) {
            this.tint = tint;
        }
    }

    private final Style style;
    private boolean started;
    private boolean landed;
    /** Le sol autour de lui réagit à son énergie : plantes, fissures, brûlures, gravier. */
    private final Garden garden = new Garden();
    private Spread spread;
    private Crater crater;
    private boolean rooted;
    /** Combien de temps dure le saut de Rebond. */
    private static final float JUMP = 1.1F;

    BoostAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        return charge + (style == Style.BOUNCE_CHARGE || style == Style.FLY_CHARGE ? JUMP + 0.4F : SHOW);
    }

    /** Vol Magnétik : il monte, flotte, puis se repose avant la fin. */
    private double lift(float time) {
        return pulse(time, 0.3, charge, end() - 0.2, 0.4);
    }

    private double shown(float time) {
        return pulse(time, 0.3, charge, end(), 0.35);
    }

    @Override
    protected void tick(float time) {
        if (time < 0.3F || time > end() - 0.2F) {
            return;
        }
        if (lead && !rooted && time > 0.45F) {
            rooted = true;
            root(time);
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
            case MINIMIZE -> {
                double small = pulse(time, 0.35, 0.2, end() - 0.45, 0.25);
                Nudge.swell(attacker, -0.55 * small, -0.55 * small);
                if (!started && time > 0.45F) {
                    started = true;
                    burst(body(attacker, 0.4), style.tint, 0.9 * breath);
                    add(Bit.sprite(Ink.RING, body(attacker, 0.3), 10, random).color(0xFFFFFF, 1).size(far * 2.5, far * 0.4));
                }
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, around.add(0, between(0.05, 0.4) * attacker.getBbHeight(), 0), 14, random).speed(new Vec3(0, 0.03, 0)).whirl(feet, 0.4).color(random.nextBoolean() ? 0xFFFFFF : style.tint, 1).size(0.2 * breath, 0.06));
                }
            }
            case AGILITY, ROCK_POLISH, AUTOTOMIZE -> {
                if (style == Style.AUTOTOMIZE && time < charge) {
                    // Des morceaux de métal se détachent de lui
                    add(Bit.cube(Ink.STEEL_CUBE, body(attacker, between(0.3, 0.9)).add(anywhere(-1).scale(girth(attacker) * 0.6)), random.nextInt(20, 30), random).speed(anywhere(-0.2).scale(0.05)).fall(0.03, 0.97).floor(feet.y + 0.05).lit().size(between(0.1, 0.18) * breath, 0.05));
                    if (random.nextInt(3) == 0) {
                        add(Bit.sprite(Ink.FLASH, body(attacker, between(0.3, 0.9)).add(anywhere(-1).scale(girth(attacker) * 0.6)), 6, random).color(0xFFFFFF, 1).size(0.35 * breath, 0.05));
                    }
                }
                // Il file d'un côté à l'autre, si vite qu'on le voit à peine
                boolean polish = style == Style.ROCK_POLISH;
                Nudge.move(attacker, dash(time));
                add(smoke(polish ? Look.ROCK : Look.WIND, attacker.position().add(0, 0.12, 0), 10).size(0.25 * breath, 0.6 * breath));
                add(Bit.sprite(Ink.SPARK, around, 14, random).speed(new Vec3(0, 0.13, 0)).color(polish ? 0xFFF0C8 : 0xD8F6FF, 1).size(0.35 * breath, 0.1));
                if (polish && random.nextInt(2) == 0) {
                    // Des reflets brillent sur la pierre polie
                    add(Bit.sprite(Ink.FLASH, body(attacker, between(0.2, 0.95)).add(anywhere(-1).scale(girth(attacker) * 0.6)), 8, random).color(0xFFF8E8, 1).size(0.45 * breath, 0.1));
                }
            }
            case SOLAR_CHARGE -> {
                // La lumière du ciel descend jusqu'à la fleur
                Vec3 top = top();
                for (int i = 0; i < 4; i++) {
                    Vec3 away = anywhere(0.1).scale(between(1.4, 2.6) * breath);
                    add(Bit.sprite(Ink.SPARK, top.add(away), 14, random).speed(away.scale(-1 / 14.5)).color(i == 0 ? 0xFFFFFF : style.tint, 1).size(0.4 * breath, 0.14 * breath));
                }
            }
            case FOCUS_ENERGY, SKY_CHARGE, RAZOR_CHARGE -> {
                // L'énergie converge vers lui
                Vec3 away = anywhere(-0.4).scale(between(1.2, 2.2) * breath);
                add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 10, random).speed(away.scale(-1 / 10.5)).color(style.tint, 1).size(0.4 * breath, 0.12));
                if (!started && time > charge) {
                    started = true;
                    burst(body(attacker, 0.8), style.tint, 1.4 * breath);
                    Shake.at(feet, 0.5);
                }
            }
            case BULK_UP -> {
                double flex = Math.max(0, Math.sin((time - 0.3) / (end() - 0.5) * Math.PI * 3)) * shown(time);
                Nudge.swell(attacker, 0.16 * flex, 0.06 * flex);
                if (random.nextInt(3) == 0) {
                    add(smoke(Look.NORMAL, around.add(0, between(0.3, 0.9) * attacker.getBbHeight(), 0), 14).speed(new Vec3(0, 0.05, 0)).color(0xFFE0D0, 0.6).size(0.2 * breath, 0.6 * breath));
                }
                if (flex > 0.95) {
                    Shake.at(feet, 0.3);
                }
            }
            case AMNESIA -> Nudge.tilt(attacker, forward, 12 * Math.sin((time - 0.3) * 4) * shown(time));
            case BIDE -> {
                double hold = shown(time);
                Nudge.swell(attacker, 0.08 * hold, -0.12 * hold);
                Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.025 * breath * hold));
                add(Bit.sprite(Ink.SPARK, around.add(0, 0.05, 0), 14, random).speed(around.subtract(feet).scale(-0.05).add(0, 0.06, 0)).color(style.tint, 1).size(0.4 * breath, 0.12));
                Shake.at(feet, 0.15 * hold);
            }
            case BOUNCE_CHARGE, FLY_CHARGE -> {
                bounce(time, feet, far);
                if (style == Style.FLY_CHARGE && time > charge && random.nextInt(2) == 0) {
                    add(Bit.flat(Ink.FEATHER, shownUp().add(anywhere(-1).scale(far * 0.6)), 30, random).speed(anywhere(0).scale(0.03)).fall(0.004, 0.94).lit().size(0.28 * breath, 0.24 * breath));
                }
            }
            case CHARGE, MAGNETIC_FLUX, MAGNET_RISE -> {
                boolean magnet = style != Style.CHARGE;
                if (style == Style.MAGNET_RISE) {
                    // Il flotte au-dessus du sol, en tanguant un peu
                    Nudge.move(attacker, new Vec3(0, (0.45 + 0.06 * Math.sin(time * 5)) * breath * lift(time), 0));
                }
                if (random.nextInt(2) == 0) {
                    Vec3 away = anywhere(-0.3).scale(between(1, 1.8) * breath);
                    add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 9, random).speed(away.scale(-1 / 9.5)).color(magnet ? (random.nextBoolean() ? 0xFF7068 : 0x68A8FF) : Zap.YELLOW, 1).size(0.32 * breath, 0.1));
                }
                if (!started && time > charge) {
                    started = true;
                    burst(body(attacker, 0.5), style.tint, 1.2 * breath);
                    Shake.at(feet, 0.4);
                }
            }
            case PHANTOM_CHARGE -> {
                // Il s'enfonce dans son ombre, puis l'ombre s'efface
                double hidden = ease((time - charge + 0.3) / 0.35);
                Nudge.swell(attacker, -0.97 * hidden, -0.97 * hidden);
                add(Bit.flat(Ink.PUDDLE, feet.add(0, 0.03, 0), 6, random).color(0x2A1E44, 0.85 * (1 - 0.6 * hidden)).size(far * 2.2, far * 0.4));
                if (hidden < 1) {
                    add(smoke(Look.GHOST, feet.add(anywhere(-1).multiply(1, 0, 1).scale(far)), 16).speed(new Vec3(0, 0.05, 0)).size(0.5 * breath, 1.1 * breath));
                }
            }
            case DIG_CHARGE, DIVE_CHARGE -> {
                boolean water = style == Style.DIVE_CHARGE;
                double sunk = ease((time - 0.3) / (charge + 0.1));
                Nudge.move(attacker, new Vec3(0, -(attacker.getBbHeight() + 0.4) * sunk, 0));
                Nudge.turn(attacker, 900 * (time - 0.3));
                if (!started) {
                    started = true;
                    add(new Mark(level, water ? Ink.PUDDLE : Ink.MUD, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), far * 1.4, 8, 80));
                }
                for (int i = 0; sunk < 1 && i < 2; i++) {
                    Vec3 spot = around.add(0, 0.1, 0);
                    add(Bit.cube(water ? Ink.WATER_CUBE : Ink.MUD_CUBE, spot, random.nextInt(18, 28), random).speed(around.subtract(feet).scale(0.12).add(0, between(0.16, 0.28), 0)).fall(0.035, 0.97).floor(feet.y + 0.05).lit().size(between(0.12, 0.26) * breath, 0.06));
                }
                if (sunk < 1) {
                    add(smoke(water ? Look.WATER : Look.MUD, around.add(0, 0.1, 0), 16).speed(new Vec3(0, 0.04, 0)).size(0.35 * breath, 0.9 * breath));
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

    /** Le sol réagit autour de lui, selon le boost. */
    private void root(float time) {
        Vec3 under = body(attacker, 0);
        Vec3 floor = new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z);
        double inner = girth(attacker) * 0.5 + 0.2;
        double wide = girth(attacker) * 0.6 + 1.4 * Math.min(1.4, breath);
        float gone = end() - 0.25F;
        int life = (int) (20 * (gone - time));
        switch (style) {
            // Synthèse, Croissance, Force Nature, Lance-Soleil : les plantes poussent autour de lui
            case SYNTHESIS, SOLAR_CHARGE -> garden.sprout(level, random, floor, inner, wide, 9, Garden.MEADOW, 0.9 * Math.min(1.4, breath), time, 0.5F, gone);
            case GROWTH -> garden.sprout(level, random, floor, inner, wide, 12, Garden.GRASS, 1.0 * Math.min(1.4, breath), time, 0.5F, gone);
            case BULK_UP, BIDE -> {
                // Ses muscles se tendent : le sol cède sous lui
                crater = new Crater(level, random, floor, inner, inner + 1.1 * Math.min(1.4, breath), 0.6, charge, 0.4F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 0.6 * breath, 4, life));
            }
            case FOCUS_ENERGY -> add(new Mark(level, Ink.CRACK, null, floor, inner + 0.5 * breath, 4, life));
            case CHARGE -> {
                for (int k = 0; k < 5; k++) {
                    double angle = k * Math.PI * 2 / 5 + between(-0.3, 0.3);
                    double out = inner + between(0.2, 1.0);
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z), between(0.4, 0.7) * Math.min(1.2, breath), 4, life));
                }
            }
            // Poliroche : la poussière de pierre retombe en gravier
            case ROCK_POLISH -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState()}, time, gone, 0.07).thin(random, 0.4);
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
            case MINIMIZE -> {
                double small = pulse(time, 0.35, 0.2, end() - 0.45, 0.25);
                aura(brush, style.tint, 0.6 * small, time);
                double ring = (time - 0.35) / 0.35;
                if (ring > 0 && ring < 1) {
                    double radius = far * (1.8 - 1.4 * ease(ring));
                    brush.bright().color(0xFFFFFF, 1 - ring).band(Ink.BEAM, feet.add(0, 0.05, 0), radius, radius, 0.5 * breath * (1 - ring), 8, time * 3);
                }
            }
            case AGILITY, ROCK_POLISH, AUTOTOMIZE -> {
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
            case FOCUS_ENERGY, SKY_CHARGE, RAZOR_CHARGE -> {
                aura(brush, style.tint, shown, time);
                Vec3 face = brush.closer(shown(attacker, 0.85, brush), 0.5 * breath);
                double glint = pulse(time, charge - 0.1, 0.08, charge + 0.35, 0.2);
                brush.bright().color(0xFFFFFF, glint).sprite(Ink.FLASH, 0, face, 1.6 * breath * glint, time * 4);
                rising(brush, feet, far, shown, time, 1.6);
            }
            case BULK_UP -> {
                aura(brush, style.tint, shown, time);
                rising(brush, feet, far, shown, time, 1.2);
            }
            case AMNESIA -> {
                Vec3 head = shown(attacker, 1, brush).add(0, 0.25 * breath, 0);
                for (int i = 0; i < 3; i++) {
                    double since = time - 0.35 - i * 0.3;
                    double pop = ease(since / 0.15) * ease((end() - 0.1 - time) / 0.25);
                    if (pop <= 0) {
                        continue;
                    }
                    Vec3 at = brush.closer(brush.slide(head, (i - 1) * 0.45 * breath, (0.15 * i + 0.08 * Math.sin(time * 5 + i)) * breath), 0.3);
                    brush.bright().color(style.tint, 0.4 * pop).sprite(Ink.GLOW, 0, at, 1.1 * breath * pop, 0);
                    double bump = 1 + 0.2 * Math.max(0, 1 - since * 6);
                    brush.color(0xFFFFFF, 1).sprite(Ink.QUESTION, 0, at, (0.55 + 0.1 * i) * breath * pop * bump, 0.25F * (float) Math.sin(time * 3 + i));
                }
            }
            case BIDE -> {
                aura(brush, style.tint, shown * Math.min(1, (time - 0.3) / charge), time);
                brush.color(style.tint, 0.5 * shown).sprite(Ink.GLOW, 0, middle, far * 2.6 * (0.6 + 0.4 * shown), 0);
                for (int i = 0; i < 3; i++) {
                    double fall = 1 - (time * 1.4 + i / 3.0) % 1;
                    brush.color(style.tint, 0.85 * shown * (1 - fall)).band(Ink.BEAM, feet.add(0, 0.05, 0), far * (0.6 + 1.2 * fall), far * (0.6 + 1.2 * fall), 0.14 * breath, 6, time);
                }
            }
            case BOUNCE_CHARGE, FLY_CHARGE -> {
                double done = jumped(time);
                for (int i = 0; i < 3; i++) {
                    double ring = (time - charge - i * 0.07) / 0.35;
                    if (ring > 0 && ring < 1) {
                        double radius = (0.4 + 1.6 * ease(ring)) * far;
                        brush.color(style.tint, 1 - ring).band(Ink.WIND, feet.add(0, 0.05 + 0.3 * i * breath * ring, 0), radius, radius * 1.1, 0.25 * breath, 4, time * 3);
                    }
                }
                if (done > 0.03 && done < 0.97) {
                    // Des traits de vitesse sous lui, ou au-dessus quand il redescend
                    Vec3 center = shown(attacker, 0.5, brush);
                    double way = done < 0.5 ? -1 : 1;
                    for (int i = 0; i < 4; i++) {
                        double angle = Math.PI * 2 * i / 4 + 0.4;
                        Vec3 start = center.add(Math.cos(angle) * far * 0.5, way * attacker.getBbHeight() * 0.4, Math.sin(angle) * far * 0.5);
                        brush.color(0xFFFFFF, 0.9).streak(Ink.BEAM, start, start.add(0, way * (1 + 0.3 * (i % 2)) * breath * Math.abs(1 - 2 * done), 0), 0.12 * breath);
                    }
                }
            }
            case CHARGE -> {
                aura(brush, style.tint, shown, time);
                brush.bright().color(style.tint, 0.5 * shown).sprite(Ink.GLOW, 0, middle, far * 3 * (0.7 + 0.3 * shown), 0);
                Zap.crackle(brush, middle, far * 1.1, 5, 0.06 * breath, shown, Zap.YELLOW, Zap.flicker(time, 4));
                Zap.ring(brush, feet.add(0, 0.1, 0), far * (1.5 - 0.5 * shown), 0.05 * breath, shown, Zap.YELLOW, Zap.flicker(time, 12));
            }
            case MAGNETIC_FLUX -> {
                // Les lignes d'un aimant : elles sortent en haut et rentrent en bas
                double size = (attacker.getBbHeight() * 0.8 + 0.5 * breath) * shown;
                for (int k = 0; k < 8; k++) {
                    double angle = k * Math.PI / 4 + time * 1.2;
                    Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                    Vec3[] path = new Vec3[15];
                    double[] wide = new double[15];
                    for (int i = 0; i < 15; i++) {
                        double turn = Math.PI * (0.06 + 0.88 * i / 14);
                        double reach = size * 1.5 * Math.sin(turn) * Math.sin(turn);
                        path[i] = middle.add(out.scale(reach * Math.sin(turn) + far * 0.25)).add(0, reach * Math.cos(turn) * 1.3, 0);
                        wide[i] = 0.035 * breath * shown;
                    }
                    brush.bright().color(k % 2 == 0 ? 0xFF6058 : 0x58A0FF, 1).tube(Ink.BEAM_CORE, path, wide, 5, 1, -time * 5);
                }
                brush.color(style.tint, 0.4 * shown).sprite(Ink.GLOW, 0, middle, far * 3, 0);
                Zap.crackle(brush, middle, far, 2, 0.04 * breath, shown, 0xB0D0FF, Zap.flicker(time, 6));
            }
            case MAGNET_RISE -> {
                // Des anneaux d'aimant sous lui, qui montent et le portent
                Vec3 under = shown(attacker, 0, brush);
                double floor = feet.y + 0.05;
                for (int i = 0; i < 4; i++) {
                    double rise = (time * 1.6 + i / 4.0) % 1;
                    Vec3 at = new Vec3(under.x, floor + (under.y - floor) * rise, under.z);
                    double radius = far * (1.2 - 0.4 * rise);
                    brush.bright().color(i % 2 == 0 ? 0xFF6058 : 0x58A0FF, 0.9 * shown * Math.sin(Math.PI * rise)).band(Ink.BEAM, at, radius, radius, 0.1 * breath, 6, time * (i % 2 == 0 ? 2 : -2));
                }
                brush.color(style.tint, 0.35 * shown).sprite(Ink.GLOW, 0, under.add(0, 0.1, 0), far * 2.6, 0);
                Zap.crackle(brush, middle, far, 2, 0.04 * breath, shown, 0xB0D0FF, Zap.flicker(time, 6));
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

    /** Vol : son milieu, là où il est en ce moment. */
    private Vec3 shownUp() {
        return attacker.position().add(0, attacker.getBbHeight() * 0.5, 0);
    }

    /** De combien il est monté pendant le saut de Rebond, de 0 à 1. */
    private double jumped(float time) {
        return Mth.clamp((time - charge) / JUMP, 0, 1);
    }

    /** Rebond : il se ramasse, s'envole très haut, puis redescend. */
    private void bounce(float time, Vec3 feet, double far) {
        double crouch = pulse(time, 0.3, charge - 0.3, charge + 0.04, 0.06);
        double done = jumped(time);
        boolean flying = done > 0 && done < 1;
        // Il s'étire en montant et en descendant, et s'écrase en se ramassant
        double stretch = flying ? Math.abs(1 - 2 * done) : 0;
        Nudge.swell(attacker, 0.15 * crouch - 0.08 * stretch, -0.22 * crouch + 0.2 * stretch);
        Nudge.move(attacker, new Vec3(0, (3.5 + 1.5 * breath + (style == Style.FLY_CHARGE ? 1.5 : 0)) * 4 * done * (1 - done), 0));
        if (!started && time > charge) {
            started = true;
            dust(feet, far, 12);
            Shake.at(feet, 0.5);
            add(Bit.sprite(Ink.RING, feet.add(0, 0.1, 0), 9, random).color(style.tint, 1).size(far, far * 3.4));
        }
        if (!landed && done >= 1) {
            landed = true;
            dust(feet, far * 1.2, 14);
            Shake.at(feet, 0.6);
        }
        if (flying) {
            add(smoke(Look.WIND, attacker.position(), 10).size(0.2 * breath, 0.6 * breath));
        }
    }

    /** Hâte : où il est, d'un côté ou de l'autre de sa place. */
    private Vec3 dash(float time) {
        double swing = Math.sin((time - 0.3) * 15);
        return side.scale(Math.signum(swing) * Math.pow(Math.abs(swing), 0.5) * 0.75 * breath * shown(time));
    }

    /** Des anneaux de lumière montent le long de son corps. */
    private void rising(Brush brush, Vec3 feet, double far, double shown, float time, double speed) {
        for (int i = 0; i < 3; i++) {
            double rise = (time * speed + i / 3.0) % 1;
            brush.color(style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.14 * breath, 5, time);
        }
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
