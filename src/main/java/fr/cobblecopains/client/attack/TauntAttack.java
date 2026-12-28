package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Rugissement, Mimi-Queue, Grimace, Groz'Yeux, Grincement, Hurlement et les attaques de voix : des ondes vers la cible, qui perd ses moyens. */
final class TauntAttack extends Attack {
    enum Style {
        GROWL, TAIL_WHIP, SCARY_FACE, LEER, SCREECH, SUPERSONIC,
        /** Hurlement : il se dresse et hurle, le souffle repousse la cible. */
        ROAR,
        /** Chant Canon : il chante, des notes de couleur filent vers la cible. */
        ROUND,
        /** Voix Enjôleuse : des ondes roses et des cœurs. */
        DISARMING_VOICE,
        /** Berceuse : il se balance en chantant, la cible s'endort. */
        SING,
        /** Mégaphone : un cri énorme, des ondes qui secouent tout. */
        HYPER_VOICE,
        /** Râle Mâle : un rugissement fier, des ondes dorées. */
        NOBLE_ROAR,
        /** Brouhaha : il crie à tue-tête en sautillant. */
        UPROAR,
        /** Bang Sonique : un boum qui balaie tout le terrain. */
        BOOMBURST,
        /** Aboiement : un grognement, des ondes sombres et hérissées. */
        SNARL,
        /** Chant Flamboyant : il chante à pleine voix, des notes de feu brûlent la cible. */
        TORCH_SONG,
        /** Strido-Son : un crissement de métal, des ondes carrées et grises. */
        METAL_SOUND,
        /** Écho : sa voix part vers la cible, puis revient en écho, plus pâle. */
        ECHOED_VOICE,
        /** Siffl'Herbe : il siffle dans une herbe, des notes et des feuilles endorment la cible. */
        GRASS_WHISTLE,
        /** Bourdon : il fait vibrer ses ailes, des ondes vertes bourdonnent jusqu'à la cible. */
        BUG_BUZZ,
        /** Sonic Boom : trois anneaux d'air claquent jusqu'à la cible. */
        SONIC_BOOM,
        /** Synchropeine : des ondes violettes partent de lui en rythme. */
        SYNCHRONOISE,
        /** Ondes Étranges : des ondes jaunes, bizarres, qui affaiblissent. */
        EERIE_IMPULSE,
        /** Confidence : il chuchote un secret, de petites ondes roses. */
        CONFIDE,
        /** Babil : un bavardage, de petites notes en rafale. */
        CHATTER,
        /** Vibrécaille : ses écailles s'entrechoquent, des ondes violettes. */
        CLANGING_SCALES,
        /** Overdrive : il gratte, une grande onde violette et jaune. */
        OVERDRIVE,
        /** Bruit Psychique : un bruit rose qui trouble l'esprit. */
        PSYCHIC_NOISE,
        /** Voix Envoûtante : une voix douce, des ondes roses. */
        ALLURING_VOICE
    }

    private static final int[] NOTES = {0xFF90C8, 0x90D0FF, 0xFFE070, 0xA0F0A0};

    private static final float SHOW = 0.9F;

    private final Style style;
    private boolean scared;
    /** Le final du grand spectacle (Bang Sonique, Vacarme Écailleux), ou null. */
    private final Finale finale;

    TauntAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.finale = style == Style.BOOMBURST ? new Finale(0x0C0C12, 0xE8ECFF, 0xFFFFFF) : style == Style.CLANGING_SCALES ? new Finale(0x0C0418, 0xA070FF, 0xF0E0FF) : null;
    }

    /** Berceuse et Siffl'Herbe : la cible s'endort. */
    private boolean sleepy() {
        return style == Style.SING || style == Style.GRASS_WHISTLE;
    }

    /** Mégaphone, Bang Sonique : les ondes font onduler le sol, de lui jusqu'à la cible. */
    private Crater ripple;
    private boolean scorched;

    /** La force de l'onde qui fait onduler le sol, 0 si le cri ne le fait pas. */
    private double rumble() {
        return switch (style) {
            case UPROAR, OVERDRIVE -> 0.9;
            case ROAR, NOBLE_ROAR, SONIC_BOOM, PSYCHIC_NOISE -> 0.8;
            case BUG_BUZZ, ECHOED_VOICE, TORCH_SONG -> 0.7;
            case SNARL, SCREECH -> 0.6;
            default -> 0;
        };
    }

    /** Les blocs du sol se soulèvent au passage de chaque onde, entre lui et la cible. */
    private void ripple(double strength) {
        ripple = new Crater();
        Vec3 home = body(attacker, 0).add(forward.scale(girth(attacker) * 0.6));
        Vec3 feet = body(target, 0);
        Vec3 start = new Vec3(home.x, groundBelow(level, home.add(0, 1, 0)), home.z);
        Vec3 stop = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z).add(forward.scale(girth(target) * 0.6 + 1.6 * Math.min(1.3, power)));
        double length = start.distanceTo(stop);
        int count = Math.max(2, (int) (length / 0.7));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = start.lerp(stop, part);
            double width = 0.7 + 2.0 * part * Math.min(1.3, power);
            for (int s = -2; s <= 2; s++) {
                Vec3 at = spot.add(side.scale(s * 0.5 * width * between(0.7, 1)));
                float born = charge + (float) (part * (travel + 0.2));
                ripple.heave(level, random, at, forward, between(0.5, 0.75) * strength * Math.min(1.3, power), between(18, 30), born, born + 0.25F);
            }
        }
    }

    @Override
    protected float end() {
        return charge + travel + SHOW;
    }

    @Override
    protected void tick(float time) {
        boolean acting = time >= charge && time < charge + SHOW;
        double rumble = rumble();
        if (rumble > 0 && acting && lead && ripple == null) {
            ripple(rumble);
        }
        if (lead && hit && !scorched && time >= charge + travel && (style == Style.TORCH_SONG || style == Style.OVERDRIVE)) {
            scorched = true;
            Vec3 floor = ground(body(target, 0).add(0, 0.5, 0));
            double wide = girth(target) * 0.6 + 1.2 * Math.min(1.3, power);
            if (style == Style.TORCH_SONG) {
                fires(Ink.FLAME, floor, wide, 10);
            } else {
                for (int i = 0; i < 5; i++) {
                    double angle = Math.PI * 2 * i / 5 + between(-0.3, 0.3);
                    double far = between(girth(target) * 0.5, wide);
                    Vec3 spot = floor.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                    spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, spot, between(0.6, 0.9) * Math.min(1.3, power), 3, 60));
                }
            }
        }
        switch (style) {
            case GROWL, SCREECH, METAL_SOUND -> {
                if (acting && lead && style == Style.METAL_SOUND) {
                    add(Bit.sprite(Ink.SPARK, mouth().add(anywhere(-1).scale(0.3 * breath)), 6, random).speed(anywhere(-1).scale(0.06)).color(0xFFFFFF, 1).size(0.2 * breath, 0.04));
                }
                if (acting && lead) {
                    Shake.at(mouth(), style == Style.GROWL ? 0.35 : 0.9);
                    add(smoke(Look.NORMAL, mouth(), 8).speed(forward.scale(0.2).add(anywhere(-1).scale(0.07))).color(0xFFFFFF, 0.6).size(0.15 * breath, 0.4 * breath));
                }
            }
            case TAIL_WHIP -> {
                // Il se dandine, dos à sa cible une fois sur deux
                if (lead && time > 0.2F && time < charge + SHOW) {
                    Nudge.turn(attacker, 28 * Math.sin((time - 0.2) * 13) * pulse(time, 0.2, 0.2, charge + SHOW, 0.2));
                }
                if (acting && lead) {
                    Vec3 tail = tail();
                    add(Bit.sprite(Ink.SPARK, tail.add(anywhere(-1).scale(0.4 * breath)), 14, random).speed(anywhere(0.2).scale(0.05)).color(0xFFF0A0, 1).size(0.3 * breath, 0.1));
                }
            }
            case ROAR, NOBLE_ROAR -> {
                if (lead && time > 0.2F) {
                    // Il se dresse pour prendre son souffle, puis se jette en avant
                    double rear = pulse(time, 0.2, 0.3, charge, 0.12);
                    double lunge = pulse(time, charge - 0.05, 0.1, charge + SHOW - 0.1, 0.2);
                    Nudge.tilt(attacker, side.reverse(), -22 * rear + 12 * lunge);
                }
                if (acting && lead) {
                    Shake.at(mouth(), 1.1);
                    add(smoke(Look.NORMAL, mouth(), 9).speed(forward.scale(0.3).add(anywhere(-1).scale(0.08))).color(0xFFFFFF, 0.6).size(0.25 * breath, 0.7 * breath));
                    // Le souffle balaie le sol jusqu'à la cible
                    Vec3 spot = body(attacker, 0).lerp(body(target, 0), between(0.15, 0.9)).add(side.scale(between(-0.6, 0.6)));
                    add(smoke(Look.NORMAL, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) + 0.1, spot.z), 12).speed(forward.scale(0.18)).fall(-0.002, 0.9).size(0.3 * power, 0.7 * power));
                }
            }
            case ROUND -> {
                // Les notes partent vers la cible en ondulant
                if (acting && lead && random.nextInt(2) == 0) {
                    Vec3 to = hit ? body(target, 0.6) : aim().add(0, 0.5, 0);
                    int life = 16;
                    Vec3 start = mouth().add(side.scale(between(-0.3, 0.3) * breath)).add(0, between(-0.1, 0.3) * breath, 0);
                    add(Bit.sprite(Ink.NOTE, start, life, random).speed(to.subtract(start).scale(1.0 / life).add(0, between(-0.02, 0.02), 0)).color(NOTES[random.nextInt(NOTES.length)], 1).size(0.65 * breath, 0.5 * power));
                }
            }
            case DISARMING_VOICE -> {
                // Des cœurs filent vers la cible avec les ondes
                if (acting && lead && random.nextInt(2) == 0) {
                    Vec3 to = hit ? body(target, 0.6) : aim().add(0, 0.5, 0);
                    int life = 14;
                    Vec3 start = mouth().add(side.scale(between(-0.3, 0.3) * breath));
                    add(Bit.sprite(Ink.HEART, start, life, random).speed(to.subtract(start).scale(1.0 / life)).color(0xFFFFFF, 1).size(0.4 * breath, 0.3 * power));
                }
            }
            case SING, GRASS_WHISTLE -> {
                // Il se balance en chantant, les notes flottent lentement
                if (lead && time > 0.2F && time < charge + SHOW) {
                    Nudge.tilt(attacker, forward, 10 * Math.sin((time - 0.2) * 5));
                }
                if (acting && lead && random.nextInt(3) == 0) {
                    Vec3 to = hit ? body(target, 0.8) : aim().add(0, 0.6, 0);
                    int life = 24;
                    Vec3 start = mouth().add(0, between(0, 0.3) * breath, 0);
                    boolean grass = style == Style.GRASS_WHISTLE;
                    add(Bit.sprite(Ink.NOTE, start, life, random).speed(to.subtract(start).scale(1.0 / life).add(0, between(-0.01, 0.03), 0)).color(grass ? 0xD0FF70 : NOTES[random.nextInt(NOTES.length)], 1).lit().size(0.55 * breath, 0.45 * power));
                    if (grass) {
                        add(Bit.flat(Ink.LEAF, start, life, random).speed(to.subtract(start).scale(1.0 / life).add(0, between(0, 0.03), 0)).lit().size(0.2 * breath, 0.16 * power));
                    }
                }
            }
            case UPROAR -> {
                // Il crie à tue-tête en sautillant
                if (acting && lead) {
                    Nudge.move(attacker, new Vec3(0, 0.1 * breath * Math.abs(Math.sin((time - charge) * 18)), 0).add(side.scale(0.04 * breath * Math.sin((time - charge) * 31))));
                    Shake.at(mouth(), 0.7);
                    if (random.nextInt(2) == 0) {
                        add(Bit.sprite(Ink.SPARK, mouth().add(anywhere(-0.5).scale(0.4 * breath)), 10, random).speed(anywhere(-0.5).scale(0.1)).color(0xFFE070, 1).size(0.35 * breath, 0.08));
                    }
                }
            }
            case BOOMBURST -> {
                if (acting && lead) {
                    Shake.at(mouth(), 1.6);
                    add(smoke(Look.NORMAL, mouth(), 8).speed(anywhere(-0.3).scale(0.25)).color(0xFFFFFF, 0.6).size(0.3 * breath, 0.9 * breath));
                }
            }
            case SNARL -> {
                // Il grogne, les crocs dehors
                if (acting && lead) {
                    Shake.at(mouth(), 0.5);
                    Nudge.move(attacker, side.scale(0.02 * breath * Math.sin(time * 50)));
                    if (random.nextInt(2) == 0) {
                        add(smoke(Look.DARK, mouth(), 10).speed(forward.scale(0.18).add(anywhere(-1).scale(0.06))).size(0.2 * breath, 0.5 * breath));
                    }
                }
            }
            case TORCH_SONG -> {
                // Il chante la tête haute, des notes de feu filent vers la cible
                if (lead && time > 0.2F && time < charge + SHOW) {
                    Nudge.tilt(attacker, side.reverse(), -12 * pulse(time, 0.2, 0.3, charge + SHOW, 0.2));
                }
                if (acting && lead && random.nextInt(2) == 0) {
                    Vec3 to = hit ? body(target, 0.6) : aim().add(0, 0.5, 0);
                    int life = 14;
                    Vec3 start = mouth().add(side.scale(between(-0.3, 0.3) * breath)).add(0, between(0, 0.3) * breath, 0);
                    Vec3 way = to.subtract(start).scale(1.0 / life);
                    add(Bit.sprite(Ink.NOTE, start, life, random).speed(way).color(random.nextBoolean() ? 0xFFB040 : 0xFF6030, 1).lit().size(0.55 * breath, 0.45 * power));
                    add(Bit.sprite(Ink.FLAME, start, life, random).speed(way).size(0.5 * breath, 0.3 * power));
                }
                if (hit && time > charge + travel && time < end() - 0.15F && random.nextInt(2) == 0) {
                    // Son attaque spéciale monte
                    double angle = between(0, Math.PI * 2);
                    double far = girth(attacker) * 0.8;
                    Vec3 spot = body(attacker, between(0, 0.4)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                    add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.07, 0)).color(0xFF6048, 1).size(0.3 * breath, 0.1));
                }
            }
            case BUG_BUZZ -> {
                if (acting && lead) {
                    // Il vibre si vite qu'il en tremble
                    Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.04 * breath));
                    add(Bit.sprite(Ink.SPARK, mouth().add(anywhere(-1).scale(0.4 * breath)), 10, random).speed(forward.scale(0.15)).color(0xC8F060, 1).size(0.25 * breath, 0.06));
                }
            }
            case HYPER_VOICE -> {
                if (acting && lead && ripple == null) {
                    ripple(1);
                }
                if (acting && lead) {
                    Shake.at(mouth(), 0.9);
                    add(smoke(Look.NORMAL, mouth(), 8).speed(forward.scale(0.3).add(anywhere(-1).scale(0.08))).color(0xFFFFFF, 0.6).size(0.25 * breath, 0.7 * breath));
                }
            }
            case ECHOED_VOICE -> {
                if (acting && lead && random.nextInt(2) == 0) {
                    Shake.at(mouth(), 0.4);
                    add(smoke(Look.NORMAL, mouth(), 8).speed(forward.scale(0.2).add(anywhere(-1).scale(0.06))).color(0xFFFFFF, 0.5).size(0.15 * breath, 0.45 * breath));
                }
            }
            case SUPERSONIC -> {
                if (acting && lead) {
                    add(Bit.sprite(Ink.SPARK, mouth(), 8, random).speed(forward.scale(0.15).add(anywhere(-1).scale(0.05))).color(0xFFF07A, 1).size(0.25 * breath, 0.1));
                }
            }
            case SCARY_FACE -> {
                if (time > charge - 0.6F && time < charge + travel) {
                    Vec3 at = face(time);
                    for (int i = 0; i < 3; i++) {
                        add(smoke(Look.DARK, at.add(anywhere(-1).scale(0.8 * power)), 14).speed(anywhere(0).scale(0.04)).size(0.5 * power, power));
                    }
                }
            }
        }
        if (style == Style.LEER && lead && time > 0.3F && time < charge) {
            Nudge.tilt(attacker, side.reverse(), 8 * ease((time - 0.3) / 0.3));
        }
        if (time >= charge + travel && time < end() - 0.15F) {
            if (!scared) {
                scared = true;
                if (finale != null && hit) {
                    // Le son fend le sol sous la cible
                    finale.strike(aim(), time, 10);
                }
                if (style == Style.SCARY_FACE) {
                    Shake.at(aim(), 1);
                    burst(aim(), Look.DARK.glow, 1.5 * power);
                }
                knock(style == Style.TAIL_WHIP || sleepy() ? 0.05 : style == Style.ROAR || style == Style.HYPER_VOICE || style == Style.BOOMBURST ? 0.4 : style == Style.BUG_BUZZ ? 0.3 : 0.18);
                if (style == Style.ROAR && hit) {
                    burst(body(target, 0.6), 0xFFE8B0, 1.2 * power);
                }
                if (style == Style.ROUND && hit) {
                    burst(body(target, 0.6), 0xFFD0F0, 1.1 * power);
                }
                if (style == Style.DISARMING_VOICE && hit) {
                    burst(body(target, 0.6), 0xFF9AD0, 1.1 * power);
                }
                if (style == Style.HYPER_VOICE && hit) {
                    burst(body(target, 0.6), 0xFFF4D0, 1.4 * power);
                    Shake.at(aim(), 0.8);
                }
                if (style == Style.BUG_BUZZ && hit) {
                    impact(Look.BUG, body(target, 0.55), 1.3);
                }
                if (style == Style.ECHOED_VOICE && hit) {
                    burst(body(target, 0.6), 0xD8E8FF, 1.1 * power);
                }
                if (style == Style.UPROAR && hit) {
                    burst(body(target, 0.6), 0xFFF0A0, 1.2 * power);
                }
                if (style == Style.BOOMBURST && hit) {
                    burst(body(target, 0.6), 0xFFFFFF, 1.7 * power);
                    Shake.at(aim(), 1.3);
                }
                if (style == Style.SNARL && hit) {
                    burst(body(target, 0.6), 0x8A60D0, 1.2 * power);
                }
                if (style == Style.TORCH_SONG && hit) {
                    impact(Look.FIRE, body(target, 0.5), 1.3);
                    fires(Ink.FLAME, ground(aim()), target.getBbWidth() * 0.6 + 0.5 * power, 8);
                }
            }
            shiver(style == Style.TAIL_WHIP || sleepy() ? 0.012 : style == Style.SCREECH || style == Style.METAL_SOUND || style == Style.ROAR || style == Style.HYPER_VOICE || style == Style.UPROAR || style == Style.BOOMBURST || style == Style.BUG_BUZZ ? 0.06 : 0.035);
            if (hit && style != Style.SUPERSONIC && style != Style.ROAR && style != Style.ROUND && style != Style.DISARMING_VOICE && !sleepy() && style != Style.HYPER_VOICE && style != Style.UPROAR && style != Style.BOOMBURST && style != Style.TORCH_SONG && style != Style.ECHOED_VOICE && style != Style.BUG_BUZZ && style != Style.SONIC_BOOM && style != Style.SYNCHRONOISE && style != Style.EERIE_IMPULSE && style != Style.CONFIDE && style != Style.CHATTER && style != Style.CLANGING_SCALES && style != Style.OVERDRIVE && style != Style.PSYCHIC_NOISE && style != Style.ALLURING_VOICE) {
                // Ses forces le quittent : de petites lumières tombent
                double angle = between(0, Math.PI * 2);
                double far = girth(target) * 0.8;
                Vec3 spot = body(target, between(0.6, 1.1)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                add(Bit.sprite(Ink.SPARK, spot, 12, random).speed(new Vec3(0, -0.07, 0)).color(style == Style.SCARY_FACE ? 0xB080F0 : 0x80B0FF, 1).size(0.28 * power, 0.12 * power));
            }
            if (hit && sleepy() && random.nextInt(2) == 0) {
                // Elle s'endort : des bulles montent de sa tête
                add(Bit.sprite(Ink.BUBBLE, body(target, 1).add(anywhere(-1).scale(0.2 * power)), 22, random).speed(new Vec3(0, 0.03, 0)).color(0xC8E0FF, 1).size(0.16 * power, 0.32 * power));
            }
        }
    }

    /** Deux yeux immenses s'ouvrent dans son dos, et leur regard traverse la cible. */
    private void leer(Brush brush, float time) {
        Vec3 from = shown(attacker, 0.85, brush).add(0, 0.55 * breath, 0);
        double open = pulse(time, charge - 0.45, 0.15, charge + 0.75, 0.2);
        if (lead && open > 0) {
            double size = 1.9 * breath * (0.7 + 0.3 * open);
            Vec3 at = brush.closer(from, 0.5 * breath);
            brush.bright().color(0xFF3020, 0.35 * open).sprite(Ink.GLOW, 0, at, size * 1.5, 0);
            brush.color(0xFF5A48, open).sprite(Ink.EYES, 0, at, size, 0);
            double glint = pulse(time, charge - 0.15, 0.08, charge + 0.25, 0.15);
            for (int eye = -1; eye <= 1; eye += 2) {
                brush.color(0xFFD0C0, glint).sprite(Ink.FLASH, 0, brush.closer(brush.slide(at, eye * 0.26 * size, 0), 0.1), 1.3 * breath * glint, time * 5);
            }
        }
        for (int i = 0; i < 3; i++) {
            double done = (time - charge - i * 0.12) / (travel + 0.15);
            if (done > 0 && done < 1) {
                Vec3 at = brush.closer(from.lerp(body(target, 0.6), done), 0.4 * power);
                brush.bright().color(0xFF5A48, 0.8 * (1 - done * done)).sprite(Ink.EYES, 0, at, (1.4 + 1.2 * done) * power, 0);
            }
        }
    }

    /** Bang Sonique : de grandes ondes au ras du sol, tout autour de lui. */
    private void boom(Brush brush, float time) {
        Vec3 feet = shown(attacker, 0, brush).add(0, 0.08, 0);
        for (int k = 0; lead && k < 3; k++) {
            double done = (time - charge - k * 0.12) / 0.6;
            if (done > 0 && done < 1) {
                double radius = girth(attacker) + 4 * ease(done);
                brush.bright().color(0xFFFFFF, 0.8 * (1 - done)).band(Ink.WIND, feet, radius, radius * 1.05, 0.9 * breath * (1 - done), 16, time * 3);
            }
        }
    }

    /** Écho : trois ondes vers la cible, puis leur écho qui revient, plus pâle et plus large. */
    private void echo(Brush brush, float time) {
        voice(brush, time, 3, 0.14, 1, 0xFFFFFF, 0xA8C8FF);
        Vec3 from = body(target, 0.5);
        Vec3 to = mouth();
        Vec3 half = to.subtract(from).normalize().scale(0.06 * power);
        for (int i = 0; lead && i < 3; i++) {
            double done = (time - charge - travel - 0.1 - i * 0.14) / (travel + 0.2);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done * 0.7);
                double radius = (0.6 + 0.8 * done) * power;
                double shown = Math.min(1, (1 - done) * 2) * 0.6;
                brush.bright().color(0xA8C8FF, shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.15}, 16, 0.5, 0, 4, time);
            }
        }
    }

    /** Des ondes qui grandissent en filant vers la cible. */
    private void voice(Brush brush, float time, int count, double gap, double grow, int rgb, int halo) {
        Vec3 from = mouth();
        Vec3 to = body(target, 0.5);
        Vec3 half = to.subtract(from).normalize().scale(0.07 * power);
        for (int i = 0; lead && i < count; i++) {
            double done = (time - charge - i * gap) / (travel + 0.2);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done);
                double radius = (0.25 + grow * done) * power;
                double shown = Math.min(1, (1 - done) * 3);
                brush.bright().color(rgb, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.15}, 16, 0.5, 0, 4, time);
                brush.color(halo, 0.45 * shown).tube(Ink.HALO, new Vec3[]{at.subtract(half.scale(2.5)), at.add(half)}, new double[]{radius * 0.85, radius * 1.3}, 16, 0.5, 0, 4, time);
            }
        }
    }

    /** Aboiement : des ondes sombres, hérissées, qui tremblent. */
    private void snarl(Brush brush, float time) {
        Vec3 from = mouth();
        Vec3 to = body(target, 0.5);
        Vec3 half = to.subtract(from).normalize().scale(0.07 * power);
        for (int i = 0; lead && i < 6; i++) {
            double done = (time - charge - i * 0.1) / (travel + 0.2);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done);
                double radius = (0.2 + 0.9 * done) * power * (1 + 0.1 * Math.sin(time * 60 + i * 2));
                double shown = Math.min(1, (1 - done) * 3);
                brush.bright().color(i % 2 == 0 ? 0xA080F0 : 0x7A58C8, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.1}, 4 + i % 2, 0.5, 0, 3, time * 2);
                brush.color(0x6040A0, 0.5 * shown).tube(Ink.HALO, new Vec3[]{at.subtract(half.scale(2)), at.add(half)}, new double[]{radius * 0.85, radius * 1.2}, 6, 0.5, 0, 3, 0);
            }
        }
    }

    /** Des étoiles qui tournent au-dessus de sa tête. */
    private void dizzy(Brush brush, float time) {
        double shown = pulse(time, charge + travel, 0.15, end(), 0.2);
        Vec3 head = body(target, 1).add(0, 0.2, 0);
        double far = Math.max(0.35, target.getBbWidth() * 0.5);
        for (int i = 0; i < 4 && shown > 0; i++) {
            double angle = time * 6 + i * Math.PI / 2;
            Vec3 at = head.add(Math.cos(angle) * far, 0.08 * Math.sin(angle * 2), Math.sin(angle) * far);
            brush.bright().color(0xFFFFFF, shown).sprite(Ink.STAR, 0, at, 0.35 * power * shown, (float) angle);
        }
    }

    private Vec3 tail() {
        Vec3 tail = locator("tail_tip", "tail");
        return tail != null ? tail : body(attacker, 0.4).subtract(forward.scale(attacker.getBbWidth() * 0.7));
    }

    /** Le visage monte derrière l'attaquant, puis se jette sur la cible. */
    private Vec3 face(float time) {
        double up = ease((time - charge + 0.6) / 0.5);
        Vec3 behind = body(attacker, 0.6 + 0.6 * up).add(0, 0.5 * power * up, 0).subtract(forward.scale(attacker.getBbWidth() * 0.5));
        double done = Math.max(0, (time - charge) / travel);
        return behind.lerp(body(target, 0.7), Math.min(1, done * done));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (ripple != null) {
            ripple.draw(brush, time);
        }
        if (finale != null) {
            finale.draw(brush, time);
        }
        switch (style) {
            case LEER -> leer(brush, time);
            case SUPERSONIC -> {
                // Des ondes en spirale, puis la cible voit des étoiles
                Vec3 from = mouth();
                Vec3 to = body(target, 0.6);
                Vec3 half = to.subtract(from).normalize().scale(0.05 * power);
                for (int i = 0; lead && i < 7; i++) {
                    double done = (time - charge - i * 0.1) / (travel + 0.2);
                    if (done > 0 && done < 1) {
                        Vec3 at = from.lerp(to, done);
                        double radius = (0.15 + 0.75 * done) * power * (1 + 0.15 * Math.sin(time * 50 + i));
                        double shown = Math.min(1, (1 - done) * 3);
                        brush.bright().color(i % 2 == 0 ? 0xFFF07A : 0x9CE8FF, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.15}, 14, 0.5, 0, 4, time * 3);
                    }
                }
                if (hit) {
                    dizzy(brush, time);
                }
            }
            case SCREECH, METAL_SOUND -> {
                // Des ondes hérissées, qui tournent à l'envers l'une de l'autre
                Vec3 from = mouth();
                Vec3 to = body(target, 0.5);
                Vec3 half = to.subtract(from).normalize().scale(0.07 * power);
                for (int i = 0; lead && i < 9; i++) {
                    double done = (time - charge - i * 0.08) / (travel + 0.2);
                    if (done > 0 && done < 1) {
                        Vec3 at = from.lerp(to, done).add(side.scale(0.12 * power * Math.sin(time * 60 + i)));
                        double radius = (0.2 + 1.05 * done) * power * (1 + 0.12 * Math.sin(time * 70 + i * 2));
                        double shown = Math.min(1, (1 - done) * 3);
                        boolean metal = style == Style.METAL_SOUND;
                        int sides = metal ? 4 : 3 + i % 3;
                        brush.bright().color(i % 2 == 0 ? metal ? 0xB8C8D8 : 0xE0A0FF : 0xFFFFFF, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.1}, sides, 0.5, 0, 3, 0);
                        brush.color(metal ? 0x7A8CA8 : 0xB060FF, 0.6 * shown).tube(Ink.HALO, new Vec3[]{at.subtract(half.scale(2)), at.add(half)}, new double[]{radius * 0.85, radius * 1.2}, metal ? 4 : sides + 2, 0.5, 0, 3, 0);
                    }
                }
            }
            case ROAR -> {
                // De grandes ondes, plus fortes que Rugissement, et le vent autour de la cible
                Vec3 from = mouth();
                Vec3 to = body(target, 0.5);
                Vec3 half = to.subtract(from).normalize().scale(0.06 * power);
                for (int i = 0; lead && i < 6; i++) {
                    double done = (time - charge - i * 0.11) / (travel + 0.2);
                    if (done > 0 && done < 1) {
                        Vec3 at = from.lerp(to, done);
                        double radius = (0.25 + 0.85 * done) * power;
                        double shown = Math.min(1, (1 - done) * 3);
                        brush.bright().color(0xFFFFFF, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.15}, 16, 0.5, 0, 4, time);
                        brush.color(0xFFD890, 0.35 * shown).tube(Ink.HALO, new Vec3[]{at.subtract(half.scale(2.5)), at.add(half)}, new double[]{radius * 0.85, radius * 1.3}, 16, 0.5, 0, 4, time);
                    }
                }
                double blown = hit ? pulse(time, charge + travel, 0.1, end(), 0.25) : 0;
                if (blown > 0) {
                    double far = girth(target);
                    brush.bright().color(0xFFFFFF, 0.8 * blown).band(Ink.WIND, body(target, 0.1), far, far * 1.3, target.getBbHeight() * 0.9, 3, time * 5);
                }
            }
            case HYPER_VOICE -> voice(brush, time, 7, 0.08, 1.3, 0xFFFFFF, 0xFFE8A0);
            case BUG_BUZZ -> voice(brush, time, 8, 0.07, 1.15, 0xE8FFB8, 0x80C020);
            case SONIC_BOOM -> voice(brush, time, 3, 0.12, 1.1, 0xFFFFFF, 0xD0D8E0);
            case SYNCHRONOISE -> voice(brush, time, 6, 0.09, 1.2, 0xF0D8FF, 0xA060E0);
            case EERIE_IMPULSE -> voice(brush, time, 7, 0.08, 1.1, 0xFFF4A0, 0xD8B020);
            case CONFIDE -> voice(brush, time, 3, 0.1, 0.8, 0xFFE0F0, 0xFF90C8);
            case CHATTER -> voice(brush, time, 6, 0.07, 1, 0xFFF8D0, 0x90D0FF);
            case PSYCHIC_NOISE -> voice(brush, time, 6, 0.08, 1.1, 0xFFD0F0, 0xE070D0);
            case ALLURING_VOICE -> voice(brush, time, 5, 0.09, 1, 0xFFE0F4, 0xFF90C8);
            case OVERDRIVE -> voice(brush, time, 9, 0.07, 1.5, 0xF0D0FF, 0xFFE040);
            case CLANGING_SCALES -> voice(brush, time, 7, 0.08, 1.2, 0xE0C8FF, 0x8058E0);
            case ECHOED_VOICE -> echo(brush, time);
            case NOBLE_ROAR -> voice(brush, time, 6, 0.11, 0.9, 0xFFE8A0, 0xFFC040);
            case UPROAR -> voice(brush, time, 8, 0.07, 1, 0xFFF0A0, 0xFFC040);
            case BOOMBURST -> {
                voice(brush, time, 9, 0.06, 1.6, 0xFFFFFF, 0xC8E8FF);
                boom(brush, time);
            }
            case DISARMING_VOICE -> voice(brush, time, 5, 0.12, 0.9, 0xFFB8E0, 0xFF80C0);
            case SNARL -> snarl(brush, time);
            case TORCH_SONG -> voice(brush, time, 5, 0.12, 1, 0xFFC060, 0xFF5020);
            case GROWL -> {
                Vec3 from = mouth();
                Vec3 to = body(target, 0.5);
                for (int i = 0; lead && i < 5; i++) {
                    double done = (time - charge - i * 0.15) / (travel + 0.25);
                    if (done > 0 && done < 1) {
                        Vec3 at = from.lerp(to, done);
                        Vec3 half = to.subtract(from).normalize().scale(0.09 * power);
                        double radius = (0.2 + 0.95 * done) * power;
                        double shown = Math.min(1, (1 - done) * 3);
                        brush.bright().color(0xFFFFFF, 0.95 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.12}, 14, 0.5, 0, 4, time);
                        brush.color(0xFFE8B0, 0.5 * shown).tube(Ink.HALO, new Vec3[]{at.subtract(half.scale(2)), at.add(half)}, new double[]{radius * 0.9, radius * 1.2}, 14, 0.5, 0, 4, time);
                    }
                }
            }
            case TAIL_WHIP -> {
                Vec3 tail = tail();
                for (int i = 0; lead && i < 5; i++) {
                    double since = time - charge + 0.1 - i * 0.2;
                    double to = ease(since / 0.12);
                    double from = ease((since - 0.1) / 0.16);
                    boolean left = i % 2 == 0;
                    brush.bright().color(0xFFFFFF, 0.9).cut(Ink.BEAM, brush.closer(tail, 0.3), 1.8 * breath, left ? 0 : Math.PI, from, to, 0.26 * breath, 0);
                    brush.color(0xFFE890, 0.6).cut(Ink.HALO, brush.closer(tail, 0.3), 1.95 * breath, left ? 0 : Math.PI, from, to, 0.5 * breath, 0);
                }
            }
            case SCARY_FACE -> {
                double up = ease((time - charge + 0.6) / 0.5);
                double done = Math.max(0, (time - charge) / travel);
                double gone = ease((time - charge - travel) / 0.35);
                if (up > 0 && gone < 1) {
                    Vec3 at = brush.closer(face(time), 0.6 * power);
                    double size = (1.7 * up + 1.1 * Math.min(1, done * done) + 0.8 * gone) * power;
                    brush.bright().color(Look.DARK.glow, 0.22 * up * (1 - gone)).sprite(Ink.GLOW, 0, at, size * 2.4, 0);
                    brush.color(0xFFFFFF, up * (1 - gone)).sprite(Ink.FACE, 0, at, size, 0.06F * (float) Math.sin(time * 30));
                }
            }
        }
    }
}
