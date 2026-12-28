package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Souvenir : il donne ses dernières forces, qui partent en flammes d'ombre affaiblir la cible. */
final class MementoAttack extends Attack {
    private static final float SHOW = 1.1F;
    private static final int WISPS = 7;
    private static final int TINT = 0x8050D0;

    private boolean reached;
    /** Ses forces quittent aussi le sol sous lui : l'herbe noircit, les plantes fanent. */
    private Spread withered;
    private final Garden garden = new Garden();

    MementoAttack(Setup setup) {
        super(setup);
    }

    private float arrive() {
        return charge + travel;
    }

    private float close() {
        return arrive() + SHOW;
    }

    @Override
    protected float end() {
        // Le sol fané sous lui reste un peu après
        return close() + 0.5F;
    }

    private Vec3 spot() {
        return hit ? body(target, 0.5) : aim().add(0, 0.3, 0);
    }

    @Override
    protected void tick(float time) {
        if (lead && withered == null && time > charge * 0.6F) {
            Vec3 feet = body(attacker, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            double inner = girth(attacker) * 0.5;
            double wide = inner + 1.3 * Math.min(1.4, breath);
            withered = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, end() - 0.2F, 0.07).thin(random, 0.6);
            garden.sprout(level, random, floor, inner, wide, 7, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.DEAD_BUSH.defaultBlockState()}, 0.8 * Math.min(1.4, breath), time + 0.1F, 0.5F, end() - 0.2F);
        }
        // Il s'affaisse à mesure que ses forces le quittent
        double weak = pulse(time, 0.3, charge, close() - 0.05, 0.3);
        Nudge.swell(attacker, 0.08 * weak, -0.3 * weak);
        if (time > 0.2F && time < arrive()) {
            Vec3 at = body(attacker, between(0.1, 1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker) * 0.7));
            add(smoke(Look.GHOST, at, 16).speed(new Vec3(0, 0.06, 0)).size(0.35 * breath, 0.9 * breath));
        }
        if (!reached && time >= arrive()) {
            reached = true;
            burst(spot(), TINT, (hit ? 1.2 : 0.7) * power);
            if (hit) {
                knock(0.05);
                Shake.at(spot(), 0.5);
            }
        }
        if (reached && hit && time < close() - 0.2F) {
            // Son attaque tombe, la normale et la spéciale
            shiver(0.025);
            for (int i = 0; i < 2; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 at = body(target, between(0.5, 1.1)).add(Math.cos(angle) * girth(target) * 0.9, 0, Math.sin(angle) * girth(target) * 0.9);
                add(Bit.sprite(Ink.SPARK, at, 14, random).speed(new Vec3(0, -0.07, 0)).color(i == 0 ? 0xFF6058 : 0xC080FF, 1).size(0.3 * power, 0.1));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (withered != null) {
            withered.draw(brush, time);
        }
        double leaving = pulse(time, 0.2, 0.3, arrive(), 0.3);
        if (leaving > 0) {
            aura(brush, TINT, leaving, time);
        }
        Vec3 from = shown(attacker, 0.6, brush);
        Vec3 middle = hit ? shown(target, 0.5, brush) : spot();
        double far = hit ? girth(target) : 0.6;
        for (int i = 0; i < WISPS && lead; i++) {
            double done = (time - charge + 0.35 - i * 0.05) / (travel + 0.1);
            double gone = ease((time - close() + 0.4 - i * 0.03) / 0.3);
            if (done <= 0 || gone >= 1) {
                continue;
            }
            // Elles tournent autour de la cible et la tirent vers le bas
            double angle = time * 5 + i * Math.PI * 2 / WISPS;
            Vec3 ring = middle.add(Math.cos(angle) * far, target.getBbHeight() * (0.35 - 0.7 * ease((time - arrive()) / SHOW)), Math.sin(angle) * far);
            Vec3 at = done < 1 ? from.lerp(ring, ease(done)).add(side.scale(0.4 * power * Math.sin(done * Math.PI * 2 + i))).add(0, 0.5 * power * Math.sin(done * Math.PI), 0) : ring;
            double size = 0.6 * power * (1 - gone) * Math.min(1, done * 3);
            brush.bright().color(TINT, 0.5).sprite(Ink.GLOW, 0, at, size * 1.8, 0);
            brush.color(0xD8C8FF, 1).crossed(Ink.GHOST_FLAME, (int) (time * 14) + i, at.subtract(0, size * 0.4, 0), at.add(0, size * 0.8, 0), size, angle);
        }
        double held = hit ? pulse(time, arrive(), 0.2, close(), 0.3) : 0;
        if (held > 0) {
            brush.bright().color(0x5030A0, 0.8 * held).band(Ink.DARK_STREAM, body(target, 0), far * 1.3, far * 0.9, target.getBbHeight() * 0.7, 5, -time * 2);
        }
    }
}
