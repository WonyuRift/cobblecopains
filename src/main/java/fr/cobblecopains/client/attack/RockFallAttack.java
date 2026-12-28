package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Éboulement : un nuage de poussière se forme au-dessus de la cible, puis de vrais rochers en tombent en pluie.
 * Le plus gros s'écrase sur elle et roule à côté ; les autres s'enfoncent dans le sol autour, puis tout s'effrite.
 * Grand spectacle : le monde brunit et le sol se fend sous le choc.
 * Tomberoche : de hauts piliers de pierre tombent en cercle autour de la cible et l'enferment, sans grand spectacle.
 */
final class RockFallAttack extends Attack {
    /** Combien de temps les rochers restent au sol après le choc, puis le temps qu'ils s'effritent. */
    private static final float HOLD = 1.0F;
    private static final float CRUMBLE = 0.45F;
    /** Le temps de leur chute. */
    private static final float FALL = 0.42F;
    private static final float ROLL = 0.32F;

    /** Un rocher : où il tombe, quand, et comment il tourne. */
    private final class Stone {
        final Vec3 land;
        final Vec3 top;
        final double size;
        final float lands;
        final boolean main;
        final BlockState state;
        final long seed = random.nextLong();
        final Vec3 axis = anywhere(-1);
        final double spin = between(5, 9);
        final float crumbles;
        /** Pour le gros rocher qui touche : où il roule ensuite. */
        Vec3 rest;
        /** Pour un pilier de Tomberoche : comment il se plante, penché vers la cible. */
        Quaternionf lean;

        Stone(Vec3 land, double size, float lands, boolean main, float crumbles) {
            this.land = land;
            this.size = size;
            this.lands = lands;
            this.main = main;
            this.crumbles = crumbles;
            this.state = Rocks.stone(seed);
            Vec3 above = cloud.add(land.subtract(there).multiply(0.6, 0, 0.6));
            this.top = new Vec3(above.x, Math.max(above.y, land.y + 2.5), above.z).add(forward.scale(-between(0.2, 0.8))).add(0, between(0, 0.8), 0);
        }

        float born() {
            return lands - FALL;
        }

        /** Sa taille : il s'effrite à la fin. */
        double size(float time) {
            return size * (1 - ease((time - crumbles) / CRUMBLE));
        }

        Vec3 at(float time) {
            float u = (time - born()) / FALL;
            if (u < 1) {
                return top.lerp(land, u * u);
            }
            if (rest == null) {
                return land;
            }
            // Le gros rocher rebondit sur la cible et roule à côté d'elle
            double r = ease((time - lands) / ROLL);
            return land.lerp(rest, r).add(0, Math.sin(Math.min(1, (time - lands) / ROLL) * Math.PI) * 0.6 * size, 0);
        }

        Quaternionf turn(float time) {
            if (lean != null) {
                // Il tourne en tombant, puis se plante droit
                float u = Math.min(1, Math.max(0, (time - born()) / FALL));
                return new Quaternionf(lean).rotateAxis((float) ((1 - u) * (1 - u) * spin * 0.6), (float) axis.x, (float) axis.y, (float) axis.z);
            }
            float spun = Math.min(time, rest != null ? lands + ROLL : lands) - born();
            return new Quaternionf().rotationAxis((float) (spun * spin + seed % 7), (float) axis.x, (float) axis.y, (float) axis.z);
        }
    }

    private final List<Stone> stones = new ArrayList<>();
    private final Finale finale = new Finale(0x4A3A26, 0xFFB860, 0xFFF0D8);
    private final Vec3 there;
    private final Vec3 cloud;
    /** Tomberoche : un cercle de piliers au lieu d'une pluie de rochers. */
    private final boolean tomb;

    RockFallAttack(Setup setup) {
        this(setup, false);
    }

    RockFallAttack(Setup setup, boolean tomb) {
        super(setup);
        this.tomb = tomb;
        there = ground(aim());
        cloud = there.add(0, target.getBbHeight() + (tomb ? 2.6 : 3.2), 0);
        if (tomb) {
            tomb();
            return;
        }
        double big = 1.25 + 0.45 * Math.min(2.5, girth(target));
        float last = charge + travel;
        // Le gros rocher arrive au moment du coup ; les autres tombent avant et après
        stones.add(new Stone(hit ? body(target, 1).add(0, big * 0.5, 0) : there.add(0, big * 0.4, 0), big * 1.4, last, true, last + HOLD));
        int count = lead ? 7 : 4;
        for (int i = 0; i < count; i++) {
            // Jamais entre l'attaquant et la cible : on ne la verrait plus
            double angle = Math.toRadians(60 + 240.0 * (i + between(0.15, 0.85)) / count);
            Vec3 out = forward.reverse().yRot((float) angle);
            double far = girth(target) + big * between(0.4, 1.3);
            Vec3 spot = there.add(out.scale(far));
            double size = big * between(0.55, 0.95);
            Vec3 land = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + size * 0.32, spot.z);
            float lands = charge + 0.1F + (travel + 0.5F) * (i + 0.5F) / count;
            stones.add(new Stone(land, size, lands, false, last + HOLD + 0.06F * (i + 1)));
        }
        Stone main = stones.get(0);
        if (hit) {
            Vec3 aside = there.add(side.scale((random.nextBoolean() ? 1 : -1) * (girth(target) * 0.9 + main.size * 0.4))).add(forward.scale(-0.3));
            main.rest = new Vec3(aside.x, groundBelow(level, aside.add(0, 2, 0)) + main.size * 0.32, aside.z);
        }
    }

    /** Les piliers : en arc autour de la cible, jamais entre elle et l'attaquant ; à côté d'elle si l'attaque rate. */
    private void tomb() {
        Vec3 center = hit ? there : there.add(side.scale(girth(target) + 0.9));
        double tall = 0.9 + 0.4 * Math.min(2, girth(target)) + 0.25 * Math.min(3, target.getBbHeight());
        int count = lead ? 6 : 4;
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(70 + 220.0 * (i + 0.5) / count + between(-8, 8));
            Vec3 out = forward.reverse().yRot((float) angle);
            Vec3 spot = center.add(out.scale(girth(target) * 0.7 + 0.5 + 0.15 * tall));
            double size = tall * between(0.85, 1.1);
            Vec3 land = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + size * 0.55, spot.z);
            Stone stone = new Stone(land, size, arrive() - 0.12F + 0.06F * i, i == 0, arrive() + HOLD + 0.05F * i);
            stone.lean = new Quaternionf().rotationY((float) between(0, Math.PI * 2)).premul(new Quaternionf().rotationAxis((float) Math.toRadians(-14), (float) -out.z, 0, (float) out.x));
            stones.add(stone);
        }
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + HOLD + 0.06F * 8 + CRUMBLE + 0.1F;
    }

    @Override
    protected void tick(float time) {
        if (lead && time < end()) {
            // Les rochers tombent de haut : la caméra recule pour voir le ciel
            BattleCamera.showSky(target.getBbHeight() + 4.5);
        }
        if (lead && time < charge) {
            // L'attaquant se cabre, le sol gronde, et le nuage se forme au-dessus de la cible
            Nudge.tilt(attacker, side.reverse(), -10 * ease(time / (0.7 * charge)));
            Shake.at(body(attacker, 0), 0.1 + 0.25 * time / charge);
            for (int i = 0; i < 2; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double far = between(0.3, 1.2 + 1.2 * girth(target)) * ease(time / (0.5 * charge) + 0.3);
                Vec3 spot = cloud.add(Math.cos(angle) * far, between(-0.3, 0.5), Math.sin(angle) * far);
                add(smoke(Look.ROCK, spot, random.nextInt(26, 44)).color(0x9A8A70, 0.95).whirl(cloud, 0.1).speed(new Vec3(0, between(-0.01, 0.01), 0)).size(1.1 * power, 2.2 * power));
            }
            if (time > 0.45F * charge && random.nextInt(2) == 0) {
                // Les premiers cailloux tombent du nuage
                add(Bit.cube(Ink.ROCK_CUBE, cloud.add(anywhere(-1).multiply(1.5, 0.3, 1.5)), random.nextInt(16, 24), random).fall(0.03, 0.99).floor(there.y + 0.05).lit().size(between(0.1, 0.18) * power, 0.1));
            }
        }
        if (lead && time >= charge && time < charge + 0.35F) {
            // Puis il s'abat en avant, et le ciel lui obéit
            Nudge.tilt(attacker, side.reverse(), -10 + 22 * ease((time - charge) / 0.12) * (1 - ease((time - charge - 0.12) / 0.23)));
        }
        if (passed(charge)) {
            Shake.at(body(attacker, 0), 0.7);
        }
        for (Stone stone : stones) {
            if (time > stone.born() && time < stone.lands) {
                // Une traînée de poussière derrière lui
                add(smoke(Look.ROCK, stone.at(time).add(anywhere(-1).scale(stone.size * 0.3)), random.nextInt(8, 14)).color(0xB8A888, 0.8).size(0.6 * stone.size, 1.1 * stone.size));
            }
            if (passed(stone.lands)) {
                landed(stone, time);
            }
            if (passed(stone.crumbles)) {
                Vec3 spot = stone.at(time);
                debris(spot.subtract(0, stone.size * 0.3, 0), 6, 0.18 * power);
                dust(spot.subtract(0, stone.size * 0.3, 0), stone.size * 0.6, 5);
            }
        }
        if (time > arrive() && time < arrive() + 0.5F) {
            shiver(0.04);
        }
    }

    private void landed(Stone stone, float time) {
        Vec3 ground = new Vec3(stone.land.x, groundBelow(level, stone.land.add(0, 1, 0)), stone.land.z);
        if (stone.main) {
            if (tomb) {
                Shake.at(ground, 0.8);
                Voice.common("boom", ground, 0.5F, 1.2F);
            } else {
                finale.strike(stone.land, time, 18);
            }
            if (hit) {
                impact(Look.ROCK, body(target, tomb ? 0.5 : 0.8), tomb ? 1.4 : 2.0);
                knock(tomb ? 0.12 : 0.3);
            }
        } else {
            Shake.at(ground, 0.6);
            if (random.nextInt(2) == 0) {
                Voice.common("boom", ground, 0.35F, (float) between(1.2, 1.5));
            }
        }
        debris(ground, 7, 0.22 * power);
        dust(ground, stone.size * 0.8, 7);
        add(new Mark(level, Ink.CRACK, null, ground, 0.5 + stone.size * 0.7, 3, (int) (20 * (stone.crumbles + CRUMBLE - time))));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead && !tomb) {
            finale.draw(brush, time);
        }
        for (Stone stone : stones) {
            if (time < stone.born()) {
                continue;
            }
            double size = stone.size(time);
            if (size > 0.02 && stone.lean != null) {
                // Un pilier : un haut bloc, coiffé d'un plus petit
                Quaternionf q = stone.turn(time);
                Vec3 c = stone.at(time);
                Rocks.slab(brush, stone.state, c, q, 0.34 * size, 0.62 * size, 0.3 * size);
                Rocks.slab(brush, Rocks.stone(stone.seed + 1), c.add(Rocks.turned(q, 0.06 * size, 0.55 * size, 0.04 * size)), new Quaternionf(q).rotateY(0.6F), 0.24 * size, 0.16 * size, 0.22 * size);
            } else if (size > 0.02) {
                Rocks.boulder(brush, stone.state, stone.at(time), size, stone.turn(time), stone.seed);
            }
        }
    }
}
