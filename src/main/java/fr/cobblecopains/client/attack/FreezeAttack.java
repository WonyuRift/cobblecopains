package fr.cobblecopains.client.attack;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Lyophilisation : un souffle glacé et sec prend la cible dans un bloc de glace, qui craque puis vole en éclats. */
final class FreezeAttack extends Attack {
    /** Combien de temps la glace tient, puis combien de temps l'effet s'efface. */
    private static final float HELD = 0.65F;
    private static final float AFTER = 0.45F;

    private boolean caught;
    private boolean broken;

    FreezeAttack(Setup setup) {
        super(setup);
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + HELD + AFTER;
    }

    private Vec3 spot() {
        return hit ? body(target, 0.5) : aim().add(0, 0.3, 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            gather(Look.ICE, mouth(), breath);
        }
        if (lead && time >= charge && time < arrive() + 0.1F) {
            // Le souffle : de la vapeur froide et des cristaux
            Vec3 way = spot().subtract(mouth()).scale(1 / (travel * 20));
            for (int i = 0; i < 3; i++) {
                add(smoke(Look.ICE, mouth(), 8).speed(way.scale(between(0.8, 1.1)).add(anywhere(-1).scale(0.05))).color(0xE0F6FF, 0.7).size(0.25 * power, 0.9 * power));
                add(Bit.sprite(Ink.SPARK, mouth(), 8, random).speed(way.add(anywhere(-1).scale(0.06))).color(0xC0F0FF, 1).size(0.25 * power, 0.1));
            }
        }
        if (!caught && time >= arrive()) {
            caught = true;
            burst(spot(), 0xC8F0FF, (hit ? 1.3 : 0.7) * power);
            add(new Mark(level, Ink.FROST, null, ground(aim()), (hit ? target.getBbWidth() * 0.6 : 0.3) + 0.9 * power, 8, 80));
        }
        if (hit && time > arrive() + HELD * 0.6F && time < arrive() + HELD) {
            // La glace craque
            shiver(0.03);
            Shake.at(spot(), 0.25);
        }
        if (!broken && time >= arrive() + HELD) {
            broken = true;
            if (hit) {
                impact(Look.ICE, spot(), 1.5);
                double floor = ground(spot()).y + 0.06;
                for (int i = 0; i < 16; i++) {
                    Vec3 from = body(target, between(0.1, 1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(target) * 0.7));
                    add(Bit.cube(Ink.ICE_CUBE, from, random.nextInt(20, 34), random).speed(anywhere(0.2).scale(between(0.1, 0.22) * power)).fall(0.035, 0.97).floor(floor).lit().size(between(0.14, 0.3) * power, 0.06));
                }
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double grown = pulse(time, 0.2, charge - 0.3, charge + 0.1, 0.1);
        brush.bright().color(Look.ICE.glow, 0.7 * grown).sprite(Ink.GLOW, 0, mouth(), 1.3 * breath * grown, 0);
        if (!hit || time < arrive() || time >= arrive() + HELD) {
            return;
        }
        // Le bloc de glace monte autour d'elle, du sol vers le haut
        double up = ease((time - arrive()) / 0.18);
        Vec3 feet = shown(target, 0, brush);
        double half = girth(target) * 0.62 + 0.12 * power;
        double tall = Math.max(0.02, (target.getBbHeight() * 1.1 + 0.15 * power) * up / 2);
        Vec3 middle = feet.add(0, tall, 0);
        brush.state(Blocks.ICE.defaultBlockState(), middle, side.scale(half), new Vec3(0, tall, 0), forward.scale(half));
        // Des blocs plus petits, un peu de travers, au pied
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + 0.6;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double size = Math.max(0.02, half * (0.42 + 0.1 * (i % 2)) * up);
            brush.state(Blocks.PACKED_ICE.defaultBlockState(), feet.add(out.scale(half * 1.15)).add(0, size * 0.6, 0), out.scale(size), new Vec3(0, size, 0), new Vec3(-out.z, 0, out.x).scale(size));
        }
        brush.bright().color(0xA0E0FF, 0.35).sprite(Ink.GLOW, 0, brush.closer(middle, half), half * 5, 0);
        double glint = (time - arrive()) / HELD;
        brush.color(0xFFFFFF, Math.sin(Math.PI * glint)).sprite(Ink.FLASH, 0, brush.closer(brush.slide(middle, -half * 0.5, tall * 0.5), half * 1.3), 0.6 * power, time * 3);
    }
}
