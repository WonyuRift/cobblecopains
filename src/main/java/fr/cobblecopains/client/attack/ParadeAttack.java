package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Cortège Funèbre et Feu Follet : des feux follets dansent autour de l'attaquant, puis partent en file vers la cible. */
final class ParadeAttack extends VolleyAttack {
    /** Feu Follet : combien de temps les flammes tournent autour de la cible. */
    private static final float AROUND = 0.8F;

    enum Style {
        INFERNAL_PARADE(8, 0.11F),
        /** Trois flammes bleues, sans visage, qui tournent ensuite autour de la cible : elle brûle. */
        WILL_O_WISP(3, 0.16F);

        private final int ghosts;
        private final float gap;

        Style(int ghosts, float gap) {
            this.ghosts = ghosts;
            this.gap = gap;
        }
    }

    private final Style style;

    ParadeAttack(Setup setup, Style style) {
        super(setup, style.ghosts, style.gap);
        this.style = style;
    }

    private boolean wisp() {
        return style == Style.WILL_O_WISP;
    }

    @Override
    protected float end() {
        return super.end() + (wisp() && hit ? AROUND : 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (wisp() && hit && time > super.end() && time < end()) {
            shiver(0.02);
            add(Bit.sprite(Ink.SPARK, body(target, between(0.2, 0.9)).add(anywhere(-1).scale(girth(target) * 0.6)), 12, random).speed(new Vec3(0, 0.05, 0)).color(0x8CB8FF, 1).size(0.25 * power, 0.08));
        }
    }

    /** La place d'un feu follet dans la ronde. */
    private Vec3 dance(int index, float time) {
        double angle = Math.PI * 2 * index / style.ghosts + time * 2.6;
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
        if (wisp()) {
            burst(shot.to, 0x8CB8FF, (last(shot) ? 1 : 0.6) * power);
            knock(0.04);
            return;
        }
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
        for (int i = 0; lead && i < style.ghosts; i++) {
            // Ils s'allument un par un, puis quittent la ronde un par un
            double grown = ease((time - 0.15 - i * 0.07) / 0.2);
            if (grown > 0 && time < charge + i * gap) {
                ghost(brush, dance(i, time), grown * 0.8 * breath, time + i);
            }
        }
        super.draw(brush, time);
        if (wisp() && hit && time > super.end()) {
            // Les flammes tournent autour de la cible, puis s'éteignent
            double shown = Math.min(1, (end() - time) / 0.3);
            Vec3 middle = shown(target, 0.5, brush);
            double far = girth(target) * 1.1;
            for (int i = 0; i < style.ghosts; i++) {
                double angle = Math.PI * 2 * i / style.ghosts + time * 5;
                ghost(brush, middle.add(Math.cos(angle) * far, 0.25 * Math.sin(time * 6 + i), Math.sin(angle) * far), 0.8 * power * shown, time + i);
            }
        }
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        ghost(brush, at.add(0, 0.14 * power * Math.sin(time * 11 + shot.index * 2), 0), power * (wisp() ? 0.8 : 0.95), time + shot.index);
    }

    private void ghost(Brush brush, Vec3 at, double size, float time) {
        brush.bright().color(wisp() ? 0x6C9CFF : Look.GHOST.glow, 0.5).sprite(Ink.GLOW, 0, at, 1.2 * size, 0);
        brush.color(wisp() ? 0xB8D0FF : 0xFFFFFF, 1).crossed(Ink.GHOST_FLAME, (int) (time * 14), at.subtract(0, 0.32 * size, 0), at.add(0, 0.62 * size, 0), 0.72 * size, time);
        if (!wisp()) {
            brush.color(0xFFF2A0, 1).sprite(Ink.EYES, 0, brush.closer(at.subtract(0, 0.06 * size, 0), 0.4 * size), 0.42 * size, 0);
        }
    }
}
