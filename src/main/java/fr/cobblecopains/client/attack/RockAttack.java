package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Jet-Pierres et Éboulement : des rochers sortent du sol et sont lancés, ou tombent du ciel sur la cible. */
final class RockAttack extends VolleyAttack {
    enum Style {
        ROCK_THROW(3, 0.15F),
        ROCK_SLIDE(9, 0.07F);

        private final int count;
        private final float gap;

        Style(int count, float gap) {
            this.count = count;
            this.gap = gap;
        }
    }

    private final Style style;
    private boolean cracked;

    RockAttack(Setup setup, Style style) {
        super(setup, style.count, style.gap);
        this.style = style;
    }

    private boolean thrown() {
        return style == Style.ROCK_THROW;
    }

    private double size(int index) {
        return thrown() ? (0.5 + 0.1 * (index % 2)) * power : (0.45 + 0.2 * (index % 3)) * power;
    }

    /** Jet-Pierres : où attend le rocher {@code index}, sorti du sol devant l'attaquant. */
    private Vec3 waiting(int index, float time) {
        Vec3 base = body(attacker, 0).add(forward.scale(girth(attacker) + 0.3)).add(side.scale((index - 1) * 0.8 * breath));
        double floor = groundBelow(level, base.add(0, 1, 0));
        double risen = ease((time - 0.2 - 0.1 * index) / 0.35);
        double height = (0.7 + 0.35 * index) * breath + 0.12 * Math.sin(time * 6 + index);
        return new Vec3(base.x, floor - 0.4 + (height + 0.4) * risen, base.z);
    }

    @Override
    protected void tick(float time) {
        if (thrown() && !cracked && time > 0.2F) {
            cracked = true;
            Vec3 feet = waiting(1, 0);
            add(new Mark(level, Ink.CRACK, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), 1.1 * breath, 6, 70));
            for (int i = 0; i < 3; i++) {
                dust(waiting(i, 0), 0.4 * breath, 6);
            }
        }
        if (thrown() && time > 0.2F && time < charge) {
            for (int i = 0; i < style.count; i++) {
                if (random.nextInt(3) == 0) {
                    add(shard(Look.ROCK, waiting(i, time), 16).speed(anywhere(-0.5).scale(0.04)).fall(0.03, 0.97).size(0.1 * power, 0.04));
                }
            }
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        if (thrown()) {
            return shot(index, waiting(index, charge + index * gap), 0.05, 0.12);
        }
        // Éboulement : ils tombent du ciel autour de la cible, et sur elle
        boolean last = index == style.count - 1;
        double wide = last ? 0 : target.getBbWidth() * 0.5 + 1.1;
        Vec3 to = aim().add(side.scale(between(-wide, wide))).add(forward.scale(between(-wide, wide) * 0.6));
        if (!last && index % 2 == 1) {
            to = new Vec3(to.x, groundBelow(level, new Vec3(to.x, body(target, 0).y + 1, to.z)) + size(index) * 0.4, to.z);
        }
        Vec3 from = to.add(side.scale(between(-0.6, 0.6))).add(0, 4.5 + target.getBbHeight() + index * 0.25, 0);
        for (int i = 0; i < 3; i++) {
            add(smoke(Look.ROCK, from.add(anywhere(-1).scale(0.5)), 16).speed(anywhere(-1).scale(0.03)).size(0.5 * power, 1.2 * power));
        }
        return shot(index, from, to, 0, 0);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        add(smoke(Look.ROCK, at.add(anywhere(-1).scale(size(shot.index) * 0.4)), 12).size(0.3 * power, 0.8 * power));
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        Vec3 ground = ground(shot.to);
        if (last) {
            impact(Look.ROCK, shot.to, thrown() ? 1.4 : 1.8);
            dust(ground, 1.1 * power, 12);
        } else {
            burst(shot.to, Look.ROCK.glow, 0.8 * power);
            Shake.at(shot.to, 0.6);
            knock(0.1);
            dust(ground, 0.5 * power, 6);
        }
        for (int i = 0; i < (last ? 10 : 4); i++) {
            add(Bit.cube(Ink.ROCK_CUBE, shot.to, random.nextInt(18, 32), random).speed(anywhere(0.2).scale(between(0.1, 0.22) * power)).fall(0.035, 0.97)
                    .floor(ground.y + 0.06).lit().size(between(0.12, 0.26) * power, 0.06));
        }
        if (!thrown()) {
            // Le rocher roule encore un peu
            add(Bit.cube(Ink.ROCK_CUBE, shot.to, random.nextInt(24, 34), random).speed(forward.scale(0.06).add(side.scale(between(-0.05, 0.05)))).fall(0.03, 0.95)
                    .floor(ground.y + size(shot.index) * 0.4).lit().size(size(shot.index) * 0.8, size(shot.index) * 0.5));
        }
    }

    private static void boulder(Brush brush, Vec3 at, double size, float turn) {
        brush.litAt(at).color(0xFFFFFF, 1);
        brush.cube(Ink.ROCK_CUBE, at, size, new Quaternionf().rotationXYZ(turn, turn * 0.7F, 0.3F));
        brush.cube(Ink.ROCK_CUBE, at.add(0.18 * size, 0.12 * size, -0.1 * size), size * 0.78, new Quaternionf().rotationXYZ(0.6F + turn, 0.2F, turn));
        brush.cube(Ink.ROCK_CUBE, at.add(-0.2 * size, -0.08 * size, 0.15 * size), size * 0.7, new Quaternionf().rotationXYZ(1.1F, turn, 0.5F));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (thrown()) {
            for (int i = 0; i < style.count; i++) {
                if (time > 0.2F && time < charge + i * gap) {
                    boulder(brush, waiting(i, time), size(i), time * 1.5F + i);
                }
            }
        }
        super.draw(brush, time);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        boulder(brush, at, size(shot.index), time * 8 + shot.index);
        brush.bright().color(0xE8DCC8, 0.5).streak(Ink.HALO, at, at.subtract(way.scale(1.4 * power)), size(shot.index) * 0.9);
    }
}
