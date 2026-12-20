package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Flammèche : des braises se rassemblent devant la bouche, puis partent en rafale. */
final class EmberAttack extends VolleyAttack {
    private static final int ORANGE = 0xFFA030;
    private static final int SMOKE = 0x4A4440;
    private static final int SHOTS = 5;

    EmberAttack(Setup setup) {
        super(setup, SHOTS, 0.1F);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            gather(Look.FIRE, mouth(), breath);
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = mouth();
        for (int i = 0; i < 4; i++) {
            add(Bit.cube(Ink.FIRE_CUBE, from, 10, random).speed(forward.scale(between(0.1, 0.25)).add(anywhere(-0.3).scale(0.08))).fall(0.02, 0.9).size(0.09 * power, 0.03));
        }
        return shot(index, from, between(0.03, 0.1), between(0.04, 0.12));
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        add(Bit.sprite(Ink.FLAME, at.add(anywhere(-1).scale(0.1)), 8, random).speed(anywhere(0).scale(0.02)).size(0.42 * power, 0.12));
        add(Bit.sprite(Ink.PUFF, at, 12, random).fall(-0.003, 0.9).color(SMOKE, 0.7).lit().size(0.25 * power, 0.5 * power));
    }

    /** La dernière braise fait le gros choc : elle laisse une brûlure et des flammes au sol. */
    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        Vec3 at = shot.to;
        Vec3 ground = ground(at);
        double size = power * (last ? 1.5 : 0.9);
        burst(at, ORANGE, size);
        Shake.at(at, last ? 0.9 : 0.35);
        knock(last ? 0.25 : 0.08);
        for (int i = 0; i < (last ? 14 : 6); i++) {
            add(Bit.sprite(Ink.FLAME, at, random.nextInt(8, 15), random).speed(anywhere(-0.2).scale(between(0.06, 0.17) * size)).fall(-0.004, 0.88).size(0.55 * size, 0.15));
            add(Bit.cube(Ink.FIRE_CUBE, at, random.nextInt(14, 26), random).speed(anywhere(0.1).scale(between(0.1, 0.24) * size)).fall(0.035, 0.97).floor(ground.y + 0.05).size(0.13 * power, 0.05));
        }
        for (int i = 0; i < (last ? 6 : 2); i++) {
            add(Bit.sprite(Ink.PUFF, at.add(anywhere(-0.5).scale(0.3 * size)), random.nextInt(18, 30), random).speed(new Vec3(0, between(0.02, 0.05), 0)).fall(-0.001, 0.95).color(SMOKE, 0.8).lit().size(0.5 * size, 1.1 * size));
        }
        if (last) {
            double reach = hit ? target.getBbWidth() * 0.6 : 0.3;
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, reach + 1.1 * power, 4, 90));
            fires(Ink.FLAME, ground, reach + 0.45 * power, 9);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        brush.bright();
        double gathered = ease((time - 0.25) / (charge - 0.25)) * (1 - ease((time - charge) / (SHOTS * gap)));
        if (gathered > 0) {
            Vec3 mouth = mouth();
            double size = gathered * breath;
            brush.color(ORANGE, gathered * 0.8).sprite(Ink.GLOW, 0, mouth, (1.3 + 0.15 * Mth.sin(time * 40)) * size, 0);
            brush.color(0xFFFFFF, 1).cube(Ink.FIRE_CUBE, mouth, 0.3 * size, new Quaternionf().rotationXYZ(time * 7, time * 9, 0));
            brush.crossed(Ink.FLAME, (int) (time * 14), mouth.subtract(0, 0.2 * size, 0), mouth.add(0, 0.55 * size, 0), 0.6 * size, time * 3);
        }
        super.draw(brush, time);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        int i = shot.index;
        brush.color(ORANGE, 0.75).sprite(Ink.GLOW, 0, at, 1.5 * power, 0);
        brush.color(0xFFFFFF, 1).cube(Ink.FIRE_CUBE, at, 0.32 * power, new Quaternionf().rotationXYZ(time * 15 + i, time * 11, i));
        brush.crossed(Ink.FLAME, (int) (time * 20) + i, at.add(way.scale(0.3 * power)), at.subtract(way.scale(1.3 * power)), 0.75 * power, time * 6);
    }
}
