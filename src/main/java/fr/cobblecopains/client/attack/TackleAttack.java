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
        /** Il serre les dents et fonce, rouge de colère. */
        FACADE(Look.NORMAL, Ink.WIND, 0xFFC890, 1.7),
        /** Il fonce tête baissée, la terre vole sous ses pas. Sa défense baisse ensuite. */
        HEADLONG_RUSH(Look.MUD, Ink.MUD_STREAM, 0xFFFFFF, 2),
        /** Un jet d'eau le propulse. */
        AQUA_JET(Look.WATER, Ink.STREAM, 0xFFFFFF, 1.3),
        /** Il tourne sur lui-même comme une vrille. */
        DRILL_PECK(Look.WIND, Ink.WIND, 0xFFFFFF, 1.5),
        /** Tunnelier : il tourne sur lui-même comme une foreuse, la terre vole. */
        DRILL_RUN(Look.SAND, Ink.WIND, 0xE8D8B0, 1.5),
        /** Empal'Korne : sa corne tourne comme une foreuse. */
        HORN_DRILL(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1.6),
        /** Perce-Vrille : une foreuse encore plus grosse. */
        HYPER_DRILL(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1.8),
        /** Sprint Bouclier : il fonce derrière un bouclier psychique. */
        PSYSHIELD_BASH(Look.MAGIC, Ink.WIND, 0xFF90E0, 1.5),
        /** Retour : il fonce, plein d'affection. */
        RETURN(Look.NORMAL, Ink.WIND, 0xFFD8EC, 1.4),
        /** Frustration : il fonce, plein de rancune. */
        FRUSTRATION(Look.DARK, Ink.WIND, 0x9080B0, 1.4),
        /** Électrikipik : il fonce en piquant, plein d'électricité. */
        ZING_ZAP(Look.ELECTRIC, Ink.BEAM, 0xFFF080, 1.4),
        /** Prise de Bec : son bec chargé d'électricité. */
        BOLT_BEAK(Look.ELECTRIC, Ink.BEAM, 0xFFE860, 1.6),
        /** Vif Roc : une charge rapide, des cailloux volent. */
        ACCELEROCK(Look.ROCK, Ink.WIND, 0xE0D0B0, 1.2),
        /** Bec-Canon : son bec chauffé à blanc, il fonce dans les flammes. */
        BEAK_BLAST(Look.FIRE, Ink.FIRE_STREAM, 0xFFFFFF, 1.6),
        /** Sentier Fleuri : il fonce, des feuilles derrière lui. */
        TRAILBLAZE(Look.GRASS, Ink.WIND, 0xC8F08A, 1.3),
        /** Glissade Herbe : il glisse sur l'herbe, très vite. */
        GRASSY_GLIDE(Look.GRASS, Ink.WIND, 0xB0F070, 1.2),
        /** Colère Ardente : il fonce, rouge de colère. */
        TEMPER_FLARE(Look.FIRE, Ink.FIRE_STREAM, 0xFFFFFF, 1.5),
        /** Charge Supercellule : il s'abat sur la cible, plein d'électricité. */
        SUPERCELL_SLAM(Look.ELECTRIC, Ink.BEAM, 0xFFE860, 1.8),
        /** Escarmouche : il fonce dès son arrivée, une lueur verte. */
        FIRST_IMPRESSION(Look.BUG, Ink.WIND, 0xD8F8A0, 1.4),
        /** Ravage Rampant : il file au ras du sol comme un insecte. */
        SKITTER_SMACK(Look.BUG, Ink.WIND, 0xB0D070, 1.3),
        /** Bulldoboule : il roule sur la cible. */
        STEAMROLLER(Look.BUG, Ink.WIND, 0xC8E890, 1.4),
        /** Furie-Bond : il bondit sur la cible, une lueur verte d'insecte. */
        LUNGE(Look.BUG, Ink.WIND, 0xD8F8A0, 1.4),
        /** Il fait mine d'attaquer d'un côté, son double y reste, et il frappe de l'autre. */
        FEINT(Look.NORMAL, Ink.WIND, 0xEEE4FF, 1.1),
        /** Deux bonds, une pirouette, puis il retombe sur la cible. */
        ACROBATICS(Look.WIND, Ink.WIND, 0xE8F6FF, 1.3),
        /** Il fonce tête la première, le crâne dur comme la pierre. Il se blesse beaucoup. */
        HEAD_SMASH(Look.ROCK, Ink.WIND, 0xE8D8B8, 2.2),
        /** Il venge un allié : une aura de colère, puis deux grands coups croisés. */
        RETALIATE(Look.NORMAL, Ink.WIND, 0xFFD8B8, 1.8),
        /** Feinte : il disparaît dans l'ombre et frappe de près sans qu'on le voie venir. */
        FEINT_ATTACK(Look.DARK, Ink.WIND, 0x9080B0, 1.4),
        /** Ombre Portée : il se glisse au ras du sol comme une ombre, et l'ombre frappe. */
        SHADOW_SNEAK(Look.GHOST, Ink.WIND, 0x7060B0, 1.3),
        /** Étonnement : il bondit, et un visage d'ombre surgit devant la cible. */
        ASTONISH(Look.GHOST, Ink.WIND, 0xC0A0FF, 0.9),
        /** Demi-Tour : il frappe et repart en salto. */
        U_TURN(Look.BUG, Ink.WIND, 0xC8F070, 1.3),
        /** Dark Lariat : il fonce en tournant, les bras tendus. */
        DARKEST_LARIAT(Look.DARK, Ink.DARK_STREAM, 0xFF6048, 1.7),
        /** Hantise : il sort de nulle part et frappe. */
        PHANTOM_FORCE(Look.GHOST, Ink.WIND, 0x9070D0, 1.6),
        /** Coup d'Boule : il fonce tête la première. */
        HEADBUTT(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1.3),
        /** Aqua-Brèche : il fonce couvert d'eau, qui éclate sur la cible. */
        LIQUIDATION(Look.WATER, Ink.STREAM, 0xBCE8FF, 1.6),
        /** Câlinerie : il se jette sur elle, et tout se perd dans un nuage de bagarre, plein de cœurs et d'étoiles. */
        PLAY_ROUGH(Look.NORMAL, Ink.WIND, 0xFFD0E8, 1.4),
        /** Danse Aquatique : il danse en tournant dans l'eau, puis frappe. */
        AQUA_STEP(Look.WATER, Ink.STREAM, 0xFFFFFF, 1.5),
        /** Étincelle : il fonce couvert d'éclairs. */
        SPARK(Look.ELECTRIC, Ink.BEAM, 0xFFE860, 1.3),
        /** Éclair Fou : il fonce dans une boule d'éclairs, l'impact tonne et l'électricité lui revient dessus. */
        WILD_CHARGE(Look.ELECTRIC, Ink.BEAM, 0xFFF080, 1.7),
        /** Frotte-Frimousse : il se jette sur la cible et frotte ses joues électriques contre elle. */
        NUZZLE(Look.ELECTRIC, Ink.WIND, 0xFFF4B0, 0.8),
        /** Vitesse Extrême : plus vite que Vive-Attaque, en zigzag, cinq traits de lumière derrière lui. */
        EXTREME_SPEED(Look.NORMAL, Ink.WIND, 0xFFF4D0, 1.4),
        /** Tout ou Rien : il brûle toutes ses forces dans une aura rouge et fonce. */
        FINAL_GAMBIT(Look.RAGE, Ink.WIND, 0xFF7058, 2.1),
        /** Draco-Charge : il fonce dans une aura de dragon. */
        DRAGON_RUSH(Look.DRAGON, Ink.DRAGON_STREAM, 0xFFFFFF, 2),
        /** Cascade : il fonce enveloppé d'eau, une chute d'eau s'abat sur la cible. */
        WATERFALL(Look.WATER, Ink.STREAM, 0xFFFFFF, 1.7),
        /** Cavalerie Lourde : il charge en martelant le sol, la terre gicle sous ses pas. */
        HIGH_HORSEPOWER(Look.MUD, Ink.MUD_STREAM, 0xFFFFFF, 1.9),
        /** Dernier Recours : il met toutes ses forces dans une charge dorée, pleine d'étoiles. */
        LAST_RESORT(Look.STAR, Ink.BEAM, 0xFFE878, 2.1),
        /** Implore : il s'approche tout mignon, des cœurs autour de lui, et lui prend son objet. */
        COVET(Look.NORMAL, Ink.WIND, 0xFFD8EC, 1.1),
        /** Tête de Fer : la tête en avant, durcie comme du métal. */
        IRON_HEAD(Look.STEEL, Ink.WIND, 0xD8E4F4, 1.8),
        /** Psykoud'Boul : la tête en avant, entourée d'anneaux de pensée roses. */
        ZEN_HEADBUTT(Look.MAGIC, Ink.WIND, 0xF4C0FF, 1.7),
        /** Piqué : enveloppé de lumière, il monte puis fond sur la cible, les ailes ouvertes. */
        SKY_ATTACK(Look.WIND, Ink.BEAM, 0xFFD070, 2.4);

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
    /** Grand spectacle des charges puissantes : le temps que le choc se calme. */
    private static final float AFTER = 0.8F;
    /** Le final du grand spectacle, ou null. */
    private final Finale finale;
    /** Tranche-Herbe, Glissade Herbe : l'herbe pousse sur son chemin. */
    private final Garden garden = new Garden();

    /** Les charges qui marquent le sol à l'impact. */
    private boolean dents() {
        return switch (style) {
            case TAKE_DOWN, SKULL_BASH, HEADBUTT, STEAMROLLER, DRAGON_RUSH, SUPERCELL_SLAM, PSYSHIELD_BASH, ACCELEROCK, DARKEST_LARIAT, SPARK -> true;
            default -> false;
        };
    }

    /** Les charges qui laissent une trace sur leur chemin : feu, herbe ou eau. */
    private boolean trail() {
        return style == Style.FLAME_CHARGE || style == Style.TEMPER_FLARE || style == Style.TRAILBLAZE || style == Style.GRASSY_GLIDE || style == Style.AQUA_STEP;
    }

    TackleAttack(Setup setup, Style style) {
        super(setup, style == Style.PLAY_ROUGH ? 0.6F : style == Style.NUZZLE ? 0.45F : 0.12F);
        this.style = style;
        this.finale = switch (style) {
            case FLARE_BLITZ -> new Finale(0x1E0800, 0xFF8030, 0xFFE8C8);
            case HEAD_SMASH -> new Finale(0x140C06, 0xFFB050, 0xFFF0D8);
            case SKY_ATTACK -> new Finale(0x0C1018, 0xFFD070, 0xFFF8E0);
            case DOUBLE_EDGE, LAST_RESORT -> new Finale(0x101014, 0xFFE8A0, 0xFFFFFF);
            case WAVE_CRASH -> new Finale(0x021020, 0x50B8FF, 0xE0F4FF);
            case HEADLONG_RUSH -> new Finale(0x140A04, 0xD89048, 0xFFE8C8);
            case PHANTOM_FORCE -> new Finale(0x0A0414, 0xA070FF, 0xF0E0FF);
            default -> null;
        };
    }

    @Override
    protected float end() {
        return super.end() + (finale != null ? AFTER : 0) + (style == Style.ZEN_HEADBUTT || style == Style.PLAY_ROUGH || style == Style.IRON_HEAD || style == Style.DRILL_RUN ? 0.9F : style == Style.WILD_CHARGE || style == Style.LIQUIDATION || style == Style.WATERFALL || style == Style.HIGH_HORSEPOWER || style == Style.AQUA_JET ? 0.6F : style == Style.SHADOW_SNEAK || style == Style.FEINT_ATTACK ? 0.9F : 0) + (dents() || trail() ? 0.6F : 0);
    }

    /** Psykoud'Boul : un bloc du sol qui lévite après le choc. */
    private record Lifted(net.minecraft.core.BlockPos pos, Vec3 center, double up, Vec3 axis, double spin, double delay) { }

    private final java.util.List<Lifted> lifted = new java.util.ArrayList<>();
    private float thought = -1;
    /** Tête de Fer : le sillon que creuse la cible en reculant. */
    private Crater furrow;
    /** Câlinerie : des pétales roses couvrent le sol autour de la bagarre. */
    private Spread petals;
    /** Éclair Fou : le sol qui se soulève sous le choc électrique. */
    private Crater blast;
    /** Aqua-Brèche, Cascade : la vague qui court dans le sol autour du choc. */
    private Crater wave;
    /** Ombre Portée, Feinte : l'ombre gagne le sol sous la cible. */
    private Spread shade;

    /** L'eau frappe : une flaque, et une vague dans le sol qui part de la cible. */
    private void splash(Vec3 ground) {
        wave = Crater.wave(level, random, ground, forward, girth(target) * 0.4, girth(target) * 0.6 + 2.4 * Math.min(1.4, power), 0.42 * Math.min(1.3, power), strike(), 0.08);
        add(new Mark(level, Ink.PUDDLE, null, ground, girth(target) * 0.6 + 1.0 * power, 4, 90));
    }

    /** Tête de Fer : repoussée, la cible laboure le sol derrière elle. */
    private void furrow(float at) {
        furrow = new Crater();
        Vec3 feet = body(target, 0);
        double length = 0.8 + 1.2 * Math.min(1.4, power);
        int count = Math.max(2, (int) (length / 0.5));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = feet.add(forward.scale(girth(target) * 0.3 + length * part));
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
            float born = at + 0.25F * (float) part;
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s);
                furrow.heave(level, random, spot.add(out.scale(girth(target) * 0.5 + between(0.1, 0.4))), out, between(0.4, 0.65) * Math.min(1.3, power), between(25, 40), born, born + 0.6F);
            }
        }
    }

    /** Psykoud'Boul : l'onde psychique soulève les blocs autour de la cible. */
    private void levitate(Vec3 at, float time) {
        thought = time;
        Vec3 ground = ground(at);
        double inner = girth(target) * 0.6 + 0.3;
        double outer = inner + 1.4 * Math.min(1.4, power);
        int range = (int) Math.ceil(outer + 1);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(ground.x) + x + 0.5;
                double cz = Math.floor(ground.z) + z + 0.5;
                double far = Math.hypot(cx - ground.x, cz - ground.z);
                double top = groundBelow(level, new Vec3(cx, ground.y + 2, cz));
                // Jamais entre la cible et l'attaquant, et pas tous : un sur deux environ
                Vec3 out = new Vec3(cx - ground.x, 0, cz - ground.z);
                if (far < inner || far > outer || Math.abs(top - ground.y) >= 2 || out.normalize().dot(forward) < -0.5 || random.nextInt(5) < 2) {
                    continue;
                }
                net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(cx, top - 0.01, cz);
                lifted.add(new Lifted(pos, Vec3.atCenterOf(pos), between(0.9, 1.8) * (1 - 0.3 * (far - inner) / (outer - inner)), anywhere(-1).normalize(), between(1.5, 3.5), (far - inner) / (outer - inner) * 0.12));
            }
        }
    }

    private boolean element() {
        return style.look != Look.NORMAL;
    }

    /** Où en est la course, de 0 à 1. */
    private double done(float time) {
        return Math.max(0, Math.min(1, (time - charge) / travel));
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (lead && trail() && time >= charge && time <= strike() && random.nextFloat() < 0.55F) {
            // Sa trace reste au sol
            Vec3 feet = placed(time, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 0.6, 0)), feet.z);
            switch (style) {
                case FLAME_CHARGE, TEMPER_FLARE -> {
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, floor, girth(attacker) * 0.5 + 0.3, 4, 50));
                    fires(Ink.FLAME, floor, girth(attacker) * 0.3, 1);
                }
                case TRAILBLAZE, GRASSY_GLIDE -> garden.sprout(level, random, floor, 0, girth(attacker) * 0.5 + 0.5, 3, Garden.GRASS, 1.0, time, 0.2F, end() - 0.3F);
                case AQUA_STEP -> add(new Mark(level, Ink.PUDDLE, null, floor, girth(attacker) * 0.5 + 0.3, 4, 50));
                default -> { }
            }
        }
        double done = done(time);
        boolean running = time > charge && time < strike();
        switch (style) {
            case DRILL_PECK, DRILL_RUN, HORN_DRILL, HYPER_DRILL -> {
                if (running) {
                    Nudge.tilt(attacker, forward, 1080 * done);
                }
            }
            case ACROBATICS -> {
                // La pirouette, pendant le second bond
                double flip = ease((done - 0.45) / 0.5);
                if (running && flip > 0) {
                    Nudge.tilt(attacker, side, -360 * flip);
                }
            }
            case HEADLONG_RUSH -> {
                if (running) {
                    Nudge.tilt(attacker, side, -14);
                    Vec3 feet = placed(time, 0).add(0, 0.1, 0);
                    for (int i = 0; i < 2; i++) {
                        Vec3 way = forward.scale(-between(0.05, 0.15)).add(side.scale(between(-0.1, 0.1))).add(0, between(0.12, 0.25), 0);
                        add(Bit.cube(Ink.MUD_CUBE, feet, random.nextInt(18, 28), random).speed(way.scale(breath)).fall(0.035, 0.97).floor(feet.y - 0.04).lit().size(between(0.12, 0.24) * breath, 0.06));
                    }
                }
                if (hit && time > strike() + 0.15F && time < end() - 0.1F) {
                    // Sa défense tombe
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = placed(time, between(0.6, 1.1)).add(Math.cos(angle) * girth(attacker) * 0.8, 0, Math.sin(angle) * girth(attacker) * 0.8);
                    add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, -0.06, 0)).color(0x80B0FF, 1).size(0.3 * breath, 0.1));
                }
            }
            case FEINT_ATTACK, PHANTOM_FORCE -> {
                // Il s'efface, puis réapparaît contre la cible
                double hidden = pulse(time, charge - 0.1, 0.08, strike() - 0.06, 0.06);
                Nudge.swell(attacker, -0.97 * hidden, -0.97 * hidden);
                if (hidden > 0 && hidden < 1 && random.nextBoolean()) {
                    add(smoke(style.look, placed(time, 0.5), 14).speed(anywhere(0).scale(0.05)).size(0.5 * breath, 0.9 * breath));
                }
            }
            case SHADOW_SNEAK -> {
                // Aplati au ras du sol pendant qu'il glisse
                double low = pulse(time, charge - 0.1, 0.1, strike(), 0.1);
                Nudge.swell(attacker, 0.15 * low, -0.55 * low);
                if (low > 0.5) {
                    Vec3 under = placed(time, 0);
                    add(Bit.flat(Ink.PUDDLE, new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)) + 0.03, under.z), 16, random).color(0x2A1E44, 0.85).size(girth(attacker) * 1.4, girth(attacker) * 0.6));
                }
            }
            case DARKEST_LARIAT -> {
                // Il tourne sur lui-même, les bras tendus
                if (running) {
                    Nudge.turn(attacker, 1080 * done);
                }
            }
            case U_TURN -> {
                // Après le choc, il repart en salto
                double flip = ease((time - strike()) / 0.35);
                if (flip > 0 && flip < 1) {
                    Nudge.tilt(attacker, side, 360 * flip);
                }
            }
            case HEAD_SMASH, IRON_HEAD, ZEN_HEADBUTT -> {
                // La tête en avant
                double down = pulse(time, charge - 0.15, 0.15, strike() + 0.1, 0.15);
                Nudge.tilt(attacker, side, (style == Style.HEAD_SMASH ? -20 : -12) * down);
                if (style == Style.IRON_HEAD && hit) {
                    // Repoussée, elle glisse en arrière en labourant le sol
                    Nudge.move(target, forward.scale((0.4 + 0.4 * Math.min(1.3, power)) * pulse(time, strike(), 0.25, strike() + 0.55, 0.35)));
                }
                if (style == Style.HEAD_SMASH && hit && time > strike() + 0.1F && time < strike() + 0.4F) {
                    // Le contrecoup le secoue
                    Nudge.move(attacker, side.scale(0.03 * breath * Math.sin(time * 70)));
                }
            }
            case PLAY_ROUGH -> {
                // Un nuage de bagarre : tout s'agite, des cœurs et des étoiles en sortent
                if (hit && time > strike() && time < strike() + 0.6F) {
                    Vec3 middle = placed(strike(), 0.5).lerp(body(target, 0.5), 0.5);
                    Nudge.move(attacker, new Vec3(0, 0.12 * breath * Math.abs(Math.sin(time * 25)), 0).add(side.scale(0.08 * breath * Math.sin(time * 31))));
                    shiver(0.05);
                    Shake.at(middle, 0.3);
                    double cloud = Math.max(girth(attacker), girth(target)) * 0.7 + 0.3;
                    for (int i = 0; i < 2; i++) {
                        add(smoke(Look.NORMAL, middle.add(anywhere(-1).scale(cloud)), random.nextInt(10, 16)).speed(anywhere(0).scale(0.04)).color(0xFFF4F8, 0.95).size(0.6 * power, 1.4 * power));
                    }
                    if (random.nextInt(2) == 0) {
                        boolean heart = random.nextBoolean();
                        add(Bit.sprite(heart ? Ink.HEART : Ink.STAR, middle.add(anywhere(-0.5).scale(cloud * 0.6)), 14, random).speed(anywhere(0.2).scale(0.12)).fall(0.006, 0.92).color(heart ? 0xFFFFFF : 0xFFE070, 1).size(0.35 * power, 0.1));
                    }
                }
            }
            case AQUA_STEP -> {
                // Il danse : il tourne sur lui-même en avançant
                if (time > 0.2F && time < strike()) {
                    Nudge.turn(attacker, 720 * ease((time - 0.2) / (strike() - 0.2)));
                }
                if (running && random.nextInt(2) == 0) {
                    Vec3 feet = placed(time, 0);
                    add(shard(Look.WATER, feet.add(anywhere(-1).scale(0.3 * bulk)), 16).speed(anywhere(0.4).scale(0.08)).fall(0.03, 0.97).floor(groundBelow(level, feet.add(0, 1, 0)) + 0.04).size(0.1 * breath, 0.05));
                }
                if (hit && time > strike() + 0.1F && time < end() - 0.1F) {
                    // Sa vitesse monte
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = placed(time, between(0, 0.4)).add(Math.cos(angle) * girth(attacker) * 0.8, 0, Math.sin(angle) * girth(attacker) * 0.8);
                    add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.07, 0)).color(0x80D8FF, 1).size(0.3 * breath, 0.1));
                }
            }
            case NUZZLE -> {
                // Il frotte ses joues contre elle
                if (hit && time > strike() && time < strike() + 0.45F) {
                    Nudge.turn(attacker, 18 * Math.sin(time * 30));
                    Nudge.move(attacker, side.scale(0.05 * breath * Math.sin(time * 30)));
                    shiver(0.02);
                    Vec3 cheek = placed(strike(), 0.6).add(forward.scale(bulk * 0.4));
                    add(Bit.sprite(Ink.SPARK, cheek.add(anywhere(-1).scale(0.2 * breath)), 7, random).speed(anywhere(-1).scale(0.07)).color(random.nextBoolean() ? Zap.YELLOW : 0xFFFFFF, 1).size(0.28 * breath, 0.05));
                    if (random.nextInt(5) == 0) {
                        add(Bit.sprite(Ink.HEART, cheek.add(0, 0.3 * breath, 0), 16, random).speed(new Vec3(0, 0.05, 0)).color(0xFFFFFF, 1).size(0.25 * breath, 0.1));
                    }
                }
            }
            case AQUA_JET -> {
                if (running) {
                    Vec3 back = placed(time, 0.5).subtract(forward.scale(bulk * 0.6));
                    for (int i = 0; i < 2; i++) {
                        add(Bit.sprite(Ink.BUBBLE, back.add(anywhere(-1).scale(0.3 * bulk)), 14, random).speed(forward.scale(-0.05).add(0, 0.02, 0)).size(0.25 * breath, 0.1));
                    }
                }
            }
            case HIGH_HORSEPOWER -> {
                if (running) {
                    // Il galope : il se cabre et retombe, la terre gicle sous ses pas
                    Nudge.tilt(attacker, side, -10 * Math.sin(done * Math.PI * 8));
                    Vec3 feet = placed(time, 0).add(0, 0.1, 0);
                    for (int i = 0; i < 2; i++) {
                        Vec3 way = forward.scale(-between(0.05, 0.15)).add(side.scale(between(-0.12, 0.12))).add(0, between(0.14, 0.28), 0);
                        add(Bit.cube(Ink.MUD_CUBE, feet, random.nextInt(18, 28), random).speed(way.scale(breath)).fall(0.035, 0.97).floor(feet.y - 0.04).lit().size(between(0.12, 0.26) * breath, 0.06));
                    }
                    if (random.nextInt(3) == 0) {
                        Shake.at(feet, 0.25);
                        dust(ground(feet), 0.5 * bulk, 3);
                    }
                }
            }
            case LAST_RESORT -> {
                if (running && random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, placed(time, 0.5).add(anywhere(-1).scale(bulk * 0.5)), 16, random).speed(forward.scale(-0.04).add(anywhere(0).scale(0.03))).color(0xFFE070, 1).size(0.3 * breath, 0.1));
                }
            }
            case COVET -> {
                // Il fait les yeux doux : il se dandine, des cœurs montent autour de lui
                if (time > 0.15F && time < strike() && random.nextInt(2) == 0) {
                    Vec3 at = placed(time, between(0.5, 1)).add(anywhere(-1).scale(bulk * 0.5));
                    add(Bit.sprite(Ink.HEART, at, 16, random).speed(new Vec3(0, 0.04, 0)).color(0xFFFFFF, 1).size(0.3 * breath, 0.15));
                }
                if (lead && time > 0.1F && time < charge) {
                    Nudge.tilt(attacker, forward, 10 * Math.sin(time * 9));
                }
            }
            default -> { }
        }
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        if (style == Style.ACROBATICS) {
            // Deux bonds, le second plus haut, en passant d'un côté puis de l'autre
            Vec3 flat = from.lerp(to, done);
            double hop = done < 0.45 ? 0.9 * Math.sin(Math.PI * done / 0.45) : 1.8 * Math.sin(Math.PI * (done - 0.45) / 0.55);
            return flat.add(side.scale(Math.sin(done * Math.PI * 2) * 0.7 * bulk)).add(0, hop * breath, 0);
        }
        Vec3 straight = super.path(from, to, done);
        if (style == Style.AQUA_STEP) {
            // Des pas de danse : de petits bonds
            return straight.add(0, 0.35 * breath * Math.abs(Math.sin(done * Math.PI * 3)), 0);
        }
        if (style == Style.FEINT) {
            // D'abord vers un côté, puis il revient de l'autre
            return straight.add(side.scale(-Math.sin(done * Math.PI * 2) * (1 - 0.3 * done) * (0.9 * bulk + 0.5)));
        }
        if (style == Style.SKY_ATTACK) {
            return straight.add(0, 2.4 * breath * Math.sin(Math.PI * Math.min(1, done * 1.25)), 0);
        }
        if (style == Style.EXTREME_SPEED) {
            return straight.add(side.scale(Math.sin(done * Math.PI * 4) * (1 - done * 0.8) * (0.7 + 0.6 * bulk)));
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
            for (int i = 0; i < (style.look == Look.ELECTRIC ? 1 : 3); i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * bulk * 0.6, between(0, 0.6) * attacker.getBbHeight(), Math.sin(angle) * bulk * 0.6);
                add(puff(style.look, spot, 10).speed(new Vec3(0, 0.07, 0)).whirl(feet, 0.2).size(0.45 * breath, 0.2 * breath));
            }
        }
    }

    @Override
    protected void rush(Vec3 center) {
        super.rush(center);
        for (int i = 0; i < (style == Style.ACROBATICS || style == Style.DRILL_PECK || style == Style.DRILL_RUN || style == Style.HORN_DRILL || style == Style.HYPER_DRILL || style.look == Look.ELECTRIC ? 2 : element() ? 5 : 1); i++) {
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
        if (finale != null) {
            // Grand spectacle : le choc fend le sol
            finale.strike(at, strike(), 14);
        }
        if (style.force >= 1.5) {
            dust(ground, 0.8 * power, 12);
        }
        if (style == Style.FLARE_BLITZ) {
            fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 12);
        }
        if (style == Style.HEADLONG_RUSH) {
            Shake.at(at, 1.2);
            dust(ground, 1.1 * power, 16);
            add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.7 * power, 4, 80));
            for (int i = 0; i < 12; i++) {
                add(Bit.cube(Ink.MUD_CUBE, at, random.nextInt(18, 32), random).speed(anywhere(0.1).add(forward.scale(0.5)).scale(between(0.1, 0.22) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).lit().size(between(0.14, 0.3) * power, 0.08));
            }
        }
        if (style == Style.SKY_ATTACK) {
            Shake.at(at, 1.4);
            burst(at, 0xFFD870, 1.8 * power);
            for (int i = 0; i < 12; i++) {
                add(Bit.flat(Ink.FEATHER, at, random.nextInt(24, 38), random).speed(anywhere(0.1).scale(between(0.1, 0.2) * power)).fall(0.006, 0.93).lit().size(0.34 * power, 0.28 * power));
            }
        }
        if (style == Style.FACADE) {
            burst(at, 0xFFB060, 1.6 * power);
        }
        if (style == Style.RETALIATE) {
            burst(at, 0xFF8A50, 1.7 * power);
        }
        if (style == Style.HEADBUTT) {
            // Des étoiles : elle voit trente-six chandelles
            for (int k = 0; k < 5; k++) {
                add(Bit.sprite(Ink.STAR, at.add(0, 0.3 * power, 0), 18, random).speed(anywhere(0.3).scale(0.08 * power)).fall(0.004, 0.9).color(0xFFE070, 1).size(0.3 * power, 0.1));
            }
        }
        if (style == Style.AQUA_JET && lead && hit) {
            // Le jet d'eau éclabousse le sol
            splash(ground);
        }
        if (style == Style.LIQUIDATION) {
            // L'eau éclate tout autour
            Shake.at(at, 0.9);
            if (lead && hit) {
                splash(ground);
            }
            scatter(Look.WATER, at, 14, 0.2 * power, 0.3 * power);
            add(Bit.sprite(Ink.RING, at, 8, random).color(0xD8F4FF, 1).size(0.5 * power, 2.4 * power));
        }
        if (style == Style.PLAY_ROUGH) {
            burst(at, 0xFF90D0, 1.4 * power);
            if (lead && hit) {
                petals = new Spread(level, random, ground(at), girth(target) * 0.6 + 1.6 * Math.min(1.4, power), Spread.petals(), strike(), strike() + 1.0F, 0.06).above();
            }
            for (int k = 0; k < 6; k++) {
                add(Bit.sprite(Ink.HEART, at, 18, random).speed(anywhere(0.3).scale(0.1 * power)).fall(0.004, 0.9).color(0xFFFFFF, 1).size(0.35 * power, 0.1));
            }
        }
        if (style.look == Look.ELECTRIC) {
            burst(at, Zap.YELLOW, (style == Style.WILD_CHARGE ? 1.8 : style == Style.SPARK ? 1.3 : 0.9) * power);
            if (style == Style.WILD_CHARGE) {
                Shake.at(at, 1.1);
                if (lead && hit) {
                    // Le choc électrique brûle et soulève le sol autour de la cible
                    double inner = girth(target) * 0.5 + 0.2;
                    blast = new Crater(level, random, ground, inner, inner + 1.6 * Math.min(1.4, power), 0.8, strike(), 0.4F);
                    add(new Mark(level, Ink.SCORCH, null, ground, inner + 0.9 * power, 4, 90));
                    for (int k = 0; k < 5; k++) {
                        // Des éclairs courent sur le sol
                        double angle = random.nextDouble() * Math.PI * 2;
                        Vec3 out = ground.add(Math.cos(angle) * (inner + 1.4 * power), 0.1, Math.sin(angle) * (inner + 1.4 * power));
                        add(Bit.sprite(Ink.SPARK, out, random.nextInt(8, 14), random).color(Zap.YELLOW, 1).size(0.4 * power, 0.1));
                    }
                }
                add(Bit.sprite(Ink.FLASH, at, 6, random).color(0xFFF4A0, 1).size(2.4 * power, 0.2));
            }
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 16), random).speed(anywhere(-0.3).scale(between(0.1, 0.22) * power)).fall(0.02, 0.9).color(i % 3 == 0 ? 0xFFFFFF : Zap.YELLOW, 1).size(0.3 * power, 0.06));
            }
        }
        if (style == Style.AQUA_STEP) {
            Shake.at(at, 0.9);
            scatter(Look.WATER, at, 14, 0.2 * power, 0.3 * power);
            add(Bit.sprite(Ink.RING, at, 8, random).color(0xD8F4FF, 1).size(0.5 * power, 2.6 * power));
            burst(at, 0x80D8FF, 1.2 * power);
        }
        if (style == Style.ASTONISH) {
            // Un visage d'ombre surgit devant elle
            add(Bit.sprite(Ink.FACE, at.add(0, 0.2 * power, 0), 12, random).speed(new Vec3(0, 0.02, 0)).color(0xD8C8FF, 1).size(1.3 * power, 1.8 * power));
            burst(at, 0xB090F0, 1.1 * power);
        }
        if (style == Style.DARKEST_LARIAT) {
            burst(at, 0xFF5040, 1.5 * power);
            add(Bit.sprite(Ink.SLASH, at, 7, random).color(0xFFB0A0, 1).size(1.6 * power, 2.6 * power));
        }
        if (style == Style.U_TURN) {
            burst(at, 0xB8F060, 1.2 * power);
        }
        if (style == Style.FEINT_ATTACK || style == Style.SHADOW_SNEAK || style == Style.PHANTOM_FORCE) {
            burst(at, style == Style.FEINT_ATTACK ? 0x8A70C0 : 0x6A50B0, 1.4 * power);
            if (style != Style.PHANTOM_FORCE && lead && hit) {
                shade = new Spread(level, random, ground, girth(target) * 0.6 + 1.4 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, strike(), strike() + 0.9F, 0.07);
            }
            add(Bit.sprite(Ink.SLASH, at, 7, random).turn(style == Style.SHADOW_SNEAK ? 1.57 : 0.6).color(0xD8C8FF, 1).size(1.3 * power, 2.2 * power));
            for (int i = 0; i < 6; i++) {
                add(smoke(Look.DARK, at, random.nextInt(10, 18)).speed(anywhere(0).scale(0.08)).size(0.4 * power, 0.9 * power));
            }
        }
        if (style == Style.HEAD_SMASH) {
            Shake.at(at, 1.4);
            for (int i = 0; i < 12; i++) {
                add(Bit.cube(Ink.ROCK_CUBE, at, random.nextInt(18, 32), random).speed(anywhere(0.1).add(forward.scale(0.4)).scale(between(0.1, 0.24) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).lit().size(between(0.14, 0.3) * power, 0.08));
            }
        }
        if (style == Style.EXTREME_SPEED) {
            Shake.at(at, 0.9);
            burst(at, 0xFFE0A0, 1.1 * power);
            add(Bit.sprite(Ink.RING, at, 8, random).color(0xFFFFFF, 1).size(0.4 * power, 2.8 * power));
        }
        if (style == Style.DRAGON_RUSH) {
            Shake.at(at, 1.3);
            burst(at, 0xB890FF, 1.5 * power);
            fires(Ink.DRAGON_FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 9);
        }
        if (style == Style.WATERFALL) {
            Shake.at(at, 1);
            if (lead && hit) {
                splash(ground);
            }
            scatter(Look.WATER, at, 14, 0.2 * power, 0.3 * power);
        }
        if (style == Style.ZEN_HEADBUTT) {
            Shake.at(at, 1);
            burst(at, 0xF0A0FF, 1.3 * power);
            if (lead) {
                levitate(at, strike());
            }
            for (int i = 0; i < 3; i++) {
                add(Bit.sprite(Ink.RING, at, 8 + 2 * i, random).color(i == 1 ? 0xFFFFFF : 0xF0A0FF, 1).size(0.3 * power, (1.8 + 0.6 * i) * power));
            }
        }
        if (style == Style.DRILL_RUN && lead && hit) {
            // La vrille laboure le sol derrière la cible
            furrow(strike());
            dust(ground, 1.1 * power, 12);
            add(new Mark(level, Ink.CRACK, null, ground.add(forward.scale(0.8)), girth(target) * 0.6 + 0.5 * power, 4, 80));
        }
        if (style == Style.IRON_HEAD) {
            Shake.at(at, 1.1);
            burst(at, 0xE0ECFF, 1.4 * power);
            if (lead && hit) {
                furrow(strike());
                dust(ground, 1.1 * power, 12);
                add(new Mark(level, Ink.CRACK, null, ground.add(forward.scale(0.8)), girth(target) * 0.6 + 0.6 * power, 4, 80));
            }
            add(Bit.sprite(Ink.RING, at, 8, random).color(0xFFFFFF, 1).size(0.4 * power, 2.4 * power));
        }
        if (dents() && lead && hit && blast == null) {
            double inner = girth(target) * 0.5 + 0.2;
            boolean heavy = style == Style.SKULL_BASH || style == Style.STEAMROLLER || style == Style.DRAGON_RUSH || style == Style.SUPERCELL_SLAM;
            switch (style) {
                // Dark Lariat : l'ombre gagne le sol ; Étincelle : le sol est brûlé
                case DARKEST_LARIAT -> shade = new Spread(level, random, ground, girth(target) * 0.6 + 1.5 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, strike(), strike() + 0.9F, 0.07);
                case SPARK -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, inner + 0.6 * power, 4, 70));
                default -> {
                    // Le choc fend et soulève le sol
                    blast = new Crater(level, random, ground, inner, inner + (heavy ? 1.6 : 1.1) * Math.min(1.4, power), heavy ? 0.9 : 0.6, strike(), 0.4F);
                    add(new Mark(level, style == Style.SUPERCELL_SLAM ? Ink.SCORCH : Ink.CRACK, style == Style.SUPERCELL_SLAM ? Ink.SCORCH_GLOW : null, ground, inner + (heavy ? 0.8 : 0.5) * power, 4, 80));
                    dust(ground, (heavy ? 1.0 : 0.7) * power, 10);
                }
            }
        }
        if (style == Style.HIGH_HORSEPOWER) {
            Shake.at(at, 1.3);
            if (lead && hit) {
                // Le coup de sabot creuse le sol
                double inner = girth(target) * 0.5 + 0.2;
                blast = new Crater(level, random, ground, inner, inner + 1.8 * Math.min(1.4, power), 1.0, strike(), 0.4F);
            }
            dust(ground, 1.2 * power, 14);
            add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.7 * power, 4, 80));
        }
        if (style == Style.LAST_RESORT) {
            Shake.at(at, 1.3);
            burst(at, 0xFFE070, 1.7 * power);
            add(Bit.sprite(Ink.RING, at, 9, random).color(0xFFF4C0, 1).size(0.5 * power, 3 * power));
            for (int k = 0; k < 10; k++) {
                add(Bit.sprite(Ink.STAR, at, random.nextInt(14, 22), random).speed(anywhere(-0.2).scale(between(0.1, 0.2) * power)).fall(0.006, 0.92).color(0xFFE070, 1).size(0.4 * power, 0.1));
            }
        }
        if (style == Style.COVET) {
            burst(at, 0xFFB0D8, 1.1 * power);
            for (int k = 0; k < 5; k++) {
                add(Bit.sprite(Ink.HEART, at, 18, random).speed(anywhere(0.3).scale(0.09 * power)).fall(0.004, 0.9).color(0xFFFFFF, 1).size(0.32 * power, 0.1));
            }
        }
        if (style == Style.FINAL_GAMBIT) {
            Shake.at(at, 1.6);
            burst(at, 0xFF5040, 2 * power);
            dust(ground, 1.1 * power, 14);
            // Il a tout donné : ses forces le quittent
            for (int i = 0; i < 12; i++) {
                add(Bit.sprite(Ink.SPARK, middle().add(anywhere(-1).scale(girth(attacker) * 0.7)), random.nextInt(14, 22), random).speed(new Vec3(0, -0.05, 0)).color(0xFF8060, 1).size(0.32 * breath, 0.08));
            }
        }
        if (style == Style.DOUBLE_EDGE || style == Style.HEAD_SMASH) {
            // Il se blesse aussi
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.SPARK, middle(), 12, random).speed(anywhere(-0.2).scale(between(0.1, 0.22) * breath)).fall(0.01, 0.9).color(0xFFD870, 1).size(0.4 * breath, 0.1));
            }
        }
    }

    private Vec3 middle() {
        return placed(strike(), 0.5);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (furrow != null) {
            furrow.draw(brush, time);
        }
        if (petals != null) {
            petals.draw(brush, time);
        }
        garden.draw(brush, time);
        if (shade != null) {
            shade.draw(brush, time);
        }
        if (blast != null) {
            blast.draw(brush, time);
        }
        if (wave != null) {
            wave.draw(brush, time);
        }
        if (thought >= 0) {
            // Les blocs montent d'un coup, flottent en tournant dans une lueur rose, puis retombent
            for (Lifted block : lifted) {
                double since = time - thought - block.delay;
                if (since <= 0) {
                    continue;
                }
                double fall = Math.max(0, since - 0.75) / 0.22;
                double up = fall >= 1 ? -1 : block.up * ease(since / 0.25) * (1 - fall * fall) + 0.05 * Math.sin(since * 6 + block.spin);
                if (up < 0) {
                    continue;
                }
                double turn = Math.min(since, 0.75) * block.spin;
                Vec3 center = block.center.add(0, up, 0);
                brush.block(block.pos, center, new org.joml.Quaternionf().rotationAxis((float) turn, (float) block.axis.x, (float) block.axis.y, (float) block.axis.z));
                brush.bright().color(0xF0A0FF, 0.35 * Math.min(1, since * 5) * (1 - Math.min(1, fall))).sprite(Ink.GLOW, 0, brush.closer(center, 0.6), 1.5, 0);
            }
        }
        if (finale != null) {
            finale.draw(brush, time);
        }
        double shown = pulse(time, charge - 0.1, 0.15, strike() + 0.14, 0.14);
        Vec3 center = shown(attacker, 0.5, brush);
        if (element() && time < charge) {
            double grown = ease((time - 0.3) / (charge - 0.3));
            brush.bright().color(style.look.glow, 0.6 * grown).sprite(Ink.GLOW, 0, center, bulk * 2.4 * grown, 0);
        }
        if (style == Style.DOUBLE_EDGE) {
            aura(brush, 0xFFD870, pulse(time, 0.2, 0.3, strike() + 0.1, 0.15), time);
        }
        if (style == Style.RETALIATE) {
            aura(brush, 0xFF8A50, pulse(time, 0.2, 0.3, strike() + 0.1, 0.15), time);
        }
        if (style == Style.DRAGON_RUSH) {
            aura(brush, 0x9A6CFF, pulse(time, 0.15, 0.35, strike() + 0.15, 0.2), time);
        }
        if (style == Style.WATERFALL && hit) {
            cascade(brush, time);
        }
        if (style == Style.HIGH_HORSEPOWER) {
            aura(brush, 0xD0A060, pulse(time, 0.15, 0.3, strike() + 0.1, 0.15), time);
        }
        if (style == Style.SKY_ATTACK) {
            aura(brush, 0xFFE0A0, pulse(time, 0.15, 0.35, strike() + 0.15, 0.2), time);
        }
        if (style == Style.LAST_RESORT) {
            aura(brush, 0xFFD860, pulse(time, 0.15, 0.35, strike() + 0.15, 0.2), time);
        }
        if (style == Style.COVET && hit) {
            // Il lui prend son objet : une petite lumière revient avec lui
            double back = ease((time - strike() - 0.05) / 0.35);
            if (back > 0 && back < 1) {
                Vec3 at = body(target, 0.6).lerp(shown(attacker, 0.7, brush), back).add(0, 0.4 * Math.sin(Math.PI * back) * breath, 0);
                brush.bright().color(0xFFE070, 0.8).sprite(Ink.GLOW, 0, at, 0.8 * breath, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, at, 0.4 * breath, time * 6);
            }
        }
        if (style == Style.FINAL_GAMBIT) {
            aura(brush, 0xFF3828, pulse(time, 0.15, 0.35, strike() + 0.15, 0.2), time);
        }
        if (style == Style.HEAD_SMASH || style == Style.IRON_HEAD || style == Style.ZEN_HEADBUTT) {
            helmet(brush, time);
        }
        if (style == Style.FACADE) {
            facade(brush, time);
        }
        if (style == Style.FEINT) {
            feint(brush, time);
        }
        if (style == Style.AQUA_JET) {
            jet(brush, time);
        }
        if (style == Style.AQUA_STEP) {
            step(brush, time);
        }
        if (style.look == Look.ELECTRIC) {
            // Des éclairs crépitent sur lui
            double zap = style == Style.NUZZLE && hit ? pulse(time, charge - 0.2, 0.1, strike() + 0.45, 0.1) : pulse(time, 0.3, 0.2, strike() + 0.1, 0.1);
            if (zap > 0) {
                Zap.crackle(brush, center, bulk * 0.7, 3, 0.05 * breath, zap, Zap.YELLOW, Zap.flicker(time, 2));
            }
            if (style == Style.WILD_CHARGE) {
                // Une boule d'éclairs l'entoure, et le contrecoup crépite sur lui après le choc
                double ball = pulse(time, 0.3, 0.2, strike() + 0.05, 0.1);
                if (ball > 0) {
                    brush.bright().color(0xFFE860, 0.45 * ball).sprite(Ink.GLOW, 0, brush.closer(center, bulk * 0.5), bulk * 3.2, 0);
                    Zap.crackle(brush, center, bulk * 1.05, 5, 0.06 * breath, ball, 0xFFFFFF, Zap.flicker(time, 5));
                }
                double back = hit ? pulse(time, strike() + 0.1, 0.05, strike() + 0.55, 0.15) : 0;
                if (back > 0) {
                    Zap.crackle(brush, center, bulk * 0.6, 3, 0.04 * breath, back, Zap.YELLOW, Zap.flicker(time, 9));
                }
            }
        }
        if (style == Style.ACROBATICS) {
            trail(brush, time);
            return;
        }
        if (style == Style.FLAME_CHARGE) {
            rings(brush, time);
        } else if ((style == Style.DOUBLE_EDGE || style == Style.RETALIATE) && hit) {
            edges(brush, time);
        }
        if (style == Style.QUICK_ATTACK || style == Style.EXTREME_SPEED) {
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
            if (style == Style.SKY_ATTACK) {
                wings(brush, center, shown, time);
            }
        } else {
            brush.bright().color(style.tint, Math.min(1, 0.45 + 0.3 * style.force) * shown).tube(style.jacket, path, outside, 12, 1.6, time * 7, 2, time * 1.5);
        }
        if (style == Style.DOUBLE_EDGE) {
            brush.color(0xFFC850, 0.4 * shown).tube(Ink.HALO, path, inside, 12, 3, time * 8, 2, -time);
        }
        if (style == Style.DRILL_PECK || style == Style.DRILL_RUN || style == Style.HORN_DRILL || style == Style.HYPER_DRILL) {
            drill(brush, center, shown, time);
        }
        if (style == Style.SKULL_BASH || style == Style.DOUBLE_EDGE || style == Style.HEAD_SMASH) {
            brush.bright().color(style == Style.SKULL_BASH ? 0xE8F6FF : 0xFFF0C0, 0.9 * shown).sprite(Ink.FLASH, 0, nose, 1.1 * breath, time * 6);
        }
    }

    /** Danse Aquatique : des anneaux d'eau tournent à ses pieds pendant qu'il danse. */
    private void step(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.2, strike() + 0.05, 0.12);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush).add(0, 0.05, 0);
        for (int i = 0; i < 2; i++) {
            double radius = girth(attacker) * (0.9 + 0.3 * i) * shown;
            brush.bright().color(0xFFFFFF, 0.8 * shown).band(Ink.STREAM, feet.add(0, 0.25 * i * attacker.getBbHeight(), 0), radius, radius * 1.08, 0.25 * breath, 8, time * (i == 0 ? 4 : -4));
        }
    }

    /** Fracass'Tête : des pierres tournent autour de sa tête, puis s'y collent. */
    private void helmet(Brush brush, float time) {
        double shown = pulse(time, 0.25, 0.25, strike() + 0.05, 0.1);
        if (shown <= 0) {
            return;
        }
        Vec3 head = shown(attacker, 0.85, brush).add(forward.scale(bulk * 0.35));
        double far = (0.25 + 0.4 * (1 - ease((time - charge + 0.2) / 0.3))) * breath;
        boolean iron = style == Style.IRON_HEAD;
        if (style == Style.ZEN_HEADBUTT) {
            // Des anneaux de pensée tournent autour de sa tête
            brush.bright().color(0xF0A0FF, 0.45 * shown).sprite(Ink.GLOW, 0, head, 1.6 * breath * shown, 0);
            for (int i = 0; i < 3; i++) {
                double size = (0.45 + 0.2 * i) * breath * shown * (1 + 0.08 * Math.sin(time * 9 + i * 2));
                brush.color(i == 1 ? 0xFFFFFF : 0xF0A0FF, 0.8 * shown).band(Ink.BEAM, head.add(0, (i - 1) * 0.14 * breath, 0), size, size * 1.05, 0.07 * breath, 6, time * (3 + i));
            }
            brush.bright();
            return;
        }
        brush.bright().color(iron ? 0xD0E4FF : 0xFFD9A0, 0.45 * shown).sprite(Ink.GLOW, 0, head, 1.6 * breath * shown, 0);
        for (int i = 0; i < 4; i++) {
            double angle = time * 8 + i * Math.PI / 2;
            Vec3 spot = head.add(side.scale(Math.cos(angle) * far)).add(0, Math.sin(angle) * far, 0);
            brush.litAt(spot).color(0xFFFFFF, 1).cube(iron ? Ink.STEEL_CUBE : Ink.ROCK_CUBE, spot, 0.16 * breath * shown, new org.joml.Quaternionf().rotationXYZ(time * 5 + i, time * 3, 0));
        }
        brush.bright();
    }

    /** Façade : il enrage, une veine gonfle sur sa tête. */
    private void facade(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.25, strike() + 0.1, 0.15);
        if (shown <= 0) {
            return;
        }
        aura(brush, 0xFF9450, shown, time);
        Vec3 head = brush.closer(brush.slide(shown(attacker, 1.02, brush), 0.4 * bulk, 0.35 * breath), 0.5 * bulk);
        brush.bright().color(0xFFFFFF, 1).sprite(Ink.ANGER, 0, head, (0.6 + 0.12 * Math.sin(time * 22)) * breath * shown, 0.15F);
    }

    /** Ruse : son double reste là où il a fait mine d'attaquer, puis s'efface en clignotant. */
    private void feint(Brush brush, float time) {
        float fake = charge + travel * 0.25F;
        if (time < fake || time > strike() + 0.12F || (time > strike() - 0.1F && (int) (time * 40) % 2 == 0)) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush).subtract(offset(time)).add(offset(fake));
        brush.copy(attacker, feet);
        brush.bright().color(style.tint, 0.35).sprite(Ink.GLOW, 0, feet.add(0, attacker.getBbHeight() * 0.5, 0), bulk * 2.2, 0);
    }

    /** Aqua-Jet : un jet d'eau le suit depuis sa place. */
    private void jet(Brush brush, float time) {
        double head = Math.min(time, strike());
        double tail = Math.max(charge, time - 0.25);
        double fade = 1 - ease((time - strike()) / 0.2);
        if (time < charge || head - tail < 0.01 || fade <= 0) {
            return;
        }
        int steps = 16;
        Vec3 center = body(attacker, 0.45);
        Vec3[] path = new Vec3[steps + 1];
        double[] wide = new double[steps + 1];
        double[] thin = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = center.add(offset((float) (tail + (head - tail) * part)));
            wide[i] = (0.15 + 0.4 * part) * bulk * fade;
            thin[i] = wide[i] * 0.6;
        }
        brush.color(0xFFFFFF, 0.9).tube(Ink.STREAM_CORE, path, thin, 10, 1.4, -time * 9);
        brush.color(0xFFFFFF, 0.8).tube(Ink.STREAM, path, wide, 10, 1.6, -time * 7, 2, time * 2);
        brush.bright().color(Look.WATER.glow, 0.4 * fade).tube(Ink.HALO, path, wide, 10, 2, -time * 8);
    }

    /** Bec Vrille : une vrille de vent devant lui. */
    private void drill(Brush brush, Vec3 center, double shown, float time) {
        int steps = 6;
        Vec3[] path = new Vec3[steps + 1];
        double[] radius = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = center.add(forward.scale(bulk * (0.2 + 1.3 * part)));
            radius[i] = (bulk * 0.55 + 0.12) * (1 - part) * shown + 0.01;
        }
        brush.bright().color(0xFFFFFF, 0.9 * shown).tube(Ink.WIND, path, radius, 8, 1, -time * 10, 3, time * 25);
        brush.color(0xFFE6A0, 0.7 * shown).tube(Ink.BEAM, path, radius, 6, 0.8, -time * 12, 2, -time * 30);
        brush.color(0xC8ECFF, 0.4 * shown).tube(Ink.HALO, path, radius, 8, 2, time * 6);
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
        int lines = style == Style.EXTREME_SPEED ? 2 : 1;
        double gap = style == Style.EXTREME_SPEED ? 0.2 : 0.28;
        int glow = style == Style.EXTREME_SPEED ? 0xFFC860 : 0x9CDCFF;
        double outer = style == Style.EXTREME_SPEED ? 0.3 : 0.6;
        for (int line = -lines; line <= lines; line++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thin = new double[steps + 1];
            double[] wide = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = center.add(offset((float) (tail + (head - tail) * part))).add(0, line * gap * attacker.getBbHeight(), 0);
                thin[i] = 0.09 * breath * part;
                wide[i] = (line == 0 ? 0.5 * bulk : 0.22 * breath) * Math.sqrt(part);
            }
            brush.bright().color(glow, line == 0 ? 0.35 : outer).tube(Ink.HALO, path, wide, 8, 2, -time * 8);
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

    /** Cascade : une chute d'eau s'abat sur la cible, de l'écume à ses pieds. */
    private void cascade(Brush brush, float time) {
        double shown = pulse(time, strike() - 0.05, 0.08, strike() + 0.6, 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        double wide = girth(target) * 0.55 + 0.15 * power;
        double fall = ease((time - strike() + 0.05) / 0.15);
        double top = target.getBbHeight() + 2.2 * power;
        int steps = 8;
        Vec3[] path = new Vec3[steps + 1];
        double[] inside = new double[steps + 1];
        double[] outside = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = feet.add(0, top - part * top * fall, 0);
            outside[i] = wide * shown * (0.8 + 0.4 * part);
            inside[i] = outside[i] * 0.7;
        }
        brush.bright().color(0xFFFFFF, 0.9).tube(Ink.STREAM_CORE, path, inside, 10, 1.6, time * 6);
        brush.color(0xFFFFFF, 0.8).tube(Ink.STREAM, path, outside, 10, 2, time * 7, 2, time);
        brush.color(0xFFFFFF, 0.7 * shown * fall).band(Ink.SPRAY, feet.add(0, 0.02, 0), wide * 0.8, wide * 1.6, 0.4 * power, 5, time * 6);
    }
}
