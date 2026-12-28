package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Écume : un nuage de bulles flotte jusqu'à la cible et éclate. Bulles d'O : un flot serré de bulles. Aria de l'Écume : il chante, de grosses bulles montent puis retombent sur la cible. */
final class BubbleAttack extends VolleyAttack {
    enum Style {
        BUBBLE(18, 0.045F),
        BUBBLE_BEAM(30, 0.028F),
        SPARKLING_ARIA(8, 0.1F);

        private final int count;
        private final float gap;

        Style(int count, float gap) {
            this.count = count;
            this.gap = gap;
        }
    }

    private static final int[] NOTES = {0x90D0FF, 0xFFB0E0, 0xFFFFFF};

    private final Style style;

    BubbleAttack(Setup setup, Style style) {
        super(setup, style.count, style.gap);
        this.style = style;
    }

    private boolean aria() {
        return style == Style.SPARKLING_ARIA;
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            gather(Look.WATER, mouth(), breath);
            if (aria() && random.nextInt(3) == 0) {
                // Il chante : des notes montent autour de lui
                Vec3 spot = body(attacker, between(0.5, 1.1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker)));
                add(Bit.sprite(Ink.NOTE, spot, 20, random).speed(new Vec3(0, 0.04, 0)).color(NOTES[random.nextInt(NOTES.length)], 1).lit().size(0.45 * breath, 0.3 * breath));
            }
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        if (aria()) {
            // Les bulles montent haut au-dessus de lui, puis retombent sur la cible
            Vec3 start = body(attacker, 1).add(side.scale(between(-0.8, 0.8) * breath)).add(0, 0.3 * breath, 0);
            add(Bit.sprite(Ink.NOTE, start, 16, random).speed(new Vec3(0, 0.05, 0)).color(NOTES[index % NOTES.length], 1).lit().size(0.4 * breath, 0.3 * breath));
            return shot(index, start, between(0.1, 0.3), between(0.35, 0.6));
        }
        Vec3 from = mouth();
        add(puff(Look.WATER, from, 8).speed(forward.scale(0.12).add(anywhere(-1).scale(0.05))).size(0.25 * power, 0.5 * power));
        return style == Style.BUBBLE_BEAM ? shot(index, from, between(0, 0.06), between(-0.02, 0.05)) : shot(index, from, between(0.02, 0.2), between(-0.02, 0.2));
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (random.nextInt(4) == 0) {
            add(Bit.sprite(Ink.BUBBLE, at, 12, random).speed(new Vec3(0, 0.02, 0)).size(0.12 * power, 0.08 * power));
        }
        if (aria() && random.nextInt(6) == 0) {
            add(Bit.sprite(Ink.SPARK, at, 10, random).color(0xFFFFFF, 1).size(0.25 * power, 0.05));
        }
    }

    @Override
    protected void land(Shot shot) {
        if (last(shot)) {
            impact(Look.WATER, shot.to, aria() ? 1.6 : 1.2);
            if (lead && hit && !aria()) {
                // L'eau retombe : une flaque sous la cible
                add(new Mark(level, Ink.PUDDLE, null, ground(shot.to), girth(target) * 0.6 + 0.8 * power, 4, 50));
            }
            if (aria()) {
                Shake.at(shot.to, 0.6);
                for (int i = 0; i < 10; i++) {
                    add(Bit.sprite(Ink.SPARK, shot.to, random.nextInt(12, 20), random).speed(anywhere(-0.2).scale(between(0.06, 0.16) * power)).fall(0.006, 0.92).color(i % 2 == 0 ? 0xFFFFFF : 0xFFB0E0, 1).size(0.3 * power, 0.06));
                }
            }
            return;
        }
        add(Bit.sprite(Ink.RING, shot.to, aria() ? 8 : 5, random).color(0xD8F4FF, 1).size(0.4 * power, (aria() ? 1.6 : 0.9) * power));
        scatter(Look.WATER, shot.to, aria() ? 4 : 2, 0.12 * power, 0.1 * power);
        knock(aria() ? 0.08 : 0.05);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double wobble = (style == Style.BUBBLE_BEAM ? 0.06 : 0.12) * power;
        Vec3 place = at.add(side.scale(Math.sin(time * 9 + shot.index) * wobble)).add(0, Math.cos(time * 7 + shot.index * 2) * wobble, 0);
        double size = (aria() ? 0.8 + 0.25 * (shot.index * 7 % 5) / 4 : 0.4 + 0.28 * (shot.index * 7 % 5) / 4) * power;
        brush.bright().color(aria() && shot.index % 2 == 1 ? 0xFFA8E0 : 0x58B8FF, 0.35).sprite(Ink.GLOW, 0, place, size * 1.5, 0);
        brush.color(0xFFFFFF, 1).sprite(Ink.BUBBLE, 0, place, size * (1 + 0.08 * Math.sin(time * 16 + shot.index)), 0);
        if (aria()) {
            // Un reflet qui brille sur la bulle
            brush.color(0xFFFFFF, 0.9).sprite(Ink.FLASH, 0, brush.slide(place, -0.22 * size, 0.22 * size), 0.35 * size, time * 3);
        }
    }
}
