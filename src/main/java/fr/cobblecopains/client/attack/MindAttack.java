package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Ce qu'il fait au calme, pour lui-même : méditer, comploter, se maudire, paresser, danser avec des épées, s'enrouler ou serrer les dents. */
final class MindAttack extends Attack {
    private static final float SHOW = 1.3F;
    private static final int SWORDS = 6;

    enum Style {
        /** Plénitude : il flotte, l'esprit clair, des ondes roses et bleues. */
        CALM_MIND(0xE0A8FF, 0x9CD8FF),
        /** Machination : un nuage de pensées sombres au-dessus de lui, un regard rouge. */
        NASTY_PLOT(0x9A58D8, 0xFF3048),
        /** Malédiction : des flammes violettes, il ralentit puis se renforce. */
        CURSE(0x8A48C8, 0xFF7048),
        /** Paresse : il se couche et récupère. */
        SLACK_OFF(0x9CF0A0, 0xFFF4C0),
        /** Danse Lames : des épées tournent autour de lui, puis se croisent au-dessus de sa tête. */
        SWORDS_DANCE(0xDCEAFF, 0xFF6048),
        /** Enroulement : il s'enroule sur lui-même, une spirale le serre, puis trois forces montent. */
        COIL(0xB8F07A, 0xFFD060),
        /** Ténacité : il serre les dents, une aura rouge le tient debout. */
        ENDURE(0xFF6A3A, 0xFFD080),
        /** Cognobidon : il tambourine sur son ventre, puis sa force monte au plus haut. */
        BELLY_DRUM(0xFF4A3A, 0xFFD070),
        /** Grondement : il hurle vers le ciel, des ondes montent, sa force monte. */
        HOWL(0xFFA060, 0xFFF0D0),
        /** Aiguisage : il se fait les griffes, des éclats jaillissent, sa force et sa précision montent. */
        HONE_CLAWS(0x9A70E0, 0xFFFFFF),
        /** Rengorgement : il se ramasse puis se gonfle, une aura rouge et rose monte. */
        WORK_UP(0xFF6A3A, 0xFF80D0),
        /** Affilage : il se concentre, une mire rouge se resserre sur lui, ses yeux brillent. */
        LASER_FOCUS(0xFF3040, 0xFFFFFF),
        /** Danse Draco : il danse en tournant, des flammes de dragon montent en spirale, son attaque et sa vitesse montent. */
        DRAGON_DANCE(0x9A6CFF, 0xFF6048),
        /** Papillodanse : il danse en tournant, des écailles brillantes montent autour de lui. */
        QUIVER_DANCE(0xC8A0FF, 0xFFD0F0),
        /** Méditation : il se concentre, une lueur bleue pâle l'entoure. */
        MEDITATE(0x9CC8FF, 0xFFFFFF),
        /** Acupression : des points de lumière dorée s'allument sur lui. */
        ACUPRESSURE(0xFFE070, 0xFF9070),
        /** Force Cosmique : des étoiles descendent du ciel et se fondent en lui. */
        COSMIC_POWER(0x8060E0, 0xFFF0A0),
        /** Astuce Force : son attaque et sa défense s'échangent, une lueur orange et bleue. */
        POWER_TRICK(0xFF9050, 0x70A8FF),
        /** Camouflage : il prend la couleur du terrain. */
        CAMOUFLAGE(0x90C060, 0xE8D8A0),
        /** Chgt Vitesse : ses engrenages tournent plus vite. */
        SHIFT_GEAR(0xB8C0D0, 0xFFE070),
        /** Conversion : il change de type, des couleurs défilent. */
        CONVERSION(0x70D0FF, 0xFF80C0),
        /** Lumiqueue : sa queue brille d'une lumière jaune. */
        TAIL_GLOW(0xFFE860, 0xFFFFFF),
        /** Ranger : il fait place nette, une lueur claire. */
        TIDY_UP(0xC8F0FF, 0xFFFFFF),
        /** Géo-Contrôle : la lumière de la terre monte en lui, aux couleurs de l'arc-en-ciel. */
        GEOMANCY(0x90F0C8, 0xFF98E0),
        /** Trempette : il saute sur place en s'agitant, l'eau gicle. Rien ne se passe. */
        SPLASH(0x9CD8FF, 0xFFFFFF),
        /** Métronome : il lève la main et l'agite comme une aiguille, des notes sortent, puis un éclair. */
        METRONOME(0xFFFFFF, 0xFFE070);

        private final int tint;
        private final int second;

        Style(int tint, int second) {
            this.tint = tint;
            this.second = second;
        }
    }

    private final Style style;
    private boolean done;
    /** Le sol réagit à sa force qui monte : fleurs, ombre, flammes, blocs qui flottent, sol qui cède. */
    private final Garden garden = new Garden();
    private Spread spread;
    private Crater crater;
    private boolean grounded;
    /** Cognobidon : le dernier coup déjà frappé. */
    private int drums = -1;
    /** Trempette : le dernier saut déjà retombé. */
    private int hops;
    /** Métronome : le dernier battement déjà joué. */
    private int beats = -1;

    MindAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        return charge + SHOW;
    }

    private double shown(float time) {
        return pulse(time, 0.3, 0.3, end(), 0.35);
    }

    /** Sa force monte : le sol autour de lui en garde la marque. */
    private void ground(float time) {
        Vec3 feet = body(attacker, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double inner = girth(attacker) * 0.5 + 0.1;
        double wide = girth(attacker) * 0.6 + 1.3 * Math.min(1.4, breath);
        float gone = end() - 0.25F;
        int life = (int) (20 * (gone - time));
        switch (style) {
            case CURSE, NASTY_PLOT -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, gone, 0.07).thin(random, style == Style.CURSE ? 0.75 : 0.6);
            case DRAGON_DANCE -> fires(Ink.DRAGON_FLAME, floor, wide, 10);
            case QUIVER_DANCE -> spread = new Spread(level, random, floor, wide, Spread.petals(), time, gone, 0.06).thin(random, 0.6).above();
            case COSMIC_POWER -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState()}, time, gone, 0.07).thin(random, 0.5);
            case GEOMANCY -> garden.sprout(level, random, floor, inner, wide + 0.6, 14, Garden.MEADOW, 1.0 * Math.min(1.4, breath), time, 0.45F, gone);
            case SPLASH -> add(new Mark(level, Ink.PUDDLE, null, floor, inner + 0.9 * breath, 4, life));
            case TAIL_GLOW, SHIFT_GEAR -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, floor, inner + 0.6 * breath, 3, life));
            case CALM_MIND, MEDITATE -> {
                // L'esprit clair : quelques cailloux flottent autour de lui
                crater = new Crater();
                for (int i = 0; i < 6; i++) {
                    double angle = i * Math.PI * 2 / 6 + between(-0.3, 0.3);
                    double out = inner + 0.5 + between(0, 0.9) * Math.min(1.3, breath);
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    crater.levitate(level, random, spot, between(0.5, 1.0) * Math.min(1.3, breath), time + (float) between(0.1, 0.3), gone - (float) between(0, 0.1));
                }
            }
            // Sa force pèse sur le sol : il cède et se fend
            case BELLY_DRUM, ENDURE, SLACK_OFF -> {
                crater = new Crater(level, random, floor, inner, inner + 1.2 * Math.min(1.3, breath), 0.7, time, 0.6F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 0.9 * breath, 4, life));
            }
            case SWORDS_DANCE, HONE_CLAWS, WORK_UP, HOWL, COIL -> add(new Mark(level, Ink.CRACK, null, floor, inner + 0.8 * breath, 4, life));
            default -> { }
        }
    }

    /** Paresse : combien il est couché, de 0 à 1. */
    private double lying(float time) {
        return pulse(time, 0.3, 0.35, end() - 0.2, 0.3);
    }

    /** Danse Lames : quand les épées se rejoignent. */
    private float meet() {
        return charge + 0.55F;
    }

    @Override
    protected void tick(float time) {
        if (lead && !grounded && time > charge) {
            grounded = true;
            ground(time);
        }
        double shown = shown(time);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        double angle = between(0, Math.PI * 2);
        Vec3 around = feet.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        switch (style) {
            case CALM_MIND, MEDITATE, ACUPRESSURE, COSMIC_POWER, POWER_TRICK, CAMOUFLAGE, SHIFT_GEAR, CONVERSION, TAIL_GLOW, TIDY_UP, GEOMANCY -> {
                if (style == Style.COSMIC_POWER && random.nextInt(2) == 0) {
                    // Des étoiles tombent du ciel sur lui
                    Vec3 sky = body(attacker, 1).add(anywhere(-1).multiply(1, 0, 1).scale(far * 1.5)).add(0, 2.5 * breath, 0);
                    add(Bit.sprite(Ink.STAR, sky, 16, random).speed(body(attacker, 0.6).subtract(sky).scale(1 / 16.0)).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.3 * breath, 0.1));
                }
                if (style == Style.ACUPRESSURE && random.nextInt(3) == 0) {
                    add(Bit.sprite(Ink.FLASH, body(attacker, between(0.2, 0.9)).add(anywhere(-1).scale(far * 0.6)), 10, random).color(style.second, 1).size(0.4 * breath, 0.05));
                }
                Nudge.move(attacker, new Vec3(0, 0.25 * breath * shown * (1 + 0.15 * Math.sin(time * 3)), 0));
                Vec3 head = body(attacker, 0.9);
                Vec3 away = anywhere(-0.5).scale(between(1.2, 2) * breath);
                add(Bit.sprite(Ink.SPARK, head.add(away), 14, random).speed(away.scale(-1 / 14.5)).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.3 * breath, 0.1));
            }
            case NASTY_PLOT -> {
                Nudge.tilt(attacker, side, -10 * shown);
                if (random.nextInt(2) == 0) {
                    add(smoke(Look.DARK, top().add(anywhere(-0.2).scale(0.3 * breath)), 18).speed(new Vec3(0, 0.05, 0)).size(0.3 * breath, 0.8 * breath));
                }
            }
            case CURSE -> {
                Nudge.swell(attacker, 0.06 * shown, -0.08 * shown);
                if (random.nextInt(3) == 0) {
                    add(Bit.fire(Ink.GHOST_FLAME, around, random.nextInt(14, 22), random).color(0xD0A0FF, 1).size(between(0.4, 0.7) * breath, 0.15 * breath));
                }
                // D'abord sa vitesse tombe, puis son attaque et sa défense montent
                boolean falling = time < charge + 0.3F;
                Vec3 spot = around.add(0, (falling ? between(0.7, 1.1) : between(0, 0.3)) * attacker.getBbHeight(), 0);
                add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, falling ? -0.06 : 0.07, 0)).color(falling ? 0x80B0FF : style.second, 1).size(0.32 * breath, 0.1));
                if (!done && !falling) {
                    done = true;
                    Shake.at(feet, 0.5);
                    burst(body(attacker, 0.6), style.tint, 1.2 * breath);
                }
            }
            case SLACK_OFF -> {
                double lie = lying(time);
                Nudge.tilt(attacker, forward, 75 * lie);
                Nudge.move(attacker, new Vec3(0, -Math.max(0, attacker.getBbHeight() - attacker.getBbWidth()) * 0.4 * lie, 0));
                Nudge.swell(attacker, 0.04 * Math.sin(time * 4) * lie, 0.04 * Math.sin(time * 4) * lie);
                if (time > charge - 0.2F) {
                    add(Bit.sprite(Ink.SPARK, around.add(0, between(0, 0.5) * attacker.getBbHeight(), 0), 18, random).speed(new Vec3(0, 0.05, 0)).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.38 * breath, 0.12));
                }
            }
            case COIL -> {
                // Il se ramasse et tourne lentement sur lui-même
                Nudge.swell(attacker, 0.08 * shown, -0.12 * shown);
                Nudge.turn(attacker, 360 * ease((time - 0.3) / (charge + 0.3)));
                if (!done && time >= charge + 0.3F) {
                    done = true;
                    Shake.at(feet, 0.4);
                    burst(body(attacker, 0.5), style.tint, 1.1 * breath);
                }
            }
            case ENDURE -> {
                // Il se raidit et tremble sous l'effort
                Nudge.swell(attacker, 0.06 * shown, -0.1 * shown);
                Nudge.move(attacker, side.scale(0.025 * breath * Math.sin(time * 70) * shown));
                if (!done && time >= charge) {
                    done = true;
                    Shake.at(feet, 0.7);
                    burst(body(attacker, 0.6), style.tint, 1.3 * breath);
                }
                if (time > charge && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, around.add(0, between(0, 0.4) * attacker.getBbHeight(), 0), 14, random).speed(new Vec3(0, 0.07, 0)).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.32 * breath, 0.1));
                }
            }
            case BELLY_DRUM -> {
                // Quatre coups sur le ventre
                double beat = (time - 0.3) / 0.18;
                int count = (int) Math.floor(beat);
                if (beat > 0 && count < 4) {
                    double blow = 1 - (beat - count);
                    Nudge.swell(attacker, 0.12 * blow * blow, -0.05 * blow * blow);
                    if (count > drums) {
                        drums = count;
                        Vec3 belly = body(attacker, 0.4).add(forward.scale(attacker.getBbWidth() * 0.5));
                        Shake.at(feet, 0.45);
                        add(Bit.sprite(Ink.RING, belly, 7, random).color(style.second, 1).size(0.4 * breath, 1.6 * breath));
                        add(Bit.sprite(Ink.FLASH, belly, 4, random).color(0xFFFFFF, 1).size(0.9 * breath, 0.2));
                    }
                }
                if (!done && time >= charge) {
                    done = true;
                    Shake.at(feet, 0.9);
                    burst(body(attacker, 0.6), style.tint, 1.5 * breath);
                }
            }
            case HOWL -> {
                // La tête vers le ciel
                Nudge.tilt(attacker, side, 25 * shown);
                if (time > 0.35F && time < charge + 0.4F && random.nextInt(2) == 0) {
                    add(smoke(Look.NORMAL, mouth(), 10).speed(forward.scale(0.02).add(0, 0.06, 0)).color(0xFFFFFF, 0.5).size(0.2 * breath, 0.5 * breath));
                }
                if (!done && time >= charge) {
                    done = true;
                    burst(body(attacker, 0.6), style.tint, 1.2 * breath);
                }
            }
            case HONE_CLAWS -> {
                // Il frotte ses griffes, des éclats jaillissent
                Nudge.tilt(attacker, side, -8 * shown);
                if (time > 0.3F && time < charge + 0.5F && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, claw(time), 8, random).speed(anywhere(-0.3).scale(0.12)).color(random.nextBoolean() ? 0xFFFFFF : style.tint, 1).size(0.3 * breath, 0.06));
                }
                if (!done && time >= charge) {
                    done = true;
                    Shake.at(feet, 0.4);
                    burst(body(attacker, 0.6), style.tint, 1.1 * breath);
                }
                if (time > charge) {
                    add(Bit.sprite(Ink.SPARK, around.add(0, between(0, 0.4) * attacker.getBbHeight(), 0), 14, random).speed(new Vec3(0, 0.07, 0)).color(random.nextBoolean() ? 0xFF6048 : style.second, 1).size(0.3 * breath, 0.1));
                }
            }
            case WORK_UP -> {
                // Il se ramasse, puis se gonfle d'un coup
                double low = pulse(time, 0.3, 0.4, charge, 0.05);
                double big = pulse(time, charge, 0.08, end(), 0.4);
                Nudge.swell(attacker, 0.06 * low + 0.08 * big, -0.1 * low + 0.1 * big);
                if (low > 0.5) {
                    Nudge.move(attacker, side.scale(0.02 * breath * Math.sin(time * 60)));
                }
                if (!done && time >= charge) {
                    done = true;
                    Shake.at(feet, 0.6);
                    burst(body(attacker, 0.6), style.tint, 1.3 * breath);
                    add(Bit.sprite(Ink.RING, body(attacker, 0.5), 9, random).color(0xFFD0B0, 1).size(girth(attacker), girth(attacker) * 3));
                }
                if (time > charge && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, around.add(0, between(0, 0.4) * attacker.getBbHeight(), 0), 14, random).speed(new Vec3(0, 0.07, 0)).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.32 * breath, 0.1));
                }
            }
            case DRAGON_DANCE, QUIVER_DANCE -> {
                // Il danse en tournant, des flammes de dragon (ou des écailles brillantes) montent autour de lui
                Nudge.turn(attacker, 720 * ease((time - 0.3) / (charge - 0.1)));
                if (style == Style.QUIVER_DANCE && time > 0.3F && time < charge + 0.4F) {
                    double turn = time * 12;
                    Vec3 spot = feet.add(Math.cos(turn) * far * 1.1, between(0, 0.6) * attacker.getBbHeight(), Math.sin(turn) * far * 1.1);
                    add(Bit.sprite(Ink.SPARK, spot, random.nextInt(14, 22), random).speed(new Vec3(0, 0.06, 0)).whirl(feet, 0.3).color(random.nextBoolean() ? style.tint : style.second, 1).size(0.3 * breath, 0.08));
                } else if (time > 0.3F && time < charge + 0.4F) {
                    double turn = time * 12;
                    Vec3 spot = feet.add(Math.cos(turn) * far * 1.1, between(0, 0.3) * attacker.getBbHeight(), Math.sin(turn) * far * 1.1);
                    add(Bit.fire(Ink.DRAGON_FLAME, spot, random.nextInt(12, 18), random).speed(new Vec3(0, 0.08, 0)).whirl(feet, 0.3).size(0.5 * breath, 0.15 * breath));
                }
                if (!done && time >= charge + 0.2F) {
                    done = true;
                    Shake.at(feet, 0.6);
                    burst(body(attacker, 0.6), style.tint, 1.3 * breath);
                }
            }
            case SPLASH -> {
                // Il saute et se tortille : rien ne se passe
                double hopping = pulse(time, 0.2, 0.05, end() - 0.2, 0.1);
                double phase = (time - 0.2) * 2.6;
                Nudge.move(attacker, new Vec3(0, 0.45 * breath * Math.abs(Math.sin(Math.PI * phase)) * hopping, 0));
                Nudge.tilt(attacker, forward, 25 * Math.sin(Math.PI * phase * 2) * hopping);
                int landed = (int) Math.floor(phase);
                if (hopping > 0.5 && landed > hops) {
                    hops = landed;
                    Vec3 ground = feet.add(0, 0.1, 0);
                    for (int i = 0; i < 8; i++) {
                        double turn = Math.PI * 2 * i / 8;
                        Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
                        add(Bit.cube(Ink.WATER_CUBE, ground, random.nextInt(14, 22), random).speed(out.scale(0.07 * breath).add(0, 0.16 * breath, 0)).fall(0.03, 0.97).floor(feet.y + 0.04).lit().size(0.12 * breath, 0.05));
                    }
                    add(puff(Look.WATER, ground, 10).speed(new Vec3(0, 0.03, 0)).size(0.5 * breath, 0.2 * breath));
                }
            }
            case METRONOME -> {
                // Une note à chaque battement
                int beat = (int) Math.floor((time - 0.3) * 2.5);
                if (time > 0.3F && beat > beats && time < charge + 0.6F) {
                    beats = beat;
                    add(Bit.sprite(Ink.NOTE, metronome(time), 18, random).speed(new Vec3(0, 0.05, 0).add(side.scale(0.03 * (beat % 2 == 0 ? 1 : -1)))).color(0xFFFFFF, 1).size(0.3 * breath, 0.1));
                }
                if (!done && time >= charge + 0.6F) {
                    done = true;
                    burst(metronome(time), style.second, 1.1 * breath);
                }
            }
            case LASER_FOCUS -> {
                // Il se penche en avant, immobile
                Nudge.tilt(attacker, side, -8 * shown);
                if (!done && time >= charge) {
                    done = true;
                    burst(body(attacker, 0.85).add(forward.scale(girth(attacker) * 0.6)), style.tint, 0.9 * breath);
                }
            }
            case SWORDS_DANCE -> {
                // Il danse : deux tours sur lui-même
                Nudge.turn(attacker, 720 * ease((time - 0.3) / (meet() - 0.3)));
                if (!done && time >= meet()) {
                    done = true;
                    Shake.at(feet, 0.6);
                    burst(top().add(0, 1.2 * breath, 0), 0xFFFFFF, 0.8 * breath);
                }
            }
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
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker);
        switch (style) {
            case CALM_MIND, MEDITATE, ACUPRESSURE, COSMIC_POWER, POWER_TRICK, CAMOUFLAGE, SHIFT_GEAR, CONVERSION, TAIL_GLOW, TIDY_UP, GEOMANCY -> calm(brush, time, shown, feet, far);
            case NASTY_PLOT -> plot(brush, time, shown, feet, far);
            case CURSE -> {
                aura(brush, style.tint, shown, time);
                for (int i = 0; i < 4; i++) {
                    double angle = time * 2 + i * Math.PI / 2;
                    Vec3 base = feet.add(Math.cos(angle) * far * 1.1, 0.05, Math.sin(angle) * far * 1.1);
                    double size = (0.7 + 0.1 * Math.sin(time * 9 + i)) * breath * shown;
                    brush.bright().color(0xE0C0FF, 0.9).crossed(Ink.GHOST_FLAME, (int) (time * 14) + i, base, base.add(0, size * 1.3, 0), size, angle);
                }
                boolean falling = time < charge + 0.3F;
                for (int i = 0; i < 3; i++) {
                    double rise = (time * 1.4 + i / 3.0) % 1;
                    double at = falling ? 1 - rise : rise;
                    brush.bright().color(falling ? 0x80B0FF : style.second, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, at * attacker.getBbHeight() * 1.2, 0), far, far, 0.14 * breath, 5, time);
                }
            }
            case SLACK_OFF -> {
                double lie = lying(time);
                Vec3 middle = shown(attacker, 0.5, brush);
                brush.bright().color(style.tint, 0.45 * lie).sprite(Ink.GLOW, 0, middle, far * 3, 0);
                for (int i = 0; i < 3 && time > charge - 0.2F; i++) {
                    double rise = (time * 1.2 + i / 3.0) % 1;
                    brush.color(i == 1 ? style.second : style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.1, 0), far * 1.1, far * 1.1, 0.14 * breath, 5, time);
                }
                // Il bâille : de petites bulles de sommeil montent
                Vec3 mouth = mouth();
                for (int i = 0; i < 3; i++) {
                    double rise = (time * 0.8 + i / 3.0) % 1;
                    Vec3 at = brush.closer(mouth.add(0, rise * 1.2 * breath, 0).add(side.scale(0.3 * rise * breath)), 0.2);
                    brush.color(0xFFFFFF, lie * (1 - rise)).sprite(Ink.BUBBLE, 0, at, (0.15 + 0.3 * rise) * breath, 0);
                }
            }
            case SWORDS_DANCE -> swords(brush, time, shown, feet, far);
            case COIL -> coil(brush, time, shown, feet, far);
            case BELLY_DRUM -> {
                double after = pulse(time, charge, 0.15, end(), 0.3);
                aura(brush, style.tint, after, time);
                for (int i = 0; i < 3 && after > 0; i++) {
                    double rise = (time * 1.8 + i / 3.0) % 1;
                    brush.bright().color(i == 1 ? style.second : style.tint, 0.9 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.16 * breath, 5, time);
                }
            }
            case HOWL -> howl(brush, time, feet, far);
            case HONE_CLAWS -> {
                aura(brush, style.tint, shown * 0.7, time);
                // Ses griffes brillent à chaque coup
                if (time > 0.3F && time < charge + 0.5F) {
                    double scrape = Math.abs(Math.sin(time * 14));
                    Vec3 claw = brush.closer(claw(time), 0.3);
                    brush.bright().color(0xFFFFFF, 0.9 * scrape).sprite(Ink.SLASH, 0, claw, 0.9 * breath, time * 14);
                    brush.color(style.tint, 0.6 * scrape).sprite(Ink.GLOW, 0, claw, 0.8 * breath, 0);
                }
                for (int i = 0; i < 3 && time > charge; i++) {
                    double rise = (time * 1.5 + i / 3.0) % 1;
                    brush.bright().color(i == 1 ? 0xFFFFFF : 0xFF6048, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.2, 0), far, far, 0.14 * breath, 5, time);
                }
            }
            case LASER_FOCUS -> focus(brush, time, shown, feet, far);
            case DRAGON_DANCE, QUIVER_DANCE -> dance(brush, time, shown, feet, far);
            case METRONOME -> wag(brush, time, shown);
            case SPLASH -> {
            }
            case WORK_UP -> {
                double after = pulse(time, charge, 0.12, end(), 0.3);
                aura(brush, style.tint, Math.max(0.5 * shown, after), time);
                for (int i = 0; i < 4 && after > 0; i++) {
                    double rise = (time * 1.6 + i / 4.0) % 1;
                    brush.bright().color(i % 2 == 0 ? style.tint : style.second, 0.9 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.15 * breath, 5, time);
                }
            }
            case ENDURE -> {
                aura(brush, style.tint, shown, time);
                // Une coque rouge le protège un instant
                double shell = pulse(time, charge - 0.05, 0.08, charge + 0.55, 0.25);
                if (shell > 0) {
                    brush.bright().color(style.tint, 0.7 * shell).bubble(Ink.HEX, shown(attacker, 0.5, brush), far * 1.1, attacker.getBbHeight() * 0.6 + 0.3 * breath, shell, 4, time * 0.3);
                }
                for (int i = 0; i < 3 && time > charge; i++) {
                    double rise = (time * 1.5 + i / 3.0) % 1;
                    brush.color(i == 1 ? style.second : style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.2, 0), far, far, 0.14 * breath, 5, time);
                }
            }
        }
    }

    /** Aiguisage : la griffe qui frotte, d'un côté puis de l'autre. */
    private Vec3 claw(float time) {
        Vec3 hand = locator("hand_primary", "physical");
        Vec3 at = hand != null ? hand : body(attacker, 0.55).add(forward.scale(attacker.getBbWidth() * 0.5));
        return at.add(side.scale(0.25 * breath * Math.sin(time * 14)));
    }

    /** Grondement : des ondes montent de sa bouche vers le ciel, puis sa force monte. */
    private void howl(Brush brush, float time, Vec3 feet, double far) {
        Vec3 mouth = mouth();
        Vec3 up = forward.scale(0.5).add(0, 1, 0).normalize();
        Vec3 across = up.cross(side).normalize();
        double calling = pulse(time, 0.4, 0.1, charge + 0.5, 0.2);
        for (int i = 0; i < 4 && calling > 0; i++) {
            double grow = (time * 1.6 + i / 4.0) % 1;
            Vec3 at = mouth.add(up.scale(grow * 1.4 * breath));
            brush.bright().color(i % 2 == 0 ? 0xFFFFFF : style.tint, 0.9 * calling * (1 - grow)).hoop(Ink.BEAM, at, side, across, (0.12 + 0.6 * grow) * breath, 0.04 * breath, 1, time * 3);
        }
        double after = pulse(time, charge, 0.15, end(), 0.3);
        for (int i = 0; i < 2 && after > 0; i++) {
            double rise = (time * 1.6 + i / 2.0) % 1;
            brush.bright().color(style.tint, 0.85 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.2, 0), far, far, 0.14 * breath, 5, time);
        }
    }

    /** Enroulement : une spirale monte autour de lui en le serrant, puis l'attaque, la défense et la précision montent. */
    private void coil(Brush brush, float time, double shown, Vec3 feet, double far) {
        double tall = attacker.getBbHeight();
        double grown = ease((time - 0.3) / (charge - 0.1));
        double tight = ease((time - charge) / 0.3);
        int steps = 36;
        int count = Math.max(2, (int) (steps * grown) + 1);
        Vec3[] path = new Vec3[count];
        double[] radius = new double[count];
        for (int i = 0; i < count; i++) {
            double part = (double) i / steps;
            double angle = part * Math.PI * 2 * 2.5 - time * 3;
            double wide = far * (1.25 - 0.4 * tight) * (1 - 0.2 * part);
            path[i] = feet.add(Math.cos(angle) * wide, part * tall * 1.1, Math.sin(angle) * wide);
            radius[i] = 0.07 * breath * shown * (i == count - 1 ? 0.4 : 1);
        }
        brush.bright().color(style.tint, 0.9 * shown).tube(Ink.BEAM, path, radius, 6, 0.8, -time * 4);
        for (int i = 0; i < count; i++) {
            radius[i] *= 2.6;
        }
        brush.color(style.tint, 0.45 * shown).tube(Ink.HALO, path, radius, 6, 1.6, -time * 3);
        // Trois forces montent : l'attaque, la défense, la précision
        double after = pulse(time, charge + 0.3, 0.15, end(), 0.3);
        int[] colors = {0xFF6048, 0x60A0FF, style.second};
        for (int i = 0; i < 3 && after > 0; i++) {
            double rise = (time * 1.7 + i / 3.0) % 1;
            brush.color(colors[i], 0.9 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * tall * 1.3, 0), far, far, 0.14 * breath, 5, time);
        }
    }

    /** Métronome : sa main levée, qui va de gauche à droite comme une aiguille. */
    private Vec3 metronome(float time) {
        double swing = Math.sin((time - 0.3) * Math.PI * 2.5) * pulse(time, 0.3, 0.1, charge + 0.6, 0.1);
        return body(attacker, 1).add(0, 0.35 * breath, 0).add(forward.scale(girth(attacker) * 0.3)).add(side.scale(0.35 * breath * swing));
    }

    private void wag(Brush brush, float time, double shown) {
        Vec3 hand = brush.closer(metronome(time), 0.2 * breath);
        double swing = Math.sin((time - 0.3) * Math.PI * 2.5);
        Vec3 up = new Vec3(0, 1, 0).add(side.scale(0.5 * swing)).normalize();
        brush.bright().color(style.second, 0.45 * shown).sprite(Ink.GLOW, 0, hand, 1.1 * breath, 0);
        Limb.HAND.draw(brush.litAt(hand), 0xF4F0FF, hand, forward.scale(-1), up, 0.45 * breath * shown);
        brush.bright();
        double flash = pulse(time, charge + 0.55, 0.05, charge + 0.85, 0.2);
        if (flash > 0) {
            brush.color(0xFFFFFF, flash).sprite(Ink.FLASH, 0, hand, 1.6 * breath * flash, time * 3);
        }
    }

    /** Danse Draco : une spirale de flammes de dragon monte autour de lui, puis son attaque et sa vitesse montent. */
    private void dance(Brush brush, float time, double shown, Vec3 feet, double far) {
        aura(brush, style.tint, 0.8 * shown, time);
        double tall = attacker.getBbHeight();
        double grown = ease((time - 0.3) / (charge - 0.1));
        int steps = 30;
        int count = Math.max(2, (int) (steps * grown) + 1);
        Vec3[] path = new Vec3[count];
        double[] radius = new double[count];
        for (int i = 0; i < count; i++) {
            double part = (double) i / steps;
            double turn = part * Math.PI * 2 * 2 + time * 6;
            double wide = far * (0.9 + 0.5 * part);
            path[i] = feet.add(Math.cos(turn) * wide, part * tall * 1.3, Math.sin(turn) * wide);
            radius[i] = 0.12 * breath * shown * (i == count - 1 ? 0.4 : 1);
        }
        if (style == Style.QUIVER_DANCE) {
            brush.bright().color(style.second, 0.85 * shown).tube(Ink.WIND, path, radius, 6, 1, -time * 4);
        } else {
            brush.bright().color(0xFFFFFF, 0.9 * shown).tube(Ink.DRAGON_STREAM, path, radius, 6, 1, -time * 4);
        }
        // Son attaque et sa vitesse montent
        double after = pulse(time, charge + 0.2, 0.15, end(), 0.3);
        int[] colors = {style.second, 0x60C8FF};
        for (int i = 0; i < 2 && after > 0; i++) {
            double rise = (time * 1.6 + i / 2.0) % 1;
            brush.color(colors[i], 0.9 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * tall * 1.3, 0), far, far, 0.14 * breath, 5, time);
        }
    }

    /** Affilage : des anneaux rouges se resserrent sur lui, une mire se pose sur sa tête, puis ses yeux brillent. */
    private void focus(Brush brush, float time, double shown, Vec3 feet, double far) {
        double tight = ease((time - 0.3) / (charge - 0.3));
        for (int i = 0; i < 3 && time < charge + 0.1F; i++) {
            double done = ((time - 0.3) * 1.4 + i / 3.0) % 1;
            if (done < 0) {
                continue;
            }
            double radius = far * (2.6 - 2.0 * done);
            brush.bright().color(style.tint, 0.8 * shown * done).band(Ink.BEAM, feet.add(0, attacker.getBbHeight() * (0.15 + 0.3 * i), 0), radius, radius, 0.05 * breath, 6, time);
        }
        // La mire : un cercle et quatre traits
        Vec3 head = brush.closer(shown(attacker, 0.85, brush), 0.5 * breath);
        Vec3 right = brush.slide(head, 1, 0).subtract(head);
        Vec3 up = brush.slide(head, 0, 1).subtract(head);
        double size = (1.5 - 0.8 * tight) * breath;
        double aim = pulse(time, 0.3, 0.2, charge + 0.4, 0.2);
        if (aim > 0) {
            brush.bright().color(style.tint, 0.9 * aim).hoop(Ink.BEAM, head, right, up, size * 0.6, 0.03 * breath, 1, time * 2);
            for (int k = 0; k < 4; k++) {
                Vec3 way = k % 2 == 0 ? right.scale(k == 0 ? 1 : -1) : up.scale(k == 1 ? 1 : -1);
                brush.color(style.tint, 0.95 * aim).streak(Ink.BEAM, head.add(way.scale(size * 0.4)), head.add(way.scale(size)), 0.05 * breath);
            }
        }
        // Ses yeux brillent
        double glint = pulse(time, charge - 0.1, 0.05, charge + 0.4, 0.15);
        if (glint > 0) {
            brush.color(0xFFFFFF, glint).sprite(Ink.FLASH, 0, head, 1.1 * breath * glint, time * 4);
            brush.color(style.tint, 0.6 * glint).sprite(Ink.GLOW, 0, head, 1.6 * breath, 0);
        }
        double after = pulse(time, charge, 0.15, end(), 0.3);
        for (int i = 0; i < 2 && after > 0; i++) {
            double rise = (time * 1.6 + i / 2.0) % 1;
            brush.color(style.tint, 0.85 * after * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.2, 0), far, far, 0.12 * breath, 5, time);
        }
    }

    /** Plénitude : des ondes calmes partent de sa tête, roses puis bleues. */
    private void calm(Brush brush, float time, double shown, Vec3 feet, double far) {
        Vec3 head = shown(attacker, 0.9, brush);
        brush.bright().color(style.tint, 0.35 * shown).sprite(Ink.GLOW, 0, shown(attacker, 0.5, brush), far * 3.2, 0);
        brush.color(0xFFFFFF, 0.6 * shown).sprite(Ink.GLOW, 0, brush.closer(head, 0.3 * breath), 1.1 * breath, 0);
        for (int i = 0; i < 4; i++) {
            double done = (time * 0.9 + i / 4.0) % 1;
            double radius = far * (0.4 + 1.9 * done);
            brush.color(i % 2 == 0 ? style.tint : style.second, 0.9 * shown * (1 - done)).band(Ink.BEAM, head.add(0, -0.03, 0), radius, radius * 1.05, 0.07 * breath, 6, time * 0.5);
        }
        for (int i = 0; i < 3; i++) {
            double rise = (time * 1.1 + i / 3.0) % 1;
            brush.color(i % 2 == 0 ? style.tint : style.second, 0.8 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.12 * breath, 5, time);
        }
    }

    /** Machination : il pense à un mauvais coup. Un nuage noir au-dessus de lui, et ses yeux luisent. */
    private void plot(Brush brush, float time, double shown, Vec3 feet, double far) {
        Vec3 head = shown(attacker, 1, brush);
        Vec3 cloud = head.add(0, 0.9 * breath, 0);
        // Les petites bulles de pensée, puis le nuage
        for (int i = 0; i < 2; i++) {
            Vec3 at = brush.closer(head.lerp(cloud, 0.3 + 0.3 * i), 0.2);
            brush.color(0x3A2458, 0.9 * shown).sprite(Ink.PUFF, 0, at, (0.18 + 0.12 * i) * breath * shown, 0);
        }
        for (int i = 0; i < 4; i++) {
            Vec3 at = brush.slide(cloud, (i - 1.5) * 0.32 * breath, (i % 2) * 0.15 * breath + 0.04 * Math.sin(time * 3 + i) * breath);
            brush.color(0x2A1840, 0.92 * shown).sprite(Ink.PUFF, i % 3, brush.closer(at, 0.1 * i), 0.75 * breath * shown, (float) (time * 0.4 + i));
        }
        double twinkle = Math.max(0, Math.sin(time * 7));
        brush.bright().color(style.second, 0.9 * shown * twinkle).sprite(Ink.FLASH, 0, brush.closer(cloud, 0.6), 0.7 * breath * twinkle, time * 2);
        // Un regard rouge, deux fois
        double glint = pulse(time, charge - 0.25, 0.06, charge, 0.12) + pulse(time, charge + 0.35, 0.06, charge + 0.6, 0.12);
        Vec3 face = brush.closer(shown(attacker, 0.85, brush), 0.5 * breath);
        brush.color(style.second, glint).sprite(Ink.FLASH, 0, face, 1.3 * breath * glint, time * 4);
        // Son attaque spéciale monte beaucoup : deux vagues d'anneaux
        for (int i = 0; i < 4 && time > charge; i++) {
            double rise = (time * 1.6 + i / 4.0) % 1;
            brush.color(style.tint, 0.85 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.14 * breath, 5, time);
        }
    }

    /** Danse Lames : six épées tournent autour de lui, montent et se croisent au-dessus de sa tête, puis éclatent. */
    private void swords(Brush brush, float time, double shown, Vec3 feet, double far) {
        double size = 0.42 * breath;
        double radius = far * 1.3 + 0.4;
        double rise = ease((time - charge - 0.1) / (meet() - charge - 0.1));
        double gone = ease((time - meet()) / 0.2);
        double tall = attacker.getBbHeight();
        for (int k = 0; k < SWORDS && gone < 1; k++) {
            double come = ease((time - 0.3 - k * 0.07) / 0.15);
            if (come <= 0) {
                continue;
            }
            double angle = time * 5 + k * Math.PI * 2 / SWORDS;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double far2 = radius * (1 - 0.75 * rise);
            Vec3 center = feet.add(out.scale(far2)).add(0, tall * 0.55 + (tall * 0.6 + 1.2 * breath) * rise, 0);
            // En montant, les pointes se penchent vers le milieu
            double lean = 0.9 * rise;
            Vec3 up = new Vec3(0, Math.cos(lean), 0).subtract(out.scale(Math.sin(lean)));
            Vec3 front = out.scale(Math.cos(lean)).add(0, Math.sin(lean), 0);
            double scale = size * come * (1 - gone) * (1 + 0.2 * rise);
            brush.bright().color(style.tint, 0.35 * come).sprite(Ink.GLOW, 0, center, scale * 3, 0);
            Limb.SWORD.draw(brush.bright(), style.tint, center, front, up, scale);
        }
        double flash = pulse(time, meet() - 0.05, 0.06, meet() + 0.3, 0.15);
        Vec3 top = shown(attacker, 1, brush).add(0, 1.2 * breath, 0);
        if (flash > 0) {
            brush.bright().color(0xFFFFFF, flash).sprite(Ink.FLASH, 0, brush.closer(top, 0.4), 1.1 * breath * flash, (float) time * 3);
        }
        // Son attaque monte beaucoup
        double after = pulse(time, meet(), 0.15, end(), 0.3);
        for (int i = 0; i < 4 && after > 0; i++) {
            double ring = (time * 1.8 + i / 4.0) % 1;
            brush.bright().color(style.second, 0.9 * after * (1 - ring)).band(Ink.BEAM, feet.add(0, ring * tall * 1.3, 0), far, far, 0.15 * breath, 5, time);
        }
    }
}
