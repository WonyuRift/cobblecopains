package fr.cobblecopains.client.attack;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** L'électricité : des éclairs de ses joues vers la cible, ou tout autour de lui. */
final class BoltAttack extends Attack {
    /** Cage Éclair : combien de temps la cible reste prise. */
    private static final float STUCK = 1F;

    enum Style {
        /** Éclair : un petit éclair part de ses joues. */
        THUNDER_SHOCK(1, 0.35F, 0.12, 1.1),
        /** Onde de Choc : deux éclairs qui ne ratent jamais. */
        SHOCK_WAVE(2, 0.4F, 0.14, 1.2),
        /** Tonnerre : trois éclairs à la fois, plus gros et plus longs. */
        THUNDERBOLT(3, 0.5F, 0.2, 1.6),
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

    /** Coup d'Jus : la décharge brûle et soulève le sol tout autour de lui. */
    private Crater blast;

    private float close() {
        return arrive() + style.last + (style == Style.THUNDER_WAVE && hit ? STUCK : 0.15F) + (style == Style.DISCHARGE ? 0.4F : 0);
    }

    @Override
    protected float end() {
        // La brûlure sous la cible luit encore un peu après
        return close() + (hit && style != Style.DISCHARGE ? 0.6F : 0);
    }

    /** Ses joues, d'où part l'électricité. */
    private Vec3 cheek(int which) {
        return mouth().subtract(forward.scale(0.1 * breath)).add(side.scale(which * 0.16 * breath));
    }

    @Override
    protected void tick(float time) {
        if (style == Style.DISCHARGE && lead && blast == null && time > arrive()) {
            // Le sol se soulève et noircit autour de lui
            Vec3 feet = body(attacker, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            double inner = girth(attacker) * 0.6 + 0.2;
            blast = new Crater(level, random, floor, inner, inner + 2.2 * Math.min(1.4, breath), 0.75, time, style.last + 0.1F);
            add(new Mark(level, Ink.SCORCH, null, floor, inner + 1.6 * breath, 4, 90));
            Shake.at(feet, 0.8);
        }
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
            Vec3 at = aim();
            if (hit && style == Style.THUNDER_WAVE) {
                burst(at, Zap.YELLOW, 0.9 * power);
                knock(0.05);
            } else if (hit) {
                impact(Look.ELECTRIC, at, style.force);
            } else {
                burst(at, Zap.YELLOW, 0.8 * power);
            }
            if (hit && lead && style != Style.DISCHARGE) {
                // L'éclair brûle le sol sous la cible, la brûlure luit encore un moment
                Vec3 feet = body(target, 0);
                double size = girth(target) * 0.4 + (style == Style.THUNDER_WAVE ? 0.25 : 0.2 * style.strands + 0.25) * Math.min(1.4, power);
                add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), size, 4, (int) (20 * (end() - 0.1F - time))));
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
        } else if (style == Style.THUNDER_WAVE && time < close() - 0.1F && (int) (time * 20) % 7 < 2) {
            // Paralysée : elle tressaute par moments
            shiver(0.03);
        }
        if (time < close() - 0.1F && random.nextInt(2) == 0) {
            Vec3 spot = body(target, between(0.2, 1)).add(anywhere(-1).scale(girth(target) * 0.6));
            add(Bit.sprite(Ink.SPARK, spot, 8, random).speed(anywhere(-1).scale(0.05)).color(Zap.YELLOW, 1).size(0.25 * power, 0.05));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (blast != null) {
            blast.draw(brush, time);
        }
        double charging = pulse(time, 0.2, 0.2, arrive() + 0.1, 0.15);
        if (lead && charging > 0 && style != Style.DISCHARGE) {
            // Ses joues s'allument
            for (int which = -1; which <= 1; which += 2) {
                Vec3 cheek = brush.closer(cheek(which), 0.1);
                brush.bright().color(Zap.YELLOW, 0.6 * charging).sprite(Ink.GLOW, 0, cheek, 0.5 * breath, 0);
                Zap.crackle(brush, cheek, 0.22 * breath, 2, 0.04 * breath, charging, Zap.YELLOW, Zap.flicker(time, which + 5));
            }
        }
        if (style == Style.DISCHARGE) {
            radiate(brush, time, charging);
        }
        double shown = pulse(time, charge, 0.04, arrive() + style.last, 0.1);
        if (shown > 0) {
            // L'éclair file vers la cible, puis reste en crépitant
            Vec3 from = style == Style.DISCHARGE ? shown(attacker, 0.5, brush) : mouth();
            Vec3 to = from.lerp(aim(), ease((time - charge) / Math.max(travel, 0.05)));
            for (int k = 0; k < style.strands; k++) {
                Zap.bolt(brush, from, to, style.width * power * 0.7, shown, Zap.YELLOW, Zap.flicker(time, k));
            }
            if (time > arrive()) {
                brush.bright().color(Zap.YELLOW, 0.5 * shown).sprite(Ink.GLOW, 0, brush.closer(aim(), 0.3), 1.6 * power, 0);
            }
        }
        if (style == Style.THUNDER_WAVE && hit) {
            cage(brush, time);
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
        double shown = pulse(time, arrive(), 0.12, close(), 0.25);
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
