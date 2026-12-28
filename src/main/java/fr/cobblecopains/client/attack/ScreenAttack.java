package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Protection, Mur Lumière et Garde Large : des carreaux de lumière s'assemblent en un grand mur devant l'attaquant. */
final class ScreenAttack extends Attack {
    private static final float HOLD = 1.05F;
    private static final int ROWS = 4;

    enum Style {
        REFLECT(0x78B4FF, 0xE4F2FF, Ink.PANE, 7, 1),
        LIGHT_SCREEN(0xFFD45A, 0xFFF8D8, Ink.PANE, 7, 1),
        /** Prévention : un mur d'écailles qui se monte en un éclair. */
        QUICK_GUARD(0xFFB45A, 0xFFF0D0, Ink.HEX, 7, 1),
        /** Bouclier : un mur de carreaux bleu-vert, dur comme du verre. */
        BARRIER(0x70E0D8, 0xE0FFFA, Ink.HEX, 7, 1),
        /** Garde Large : un mur bien plus large, qui couvre aussi ses alliés. */
        WIDE_GUARD(0xE89A50, 0xFFEAC8, Ink.HEX, 13, 1.5),
        /** Reflet Magik : un miroir violet qui renvoie les attaques. */
        MAGIC_COAT(0xC8A0FF, 0xF0E4FF, Ink.PANE, 7, 1),
        /** Voile Aurore : un grand voile vert et bleu, comme une aurore. */
        AURORA_VEIL(0x80F0D8, 0xE8FFF8, Ink.PANE, 11, 1.3);

        private final int tint;
        private final int shine;
        private final Ink tile;
        /** Le nombre de colonnes de carreaux, et à quelle distance de lui est le mur. */
        private final int columns;
        private final double spread;

        Style(int tint, int shine, Ink tile, int columns, double spread) {
            this.tint = tint;
            this.shine = shine;
            this.tile = tile;
            this.columns = columns;
            this.spread = spread;
        }
    }

    private final Style style;
    private final double radius;
    /** La taille d'un carreau. */
    private final double tile;
    private boolean shut;
    private boolean broken;
    /** Voile Aurore : le givre au pied du voile. */
    private Spread spread;

    ScreenAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        double near = girth(attacker) * 1.1 + 0.5;
        this.radius = near * style.spread;
        this.tile = Math.max(0.27 * near, (attacker.getBbHeight() + 0.5) / ROWS);
    }

    private float ready() {
        return charge + travel;
    }

    /** La fin du mur lui-même. */
    private float close() {
        return ready() + HOLD;
    }

    @Override
    protected float end() {
        // Les traces au pied du mur restent un peu après lui
        return close() + 0.5F;
    }

    /** Vers où regarde une colonne de carreaux. */
    private Vec3 way(int column) {
        return forward.yRot((float) ((column - (style.columns - 1) / 2.0) * tile / radius));
    }

    private Vec3 place(int column, int row) {
        return body(attacker, 0).add(way(column).scale(radius)).add(0, (row + 0.5) * tile + 0.05, 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            Vec3 away = anywhere(-0.3).scale(girth(attacker) * 1.3);
            add(Bit.sprite(Ink.SPARK, body(attacker, 0.5).add(away), 10, random).speed(away.scale(-1 / 10.5)).color(style.tint, 1).size(0.4 * breath, 0.14 * breath));
        }
        if (!shut && time >= ready()) {
            shut = true;
            Vec3 middle = body(attacker, 0.5).add(forward.scale(radius));
            Shake.at(middle, 0.4);
            add(Bit.sprite(Ink.FLASH, middle, 7, random).color(style.shine, 1).size(2.4 * breath, breath));
            add(Bit.sprite(Ink.RING, middle, 9, random).color(style.shine, 1).size(breath, 3.4 * breath));
            if (lead) {
                plant(time);
            }
        }
        if (style == Style.LIGHT_SCREEN && shut && !broken) {
            // De la lumière monte le long du mur
            Vec3 foot = place(random.nextInt(style.columns), 0);
            add(Bit.sprite(Ink.SPARK, foot, 16, random).speed(new Vec3(0, 0.09 * breath, 0)).color(style.shine, 1).size(0.34 * breath, 0.1));
        }
        if (!broken && time >= close() - 0.2F) {
            broken = true;
            for (int column = 0; column < style.columns; column++) {
                for (int row = 0; row < ROWS; row++) {
                    add(Bit.sprite(Ink.SPARK, place(column, row), random.nextInt(8, 16), random).speed(way(column).scale(0.04).add(0, 0.03, 0)).color(style.tint, 1).size(0.36 * breath, 0.08));
                }
            }
        }
    }

    /** Le mur se plante dans le sol : il se fend à son pied, ou se couvre de givre pour Voile Aurore. */
    private void plant(float time) {
        int life = (int) (20 * (end() - 0.1F - time));
        for (int column = 0; column < style.columns; column += 2) {
            Vec3 foot = place(column, 0);
            Vec3 floor = new Vec3(foot.x, groundBelow(level, foot.add(0, 1, 0)), foot.z);
            add(new Mark(level, style == Style.AURORA_VEIL ? Ink.FROST : Ink.CRACK, null, floor, tile * 1.15 + 0.15 * random.nextDouble(), 4, life));
        }
        if (style == Style.AURORA_VEIL) {
            Vec3 foot = place((style.columns - 1) / 2, 0);
            Vec3 floor = new Vec3(foot.x, groundBelow(level, foot.add(0, 1, 0)), foot.z);
            spread = new Spread(level, random, floor, radius * 0.75, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState()}, time, end() - 0.15F, 0.05).thin(random, 0.5).above();
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (spread != null) {
            spread.draw(brush, time);
        }
        double gone = ease((close() - time) / 0.22);
        double sweep = (time - ready()) / 0.5 * (style.columns + ROWS + 2) - 1;
        for (int column = 0; column < style.columns; column++) {
            for (int row = 0; row < ROWS; row++) {
                // Le mur se monte à partir du milieu, en bas
                double order = Math.abs(column - (style.columns - 1) / 2.0) + row;
                double grown = ease((time - charge * 0.55 - order * 0.07) / 0.22);
                if (grown <= 0) {
                    continue;
                }
                Vec3 out = way(column);
                Vec3 at = place(column, row).add(out.scale(0.9 * breath * (1 - grown)));
                // Un reflet le traverse
                double light = Math.max(0, 1 - Math.abs(column + row - sweep) / 1.6);
                double size = tile * 0.97 * grown;
                brush.bright().color(style.tint, (0.8 + 0.2 * light) * gone).plate(style.tile, at, out, size);
                brush.color(style.tint, (style == Style.LIGHT_SCREEN ? 0.4 : 0.22) * gone).plate(Ink.HALO, at, out, size);
                if (light > 0) {
                    brush.color(style.shine, 0.8 * light * gone).plate(Ink.HALO, at.add(out.scale(0.01)), out, size);
                }
            }
        }
        if (style == Style.LIGHT_SCREEN && shut) {
            for (int i = 0; i < 4; i++) {
                Vec3 foot = place(i * 2, 0).subtract(0, 0.5 * tile, 0);
                brush.bright().color(style.tint, 0.5 * gone * (0.7 + 0.3 * Math.sin(time * 6 + i * 2))).crossed(Ink.RAY, 0, foot.add(0, tile * ROWS, 0), foot, 0.6 * breath, i);
            }
        }
    }
}
