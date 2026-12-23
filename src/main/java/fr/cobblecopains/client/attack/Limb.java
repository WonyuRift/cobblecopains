package fr.cobblecopains.client.attack;

import net.minecraft.util.FastColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Les membres des coups au corps à corps : poing, main ouverte, pied et bec, faits de pavés à teinter. Et ce qu'on tient : marteau, épée. */
enum Limb {
    FIST, HAND, FOOT, BEAK,
    /** Un marteau de vraies bûches de chêne : on frappe avec le bout, où se voient les cernes. */
    HAMMER,
    /** Une épée, la lame vers le haut. */
    SWORD,
    /** Une branche, la pointe en avant, avec deux feuilles. */
    STICK,
    /** Un os, tenu par le milieu : on frappe avec un bout. */
    BONE,
    /** Un bâton de relais blanc, les bouts de couleur. */
    BATON;

    /**
     * {@code center} : son milieu. {@code front} : vers où il frappe. {@code up} : à peu près son haut.
     * {@code size} : sa largeur, en blocs. La lumière est celle que le pinceau a déjà.
     */
    void draw(Brush brush, int rgb, Vec3 center, Vec3 front, Vec3 up, double size) {
        Vec3 a = front.normalize();
        Vec3 b = a.cross(up);
        b = b.lengthSqr() < 1.0E-4 ? Brush.across(a) : b.normalize();
        Vec3 c = b.cross(a);
        Frame frame = new Frame(brush, center, a, b, c, size);
        int light = mix(rgb, 0xFFFFFF, 0.4);
        int dark = mix(rgb, 0x000000, 0.28);
        switch (this) {
            case FIST -> {
                frame.box(dark, -0.86, 0, -0.02, 0.26, 0.34, 0.3);
                frame.box(rgb, -0.38, 0, 0, 0.26, 0.5, 0.42);
                // Les quatre doigts repliés : ce sont eux qui frappent
                for (int i = 0; i < 4; i++) {
                    frame.box(light, 0.05, -0.375 + 0.25 * i, 0.1, 0.17, 0.11, 0.27);
                }
                frame.box(light, 0.01, -0.12, -0.3, 0.14, 0.33, 0.11);
            }
            case HAND -> {
                // La paume face à la cible, les doigts vers le haut
                frame.box(rgb, 0, 0, 0, 0.1, 0.42, 0.4);
                double[] length = {0.24, 0.3, 0.29, 0.22};
                for (int i = 0; i < 4; i++) {
                    frame.box(light, 0, -0.33 + 0.22 * i, 0.4 + length[i], 0.085, 0.09, length[i]);
                }
                frame.box(light, 0, 0.56, 0.04, 0.085, 0.15, 0.1);
                frame.box(dark, -0.02, 0, -0.56, 0.09, 0.3, 0.17);
            }
            case FOOT -> {
                // La plante face à la cible, trois orteils en haut
                frame.box(rgb, 0, 0, 0, 0.11, 0.36, 0.44);
                for (int i = -1; i <= 1; i++) {
                    frame.box(light, 0.02, 0.24 * i, 0.56, 0.12, 0.1, 0.13);
                }
                frame.box(dark, 0.08, 0, -0.06, 0.05, 0.2, 0.22);
                frame.box(dark, -0.5, 0, -0.2, 0.4, 0.24, 0.24);
            }
            case BEAK -> {
                frame.cone(rgb, -0.8, 0.45, 0.05, new double[]{0.34, 0.27, 0.18, 0.08, 0.01});
                frame.cone(dark, -0.75, 0.1, -0.17, new double[]{0.24, 0.17, 0.09, 0.01});
            }
            case HAMMER -> {
                // La tête, bûche couchée dans le sens du coup, puis le manche qui repart vers l'attaquant
                brush.state(Blocks.OAK_LOG.defaultBlockState(), frame.at(-0.15, 0, 0), b.scale(0.5 * size), a.scale(0.75 * size), c.scale(0.5 * size));
                brush.state(Blocks.STRIPPED_OAK_LOG.defaultBlockState(), frame.at(-0.15, 0, -1.45), b.scale(0.13 * size), c.scale(0.95 * size), a.scale(0.13 * size));
            }
            case SWORD -> {
                int gold = 0xE8B848;
                frame.box(0x6A4630, 0, 0, -0.74, 0.07, 0.07, 0.2);
                frame.box(gold, 0, 0, -0.99, 0.1, 0.1, 0.06);
                frame.box(gold, 0, 0, -0.5, 0.1, 0.36, 0.06);
                frame.box(rgb, 0, 0, 0.32, 0.04, 0.14, 0.76);
                frame.box(light, 0.012, 0, 0.32, 0.04, 0.045, 0.72);
                frame.spike(rgb, 1.08, 1.42, 0.14);
            }
            case BONE -> {
                frame.box(rgb, -0.66, 0, 0, 0.72, 0.085, 0.085);
                for (int end = 0; end < 2; end++) {
                    double x = end == 0 ? 0.1 : -1.42;
                    frame.box(light, x, -0.11, 0, 0.13, 0.12, 0.12);
                    frame.box(light, x, 0.11, 0, 0.13, 0.12, 0.12);
                }
            }
            case BATON -> {
                frame.box(0xF4F4FA, 0, 0, 0, 0.6, 0.065, 0.065);
                frame.box(light, 0, 0, 0, 0.07, 0.075, 0.075);
                for (int end = 0; end < 2; end++) {
                    frame.box(rgb, end == 0 ? 0.62 : -0.62, 0, 0, 0.08, 0.09, 0.09);
                }
            }
            case STICK -> {
                brush.state(Blocks.OAK_LOG.defaultBlockState(), frame.at(-0.6, 0, 0), b.scale(0.09 * size), a.scale(0.75 * size), c.scale(0.09 * size));
                frame.box(0x5A9A3A, -0.5, 0.17, 0.12, 0.07, 0.13, 0.07);
                frame.box(0x6AB040, -0.85, -0.15, 0.1, 0.07, 0.11, 0.07);
            }
        }
    }

    static int mix(int rgb, int other, double part) {
        int red = (int) (FastColor.ARGB32.red(rgb) * (1 - part) + FastColor.ARGB32.red(other) * part);
        int green = (int) (FastColor.ARGB32.green(rgb) * (1 - part) + FastColor.ARGB32.green(other) * part);
        int blue = (int) (FastColor.ARGB32.blue(rgb) * (1 - part) + FastColor.ARGB32.blue(other) * part);
        return red << 16 | green << 8 | blue;
    }

    /** Le repère du membre : {@code a} vers l'avant, {@code b} en travers, {@code c} vers le haut. */
    private record Frame(Brush brush, Vec3 center, Vec3 a, Vec3 b, Vec3 c, double size) {
        Vec3 at(double x, double y, double z) {
            return center.add(a.scale(x * size)).add(b.scale(y * size)).add(c.scale(z * size));
        }

        void box(int rgb, double x, double y, double z, double halfA, double halfB, double halfC) {
            brush.color(rgb, 1).box(Ink.KNUCKLE, at(x, y, z), a.scale(halfA * size), b.scale(halfB * size), c.scale(halfC * size));
        }

        /** Une pointe plate vers le haut, de {@code from} à {@code to}, large de {@code half} au pied. */
        void spike(int rgb, double from, double to, double half) {
            int steps = 4;
            for (int i = 0; i < steps; i++) {
                double low = from + (to - from) * i / steps;
                double high = from + (to - from) * (i + 1) / steps;
                double wide = half * (1 - (i + 0.5) / steps);
                box(rgb, 0, 0, (low + high) / 2, 0.04, wide, (high - low) / 2);
            }
        }

        /** Une pointe à quatre faces, de {@code from} à {@code to} le long de l'avant. */
        void cone(int rgb, double from, double to, double z, double[] radius) {
            Vec3[] path = new Vec3[radius.length];
            double[] scaled = new double[radius.length];
            for (int i = 0; i < radius.length; i++) {
                path[i] = at(from + (to - from) * i / (radius.length - 1), 0, z);
                scaled[i] = radius[i] * size;
            }
            brush.color(rgb, 1).tube(Ink.KNUCKLE, path, scaled, 4, size, 0);
        }
    }
}
