package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tranch'Herbe, Feuille Magik, Météores et Lame d'Air : des feuilles, des étoiles ou des lames de vent filent vers la cible. */
final class BladeAttack extends VolleyAttack {
    /** Les couleurs de Feuille Magik. */
    private static final int[] RAINBOW = {0xFF8AD0, 0x86ECFF, 0xB4FF8A, 0xFFE27A, 0xC8A0FF};

    enum Style {
        RAZOR_LEAF(Look.GRASS, 11, 0.055F, 0.62, 0.02, 0.16),
        MAGICAL_LEAF(Look.MAGIC, 10, 0.06F, 0.6, 0.2, 0.42),
        SWIFT(Look.STAR, 12, 0.05F, 0.7, 0.1, 0.36),
        AIR_SLASH(Look.WIND, 3, 0.17F, 1.9, 0.04, 0.04),
        /** Une poignée de feuilles lancée en cloche. */
        LEAFAGE(Look.GRASS, 7, 0.06F, 0.75, 0.02, 0.12);

        private final Look look;
        private final int shots;
        private final float gap;
        private final double size;
        /** De combien les trajets s'écartent sur le côté, au moins et au plus. */
        private final double straight;
        private final double curved;

        Style(Look look, int shots, float gap, double size, double straight, double curved) {
            this.look = look;
            this.shots = shots;
            this.gap = gap;
            this.size = size;
            this.straight = straight;
            this.curved = curved;
        }
    }

    private final Style style;

    BladeAttack(Setup setup, Style style) {
        super(setup, style.shots, style.gap);
        this.style = style;
    }

    private boolean wind() {
        return style == Style.AIR_SLASH;
    }

    private int tint(int index) {
        return switch (style) {
            case RAZOR_LEAF, LEAFAGE -> 0xC8F58A;
            case SWIFT -> 0xFFE05A;
            case AIR_SLASH -> 0xBCE8FF;
            case MAGICAL_LEAF -> RAINBOW[index % RAINBOW.length];
        };
    }

    /** Un éclat de la bonne couleur. */
    private Bit piece(Vec3 at, int life, int index) {
        Bit bit = shard(style.look, at, life);
        return style == Style.MAGICAL_LEAF ? bit.color(tint(index), 1) : bit;
    }

    @Override
    protected void tick(float time) {
        if (lead && time > 0.1F && time < charge) {
            // Les feuilles, les étoiles ou le vent tournent autour de l'attaquant
            Vec3 feet = body(attacker, 0);
            double far = girth(attacker);
            for (int i = 0; i < 2; i++) {
                double angle = time * 8 + i * Math.PI;
                Vec3 spot = feet.add(Math.cos(angle) * far, between(0.1, 0.9) * attacker.getBbHeight(), Math.sin(angle) * far);
                Bit bit = wind() ? smoke(style.look, spot, 10).size(0.2 * breath, 0.45 * breath) : piece(spot, 16, random.nextInt(5)).size(0.36 * breath, 0.3 * breath);
                add(bit.speed(new Vec3(0, 0.03, 0)).whirl(feet, 0.4));
            }
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = wind() ? body(attacker, 0.6).add(forward.scale(attacker.getBbWidth() * 0.5))
                : body(attacker, between(0.5, 1.1)).add(side.scale(between(-0.6, 0.6) * attacker.getBbWidth()));
        double arch = switch (style) {
            case AIR_SLASH -> 0.02;
            case RAZOR_LEAF -> between(0, 0.1);
            case LEAFAGE -> between(0.25, 0.4);
            // Elles s'écartent, puis reviennent sur la cible : on ne peut pas les éviter
            case MAGICAL_LEAF, SWIFT -> between(-0.05, 0.32);
        };
        return shot(index, from, between(style.straight, style.curved), arch);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (wind()) {
            add(smoke(style.look, at.add(anywhere(-1).scale(0.3 * power)), 9).color(0xF0FBFF, 0.5).size(0.2 * power, 0.5 * power));
        } else if (style.look.magic()) {
            add(Bit.sprite(Ink.SPARK, at, 10, random).color(tint(shot.index), 1).size(0.3 * power, 0.08));
        }
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        if (wind() || last) {
            impact(style.look, shot.to, last ? 1.3 : 0.8);
            return;
        }
        add(Bit.sprite(style == Style.SWIFT ? Ink.FLASH : Ink.SLASH, shot.to, 5, random).color(0xF8FFF0, 1).size(0.8 * power, 1.4 * power));
        add(Bit.sprite(Ink.GLOW, shot.to, 5, random).color(tint(shot.index), 0.7).size(0.8 * power, power));
        for (int i = 0; i < 2; i++) {
            add(piece(shot.to, random.nextInt(12, 22), shot.index).speed(anywhere(0).scale(between(0.07, 0.16) * power)).fall(0.012, 0.92).size(0.28 * power, 0.12 * power));
        }
        knock(0.06);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double size = style.size * power;
        int tint = tint(shot.index);
        float turn = time * 26 + shot.index;
        switch (style) {
            case RAZOR_LEAF, LEAFAGE -> leaf(brush.litAt(at).color(0xFFFFFF, 1), Ink.LEAF, at, size, turn);
            case MAGICAL_LEAF -> leaf(brush.bright().color(tint, 1), Ink.MAGIC_LEAF, at, size, turn);
            case SWIFT -> brush.bright().color(0xFFFFFF, 1).sprite(Ink.STAR, 0, at, size, time * 16 + shot.index);
            case AIR_SLASH -> {
                double roll = brush.rollOf(way) + (shot.index - 1) * 0.35;
                brush.bright().color(tint, 0.8).cut(Ink.HALO, at, size * 1.1, roll, 0, 1, 0.8 * power, time * 3);
                brush.color(0xE6FAFF, 1).cut(Ink.BEAM, at, size, roll, 0, 1, 0.4 * power, -time * 6);
                brush.color(0xFFFFFF, 0.8).cut(Ink.WIND, at.subtract(way.scale(0.35 * power)), size * 0.95, roll, 0, 1, 0.9 * power, -time * 6);
                return;
            }
        }
        if (style.look.magic()) {
            brush.bright().color(tint, 0.6).sprite(Ink.GLOW, 0, at, size * 2, 0);
        }
        brush.bright().color(tint, 0.8).streak(Ink.HALO, at, at.subtract(way.scale((style.look.magic() ? 1.7 : 1.3) * power)), 0.3 * power);
    }

    private static void leaf(Brush brush, Ink ink, Vec3 at, double size, float turn) {
        brush.tumbling(ink, at, size, new Quaternionf().rotationXYZ(1.3F, 0, turn));
        brush.tumbling(ink, at, size, new Quaternionf().rotationXYZ(0.2F, turn, 0.8F));
    }
}
