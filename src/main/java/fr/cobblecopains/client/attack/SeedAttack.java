package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Canon Graine, Vampigraine, Soucigraine et Don Naturel : une graine ou une baie en cloche, qui explose, pousse ou inquiète. */
final class SeedAttack extends VolleyAttack {
    private static final float AFTER = 1.1F;
    private static final int VINES = 5;
    /** Les couleurs des baies. */
    private static final int[] BERRIES = {0xFF7A7A, 0xFFE05A, 0x86C8FF, 0xB4FF8A, 0xE0A0FF};

    enum Style {
        SEED_BOMB(Ink.SEED, 4, 0.13F, 0.4, 0.28),
        LEECH_SEED(Ink.SEED, 3, 0.1F, 0.22, 0.32),
        WORRY_SEED(Ink.SEED, 1, 0, 0.3, 0.3),
        NATURAL_GIFT(Ink.BERRY, 1, 0, 0.62, 0.3),
        /** Balle Graine : il crache des graines en rafale, comme une mitraillette. */
        BULLET_SEED(Ink.SEED, 5, 0.09F, 0.2, 0.03);

        private final Ink ink;
        private final int count;
        private final float gap;
        private final double size;
        private final double arch;

        Style(Ink ink, int count, float gap, double size, double arch) {
            this.ink = ink;
            this.count = count;
            this.gap = gap;
            this.size = size;
            this.arch = arch;
        }
    }

    private final Style style;
    private final float landed;

    SeedAttack(Setup setup, Style style) {
        super(setup, style.count, style.gap);
        this.style = style;
        this.landed = charge + (style.count - 1) * style.gap + travel;
    }

    @Override
    protected float end() {
        return super.end() + (hit && (style == Style.LEECH_SEED || style == Style.WORRY_SEED) ? AFTER : 0) + (hit && (style == Style.SEED_BOMB || style == Style.BULLET_SEED) ? 0.8F : 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            gather(Look.GRASS, top(), breath);
            if (style == Style.NATURAL_GIFT) {
                // La nature lui prête ses forces
                Vec3 away = anywhere(-0.8).scale(between(1.2, 2) * breath);
                add(Bit.sprite(Ink.SPARK, top().add(away), 12, random).speed(away.scale(-1 / 12.5)).color(BERRIES[random.nextInt(BERRIES.length)], 1).size(0.4 * breath, 0.16 * breath));
            }
        }
        super.tick(time);
        if (!hit || time < landed || time > landed + AFTER) {
            return;
        }
        if (style == Style.LEECH_SEED && time > landed + 0.35F) {
            // L'énergie volée revient vers l'attaquant
            Vec3 from = body(target, between(0.3, 0.9)).add(anywhere(-1).scale(target.getBbWidth() * 0.4));
            Vec3 way = body(attacker, 0.6).subtract(from);
            add(Bit.sprite(Ink.SPARK, from, 16, random).speed(way.scale(1 / 16.0)).color(0x9CF070, 1).size(0.28 * power, 0.14 * power));
            shiver(0.03);
        } else if (style == Style.WORRY_SEED) {
            add(shard(Look.GRASS, body(target, 1.1), 14).speed(anywhere(0).scale(0.05)).size(0.2 * power, 0.15 * power));
            shiver(0.025);
        }
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = style == Style.BULLET_SEED ? mouth() : top();
        add(puff(Look.GRASS, from, 10).speed(style == Style.BULLET_SEED ? forward.scale(0.1) : new Vec3(0, 0.08, 0)).size(0.3 * power, 0.7 * power));
        return switch (style) {
            case BULLET_SEED -> shot(index, from, between(0.02, 0.06), style.arch);
            case SEED_BOMB, NATURAL_GIFT -> shot(index, from, 0.06, style.arch);
            case WORRY_SEED -> shot(index, from, hit ? body(target, 1) : aim(), 0, style.arch);
            case LEECH_SEED -> {
                Vec3 spot = hit ? body(target, 0).subtract(forward.scale(target.getBbWidth() * 0.5 + 0.2)).add(side.scale((index - 1) * (target.getBbWidth() * 0.4 + 0.2))) : aim();
                yield shot(index, from, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) + 0.1, spot.z), 0.05, style.arch);
            }
        };
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        add(shard(Look.GRASS, at, 12).speed(anywhere(-1).scale(0.03)).fall(0.005, 0.95).size(0.2 * power, 0.14 * power));
        if (style == Style.NATURAL_GIFT) {
            for (int i = 0; i < 3; i++) {
                add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).scale(0.3 * power)), 14, random).color(BERRIES[random.nextInt(BERRIES.length)], 1).size(0.4 * power, 0.08));
            }
        }
    }

    /** Canon Graine, Balle Graine : là où tombent les graines, l'herbe et les fleurs jaillissent. */
    private final Garden garden = new Garden();

    @Override
    protected void land(Shot shot) {
        if (lead && hit && (style == Style.SEED_BOMB || style == Style.BULLET_SEED)) {
            float at = charge + shot.index * style.gap + travel;
            boolean bomb = style == Style.SEED_BOMB;
            garden.sprout(level, random, ground(shot.to), girth(target) * 0.5, girth(target) * 0.5 + (bomb ? 1.6 : 1.1) * Math.min(1.4, power), bomb ? 5 : 2,
                    bomb ? Garden.MEADOW : Garden.GRASS, (bomb ? 0.95 : 0.75) * Math.min(1.4, power), at, 0.08F, end() - 0.4F);
        }
        switch (style) {
            case SEED_BOMB -> impact(Look.GRASS, shot.to, last(shot) ? 1.5 : 0.9);
            case BULLET_SEED -> {
                impact(Look.GRASS, shot.to, last(shot) ? 1.1 : 0.6);
                // La graine rebondit sur la cible
                add(Bit.cube(Ink.SEED, shot.to, random.nextInt(16, 24), random).speed(forward.scale(-0.08).add(anywhere(0).scale(0.05)).add(0, 0.12, 0)).fall(0.035, 0.97).floor(ground(shot.to).y + 0.05).lit().size(0.14 * power, 0.08));
            }
            case NATURAL_GIFT -> {
                impact(Look.GRASS, shot.to, 1.7);
                double floor = ground(shot.to).y + 0.06;
                for (int i = 0; i < 26; i++) {
                    int color = BERRIES[i % BERRIES.length];
                    Vec3 way = anywhere(-0.1).scale(between(0.12, 0.3) * power);
                    add(i % 2 == 0 ? Bit.cube(Ink.BERRY, shot.to, random.nextInt(18, 32), random).speed(way).fall(0.035, 0.97).floor(floor).size(0.2 * power, 0.08)
                            : Bit.sprite(Ink.SPARK, shot.to, random.nextInt(12, 20), random).speed(way).fall(0.004, 0.92).color(color, 1).size(0.5 * power, 0.12));
                }
                for (int i = 0; i < 3; i++) {
                    add(Bit.sprite(Ink.RING, shot.to, 9 + 3 * i, random).color(BERRIES[i], 0.9).size(0.5 * power, (2.2 + 0.8 * i) * power));
                }
            }
            case LEECH_SEED -> {
                scatter(Look.GRASS, shot.to, 4, 0.12 * power, 0.22 * power);
                if (lead && hit && last(shot)) {
                    // Les graines prennent racine : l'herbe pousse autour d'elle
                    garden.sprout(level, random, ground(shot.to), girth(target) * 0.4, girth(target) * 0.5 + 1.0 * Math.min(1.4, power), 9, Garden.GRASS, 0.85 * Math.min(1.4, power), charge + shot.index * style.gap + travel, 0.4F, end() - 0.4F);
                }
                dust(ground(shot.to), 0.4 * power, 5);
            }
            case WORRY_SEED -> {
                burst(shot.to, Look.DARK.glow, 0.9 * power);
                scatter(Look.GRASS, shot.to, 6, 0.12 * power, 0.24 * power);
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        double grown = ease((time - 0.25) / (charge - 0.25));
        if (grown > 0 && time < charge) {
            Vec3 top = style == Style.BULLET_SEED ? mouth() : top();
            brush.bright().color(Look.GRASS.glow, 0.5 * grown).sprite(Ink.GLOW, 0, top, 1.4 * grown * breath, 0);
            seed(brush, top, style.size * grown * breath, time * 3);
        }
        super.draw(brush, time);
        double shown = hit ? pulse(time, landed, 0.4, landed + AFTER, 0.25) : 0;
        if (shown <= 0) {
            return;
        }
        if (style == Style.LEECH_SEED) {
            vines(brush, time, shown);
        } else if (style == Style.WORRY_SEED) {
            // Des cercles d'inquiétude au-dessus de la tête
            Vec3 head = body(target, 1).add(0, 0.15, 0);
            for (int i = 0; i < 3; i++) {
                double done = (time * 1.4 + i / 3.0) % 1;
                double radius = (0.25 + 0.5 * done) * power;
                brush.bright().color(i == 1 ? 0xB8F070 : 0xC890F0, shown * (1 - done)).band(Ink.BEAM, head.add(0, 0.7 * done * power, 0), radius, radius, 0.14 * power, 4, time);
            }
        }
    }

    private void seed(Brush brush, Vec3 at, double size, float turn) {
        Quaternionf rotation = new Quaternionf().rotationXYZ(turn, turn * 0.8F, 0);
        brush.litAt(at).color(0xFFFFFF, 1).cube(style.ink, at, size, rotation);
        if (style == Style.NATURAL_GIFT) {
            // Une baie bien ronde, avec ses deux feuilles
            brush.cube(style.ink, at, size * 0.86, new Quaternionf(rotation).rotateXYZ(0.78F, 0.78F, 0));
            Vec3 up = new Vec3(rotation.transform(new Vector3f(0, 1, 0)));
            brush.crossed(Ink.LEAF, 0, at.add(up.scale(size * 0.4)), at.add(up.scale(size * 1.25)), size * 0.7, turn);
        }
    }

    /** Des lianes sortent de terre et s'enroulent autour de la cible. */
    private void vines(Brush brush, float time, double shown) {
        Vec3 feet = body(target, 0);
        double wide = target.getBbWidth() * 0.5 + 0.25 * power;
        double tall = target.getBbHeight() * 0.85 + 0.2;
        int steps = 16;
        for (int vine = 0; vine < VINES; vine++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps * shown;
                double angle = Math.PI * 2 * vine / VINES + part * 3.4 + 0.1 * Mth.sin(time * 5 + vine);
                double far = wide * (1.35 - 0.5 * part);
                path[i] = feet.add(Math.cos(angle) * far, tall * part - 0.05, Math.sin(angle) * far);
                radius[i] = 0.065 * power * (1 - 0.85 * i / steps);
            }
            brush.litAt(path[steps / 2]).color(0xFFFFFF, 1).tube(Ink.VINE, path, radius, 5, 0.7, 0);
            brush.crossed(Ink.LEAF, 0, path[steps / 2], path[steps / 2].add(0, 0.3 * power * shown, 0), 0.26 * power * shown, vine);
        }
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        brush.bright().color(Look.GRASS.glow, 0.45).sprite(Ink.GLOW, 0, at, style.size * 3 * power, 0);
        seed(brush, at, style.size * power, time * 10 + shot.index);
        brush.bright().color(0xD8FFA8, 0.6).streak(Ink.HALO, at, at.subtract(way.scale(1.5 * power)), style.size * 0.95 * power);
    }
}
