package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Clairvoyance et Détection : un grand œil perce la cible à jour, ou le regard de l'attaquant s'aiguise et il esquive. */
final class SightAttack extends Attack {
    private static final float SHOW = 0.9F;
    private static final int TINT = 0xC890FF;

    enum Style { FORESIGHT, DETECT }

    private final Style style;
    private boolean seen;
    private boolean flashed;

    SightAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        return charge + travel + SHOW;
    }

    private float arrival() {
        return charge + travel;
    }

    /** L'œil de Clairvoyance, au-dessus de sa tête. */
    private Vec3 eye() {
        return body(attacker, 1).add(0, 0.6 * breath, 0);
    }

    /** Détection : il fait un pas de côté, puis de l'autre. */
    private Vec3 dodge(float time) {
        double done = (time - charge) / 0.5;
        return done <= 0 || done >= 1 ? Vec3.ZERO : side.scale(0.9 * breath * Math.sin(Math.PI * 2 * done));
    }

    @Override
    protected void tick(float time) {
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
        if (time > 0.3F && time < charge) {
            Vec3 away = anywhere(-0.5).scale(between(0.6, 1.1) * breath);
            add(Bit.sprite(Ink.SPARK, eye().add(away), 9, random).speed(away.scale(-1 / 9.5)).color(TINT, 1).size(0.3 * breath, 0.1));
        }
        if (!seen && time >= arrival()) {
            seen = true;
            if (hit) {
                burst(body(target, 0.5), TINT, 0.9 * power);
                knock(0.05);
            }
        }
        if (seen && hit && time < end() - 0.2F) {
            shiver(0.012);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (style == Style.DETECT) {
            detect(brush, time);
        } else {
            foresight(brush, time);
        }
    }

    private void foresight(Brush brush, float time) {
        double open = pulse(time, 0.25, 0.3, end(), 0.25);
        if (lead && open > 0) {
            Vec3 eye = brush.closer(eye(), 0.4 * breath);
            double blink = 1 - 0.85 * pulse(time, charge - 0.3, 0.05, charge - 0.18, 0.05);
            brush.bright().color(TINT, 0.4 * open).sprite(Ink.GLOW, 0, eye, 2.4 * breath * open, 0);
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
            brush.bright().color(TINT, 0.35).tube(Ink.HALO, path, radius, 12, 2, -time * 4);
            brush.color(0xFFFFFF, 0.5).tube(Ink.BEAM, path, radius, 12, 2, -time * 6, 2, time);
        }
        // Puis il la passe au crible, de haut en bas
        double scan = hit ? pulse(time, arrival(), 0.12, end(), 0.2) : 0;
        if (scan > 0) {
            Vec3 feet = body(target, 0);
            double far = girth(target) * 1.05;
            double level = target.getBbHeight() * (0.5 + 0.5 * Math.sin((time - arrival()) * 7));
            brush.bright().color(TINT, 0.9 * scan).band(Ink.BEAM, feet.add(0, level, 0), far, far, 0.12 * power, 8, time);
            brush.color(0xFFFFFF, 0.5 * scan).band(Ink.HALO, feet.add(0, level - 0.1 * power, 0), far * 1.02, far * 1.02, 0.3 * power, 8, 0);
            Vec3 middle = brush.closer(body(target, 0.5), girth(target));
            double size = girth(target) * 2.4 * (1.3 - 0.3 * ease((time - arrival()) / 0.25));
            brush.color(TINT, 0.8 * scan).sprite(Ink.RING, 0, middle, size, time);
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
        double dome = pulse(time, charge + 0.45, 0.08, end(), 0.3);
        if (dome > 0) {
            double radius = girth(attacker) * 1.2;
            brush.bright().color(0xE4F4FF, 0.75 * dome).bubble(Ink.HEX, body(attacker, 0.5), radius, attacker.getBbHeight() * 0.6 + 0.4 * breath, dome, 4, time * 0.2);
        }
    }
}
