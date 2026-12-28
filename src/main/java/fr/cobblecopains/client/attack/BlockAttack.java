package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Barrage : il se fait large, un mur rouge se dresse derrière la cible et lui barre la route. */
final class BlockAttack extends Attack {
    private static final float SHOW = 1F;
    private static final int RED = 0xFF5048;
    private static final int COLUMNS = 7;
    private static final int ROWS = 3;

    private boolean raised;

    BlockAttack(Setup setup) {
        super(setup);
    }

    /** Quand le mur se dresse. */
    private float arrive() {
        return charge + travel;
    }

    private float close() {
        return arrive() + SHOW;
    }

    @Override
    protected float end() {
        // Le sol fendu au pied du mur reste un peu après lui
        return close() + 0.5F;
    }

    /** Le pied du mur, derrière la cible. */
    private Vec3 wall() {
        Vec3 base = (hit ? body(target, 0) : aim()).add(forward.scale((hit ? girth(target) : 0.3) + 0.6 * power));
        return new Vec3(base.x, groundBelow(level, base.add(0, 1, 0)), base.z);
    }

    private double tile() {
        return 0.45 * power + 0.1;
    }

    @Override
    protected void tick(float time) {
        // Il se fait large pour barrer le passage
        double wide = pulse(time, 0.2, 0.25, arrive() + 0.3, 0.25);
        if (lead && wide > 0) {
            Nudge.swell(attacker, 0.12 * wide, 0.04 * wide);
        }
        if (!raised && time >= arrive()) {
            raised = true;
            Shake.at(wall(), 0.6);
            dust(wall(), 0.9 * power, 10);
            if (lead) {
                // Le mur sort du sol : il le fend tout le long de son pied
                int life = (int) (20 * (end() - 0.1F - time));
                for (int column = 0; column < COLUMNS; column += 2) {
                    Vec3 foot = wall().add(side.scale((column - (COLUMNS - 1) / 2.0) * tile()));
                    add(new Mark(level, Ink.CRACK, null, new Vec3(foot.x, groundBelow(level, foot.add(0, 1, 0)), foot.z), tile() * 1.2 + 0.1 * random.nextDouble(), 4, life));
                }
            }
            if (hit) {
                burst(body(target, 0.5), RED, 0.9 * power);
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = pulse(time, arrive() - 0.05, 0.25, close(), 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 base = wall();
        double tile = tile();
        Vec3 out = forward.scale(-1);
        for (int column = 0; column < COLUMNS; column++) {
            for (int row = 0; row < ROWS; row++) {
                // Le mur monte du milieu, en bas
                double order = Math.abs(column - (COLUMNS - 1) / 2.0) + row;
                double up = ease((time - arrive() + 0.05 - order * 0.04) / 0.2);
                if (up <= 0) {
                    continue;
                }
                Vec3 at = base.add(side.scale((column - (COLUMNS - 1) / 2.0) * tile)).add(0, (row + 0.5) * tile * up, 0);
                brush.bright().color(RED, 0.75 * shown).plate(Ink.HEX, at, out, tile * 0.97 * up);
                brush.color(RED, 0.25 * shown).plate(Ink.HALO, at, out, tile * up);
            }
        }
        // Une grande croix sur le mur
        double grown = ease((time - arrive() - 0.15) / 0.2);
        if (grown > 0) {
            Vec3 middle = brush.closer(base.add(0, ROWS * tile * 0.5, 0), 0.15);
            double arm = ROWS * tile * 0.4 * grown;
            for (int k = 0; k < 2; k++) {
                double s = k == 0 ? 1 : -1;
                brush.bright().color(0xFFE0E0, 0.9 * shown).streak(Ink.BEAM, brush.slide(middle, -arm, s * arm), brush.slide(middle, arm, -s * arm), 0.16 * power);
            }
        }
    }
}
