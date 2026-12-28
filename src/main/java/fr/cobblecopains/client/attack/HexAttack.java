package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Châtiment : un cercle maudit s'ouvre sous la cible, des flammes violettes l'entourent, puis se referment sur elle. */
final class HexAttack extends Attack {
    /** Combien de temps le sort reste ouvert avant de se refermer. */
    private static final float OPEN = 0.55F;
    private static final float HOLD = 0.45F;
    private static final int VIOLET = 0x9060E0;
    private static final int PALE = 0xE0C8FF;
    private static final int FLAMES = 5;

    private boolean opened;
    private boolean closed;
    /** Le sol maudit sous la cible. */
    private Spread cursed;

    HexAttack(Setup setup) {
        super(setup);
    }

    private float arrive() {
        return charge + travel;
    }

    private float shut() {
        return arrive() + OPEN;
    }

    @Override
    protected float end() {
        // L'ombre au sol reste un peu après
        return shut() + HOLD + (hit ? 0.5F : 0);
    }

    /** Sous la cible, ou sur le sol à côté si l'attaque rate. */
    private Vec3 floor() {
        return ground(hit ? body(target, 0) : aim());
    }

    private double radius() {
        return (hit ? girth(target) : 0.6) + 0.5 * power;
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < arrive() && random.nextInt(2) == 0) {
            // Des flammes violettes montent autour de lui
            double angle = between(0, Math.PI * 2);
            double far = girth(attacker) * 0.9;
            Vec3 spot = body(attacker, 0).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            add(Bit.fire(Ink.GHOST_FLAME, spot, random.nextInt(12, 20), random).color(PALE, 1).size(between(0.35, 0.6) * breath, 0.15 * breath));
        }
        if (!opened && time >= arrive()) {
            opened = true;
            add(Bit.sprite(Ink.RING, floor().add(0, 0.2, 0), 9, random).color(VIOLET, 1).size(0.5 * power, radius() * 2.4));
            if (hit && lead) {
                // Le cercle maudit noircit le sol
                cursed = new Spread(level, random, floor(), radius(), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, end() - 0.2F, 0.05).thin(random, 0.75);
            }
        }
        if (time >= arrive() && time < shut()) {
            // Des étincelles tournent autour d'elle, elle tremble
            if (hit) {
                shiver(0.025);
            }
            Vec3 middle = floor();
            double angle = between(0, Math.PI * 2);
            Vec3 spot = middle.add(Math.cos(angle) * radius(), 0.05, Math.sin(angle) * radius());
            add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.06, 0)).whirl(middle, 0.3).color(random.nextBoolean() ? VIOLET : PALE, 1).size(0.3 * power, 0.08));
            if (random.nextInt(3) == 0) {
                add(smoke(Look.GHOST, spot, 16).speed(new Vec3(0, 0.04, 0)).size(0.3 * power, 0.7 * power));
            }
        }
        if (!closed && time >= shut()) {
            closed = true;
            Vec3 middle = hit ? body(target, 0.5) : floor().add(0, 0.4, 0);
            burst(middle, VIOLET, (hit ? 1.6 : 0.9) * power);
            if (hit) {
                Shake.at(middle, 0.8);
                knock(0.15);
                impact(Look.GHOST, middle, 1.2);
                if (lead) {
                    fires(Ink.GHOST_FLAME, floor(), radius(), 7);
                }
            }
            for (int i = 0; i < 10; i++) {
                add(puff(Look.GHOST, middle, random.nextInt(10, 18)).speed(anywhere(-0.1).scale(between(0.06, 0.14) * power)).fall(-0.004, 0.9).size(0.5 * power, 0.12));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (cursed != null) {
            cursed.draw(brush, time);
        }
        // Ses yeux s'allument de violet
        double charging = pulse(time, 0.2, 0.25, arrive(), 0.2);
        if (charging > 0) {
            Vec3 eyes = mouth().add(0, 0.12 * breath, 0);
            brush.bright().color(VIOLET, 0.8 * charging).sprite(Ink.GLOW, 0, eyes, 0.9 * breath, 0);
            brush.color(0xFFFFFF, charging).sprite(Ink.FLASH, 0, eyes, 0.3 * breath, time * 4);
        }
        double open = pulse(time, arrive(), 0.15, shut() + 0.05, 0.12);
        if (open <= 0) {
            return;
        }
        Vec3 middle = floor().add(0, 0.05, 0);
        double radius = radius() * (0.4 + 0.6 * open);
        // Le cercle maudit et ses signes
        brush.bright().color(VIOLET, 0.85 * open).band(Ink.BEAM, middle, radius, radius * 1.06, 0.1, 12, time * 2);
        brush.color(VIOLET, 0.4 * open).band(Ink.HALO, middle, radius * 0.85, radius * 1.15, 0.3, 12, 0);
        brush.color(PALE, 0.8 * open).band(Ink.RUNE, middle, radius * 0.92, radius * 0.92, 0.35 * power, 12, time * 1.5);
        // Des flammes violettes l'entourent, puis se referment sur elle
        double closing = ease((time - shut() + 0.15) / 0.2);
        for (int i = 0; i < FLAMES; i++) {
            double angle = -time * 2 + i * Math.PI * 2 / FLAMES;
            double far = radius * (1 - 0.8 * closing);
            Vec3 base = middle.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            double size = (0.6 + 0.1 * Math.sin(time * 9 + i)) * power * open;
            brush.color(0xE0C0FF, 0.9).crossed(Ink.GHOST_FLAME, (int) (time * 14) + i, base, base.add(0, size * 1.4, 0), size, angle);
        }
        // Un œil s'ouvre au-dessus d'elle
        Vec3 over = brush.closer(hit ? body(target, 1).add(0, 0.4 * power, 0) : middle.add(0, 1.2, 0), 0.3);
        brush.color(VIOLET, 0.5 * open).sprite(Ink.GLOW, 0, over, 1.2 * power, 0);
        brush.color(0xFFD8FF, open).sprite(Ink.EYE, 0, over, 0.7 * power * open, 0);
    }
}
