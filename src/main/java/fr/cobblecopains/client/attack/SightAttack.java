package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Clairvoyance, Œil Miracle, Détection et Flair : un grand œil perce la cible à jour, le regard de l'attaquant s'aiguise, ou il la flaire. */
final class SightAttack extends Attack {
    private static final float SHOW = 0.9F;
    private static final int TINT = 0xC890FF;
    private static final int SCENT = 0xFFE49A;

    enum Style {
        FORESIGHT, DETECT,
        /** Flair : il renifle, l'odeur de la cible vient à lui, puis il la passe au crible. */
        ODOR_SLEUTH,
        /** Œil Miracle : comme Clairvoyance, en rose. */
        MIRACLE_EYE,
        /** Lire-Esprit : il lit les gestes de la cible, une mire se pose sur elle. */
        MIND_READER,
        /** Verrouillage : un fin rayon rouge part de ses yeux, une mire rouge tourne puis se fixe sur la cible. */
        LOCK_ON
    }

    private final Style style;
    private boolean seen;
    private boolean flashed;
    /** Combien de traces il a déjà laissées au sol. */
    private int marks;

    SightAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        // Les traces au sol restent un peu après
        return show() + (style == Style.DETECT || style == Style.LOCK_ON ? 0.4F : 0);
    }

    /** La fin de ce qui flotte dans les airs. */
    private float show() {
        return charge + travel + SHOW;
    }

    private float arrival() {
        return charge + travel;
    }

    private int tint() {
        return style == Style.MIRACLE_EYE ? 0xFF80D0 : style == Style.MIND_READER ? 0x50E8C0 : style == Style.LOCK_ON ? 0xFF4040 : TINT;
    }

    /** L'œil de Clairvoyance, au-dessus de sa tête. */
    private Vec3 eye() {
        return body(attacker, 1).add(0, 0.6 * breath, 0);
    }

    /** Détection : ses pas glissés raclent le sol. Verrouillage : le point rouge brûle le sol sous la cible. */
    private void scuff(float time) {
        int life = (int) (20 * (end() - 0.1F - time));
        if (style == Style.DETECT && marks < 2 && time > charge + 0.125F + marks * 0.25F) {
            Vec3 feet = attacker.position().add(side.scale((marks == 0 ? 0.9 : -0.9) * breath));
            add(new Mark(level, Ink.CRACK, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(attacker) * 0.4 + 0.35 * breath, 3, life));
            marks++;
        }
        if (style == Style.LOCK_ON && hit && marks == 0 && time > arrival()) {
            Vec3 feet = body(target, 0);
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(target) * 0.3 + 0.3 * power, 4, life));
            marks++;
        }
    }

    /** Détection : il fait un pas de côté, puis de l'autre. */
    private Vec3 dodge(float time) {
        double done = (time - charge) / 0.5;
        return done <= 0 || done >= 1 ? Vec3.ZERO : side.scale(0.9 * breath * Math.sin(Math.PI * 2 * done));
    }

    @Override
    protected void tick(float time) {
        if (lead) {
            scuff(time);
        }
        if (style == Style.DETECT) {
            Nudge.move(attacker, dodge(time));
            if (!flashed && time > charge - 0.25F) {
                flashed = true;
                burst(mouth(), 0xE4F4FF, 0.3 * breath);
            }
            if (time > charge && time < charge + 0.5F) {
                add(smoke(Look.WIND, attacker.position().add(0, 0.1, 0), 10).size(0.25 * breath, 0.6 * breath));
            }
            return;
        }
        boolean smell = style == Style.ODOR_SLEUTH;
        if (smell) {
            // Il renifle, le museau en avant
            if (lead && time > 0.2F && time < arrival()) {
                Nudge.tilt(attacker, side.reverse(), 9 + 5 * Math.sin(time * 26) * pulse(time, 0.3, 0.1, arrival(), 0.1));
            }
            if (hit && time > 0.3F && time < arrival()) {
                // L'odeur de la cible file jusqu'à son nez
                Vec3 from = body(target, between(0.3, 0.9)).add(anywhere(-1).scale(girth(target) * 0.4));
                add(Bit.sprite(Ink.PUFF, from, 22, random).speed(mouth().subtract(from).scale(1 / 22.0)).fall(0, 1).color(SCENT, 0.5).lit().size(0.25 * power, 0.1 * breath));
            }
        } else if (time > 0.3F && time < charge) {
            Vec3 away = anywhere(-0.5).scale(between(0.6, 1.1) * breath);
            add(Bit.sprite(Ink.SPARK, eye().add(away), 9, random).speed(away.scale(-1 / 9.5)).color(tint(), 1).size(0.3 * breath, 0.1));
        }
        if (!seen && time >= arrival()) {
            seen = true;
            if (smell && lead) {
                burst(mouth(), SCENT, 0.4 * breath);
            }
            if (hit) {
                burst(body(target, 0.5), smell ? SCENT : tint(), 0.9 * power);
                knock(0.05);
            }
        }
        if (seen && hit && time < show() - 0.2F) {
            shiver(0.012);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        switch (style) {
            case DETECT -> detect(brush, time);
            case FORESIGHT, MIRACLE_EYE -> foresight(brush, time);
            case MIND_READER -> {
                foresight(brush, time);
                lock(brush, time);
            }
            case ODOR_SLEUTH -> sleuth(brush, time);
            case LOCK_ON -> {
                laser(brush, time);
                lock(brush, time);
            }
        }
    }

    /** Flair : une traînée d'odeur ondule de la cible à son nez, puis il la passe au crible. */
    private void sleuth(Brush brush, float time) {
        Vec3 nose = mouth();
        Vec3 from = hit ? body(target, 0.6) : aim();
        double shown = pulse(time, 0.3, 0.25, arrival() + 0.1, 0.2);
        if (shown > 0) {
            int steps = 14;
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                double wave = Math.sin(part * Math.PI * 3 - time * 9) * Math.sin(Math.PI * part);
                path[i] = from.lerp(nose, part).add(side.scale(0.3 * power * wave)).add(0, 0.15 * power * Math.cos(part * Math.PI * 2 - time * 7), 0);
                radius[i] = (0.25 * power * (1 - part) + 0.06 * breath) * shown;
            }
            brush.bright().color(SCENT, 0.45 * shown).tube(Ink.WIND, path, radius, 8, 1.2, time * 6, 2, time);
            brush.color(0xFFF6D8, 0.3 * shown).tube(Ink.HALO, path, radius, 8, 2, time * 4);
        }
        // Il a trouvé : un éclair au bout du nez
        double found = pulse(time, arrival(), 0.06, arrival() + 0.3, 0.15);
        if (lead && found > 0) {
            brush.bright().color(0xFFFFFF, found).sprite(Ink.FLASH, 0, brush.closer(nose, 0.3 * breath), 0.9 * breath * found, time * 5);
        }
        scan(brush, time, SCENT);
    }

    private void foresight(Brush brush, float time) {
        double open = pulse(time, 0.25, 0.3, show(), 0.25);
        if (lead && open > 0) {
            Vec3 eye = brush.closer(eye(), 0.4 * breath);
            double blink = 1 - 0.85 * pulse(time, charge - 0.3, 0.05, charge - 0.18, 0.05);
            brush.bright().color(tint(), 0.4 * open).sprite(Ink.GLOW, 0, eye, 2.4 * breath * open, 0);
            brush.color(0xFFFFFF, open * blink).sprite(Ink.EYE, 0, eye, 1.5 * breath * (0.6 + 0.4 * open), 0);
        }
        // Le regard file jusqu'à la cible
        Vec3 from = eye();
        // Ratée, elle regarde à côté
        Vec3 to = hit ? body(target, 0.55) : aim();
        double head = ease((time - charge) / travel);
        double gone = ease((time - arrival() - 0.3) / 0.3);
        if (head > 0.02 && gone < 1) {
            int steps = 8;
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = head * i / steps;
                path[i] = from.lerp(to, part);
                radius[i] = (0.08 + girth(target) * 0.8 * part) * (1 - gone);
            }
            brush.bright().color(tint(), 0.35).tube(Ink.HALO, path, radius, 12, 2, -time * 4);
            brush.color(0xFFFFFF, 0.5).tube(Ink.BEAM, path, radius, 12, 2, -time * 6, 2, time);
        }
        scan(brush, time, tint());
    }

    /** Lire-Esprit : quatre traits se referment sur la cible, il ne la ratera plus. */
    private void lock(Brush brush, float time) {
        double shown = hit ? pulse(time, arrival() + 0.15, 0.2, show(), 0.2) : 0;
        if (shown <= 0) {
            return;
        }
        Vec3 middle = brush.closer(shown(target, 0.5, brush), girth(target) + 0.2);
        double size = girth(target) * (2.2 - 1.1 * shown);
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 2 * i;
            Vec3 out = brush.slide(middle, Math.cos(angle) * size, Math.sin(angle) * size);
            Vec3 in = brush.slide(middle, Math.cos(angle) * size * 0.55, Math.sin(angle) * size * 0.55);
            brush.bright().color(style == Style.LOCK_ON ? 0xFF3030 : 0x30D8A8, 1).tube(Ink.BEAM_CORE, new Vec3[]{out, in}, new double[]{0.05 * power * shown, 0.05 * power * shown}, 6, 1, 0);
        }
    }

    /** Verrouillage : le rayon de visée, puis un cercle qui tourne et se resserre autour de la mire. */
    private void laser(Brush brush, float time) {
        Vec3 eyes = mouth().add(0, 0.1 * breath, 0);
        Vec3 spot = hit ? shown(target, 0.5, brush) : aim();
        double beam = pulse(time, 0.35, 0.15, arrival() + 0.3, 0.2);
        if (beam > 0) {
            double flick = 0.7 + 0.3 * Math.sin(time * 40);
            brush.bright().color(0xFF3030, 0.8 * beam * flick).streak(Ink.BEAM, eyes, spot, 0.07 * breath);
            brush.color(0xFFE0E0, beam).streak(Ink.BEAM_CORE, eyes, spot, 0.02 * breath);
            brush.color(0xFF4040, 0.8 * beam).sprite(Ink.GLOW, 0, eyes, 0.5 * breath, 0);
        }
        double ring = hit ? pulse(time, arrival(), 0.15, show(), 0.2) : 0;
        if (ring > 0) {
            Vec3 middle = brush.closer(spot, girth(target) + 0.2);
            double size = girth(target) * (3.6 - 1.6 * ease((time - arrival()) / 0.4));
            brush.bright().color(0xFF4040, 0.85 * ring).sprite(Ink.RING, 0, middle, size, (float) (time * 4 * (1 - ease((time - arrival()) / 0.5))));
            brush.color(0xFF2020, 0.3 * ring).sprite(Ink.GLOW, 0, middle, size * 0.8, 0);
        }
    }

    /** Il passe la cible au crible, de haut en bas. */
    private void scan(Brush brush, float time, int tint) {
        double scan = hit ? pulse(time, arrival(), 0.12, show(), 0.2) : 0;
        if (scan > 0) {
            Vec3 feet = body(target, 0);
            double far = girth(target) * 1.05;
            double level = target.getBbHeight() * (0.5 + 0.5 * Math.sin((time - arrival()) * 7));
            brush.bright().color(tint, 0.9 * scan).band(Ink.BEAM, feet.add(0, level, 0), far, far, 0.12 * power, 8, time);
            brush.color(0xFFFFFF, 0.5 * scan).band(Ink.HALO, feet.add(0, level - 0.1 * power, 0), far * 1.02, far * 1.02, 0.3 * power, 8, 0);
            Vec3 middle = brush.closer(body(target, 0.5), girth(target));
            double size = girth(target) * 2.4 * (1.3 - 0.3 * ease((time - arrival()) / 0.25));
            brush.color(tint, 0.8 * scan).sprite(Ink.RING, 0, middle, size, time);
            for (int i = 0; i < 4; i++) {
                double angle = Math.PI / 4 + i * Math.PI / 2 + time * 1.5;
                brush.color(0xFFFFFF, scan).sprite(Ink.SPARK, 0, brush.slide(middle, Math.cos(angle) * size * 0.45, Math.sin(angle) * size * 0.45), 0.3 * power, 0);
            }
        }
    }

    private void detect(Brush brush, float time) {
        Vec3 face = brush.closer(mouth(), 0.3 * breath);
        double glint = pulse(time, charge - 0.3, 0.06, charge - 0.05, 0.12);
        for (int eye = -1; eye <= 1 && glint > 0; eye += 2) {
            brush.bright().color(0xFFFFFF, glint).sprite(Ink.FLASH, 0, brush.slide(face, eye * 0.14 * breath, 0.06 * breath), 0.38 * breath * glint, time * 6);
        }
        // Il sent tout venir : un cercle s'élargit autour de lui
        double done = (time - charge + 0.2) / 0.45;
        if (done > 0 && done < 1) {
            double radius = girth(attacker) * (0.8 + 2.2 * ease(done));
            brush.bright().color(0xE4F4FF, 1 - done).band(Ink.BEAM, body(attacker, 0.45), radius, radius, 0.1 * breath, 8, 0);
        }
        // Là où il était, il ne reste que son image
        if (dodge(time).length() > 0.3 && (int) (time * 20) % 2 == 0) {
            brush.copy(attacker, body(attacker, 0));
        }
        double dome = pulse(time, charge + 0.45, 0.08, show(), 0.3);
        if (dome > 0) {
            double radius = girth(attacker) * 1.2;
            brush.bright().color(0xE4F4FF, 0.75 * dome).bubble(Ink.HEX, body(attacker, 0.5), radius, attacker.getBbHeight() * 0.6 + 0.4 * breath, dome, 4, time * 0.2);
        }
    }
}
