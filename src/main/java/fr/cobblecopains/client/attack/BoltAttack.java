package fr.cobblecopains.client.attack;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** La foudre : des éclairs de ses joues vers la cible, du ciel sur elle, ou tout autour de lui. */
final class BoltAttack extends Attack {
    /** Cage Éclair : combien de temps la cible reste prise. */
    private static final float STUCK = 1F;
    private static final int CLOUD = 0x3A3A48;

    enum Style {
        /** Éclair : un petit éclair part de ses joues. */
        THUNDER_SHOCK(1, 0.35F, 0.12, 1.1),
        /** Tonnerre : trois éclairs à la fois, plus gros et plus longs. */
        THUNDERBOLT(3, 0.5F, 0.2, 1.6),
        /** Fatal-Foudre : il envoie l'électricité au ciel, un nuage noir se forme, la foudre tombe sur la cible. */
        THUNDER(2, 0.45F, 0.34, 2.2),
        /** Coup d'Jus : des éclairs partent dans tous les sens autour de lui. */
        DISCHARGE(2, 0.55F, 0.15, 1.4),
        /** Cage Éclair : un éclair faible, puis des anneaux électriques l'enferment. */
        THUNDER_WAVE(1, 0.25F, 0.08, 0);

        private final int strands;
        /** Combien de temps l'éclair reste. */
        private final float last;
        private final double width;
        private final double force;

        Style(int strands, float last, double width, double force) {
            this.strands = strands;
            this.last = last;
            this.width = width;
            this.force = force;
        }
    }

    private final Style style;
    private boolean struck;

    BoltAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + style.last + (style == Style.THUNDER_WAVE && hit ? STUCK : 0.15F);
    }

    /** Ses joues, d'où part l'électricité. */
    private Vec3 cheek(int which) {
        return mouth().subtract(forward.scale(0.1 * breath)).add(side.scale(which * 0.16 * breath));
    }

    /** Où l'éclair frappe : la cible, ou le sol à côté. */
    private Vec3 point() {
        return style == Style.THUNDER && hit ? body(target, 0.6) : aim();
    }

    /** Fatal-Foudre : le nuage, au-dessus de la cible. */
    private Vec3 sky() {
        Vec3 top = hit ? body(target, 1) : aim();
        return top.add(0, 0.55 * power + 0.45, 0);
    }

    @Override
    protected void tick(float time) {
        if (lead && time > 0.2F && time < charge && random.nextInt(2) == 0) {
            // L'électricité crépite sur ses joues, ou sur tout son corps
            Vec3 at = style == Style.DISCHARGE ? body(attacker, between(0.2, 0.9)).add(anywhere(-1).scale(girth(attacker) * 0.6)) : cheek(random.nextBoolean() ? 1 : -1);
            add(Bit.sprite(Ink.SPARK, at, random.nextInt(5, 9), random).speed(anywhere(-1).scale(0.06 * breath)).color(random.nextBoolean() ? Zap.YELLOW : 0xFFFFFF, 1).size(0.25 * breath, 0.05));
        }
        if (lead && style == Style.DISCHARGE && time > charge - 0.2F && time < arrive() + style.last) {
            // Il tremble sous la charge
            Nudge.move(attacker, side.scale(((int) (time * 20) % 2 == 0 ? 1 : -1) * 0.025 * breath));
        }
        if (!struck && time >= arrive()) {
            struck = true;
            Vec3 at = point();
            if (hit && style == Style.THUNDER_WAVE) {
                burst(at, Zap.YELLOW, 0.9 * power);
                knock(0.05);
            } else if (hit) {
                impact(Look.ELECTRIC, at, style.force);
            } else {
                burst(at, Zap.YELLOW, 0.8 * power);
            }
            if (style == Style.THUNDER) {
                // La foudre éclaire tout et brûle le sol
                Shake.at(at, hit ? 1.4 : 0.8);
                add(Bit.sprite(Ink.FLASH, at, 6, random).color(0xFFFFFF, 1).size(3 * power, 0.5));
                add(new Mark(level, Ink.SCORCH, null, ground(at), (hit ? target.getBbWidth() * 0.6 : 0.3) + 0.6 * power, 3, 90));
            }
            for (int i = 0; i < (style == Style.THUNDER_WAVE ? 6 : 12); i++) {
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 16), random).speed(anywhere(-0.3).scale(between(0.1, 0.25) * power)).fall(0.02, 0.9).color(i % 3 == 0 ? 0xFFFFFF : Zap.YELLOW, 1).size(0.3 * power, 0.06));
            }
        }
        if (!hit || time < arrive()) {
            return;
        }
        if (time < arrive() + style.last) {
            // Elle est électrocutée
            shiver(0.04);
        } else if (style == Style.THUNDER_WAVE && time < end() - 0.1F && (int) (time * 20) % 7 < 2) {
            // Paralysée : elle tressaute par moments
            shiver(0.03);
        }
        if (time < end() - 0.1F && random.nextInt(2) == 0) {
            Vec3 spot = body(target, between(0.2, 1)).add(anywhere(-1).scale(girth(target) * 0.6));
            add(Bit.sprite(Ink.SPARK, spot, 8, random).speed(anywhere(-1).scale(0.05)).color(Zap.YELLOW, 1).size(0.25 * power, 0.05));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double charging = pulse(time, 0.2, 0.2, arrive() + 0.1, 0.15);
        if (lead && charging > 0 && style != Style.DISCHARGE) {
            // Ses joues s'allument
            for (int which = -1; which <= 1; which += 2) {
                Vec3 cheek = brush.closer(cheek(which), 0.1);
                brush.bright().color(Zap.YELLOW, 0.6 * charging).sprite(Ink.GLOW, 0, cheek, 0.5 * breath, 0);
                Zap.crackle(brush, cheek, 0.22 * breath, 2, 0.04 * breath, charging, Zap.YELLOW, Zap.flicker(time, which + 5));
            }
        }
        if (style == Style.THUNDER) {
            thunder(brush, time);
            return;
        }
        if (style == Style.DISCHARGE) {
            radiate(brush, time, charging);
        }
        double shown = pulse(time, charge, 0.04, arrive() + style.last, 0.1);
        if (shown > 0) {
            // L'éclair file vers la cible, puis reste en crépitant
            Vec3 from = style == Style.DISCHARGE ? shown(attacker, 0.5, brush) : mouth();
            Vec3 to = from.lerp(point(), ease((time - charge) / Math.max(travel, 0.05)));
            for (int k = 0; k < style.strands; k++) {
                Zap.bolt(brush, from, to, style.width * power * 0.7, shown, Zap.YELLOW, Zap.flicker(time, k));
            }
            if (time > arrive()) {
                brush.bright().color(Zap.YELLOW, 0.5 * shown).sprite(Ink.GLOW, 0, brush.closer(point(), 0.3), 1.6 * power, 0);
            }
        }
        if (style == Style.THUNDER_WAVE && hit) {
            cage(brush, time);
        }
    }

    /** Fatal-Foudre : un éclair monte de lui vers le ciel, un nuage noir se forme au-dessus d'elle, et la foudre tombe. */
    private void thunder(Brush brush, float time) {
        double rising = pulse(time, charge - 0.3, 0.06, charge, 0.08);
        if (lead && rising > 0) {
            Vec3 head = shown(attacker, 1, brush);
            Zap.bolt(brush, head, head.add(0, 3 * power, 0), 0.16 * power, rising, Zap.YELLOW, Zap.flicker(time, 9));
        }
        Vec3 sky = sky();
        double cloud = pulse(time, charge - 0.15, 0.25, end(), 0.25);
        if (cloud > 0) {
            for (int i = 0; i < 7; i++) {
                double angle = i * 2.4 + time * 0.8;
                double far = (i == 0 ? 0 : 0.75) * power * cloud;
                Vec3 at = sky.add(Math.cos(angle) * far, 0.15 * Math.sin(i * 1.7) * power, Math.sin(angle) * far);
                brush.bright().color(CLOUD, 0.9 * cloud).sprite(Ink.PUFF, i, at, (1.1 + 0.2 * (i % 3)) * power * cloud, (float) (i + time * 0.3));
            }
            if ((int) (time * 20) % 5 == 0) {
                // L'orage gronde : le nuage s'éclaire
                brush.color(Zap.PALE, 0.4 * cloud).sprite(Ink.GLOW, 0, sky, 2.4 * power, 0);
            }
        }
        double shown = pulse(time, arrive() - 0.03, 0.03, arrive() + style.last, 0.12);
        if (shown > 0) {
            Vec3 down = point();
            for (int k = 0; k < style.strands; k++) {
                Zap.bolt(brush, sky, down, style.width * power * 0.7, shown, Zap.YELLOW, Zap.flicker(time, k));
            }
            brush.bright().color(Zap.PALE, 0.5 * shown).sprite(Ink.GLOW, 0, brush.closer(down, 0.3), 3 * power, 0);
        }
    }

    /** Coup d'Jus : il se charge tout entier, puis des éclairs partent de lui dans tous les sens. */
    private void radiate(Brush brush, float time, double charging) {
        if (!lead) {
            return;
        }
        Vec3 middle = shown(attacker, 0.5, brush);
        double size = girth(attacker);
        if (charging > 0) {
            brush.bright().color(Zap.YELLOW, 0.45 * charging).sprite(Ink.GLOW, 0, middle, size * 2.6, 0);
            Zap.crackle(brush, middle, size * 0.8, 3, 0.05 * breath, charging, Zap.YELLOW, Zap.flicker(time, 1));
        }
        double shown = pulse(time, charge - 0.05, 0.08, arrive() + style.last, 0.12);
        if (shown <= 0) {
            return;
        }
        brush.bright().color(Zap.PALE, 0.35 * shown).bubble(Ink.HALO, middle, size * 1.1, size * 1.1, 1, 3, time * 3);
        RandomSource ways = RandomSource.create(Zap.flicker(time, 3));
        for (int k = 0; k < 7; k++) {
            double angle = ways.nextDouble() * Math.PI * 2;
            Vec3 way = new Vec3(Math.cos(angle), ways.nextDouble() * 0.9 - 0.2, Math.sin(angle)).normalize();
            Vec3 start = middle.add(way.scale(size * 0.4));
            Zap.bolt(brush, start, start.add(way.scale((1.2 + ways.nextDouble()) * power)), 0.1 * power, shown, Zap.YELLOW, ways.nextLong());
        }
    }

    /** Cage Éclair : des anneaux électriques l'enferment et des éclairs crépitent sur elle. */
    private void cage(Brush brush, float time) {
        double shown = pulse(time, arrive(), 0.12, end(), 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        double far = girth(target) * 0.9;
        for (int i = 0; i < 3; i++) {
            double level = target.getBbHeight() * (0.15 + 0.38 * i) + 0.06 * Math.sin(time * 8 + i);
            Zap.ring(brush, feet.add(0, level, 0), far * (1 - 0.12 * Math.abs(i - 1)), 0.07 * power, shown, Zap.YELLOW, Zap.flicker(time, 20 + i));
        }
        Zap.crackle(brush, shown(target, 0.5, brush), girth(target) * 0.6, 2, 0.05 * power, shown, Zap.YELLOW, Zap.flicker(time, 30));
    }
}
