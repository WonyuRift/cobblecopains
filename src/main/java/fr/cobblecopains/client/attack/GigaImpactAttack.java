package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Giga Impact : la terre se soulève autour de lui dans une aura sombre, il fonce comme une comète violette, et le choc creuse un cratère. Il doit ensuite reprendre son souffle. */
final class GigaImpactAttack extends RushAttack {
    private static final int VIOLET = 0x9050E0;
    private static final int PALE = 0xE0C8FF;
    private static final float AFTER = 1.2F;
    private static final int TRAIL = 8;

    private List<Vec3[]> cracks = List.of();
    private Vec3 impact;
    private float landed = -1;

    GigaImpactAttack(Setup setup) {
        super(setup, 0.3F);
    }

    @Override
    protected float end() {
        return super.end() + AFTER;
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time < charge) {
            return;
        }
        if (landed >= 0 && time - landed < 0.4F) {
            shiver(0.05);
        }
        if (lead && landed >= 0 && time > landed + 0.5F && time < end() - 0.3F && random.nextInt(3) == 0) {
            // Il reprend son souffle
            add(Bit.sprite(Ink.PUFF, body(attacker, 0.9).add(anywhere(0).scale(0.2)), random.nextInt(12, 20), random).speed(new Vec3(0, 0.04, 0)).color(0xE8E0F0, 0.7).lit().size(0.2 * breath, 0.5 * breath));
        }
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (time < 0.15F) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        // Des pierres se soulèvent autour de lui
        if (random.nextInt(2) == 0) {
            Vec3 at = feet.add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(0.8, 1.6) * bulk));
            at = new Vec3(at.x, groundBelow(level, at.add(0, 1, 0)) + 0.05, at.z);
            add(Bit.cube(Ink.ROCK_CUBE, at, random.nextInt(18, 28), random).speed(new Vec3(0, between(0.03, 0.07), 0)).fall(-0.0005, 0.97).lit().size(between(0.1, 0.22) * breath, 0.06));
        }
        Vec3 at = body(attacker, between(0, 1)).add(anywhere(-0.2).multiply(1, 0, 1).scale(girth(attacker)));
        add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 14), random).speed(new Vec3(0, between(0.05, 0.1), 0)).color(random.nextBoolean() ? VIOLET : PALE, 1).size(0.3 * breath, 0.05));
        if (Math.abs(time - 0.45F) < 0.025F) {
            add(new Mark(level, Ink.CRACK, null, feet, bulk * 0.9, 6, 90));
            Shake.at(feet, 0.4);
        }
    }

    @Override
    protected void rush(Vec3 center) {
        super.rush(center);
        Vec3 feet = new Vec3(center.x, groundBelow(level, center), center.z);
        add(new Mark(level, Ink.SCORCH, null, feet, 0.4 * bulk, 2, 70));
        for (int i = 0; i < 3; i++) {
            add(smoke(Look.DARK, center.add(anywhere(-1).scale(0.5 * bulk)), random.nextInt(10, 18)).speed(forward.scale(-0.08).add(0, 0.02, 0)).size(0.5 * bulk, 1.1 * bulk));
        }
    }

    @Override
    protected void land(Vec3 at) {
        impact = at;
        landed = strike();
        Vec3 ground = ground(at);
        Shake.at(at, hit ? 3 : 2);
        knock(0.45);
        add(Bit.sprite(Ink.FLASH, at, 7, random).color(0xFFFFFF, 1).size(2.8 * power, 0.6));
        burst(at, VIOLET, 1.6 * power);
        add(new Mark(level, Ink.CRACK, null, ground, 2 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 120));
        debris(ground, 24, 0.4 * power);
        dust(ground, 2 * power, 22);
        for (int i = 0; i < 10; i++) {
            add(smoke(Look.DARK, at.add(anywhere(-0.3).scale(0.5 * power)), random.nextInt(22, 36)).speed(anywhere(0.1).scale(between(0.05, 0.14) * power).add(0, 0.03, 0)).fall(-0.001, 0.94).size(0.6 * power, 1.8 * power));
        }
        cracks = cracks(ground, 10, 3.2 * power);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double rushing = pulse(time, charge, 0.03, strike() + 0.05, 0.05);
        float since = landed < 0 ? -1 : time - landed;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, 0x120620, 0.48 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, 0xF0E0FF, 0.3 * boom);
        double power = pulse(time, 0.1, 0.4, strike() + 0.1, 0.15);
        aura(brush, VIOLET, power, time);
        Vec3 center = placed(time, 0.5);
        if (time < charge && power > 0) {
            Zap.crackle(brush, center, girth(attacker) * 0.9, 3, 0.05 * breath, power, PALE, Zap.flicker(time, 4));
            brush.bright().color(VIOLET, 0.4 * power).sprite(Ink.GLOW, 0, center, girth(attacker) * 3, 0);
        }
        if (rushing > 0) {
            comet(brush, time, center, rushing);
        }
        if (since < 0 || impact == null) {
            return;
        }
        Vec3 ground = ground(impact);
        double grown = ease(since / 0.45);
        double fading = pulse(since, 0, 0.03, AFTER, 0.5);
        brush.bright().color(VIOLET, 0.5 * fading).bubble(Ink.HALO, impact, this.power * (0.6 + 1.4 * grown), this.power * (0.5 + 1.1 * grown), 1, 4, time * 2);
        brush.color(PALE, 0.8 * boom).sprite(Ink.GLOW, 0, brush.closer(impact, 0.5), 5.5 * this.power, 0);
        shockwave(brush, ground, since / 0.5, 4.6 * this.power, PALE);
        shockwave(brush, ground, (since - 0.12) / 0.6, 5.6 * this.power, VIOLET);
        glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, AFTER - 0.1, 0.5), VIOLET, 0.22 * this.power);
    }

    /** Une comète violette : une bulle d'énergie devant, une longue traînée et des anneaux derrière. */
    private void comet(Brush brush, float time, Vec3 center, double shown) {
        double size = girth(attacker);
        Vec3 nose = center.add(forward.scale(size * 0.5));
        brush.bright().color(VIOLET, 0.55 * shown).bubble(Ink.HALO, center, size * 1.1, size * 1.0, 1, 3, time * 5);
        brush.color(PALE, 0.7 * shown).sprite(Ink.GLOW, 0, nose, size * 2.4, 0);
        Vec3[] path = new Vec3[TRAIL + 1];
        double[] outside = new double[TRAIL + 1];
        double[] inside = new double[TRAIL + 1];
        for (int i = 0; i <= TRAIL; i++) {
            double part = (double) i / TRAIL;
            path[i] = nose.subtract(forward.scale(size * 3.4 * part)).add(side.scale(0.08 * size * Math.sin(time * 30 + i)));
            outside[i] = size * 0.95 * (1 - part * 0.85);
            inside[i] = outside[i] * 0.4;
        }
        brush.color(VIOLET, 0.6 * shown).tube(Ink.HALO, path, outside, 10, 1, 0);
        brush.color(0xFFFFFF, 0.8 * shown).tube(Ink.HALO, path, inside, 8, 1, 0);
        Vec3 up = new Vec3(0, 1, 0);
        for (int k = 0; k < 3; k++) {
            double along = (time * 4 + k / 3.0) % 1;
            brush.color(PALE, 0.7 * shown * (1 - along)).hoop(Ink.HALO, nose.subtract(forward.scale(size * 2.6 * along)), side, up, size * (0.9 + 0.5 * along), 0.05 * size, 1, 0);
        }
    }
}
