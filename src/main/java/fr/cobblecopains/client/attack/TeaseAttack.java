package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les taquineries : provoquer, tourmenter, charmer, se vanter, applaudir, faire les yeux doux, séduire, en vouloir, pleurer. La cible s'énerve, se trouble, fond ou recommence. */
final class TeaseAttack extends Attack {
    private static final float SHOW = 1.1F;
    private static final int HEARTS = 5;
    private static final int SPIRITS = 4;

    enum Style {
        /** Provoc : il sautille et la nargue, la cible enrage. */
        TAUNT,
        /** Tourmente : des esprits violets tournent autour de la tête de la cible. */
        TORMENT,
        /** Charme : un clin d'œil, des cœurs volent vers la cible. */
        CHARM,
        /** Vantardise : il se pavane, la cible rougit de colère puis voit des étoiles. */
        SWAGGER,
        /** Encore : il applaudit, un projecteur s'allume sur la cible, qui doit recommencer. */
        ENCORE,
        /** Regard Touchant : de grands yeux qui brillent, des cœurs. */
        BABY_DOLL_EYES,
        /** Séduction : des cœurs tournent autour de lui, puis volent vers la cible. */
        CAPTIVATE,
        /** Dépit : une aura d'ombre, et les forces de la cible s'éteignent. */
        SPITE,
        /** Larme à l'Œil : des yeux humides, des larmes, et la cible n'ose plus attaquer. */
        TEARFUL_LOOK,
        /** Doux Baiser : il envoie un baiser, un gros cœur vole vers la cible, qui voit des étoiles. */
        SWEET_KISS,
        /** Camaraderie : il sautille gentiment, des cœurs et des étoiles volent vers la cible, qui se radoucit. */
        PLAY_NICE,
        /** À la Queue : une grande main d'ombre appuie sur la tête de la cible, qui passera la dernière. */
        QUASH,
        /** Après Vous : il s'incline, une lumière dorée passe à la cible, qui jouera juste après lui. */
        AFTER_YOU,
        /** Flatterie : il applaudit la cible, qui se rengorge, puis la tête lui tourne. */
        FLATTER,
        /** Croco Larme : de grosses larmes, trop grosses pour être vraies, et la cible baisse sa garde. */
        FAKE_TEARS,
        /** Attraction : des cœurs volent jusqu'à la cible, qui tombe sous le charme ; des cœurs tournent autour de sa tête. */
        ATTRACT,
        /** Chatouille : deux plumes filent jusqu'à la cible et la chatouillent, elle se tord de rire. */
        TICKLE,
        /** Ten-Danse : il danse, des notes volent jusqu'à la cible, qui se met à danser comme lui. */
        ENTRAINMENT,
        /** Danse Folle : il danse en titubant, la cible se met à tituber et la tête lui tourne. */
        TEETER_DANCE
    }

    private final Style style;
    private boolean reached;
    /** Ce qui reste au sol : pétales sous la cible charmée, flaque de larmes, sol fendu par la colère. */
    private Spread spread;
    private boolean marked;

    TeaseAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    /** Quand la cible réagit. */
    private float reach() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return reach() + SHOW;
    }

    /** La cible réagit : le sol en garde une petite trace. */
    private void mark(float time) {
        float gone = end() - 0.2F;
        int life = (int) (20 * (gone - time));
        Vec3 feet = body(hit ? target : attacker, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double inner = girth(hit ? target : attacker) * 0.5;
        switch (style) {
            case CHARM, BABY_DOLL_EYES, CAPTIVATE, SWEET_KISS, FLATTER -> {
                if (hit) {
                    spread = new Spread(level, random, floor, inner + 1.1 * Math.min(1.4, power), Spread.petals(), time, gone, 0.06).thin(random, 0.5).above();
                }
            }
            // Les larmes tombent à ses pieds
            case TEARFUL_LOOK, FAKE_TEARS -> {
                Vec3 own = body(attacker, 0);
                add(new Mark(level, Ink.PUDDLE, null, new Vec3(own.x, groundBelow(level, own.add(0, 1, 0)), own.z), girth(attacker) * 0.4 + (style == Style.FAKE_TEARS ? 0.9 : 0.6) * breath, 4, life));
            }
            // Il tape du pied de colère
            case TAUNT, SWAGGER -> {
                Vec3 own = body(attacker, 0);
                add(new Mark(level, Ink.CRACK, null, new Vec3(own.x, groundBelow(level, own.add(0, 1, 0)), own.z), girth(attacker) * 0.4 + 0.7 * breath, 4, life));
            }
            case TORMENT, SPITE -> {
                if (hit) {
                    spread = new Spread(level, random, floor, inner + 1.0 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, gone, 0.07).thin(random, 0.7);
                }
            }
            default -> { }
        }
    }

    /** Ce qu'il fait avant, pendant l'élan. */
    private double acting(float time) {
        return pulse(time, 0.2, 0.15, reach() + 0.1, 0.15);
    }

    @Override
    protected void tick(float time) {
        double acting = acting(time);
        if (lead && !marked && time >= reach()) {
            marked = true;
            mark(time);
        }
        if (lead && acting > 0) {
            switch (style) {
                case TAUNT -> {
                    // Deux petits bonds, et il se dandine
                    Nudge.move(attacker, new Vec3(0, 0.25 * breath * Math.abs(Math.sin((time - 0.2) * 9)) * acting, 0));
                    Nudge.turn(attacker, 25 * Math.sin((time - 0.2) * 9) * acting);
                }
                case CHARM, BABY_DOLL_EYES, CAPTIVATE, SWEET_KISS, ATTRACT -> Nudge.tilt(attacker, forward, 14 * Math.sin((time - 0.2) * 6) * acting);
                case TICKLE -> Nudge.turn(attacker, 12 * Math.sin((time - 0.2) * 22) * acting);
                case ENTRAINMENT, TEETER_DANCE -> dance(attacker, time - 0.2F, acting, breath);
                case PLAY_NICE -> {
                    // Il sautille gentiment
                    Nudge.move(attacker, new Vec3(0, 0.15 * breath * Math.abs(Math.sin((time - 0.2) * 10)) * acting, 0));
                    Nudge.turn(attacker, 15 * Math.sin((time - 0.2) * 5) * acting);
                }
                case AFTER_YOU -> {
                    // Il s'incline et montre le chemin
                    Nudge.tilt(attacker, side.reverse(), 24 * acting);
                    if (time > charge * 0.6F && time < reach()) {
                        Vec3 at = mouth().lerp(body(target, 0.5), between(0, ease((time - charge * 0.6) / (reach() - charge * 0.6))));
                        add(Bit.sprite(Ink.SPARK, at.add(0, 0.25 * power, 0), 14, random).speed(anywhere(0).scale(0.02)).color(random.nextBoolean() ? 0xFFE070 : 0xFFFFFF, 1).size(0.34 * breath, 0.1));
                    }
                }
                case TEARFUL_LOOK, FAKE_TEARS -> {
                    // Des larmes coulent de ses yeux : de vraies, ou de trop grosses
                    double big = style == Style.FAKE_TEARS ? 1.7 : 1;
                    Nudge.tilt(attacker, forward, 8 * Math.sin((time - 0.2) * 4) * acting);
                    Vec3 eye = mouth().add(0, 0.12 * breath, 0).add(side.scale((random.nextBoolean() ? 1 : -1) * 0.15 * breath));
                    add(Bit.sprite(Ink.BUBBLE, eye, 16, random).speed(new Vec3(0, -0.03, 0)).fall(0.008, 0.98).color(0x9CD8FF, 1).lit().size(0.16 * breath * big, 0.1 * breath * big));
                }
                case SPITE -> {
                    if (random.nextInt(2) == 0) {
                        add(smoke(Look.GHOST, body(attacker, between(0.2, 1)).add(anywhere(-1).scale(girth(attacker) * 0.6)), 14).speed(new Vec3(0, 0.04, 0)).size(0.3 * breath, 0.8 * breath));
                    }
                }
                case SWAGGER -> {
                    // Il bombe le torse et se pavane d'un côté à l'autre
                    Nudge.swell(attacker, 0.14 * acting, 0.08 * acting);
                    Nudge.move(attacker, side.scale(0.35 * breath * Math.sin((time - 0.2) * 5) * acting).add(0, 0.08 * breath * Math.abs(Math.sin((time - 0.2) * 10)) * acting, 0));
                    Nudge.turn(attacker, 30 * Math.sin((time - 0.2) * 5) * acting);
                    if (random.nextInt(3) == 0) {
                        add(Bit.sprite(Ink.FLASH, body(attacker, between(0.3, 1)).add(anywhere(-1).scale(girth(attacker) * 0.8)), 8, random).color(0xFFE070, 1).size(0.5 * breath, 0.05));
                    }
                }
                case ENCORE, FLATTER -> {
                    // Il sautille en applaudissant
                    Nudge.move(attacker, new Vec3(0, 0.12 * breath * Math.abs(Math.sin((time - 0.2) * 12)) * acting, 0));
                    if ((int) (time * 20) % 4 == 0 && time < reach()) {
                        Vec3 hands = body(attacker, 0.6).add(forward.scale(attacker.getBbWidth() * 0.5 + 0.15 * breath));
                        add(Bit.sprite(Ink.FLASH, hands, 4, random).color(0xFFF0A0, 1).size(0.5 * breath, 0.1));
                        add(Bit.sprite(Ink.STAR, hands, 14, random).speed(anywhere(0.2).scale(0.06)).fall(0.004, 0.92).color(0xFFE070, 1).size(0.22 * breath, 0.08));
                    }
                }
                default -> { }
            }
        }
        if (time < reach() || time >= end() - 0.15F) {
            return;
        }
        if (!reached) {
            reached = true;
            if (hit) {
                knock(0.12);
                burst(body(target, 0.7), switch (style) {
                    case TAUNT, SWAGGER -> 0xFF5040;
                    case TORMENT -> 0xA060E0;
                    case CHARM, BABY_DOLL_EYES, CAPTIVATE, SWEET_KISS, PLAY_NICE, ATTRACT -> 0xFF90C8;
                    case TICKLE -> 0xFFF0B0;
                    case ENTRAINMENT, TEETER_DANCE -> 0xFFE070;
                    case SPITE, QUASH -> 0x8050D0;
                    case TEARFUL_LOOK, FAKE_TEARS -> 0x80C0FF;
                    case ENCORE, AFTER_YOU, FLATTER -> 0xFFE070;
                }, 1.1 * power);
            }
        }
        if (!hit) {
            return;
        }
        shiver(style == Style.CHARM || style == Style.BABY_DOLL_EYES || style == Style.CAPTIVATE || style == Style.SWEET_KISS || style == Style.PLAY_NICE || style == Style.ATTRACT || style == Style.ENTRAINMENT ? 0.01 : 0.03);
        Vec3 head = body(target, 1).add(0, 0.1, 0);
        double far = girth(target) * 0.7;
        double angle = between(0, Math.PI * 2);
        Vec3 spot = head.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        switch (style) {
            case TAUNT, SWAGGER -> {
                // La colère lui monte à la tête
                if (random.nextInt(2) == 0) {
                    add(smoke(Look.RAGE, spot, 16).speed(new Vec3(0, 0.07, 0)).size(0.3 * power, 0.8 * power));
                }
            }
            case TORMENT -> add(smoke(Look.DARK, spot.subtract(0, 0.3 * target.getBbHeight(), 0), 18).speed(new Vec3(0, 0.03, 0)).whirl(body(target, 0), 0.1).size(0.4 * power, 0.9 * power));
            case ENCORE -> {
                // Des étoiles dorées tournent autour d'elle : elle va recommencer
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, spot, 16, random).speed(new Vec3(0, 0.03, 0)).whirl(body(target, 0), 0.25).color(0xFFE070, 1).size(0.28 * power, 0.1));
                }
            }
            case TEARFUL_LOOK, FAKE_TEARS -> add(Bit.sprite(Ink.SPARK, spot, 12, random).speed(new Vec3(0, -0.07, 0)).color(0x80B0FF, 1).size(0.28 * power, 0.1));
            case ATTRACT -> {
                // Sous le charme, elle se balance doucement
                Nudge.tilt(target, side, 10 * Math.sin((time - reach()) * 5) * pulse(time, reach(), 0.15, end() - 0.2, 0.2));
                Vec3 low = body(target, between(0.6, 1.1)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                add(Bit.sprite(Ink.SPARK, low, 12, random).speed(new Vec3(0, -0.05, 0)).color(0xFF90C8, 1).size(0.26 * power, 0.1));
            }
            case TICKLE -> {
                // Elle se tord de rire
                double laugh = pulse(time, reach(), 0.08, end() - 0.2, 0.2);
                Nudge.tilt(target, forward, 14 * Math.sin((time - reach()) * 24) * laugh);
                Nudge.move(target, new Vec3(0, 0.12 * power * Math.abs(Math.sin((time - reach()) * 16)) * laugh, 0));
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, spot, 12, random).speed(anywhere(0.3).scale(0.05)).color(0xFFF0A0, 1).size(0.2 * power, 0.06));
                }
            }
            case TEETER_DANCE -> {
                // Elle titube
                double sway = pulse(time, reach(), 0.15, end() - 0.2, 0.2);
                Nudge.tilt(target, side, 16 * Math.sin((time - reach()) * 4) * sway);
                Nudge.turn(target, 25 * Math.sin((time - reach()) * 2.5) * sway);
            }
            case ENTRAINMENT -> {
                // Elle danse comme lui
                dance(target, time - reach(), pulse(time, reach(), 0.15, end() - 0.2, 0.2), power);
                if (random.nextInt(3) == 0) {
                    add(Bit.sprite(Ink.NOTE, spot, 18, random).speed(new Vec3(0, 0.04, 0)).whirl(body(target, 0), 0.2).color(random.nextBoolean() ? 0xFFE070 : 0xFF90C8, 1).size(0.3 * power, 0.1));
                }
            }
            case FLATTER -> {
                // Flattée, elle se rengorge, puis la tête lui tourne
                double proud = pulse(time, reach(), 0.15, end() - 0.3, 0.2);
                Nudge.swell(target, 0.12 * proud, 0.1 * proud);
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, spot, 14, random).speed(new Vec3(0, 0.02, 0)).whirl(body(target, 0), 0.3).color(0xFFE070, 1).size(0.22 * power, 0.08));
                }
            }
            case AFTER_YOU -> {
                // Elle bondit, prête à jouer
                Nudge.move(target, new Vec3(0, 0.3 * power * Math.abs(Math.sin((time - reach()) * 8)) * pulse(time, reach(), 0.05, end() - 0.2, 0.2), 0));
                add(Bit.sprite(Ink.SPARK, body(target, 0).add(Math.cos(angle) * far * 1.3, 0.1, Math.sin(angle) * far * 1.3), 14, random).speed(new Vec3(0, 0.09, 0)).color(0xFFE070, 1).size(0.3 * power, 0.1));
            }
            case QUASH -> {
                // Écrasée par la main, elle attend son tour
                double squash = pulse(time, reach(), 0.08, end() - 0.35, 0.2);
                Nudge.swell(target, 0.22 * squash, -0.3 * squash);
                add(smoke(Look.DARK, body(target, 0).add(Math.cos(angle) * far * 1.4, 0.1, Math.sin(angle) * far * 1.4), 14).speed(new Vec3(Math.cos(angle) * 0.04, 0.01, Math.sin(angle) * 0.04)).size(0.3 * power, 0.7 * power));
            }
            case SPITE -> {
                // Ses forces s'éteignent : des lueurs bleues montent et disparaissent
                add(Bit.sprite(Ink.SPARK, spot, 16, random).speed(new Vec3(0, 0.05, 0)).color(0x80A8FF, 1).size(0.3 * power, 0.05));
            }
            case SWEET_KISS -> {
                // Elle est confuse : de petites étoiles tournent
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.STAR, spot, 14, random).speed(new Vec3(0, 0.02, 0)).whirl(body(target, 0), 0.3).color(0xFFE070, 1).size(0.22 * power, 0.08));
                }
            }
            case CHARM, BABY_DOLL_EYES, CAPTIVATE, PLAY_NICE -> {
                // Son attaque fond : des étincelles roses tombent
                Vec3 low = body(target, between(0.6, 1.1)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                add(Bit.sprite(Ink.SPARK, low, 12, random).speed(new Vec3(0, -0.07, 0)).color(0xFF90C8, 1).size(0.28 * power, 0.1));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (spread != null) {
            spread.draw(brush, time);
        }
        switch (style) {
            case TAUNT -> anger(brush, time, 0xFFFFFF);
            case TORMENT -> torment(brush, time);
            case CHARM, BABY_DOLL_EYES, CAPTIVATE, PLAY_NICE -> charm(brush, time);
            case ATTRACT -> {
                charm(brush, time);
                smitten(brush, time);
            }
            case TICKLE -> tickle(brush, time);
            case ENTRAINMENT -> notes(brush, time);
            case TEETER_DANCE -> {
                notes(brush, time);
                if (hit) {
                    dizzy(brush, time);
                }
            }
            case SWEET_KISS -> {
                charm(brush, time);
                if (hit) {
                    dizzy(brush, time);
                }
            }
            case SPITE -> torment(brush, time);
            case QUASH -> quash(brush, time);
            case AFTER_YOU -> {
                double lit = hit ? pulse(time, reach(), 0.12, end(), 0.3) : 0;
                for (int i = 0; lit > 0 && i < 3; i++) {
                    double rise = (time * 1.6 + i / 3.0) % 1;
                    brush.bright().color(0xFFD850, 0.9 * lit * (1 - rise)).band(Ink.BEAM, body(target, 0).add(0, rise * target.getBbHeight() * 1.2, 0), girth(target), girth(target), 0.15 * power, 5, time * 2);
                }
            }
            case TEARFUL_LOOK, FAKE_TEARS -> tears(brush, time);
            case FLATTER -> {
                if (hit) {
                    dizzy(brush, time);
                }
            }
            case ENCORE -> encore(brush, time);
            case SWAGGER -> {
                if (hit) {
                    double red = pulse(time, reach(), 0.1, reach() + 0.5, 0.25);
                    brush.bright().color(0xFF3020, 0.5 * red).sprite(Ink.GLOW, 0, brush.closer(body(target, 0.5), girth(target) * 0.6), girth(target) * 2.8, 0);
                    anger(brush, time, 0xFFFFFF);
                    dizzy(brush, time);
                }
            }
        }
    }

    /** À la Queue : la main descend, paume vers le bas, et appuie. */
    private void quash(Brush brush, float time) {
        double shown = pulse(time, charge - 0.25, 0.2, end() - 0.3, 0.15);
        if (shown <= 0) {
            return;
        }
        double size = (0.35 * power + 0.35 * girth(target)) * shown;
        double down = ease((time - charge) / travel);
        Vec3 head = hit ? shown(target, 1, brush) : aim().add(0, 0.3, 0);
        Vec3 at = head.add(0, (1 - down) * 1.8 * power + 0.15 * size - 0.25 * target.getBbHeight() * (hit ? pulse(time, reach(), 0.08, end() - 0.35, 0.2) : 0), 0);
        brush.bright();
        Limb.HAND.draw(brush, 0x8A68C8, at, new Vec3(0, -1, 0), forward, size);
        brush.bright().color(0x8050D0, 0.4 * shown).sprite(Ink.GLOW, 0, at, size * 3.5, 0);
        for (int i = 0; i < 3; i++) {
            double x = (i - 1) * 0.7 * size;
            Vec3 top = at.add(side.scale(x)).add(0, 0.2 * size, 0);
            brush.color(0xB090FF, 0.8 * shown * (1 - down)).streak(Ink.BEAM, top, top.add(0, 1.2 * power, 0), 0.12 * power);
        }
    }

    /** Des veines de colère qui éclatent autour de sa tête. */
    private void anger(Brush brush, float time, int rgb) {
        if (!hit) {
            return;
        }
        Vec3 head = shown(target, 1, brush);
        // À l'échelle de la cible : sur une petite, les veines ne doivent pas se confondre
        double scale = Math.min(power, 0.55 + girth(target) * 0.6);
        for (int i = 0; i < 3; i++) {
            double since = time - reach() - i * 0.12;
            double pop = ease(since / 0.1) * ease((end() - 0.1 - time) / 0.25);
            if (pop <= 0) {
                continue;
            }
            double bump = 1 + 0.35 * Math.max(0, 1 - since * 5) + 0.1 * Math.sin(time * 20 + i);
            Vec3 at = brush.closer(brush.slide(head, (i - 1) * 0.6 * scale, (0.2 + 0.3 * (i % 2)) * scale), girth(target) * 0.6);
            brush.bright().color(0xFF3020, 0.3 * pop).sprite(Ink.GLOW, 0, at, 0.7 * scale * pop, 0);
            brush.color(rgb, 1).sprite(Ink.ANGER, 0, at, (0.4 + 0.06 * i) * scale * pop * bump, 0.3F * (i - 1));
        }
    }

    /** Tourmente : des esprits violets filent jusqu'à la cible et tournent autour de sa tête. */
    private void torment(Brush brush, float time) {
        Vec3 from = mouth();
        Vec3 head = hit ? body(target, 1) : aim().add(0, 0.6, 0);
        double far = girth(target) * 0.75;
        for (int k = 0; k < SPIRITS; k++) {
            double done = (time - charge + 0.1 - k * 0.08) / travel;
            double gone = ease((time - end() + 0.35) / 0.3);
            if (done <= 0 || gone >= 1) {
                continue;
            }
            double angle = time * 4 + k * Math.PI * 2 / SPIRITS;
            Vec3 ring = head.add(Math.cos(angle) * far, 0.15 * Math.sin(time * 5 + k), Math.sin(angle) * far);
            Vec3 at = done < 1 ? from.lerp(ring, ease(done)).add(side.scale(0.3 * Math.sin(done * Math.PI * 2 + k) * power)) : ring;
            double size = 0.5 * power * (1 - gone) * Math.min(1, done * 3);
            brush.bright().color(0x8A50E0, 0.5).sprite(Ink.GLOW, 0, at, size * 2, 0);
            brush.color(0xE0C8FF, 1).crossed(Ink.GHOST_FLAME, (int) (time * 14) + k, at.subtract(0, size * 0.4, 0), at.add(0, size * 0.8, 0), size, angle);
        }
        if (hit) {
            double shown = pulse(time, reach(), 0.2, end(), 0.3);
            brush.bright().color(0x9A60E0, 0.7 * shown).band(Ink.HALO, body(target, 0.85), far * 1.1, far * 1.3, 0.25 * power, 4, time * 3);
            anger(brush, time, 0xD8A8FF);
        }
    }

    /** Larme à l'Œil : de grands yeux humides qui brillent. */
    private void tears(Brush brush, float time) {
        double wet = pulse(time, 0.3, 0.15, reach(), 0.2);
        if (!lead || wet <= 0) {
            return;
        }
        Vec3 face = brush.closer(shown(attacker, 0.85, brush), 0.5 * breath);
        for (int eye = -1; eye <= 1; eye += 2) {
            Vec3 at = brush.slide(face, eye * 0.13 * breath, 0.08 * breath);
            brush.bright().color(0x80C8FF, 0.5 * wet).sprite(Ink.GLOW, 0, at, 0.45 * breath * wet, 0);
            brush.color(0xE8F6FF, wet).sprite(Ink.FLASH, 0, at, (0.28 + 0.05 * Math.sin(time * 10)) * breath * wet, time * 3 + eye);
        }
    }

    /** Charme : un clin d'œil, puis des cœurs qui flottent jusqu'à la cible. */
    private void charm(Brush brush, float time) {
        Vec3 face = brush.closer(shown(attacker, 0.85, brush), 0.5 * breath);
        boolean eyes = style == Style.BABY_DOLL_EYES;
        double wink = eyes ? pulse(time, 0.3, 0.12, charge, 0.15) : pulse(time, charge - 0.35, 0.06, charge - 0.1, 0.12);
        if (lead && wink > 0 && eyes) {
            // Deux grands yeux qui brillent
            for (int eye = -1; eye <= 1; eye += 2) {
                Vec3 at = brush.slide(face, eye * 0.13 * breath, 0.08 * breath);
                brush.bright().color(0xFF9AD0, 0.5 * wink).sprite(Ink.GLOW, 0, at, 0.45 * breath * wink, 0);
                brush.color(0xFFE8F4, wink).sprite(Ink.FLASH, 0, at, (0.3 + 0.06 * Math.sin(time * 12)) * breath * wink, time * 4 + eye);
            }
        } else if (lead && wink > 0) {
            brush.bright().color(0xFFD0E8, wink).sprite(Ink.FLASH, 0, brush.slide(face, 0.2 * breath, 0.1 * breath), 1.2 * breath * wink, time * 4);
        }
        double pop = pulse(time, 0.3, 0.12, charge, 0.15);
        if (lead && pop > 0 && style == Style.CAPTIVATE) {
            // Des cœurs tournent autour de lui
            for (int k = 0; k < 5; k++) {
                double angle = time * 4 + k * Math.PI * 2 / 5;
                Vec3 at = shown(attacker, 0.6, brush).add(Math.cos(angle) * girth(attacker) * 1.1, 0.2 * Math.sin(angle * 2) * breath, Math.sin(angle) * girth(attacker) * 1.1);
                heart(brush, at, 0.35 * breath * pop, 0);
            }
        } else if (lead && pop > 0 && !eyes) {
            Vec3 above = brush.closer(shown(attacker, 1, brush).add(0, 0.5 * breath, 0), 0.4 * breath);
            heart(brush, above, (0.6 + 0.08 * Math.sin(time * 14)) * breath * pop, 0);
        }
        Vec3 from = mouth();
        Vec3 to = aim();
        int hearts = style == Style.CAPTIVATE ? HEARTS + 3 : eyes ? 3 : style == Style.SWEET_KISS ? 1 : HEARTS;
        for (int k = 0; k < hearts && lead; k++) {
            double done = (time - charge - k * 0.09) / (travel + 0.15);
            if (done <= 0 || done >= 1) {
                continue;
            }
            Vec3 at = from.lerp(to, done).add(side.scale(0.35 * Math.sin(done * Math.PI * 3 + k * 1.3) * power)).add(0, 0.3 * Math.sin(done * Math.PI) * power, 0);
            double size = (0.35 + 0.05 * k) * power * Math.min(1, (1 - done) * 4) * Math.min(1, done * 6) * (style == Style.SWEET_KISS ? 1.9 : 1);
            if (style == Style.PLAY_NICE && k % 2 == 1) {
                brush.bright().color(0xFFE070, 1).sprite(Ink.STAR, 0, brush.closer(at, 0.2), size, (float) (time * 4 + k));
            } else {
                heart(brush, brush.closer(at, 0.2), size, 0.3F * (float) Math.sin(time * 6 + k));
            }
        }
        if (hit) {
            // Les cœurs éclatent autour de sa tête
            Vec3 head = shown(target, 1, brush);
            for (int k = 0; k < 3; k++) {
                double since = time - reach() - k * 0.1;
                double shown = ease(since / 0.12) * ease((end() - 0.1 - time) / 0.3);
                if (shown <= 0) {
                    continue;
                }
                Vec3 at = brush.closer(brush.slide(head, (k - 1) * 0.55 * girth(target), (0.25 + 0.2 * since) * power), girth(target) * 0.6);
                heart(brush, at, (0.35 + 0.06 * k) * power * shown, 0.25F * (k - 1));
            }
        }
    }

    /** Ten-Danse : il se dandine et sautille en rythme. */
    private void dance(net.minecraft.world.entity.Entity who, float since, double amount, double size) {
        if (amount <= 0) {
            return;
        }
        Nudge.move(who, new Vec3(0, 0.18 * size * Math.abs(Math.sin(since * 9)) * amount, 0));
        Nudge.turn(who, 35 * Math.sin(since * 4.5) * amount);
        Nudge.tilt(who, forward, 12 * Math.sin(since * 9) * amount);
    }

    /** Attraction : des cœurs tournent autour de sa tête. */
    private void smitten(Brush brush, float time) {
        double shown = hit ? pulse(time, reach() + 0.15, 0.2, end(), 0.3) : 0;
        if (shown <= 0) {
            return;
        }
        Vec3 head = shown(target, 1, brush).add(0, 0.2 * power, 0);
        double far = girth(target) * 0.9;
        for (int k = 0; k < 4; k++) {
            double angle = time * 3 + k * Math.PI / 2;
            Vec3 at = head.add(Math.cos(angle) * far, 0.12 * power * Math.sin(angle * 2), Math.sin(angle) * far);
            heart(brush, at, 0.3 * power * shown, 0.2F * (float) Math.sin(time * 5 + k));
        }
    }

    /** Chatouille : deux plumes volent jusqu'à elle, puis la chatouillent de chaque côté. */
    private void tickle(Brush brush, float time) {
        double fly = ease((time - charge) / travel);
        double shown = pulse(time, charge - 0.1, 0.1, end() - 0.1, 0.2);
        if (shown <= 0) {
            return;
        }
        Vec3 from = mouth();
        Vec3 to = hit ? shown(target, 0.55, brush) : aim();
        for (int k = -1; k <= 1; k += 2) {
            Vec3 at;
            if (time < reach()) {
                at = from.lerp(to, fly).add(side.scale(k * 0.4 * power * Math.sin(Math.PI * fly))).add(0, 0.25 * power * Math.sin(Math.PI * fly), 0);
            } else {
                // Elles s'agitent de chaque côté de la cible
                double wag = Math.sin((time - reach()) * 26 + k);
                at = to.add(side.scale(k * (girth(target) * 0.9 + 0.1 * wag * power))).add(0, (0.15 * wag - 0.1) * power, 0);
            }
            float roll = (float) (k * 0.6 + 0.5 * Math.sin(time * 26 + k));
            brush.bright().color(0xFFFFFF, shown).sprite(Ink.FEATHER, 0, brush.closer(at, 0.2), 0.5 * power, roll);
        }
    }

    /** Ten-Danse : des notes volent de lui jusqu'à elle en ondulant. */
    private void notes(Brush brush, float time) {
        Vec3 from = mouth();
        Vec3 to = hit ? shown(target, 0.8, brush) : aim();
        for (int k = 0; k < 6 && lead; k++) {
            double done = (time - charge * 0.6 - k * 0.1) / (travel + charge * 0.4 + 0.1);
            if (done <= 0 || done >= 1) {
                continue;
            }
            Vec3 at = from.lerp(to, done).add(0, 0.3 * power * Math.sin(done * Math.PI * 3 + k), 0).add(side.scale(0.25 * power * Math.cos(done * Math.PI * 2 + k)));
            double size = 0.34 * power * Math.min(1, done * 6) * Math.min(1, (1 - done) * 4);
            brush.bright().color(k % 2 == 0 ? 0xFFE070 : 0xFF90C8, 1).sprite(Ink.NOTE, 0, brush.closer(at, 0.2), size, 0.3F * (float) Math.sin(time * 8 + k));
        }
    }

    /** Encore : un projecteur tombe sur la cible, et une boucle dorée tourne autour d'elle. */
    private void encore(Brush brush, float time) {
        double light = pulse(time, reach() - 0.1, 0.12, end(), 0.25);
        if (light <= 0) {
            return;
        }
        Vec3 feet = hit ? shown(target, 0, brush) : ground(aim());
        double far = hit ? girth(target) : 0.5 * power;
        double tall = (hit ? target.getBbHeight() : 0.5) + 2.2 * power;
        int steps = 6;
        Vec3[] path = new Vec3[steps + 1];
        double[] radius = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = feet.add(0, tall * (1 - part), 0);
            radius[i] = far * (0.25 + 0.95 * part) * light;
        }
        brush.bright().color(0xFFF0B0, 0.25 * light).tube(Ink.HALO, path, radius, 12, 3, -time);
        brush.color(0xFFF6D0, 0.6 * light).band(Ink.BEAM, feet.add(0, 0.04, 0), far * 1.15, far * 1.25, 0.08 * power, 8, time);
        if (hit) {
            double size = far * 1.1;
            for (int i = 0; i < 2; i++) {
                double level = target.getBbHeight() * (0.35 + 0.4 * i) + 0.08 * Math.sin(time * 6 + i);
                brush.color(0xFFE070, 0.8 * light).hoop(Ink.BEAM, feet.add(0, level, 0), forward, side, size, 0.05 * power, 1, time * (i == 0 ? 5 : -5));
            }
        }
    }

    private void heart(Brush brush, Vec3 at, double size, float roll) {
        if (size <= 0.01) {
            return;
        }
        brush.bright().color(0xFF70B0, 0.4).sprite(Ink.GLOW, 0, at, size * 2.4, 0);
        brush.color(0xFFFFFF, 1).sprite(Ink.HEART, 0, at, size, roll);
    }

    /** Des étoiles qui tournent au-dessus de sa tête : il est confus. */
    private void dizzy(Brush brush, float time) {
        double shown = pulse(time, reach() + 0.35, 0.15, end(), 0.2);
        Vec3 head = shown(target, 1, brush).add(0, 0.25, 0);
        double far = Math.max(0.35, target.getBbWidth() * 0.5);
        for (int i = 0; i < 4 && shown > 0; i++) {
            double angle = time * 6 + i * Math.PI / 2;
            Vec3 at = head.add(Math.cos(angle) * far, 0.08 * Math.sin(angle * 2), Math.sin(angle) * far);
            brush.bright().color(0xFFFFFF, shown).sprite(Ink.STAR, 0, at, 0.35 * power * shown, (float) angle);
        }
    }
}
