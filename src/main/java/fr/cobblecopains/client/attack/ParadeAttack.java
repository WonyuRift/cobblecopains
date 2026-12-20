package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Cortège Funèbre : des feux follets dansent autour de l'attaquant, puis partent en file vers la cible. */
final class ParadeAttack extends VolleyAttack {
    private static final int GHOSTS = 8;

    ParadeAttack(Setup setup) {
        super(setup, GHOSTS, 0.11F);
    }

    /** La place d'un feu follet dans la ronde. */
    private Vec3 dance(int index, float time) {
        double angle = Math.PI * 2 * index / GHOSTS + time * 2.6;
        double far = girth(attacker) * 1.15;
        return body(attacker, 0.45).add(Math.cos(angle) * far, 0.18 * breath * Math.sin(time * 6 + index * 2), Math.sin(angle) * far);
    }

    @Override
    protected Shot launch(int index) {
        return shot(index, dance(index, charge + index * gap), between(0.1, 0.16), between(0.02, 0.1));
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        add(puff(Look.GHOST, at.add(anywhere(-1).scale(0.12 * power)), 9).speed(new Vec3(0, 0.02, 0)).size(0.36 * power, 0.1));
        add(smoke(Look.GHOST, at, 14).color(0x3A2E70, 0.6).size(0.25 * power, 0.6 * power));
    }

    @Override
    protected void land(Shot shot) {
        if (last(shot)) {
            impact(Look.GHOST, shot.to, 1.6);
            fires(Ink.GHOST_FLAME, ground(shot.to), target.getBbWidth() * 0.6 + 0.5 * power, 10);
            return;
        }
        burst(shot.to, Look.GHOST.glow, 0.7 * power);
        knock(0.07);
        Shake.at(shot.to, 0.25);
        for (int i = 0; i < 4; i++) {
            add(puff(Look.GHOST, shot.to, random.nextInt(8, 14)).speed(anywhere(-0.1).scale(between(0.06, 0.14) * power)).fall(-0.004, 0.9).size(0.5 * power, 0.12));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        for (int i = 0; lead && i < GHOSTS; i++) {
            // Ils s'allument un par un, puis quittent la ronde un par un
            double grown = ease((time - 0.15 - i * 0.07) / 0.2);
            if (grown > 0 && time < charge + i * gap) {
                ghost(brush, dance(i, time), grown * 0.8 * breath, time + i);
            }
        }
        super.draw(brush, time);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        ghost(brush, at.add(0, 0.14 * power * Math.sin(time * 11 + shot.index * 2), 0), power * 0.95, time + shot.index);
    }

    private static void ghost(Brush brush, Vec3 at, double size, float time) {
        brush.bright().color(Look.GHOST.glow, 0.5).sprite(Ink.GLOW, 0, at, 1.2 * size, 0);
        brush.color(0xFFFFFF, 1).crossed(Ink.GHOST_FLAME, (int) (time * 14), at.subtract(0, 0.32 * size, 0), at.add(0, 0.62 * size, 0), 0.72 * size, time);
        brush.color(0xFFF2A0, 1).sprite(Ink.EYES, 0, brush.closer(at.subtract(0, 0.06 * size, 0), 0.4 * size), 0.42 * size, 0);
    }
}
