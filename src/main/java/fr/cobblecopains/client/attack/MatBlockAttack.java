package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Tatamigaeshi : il frappe le sol, un grand tatami se relève devant lui comme un mur, puis retombe. */
final class MatBlockAttack extends Attack {
    private static final float HOLD = 0.9F;
    private static final float FLIP = 0.25F;
    private static final int STRAW = 0xD8C07A;

    private boolean up;
    private boolean down;
    /** La terre nue là où le tatami était posé. */
    private Spread bare;

    MatBlockAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + FLIP + HOLD + FLIP;
    }

    private double wide() {
        return girth(attacker) * 1.6 + 0.6 * breath;
    }

    private double tall() {
        return attacker.getBbHeight() + 0.5 * breath;
    }

    /** Le bord du tatami qui reste au sol. */
    private Vec3 hinge() {
        Vec3 spot = body(attacker, 0).add(forward.scale(girth(attacker) + 0.3 * breath));
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) + 0.02, spot.z);
    }

    /** De combien il est relevé : 0 à plat, 1 debout. */
    private double raised(float time) {
        return ease((time - charge) / FLIP) * (1 - ease((time - end() + FLIP) / FLIP));
    }

    @Override
    protected void tick(float time) {
        if (time > 0.3F && time < charge) {
            // Il se penche pour saisir le bord du tatami
            Nudge.tilt(attacker, side.reverse(), -18 * ease((time - 0.3) / 0.3));
        }
        if (!up && time >= charge + FLIP) {
            up = true;
            Shake.at(hinge(), 0.7);
            dust(hinge(), wide() * 0.6, 12);
            burst(hinge().add(0, tall() * 0.5, 0), 0xFFF0C8, 1.1 * breath);
            if (lead) {
                // Le sol se fend là où il a frappé, et la terre se voit sous le tatami relevé
                add(new Mark(level, Ink.CRACK, null, hinge(), wide() * 0.45, 4, (int) (20 * (end() + 0.4F - time))));
                Vec3 under = hinge().add(forward.scale(tall() * 0.5));
                bare = new Spread(level, random, new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z), Math.min(wide(), tall()) * 0.5, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()}, time, end() - FLIP, 0.04).thin(random, 0.8);
            }
        }
        if (!down && time >= end() - 0.05F) {
            down = true;
            dust(hinge().add(forward.scale(tall() * 0.6)), wide() * 0.5, 10);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (bare != null) {
            bare.draw(brush, time);
        }
        double raised = raised(time);
        double shown = pulse(time, charge - 0.3, 0.2, end(), 0.15);
        if (shown <= 0) {
            return;
        }
        // Il tourne autour du bord au sol : couché vers la cible, puis debout devant lui
        double angle = Math.PI / 2 * raised;
        Vec3 along = forward.scale(Math.cos(angle)).add(0, Math.sin(angle), 0);
        Vec3 normal = forward.scale(-Math.sin(angle)).add(0, Math.cos(angle), 0);
        double half = tall() * 0.5;
        Vec3 middle = hinge().add(along.scale(half)).add(normal.scale(0.09 * breath));
        brush.litAt(middle).color(STRAW, shown).box(Ink.DUST_CUBE, middle, side.scale(wide() * 0.5), along.scale(half), normal.scale(0.09 * breath));
        // Le bord vert du tatami
        for (int k = -1; k <= 1; k += 2) {
            Vec3 edge = middle.add(side.scale(k * wide() * 0.5));
            brush.color(0x4E7A3A, shown).box(Ink.DUST_CUBE, edge, side.scale(0.06 * breath), along.scale(half), normal.scale(0.08 * breath));
        }
        if (raised > 0.9) {
            brush.bright().color(0xFFF0C8, 0.5 * shown).plate(Ink.HALO, middle.add(normal.scale(0.12 * breath)), normal, wide() * 0.55);
        }
    }
}
