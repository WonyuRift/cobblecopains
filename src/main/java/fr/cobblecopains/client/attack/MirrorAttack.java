package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les attaques qui copient. L'attaque copiée suit. */
final class MirrorAttack extends Attack {
    private static final float SHOW = 0.45F;
    private static final int GLASS = 0xBFE8FF;
    private static final int FRAME = 0xFFD24A;
    private static final int SCAN = 0xA8FFC8;
    /** Photocopie : quand la copie apparaît. */
    private static final float APPEAR = 0.45F;

    enum Style {
        /** Mimique : un grand miroir apparaît devant lui et renvoie la lumière vers la cible. */
        MIRROR_MOVE,
        /** Photocopie : une lumière de photocopieuse passe sur lui, un double sort à côté puis s'efface. */
        COPYCAT,
        /** Moi d'Abord : il fonce devant la cible, lui prend son attaque et revient avec. */
        ME_FIRST,
        /** Copie : un miroir rose apparaît devant lui, la lumière de la cible vient s'y graver. */
        MIMIC,
        /** Voile Miroir : son corps devient un miroir, qui renvoie l'attaque en rayons de couleur. */
        MIRROR_COAT
    }

    private final Style style;
    private final double tall;
    private final double wide;
    private boolean shone;
    private boolean reached;
    private boolean copied;
    private boolean gone;

    MirrorAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.tall = 0.9 * breath + 0.5;
        this.wide = 0.62 * tall;
    }

    @Override
    protected float end() {
        return switch (style) {
            case MIRROR_MOVE, MIMIC, MIRROR_COAT -> charge + travel + SHOW;
            case COPYCAT -> charge + 0.55F;
            case ME_FIRST -> charge + travel + 0.35F;
        };
    }

    /** Photocopie : où se tient la copie, un peu en arrière, à côté de lui. */
    private Vec3 copySpot() {
        return body(attacker, 0).add(side.scale(girth(attacker) * 1.6 + 0.3)).subtract(forward.scale(girth(attacker) * 1.4 + 0.3));
    }

    /** Photocopie : quand la copie s'efface. */
    private float vanish() {
        return charge + 0.3F;
    }

    /** Moi d'Abord : jusqu'où il fonce. */
    private double reach() {
        double gap = body(target, 0).subtract(body(attacker, 0)).multiply(1, 0, 1).length();
        return Math.max(0, gap - girth(attacker) - girth(target) - 0.4) * 0.9;
    }

    /** Moi d'Abord : où il en est de sa course, de 0 à 1. */
    private double rush(float time) {
        return ease(pulse(time, 0.05, 0.2, charge + 0.25, 0.25));
    }

    /** Moi d'Abord : devant la cible, là où il lui prend l'attaque. */
    private Vec3 front() {
        return body(target, 0.55).subtract(forward.scale(girth(target) + 0.2));
    }

    private void copycat(float time) {
        if (!copied && time >= APPEAR) {
            copied = true;
            burst(copySpot().add(0, attacker.getBbHeight() * 0.5, 0), 0xFFFFFF, 1.1 * breath);
        }
        if (!gone && time >= vanish()) {
            gone = true;
            Vec3 at = copySpot().add(0, attacker.getBbHeight() * 0.5, 0);
            burst(at, SCAN, 1.2 * breath);
            for (int i = 0; i < 8; i++) {
                add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).scale(girth(attacker) * 0.6)), random.nextInt(10, 18), random).speed(new Vec3(0, 0.05, 0)).color(i % 2 == 0 ? 0xFFFFFF : SCAN, 1).size(0.3 * breath, 0.08));
            }
        }
        if (!shone && time >= charge) {
            shone = true;
            burst(body(attacker, 0.6), SCAN, 1.2 * breath);
        }
    }

    private void meFirst(float time) {
        double rush = rush(time);
        if (lead && rush > 0) {
            Nudge.move(attacker, forward.scale(reach() * rush));
        }
        if (rush > 0.05 && rush < 0.95 && time < charge) {
            Vec3 at = body(attacker, 0.5).add(forward.scale(reach() * rush));
            add(smoke(Look.WIND, at.subtract(forward.scale(girth(attacker))), 10).speed(forward.scale(-0.06)).size(0.3 * breath, 0.6 * breath));
        }
        if (!shone && time >= 0.25F) {
            shone = true;
            // Il lui prend son attaque
            Vec3 at = front();
            burst(at, 0xFFE070, 1.2 * power);
            add(Bit.sprite(Ink.RING, at, 9, random).color(0xFFF0B0, 1).size(0.4 * power, 2.4 * power));
            for (int i = 0; i < 8; i++) {
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 14), random).speed(anywhere(-0.3).scale(between(0.08, 0.18) * power)).fall(0.01, 0.9).color(i % 2 == 0 ? 0xFFFFFF : 0xFFE070, 1).size(0.3 * power, 0.06));
            }
        }
        if (!reached && time >= charge + travel) {
            reached = true;
            burst(body(attacker, 0.6), 0xFFE070, 1.1 * breath);
        }
    }

    /** Photocopie : la lumière passe deux fois sur lui et sur sa copie. */
    private void drawCopycat(Brush brush, float time) {
        if (time >= APPEAR && time < vanish()) {
            brush.copy(attacker, copySpot());
        }
        double scan = (time - 0.2) / (charge - 0.2);
        if (scan <= 0 || scan >= 1) {
            return;
        }
        double pass = scan * 2 % 1;
        double alpha = Math.sin(Math.PI * pass);
        for (int k = 0; k < 2; k++) {
            if (k == 1 && time < APPEAR) {
                continue;
            }
            Vec3 feet = k == 0 ? shown(attacker, 0, brush) : copySpot();
            double far = girth(attacker) * 0.9;
            Vec3 at = feet.add(0, (1 - pass) * (attacker.getBbHeight() + 0.1), 0);
            brush.bright().color(SCAN, 0.4 * alpha).box(Ink.HALO, at, side.scale(far), new Vec3(0, 0.03 * breath, 0), forward.scale(far));
            brush.color(0xFFFFFF, 0.6 * alpha).box(Ink.HALO, at, side.scale(far * 0.9), new Vec3(0, 0.006 * breath, 0), forward.scale(far * 0.9));
        }
    }

    /** Moi d'Abord : des traits de vitesse, puis la lumière volée qui revient avec lui. */
    private void drawMeFirst(Brush brush, float time) {
        double rush = rush(time);
        if (rush > 0.05 && rush < 0.95) {
            Vec3 center = shown(attacker, 0.5, brush);
            Vec3 way = time < 0.3F ? forward : forward.scale(-1);
            for (int i = 0; i < 4; i++) {
                Vec3 start = center.add(side.scale((i - 1.5) * 0.25 * breath)).add(0, ((i * 3) % 4 - 1.5) * 0.15 * attacker.getBbHeight(), 0);
                brush.bright().color(i % 2 == 0 ? 0xFFFFFF : 0xFFE8A0, 0.8).streak(Ink.BEAM, start, start.subtract(way.scale(1.2 * breath)), 0.07 * breath);
            }
        }
        double head = ease((time - charge) / (travel + 0.25));
        if (head > 0 && head < 1) {
            Vec3 at = front().lerp(body(attacker, 0.55).add(forward.scale(reach() * rush)), head);
            brush.bright().color(0xFFE070, 0.7).sprite(Ink.GLOW, 0, at, 1.1 * breath, 0);
            brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, at, 0.5 * breath, time * 6);
        }
    }

    /** Voile Miroir : l'éclat des coups reçus se rassemble sur lui, puis repart. */
    private void coat(float time) {
        if (time > 0.15F && time < charge) {
            Vec3 away = anywhere(-0.4).scale(girth(attacker) * 1.8);
            add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 9, random).speed(away.scale(-1 / 9.5)).color(random.nextBoolean() ? 0xFFB0E8 : GLASS, 1).size(0.3 * breath, 0.1));
        }
        if (!shone && time >= charge) {
            shone = true;
            burst(body(attacker, 0.5), 0xC0A0FF, 0.7 * breath);
            Shake.at(body(attacker, 0.5), 0.5);
        }
        if (!reached && time >= charge + travel) {
            reached = true;
            if (hit) {
                impact(Look.MAGIC, body(target, 0.5), 1.4);
                Shake.at(aim(), 1);
            }
        }
    }

    /** Voile Miroir : un voile de verre autour de lui, puis trois rayons vers la cible. */
    private void drawCoat(Brush brush, float time) {
        double shown = pulse(time, 0.15, 0.3, charge + travel + 0.15, 0.25);
        Vec3 middle = shown(attacker, 0.5, brush);
        double far = girth(attacker) * 1.2;
        if (shown > 0) {
            double tall = attacker.getBbHeight() * 0.62 + 0.1;
            brush.bright().color(0xE0F0FF, 0.75 * shown).bubble(Ink.PANE, middle, far, tall, shown, 5, time * 0.25);
            brush.color(0xFFC8F0, 0.3 * shown).bubble(Ink.HALO, middle, far * 1.03, tall * 1.03, shown, 3, -time * 0.4);
        }
        Vec3 to = hit ? body(target, 0.5) : aim();
        int[] colors = {0xFF50C0, 0xFFD050, 0x40B0FF};
        for (int i = 0; i < 3; i++) {
            double head = ease((time - charge) / travel);
            double tail = ease((time - charge - 0.2) / travel);
            if (head - tail > 0.02) {
                Vec3 from = middle.add(side.scale((i - 1) * far * 0.6)).add(0, (i == 1 ? 0.25 : 0) * attacker.getBbHeight(), 0);
                Vec3[] ray = {from.lerp(to, tail), from.lerp(to, head)};
                brush.bright().color(colors[i], 1).tube(Ink.BEAM_CORE, ray, new double[]{0.02, 0.09 * power}, 6, 1, -time * 6);
                brush.color(colors[i], 0.35).tube(Ink.HALO, ray, new double[]{0.05, 0.2 * power}, 6, 1, -time * 6);
            }
        }
    }

    /** La couleur du verre : rose pour Copie. */
    private int glass() {
        return style == Style.MIMIC ? 0xFFC8EC : GLASS;
    }

    private Vec3 middle() {
        return body(attacker, 0).add(forward.scale(girth(attacker) + 0.35)).add(0, tall / 2 + 0.1, 0);
    }

    @Override
    protected void tick(float time) {
        if (style == Style.COPYCAT) {
            copycat(time);
            return;
        }
        if (style == Style.MIRROR_COAT) {
            coat(time);
            return;
        }
        if (style == Style.ME_FIRST) {
            meFirst(time);
            return;
        }
        if (time > 0.2F && time < charge) {
            Vec3 away = anywhere(-0.4).scale(between(0.6, 1.2) * breath);
            add(Bit.sprite(Ink.SPARK, middle().add(away), 9, random).speed(away.scale(-1 / 9.5)).color(glass(), 1).size(0.3 * breath, 0.1));
        }
        boolean copy = style == Style.MIMIC;
        if (!shone && time >= charge) {
            // Copie : la lumière part de la cible ; Mimique : du miroir
            shone = true;
            burst(copy ? body(target, 0.55) : middle(), copy ? glass() : 0xFFFFFF, copy ? 0.9 * power : 1.3 * breath);
        }
        if (!reached && time >= charge + travel) {
            reached = true;
            burst(copy ? middle() : body(target, 0.5), copy ? 0xFFFFFF : 0xE4F6FF, copy ? 1.3 * breath : 0.8 * power);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (style == Style.COPYCAT) {
            drawCopycat(brush, time);
            return;
        }
        if (style == Style.MIRROR_COAT) {
            drawCoat(brush, time);
            return;
        }
        if (style == Style.ME_FIRST) {
            drawMeFirst(brush, time);
            return;
        }
        double grown = pulse(time, 0.2, 0.3, end(), 0.2);
        if (grown <= 0) {
            return;
        }
        // Il tourne deux fois sur lui-même en apparaissant, puis fait face à la cible
        double spin = (1 - ease((time - 0.2) / 0.45)) * Math.PI * 4;
        Vec3 normal = forward.yRot((float) spin).scale(-1);
        Vec3 across = Brush.across(normal);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 middle = middle();
        double halfWide = wide / 2 * grown;
        double halfTall = tall / 2 * grown;
        brush.bright().color(glass(), 0.6).box(Ink.PANE, middle, across.scale(halfWide), up.scale(halfTall), normal.scale(0.02));
        brush.color(glass(), 0.25).box(Ink.HALO, middle, across.scale(halfWide), up.scale(halfTall), normal.scale(0.025));
        double bar = 0.06 * breath;
        brush.litAt(middle).color(FRAME, 1);
        for (int way = -1; way <= 1; way += 2) {
            brush.box(Ink.KNUCKLE, middle.add(up.scale(way * (halfTall + bar))), across.scale(halfWide + 2 * bar), up.scale(bar), normal.scale(bar));
            brush.box(Ink.KNUCKLE, middle.add(across.scale(way * (halfWide + bar))), across.scale(bar), up.scale(halfTall), normal.scale(bar));
        }
        // Un reflet glisse sur la glace
        double sweep = (time - charge + 0.2) / 0.35;
        if (sweep > 0 && sweep < 1) {
            Vec3 shine = middle.add(across.scale((-0.8 + 1.6 * sweep) * halfWide)).add(normal.scale(0.04));
            brush.bright().color(0xFFFFFF, Math.sin(Math.PI * sweep)).box(Ink.HALO, shine, across.scale(0.12 * halfWide), up.scale(halfTall * 0.95), normal.scale(0.005));
        }
        // La lumière renvoyée file vers la cible
        double head = ease((time - charge) / travel);
        double tail = ease((time - charge - 0.15) / travel);
        if (head - tail > 0.02) {
            Vec3 from = style == Style.MIMIC ? body(target, 0.55) : middle;
            Vec3 to = style == Style.MIMIC ? middle : body(target, 0.55);
            brush.bright().color(glass(), 0.9).streak(Ink.HALO, from.lerp(to, head), from.lerp(to, tail), 0.5 * breath);
            brush.color(0xFFFFFF, 1).streak(Ink.BEAM, from.lerp(to, head), from.lerp(to, tail), 0.15 * breath);
        }
    }
}
