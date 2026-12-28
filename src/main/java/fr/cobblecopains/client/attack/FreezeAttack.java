package fr.cobblecopains.client.attack;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Lyophilisation et Glaciation : un souffle glacé prend la cible dans un bloc de glace, qui craque puis vole en éclats. Avec Glaciation, tout le sol gèle autour. */
final class FreezeAttack extends Attack {
    /** Combien de temps l'effet met à s'effacer. */
    private static final float AFTER = 0.45F;

    /** Glaciation : un froid absolu, bien plus large. */
    private final boolean sheer;
    /** Combien de temps la glace tient. */
    private final float held;
    private boolean caught;
    private boolean broken;
    /** Le sol gèle autour de la cible. */
    private Spread ice;

    FreezeAttack(Setup setup, boolean sheer) {
        super(setup);
        this.sheer = sheer;
        this.held = sheer ? 0.95F : 0.65F;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + held + AFTER;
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
            if (lead) {
                // Le sol se couvre de glace
                ice = new Spread(level, random, ground(aim()), (hit ? girth(target) * 0.6 : 0.3) + (sheer ? 2.8 : 1.4) * Math.min(1.4, power), sheer ? new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.BLUE_ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.ICE.defaultBlockState()} : new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, arrive(), end() - 0.4F, sheer ? 0.04 : 0.06);
            }
            add(new Mark(level, Ink.FROST, null, ground(aim()), (hit ? target.getBbWidth() * 0.6 : 0.3) + (sheer ? 2.6 : 0.9) * power, sheer ? 14 : 8, 90));
            if (sheer) {
                // De grands cristaux jaillissent tout autour
                Shake.at(spot(), 1.3);
                double far = girth(target) + 0.5 * power;
                for (int i = 0; i < 18; i++) {
                    double angle = Math.PI * 2 * i / 18 + between(-0.15, 0.15);
                    double out = far * (i % 2 == 0 ? 1.1 : 1.8);
                    Vec3 foot = ground(aim()).add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    Vec3 way = new Vec3(Math.cos(angle) * 0.35, 1, Math.sin(angle) * 0.35).scale((i % 2 == 0 ? 1.3 : 0.8) * between(0.8, 1.2) * power);
                    add(Bit.spike(Ink.CRYSTAL, new Vec3(foot.x, groundBelow(level, foot.add(0, 1, 0)) - 0.02, foot.z), way, random.nextInt(30, 40), random).color(0xB8E8FF, 1).lit());
                }
            }
        }
        if (hit && time > arrive() + held * 0.6F && time < arrive() + held) {
            // La glace craque
            shiver(0.03);
            Shake.at(spot(), 0.25);
        }
        if (!broken && time >= arrive() + held) {
            broken = true;
            if (hit) {
                impact(Look.ICE, spot(), sheer ? 2.3 : 1.5);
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
        if (ice != null) {
            ice.draw(brush, time);
        }
        double grown = pulse(time, 0.2, charge - 0.3, charge + 0.1, 0.1);
        brush.bright().color(Look.ICE.glow, 0.7 * grown).sprite(Ink.GLOW, 0, mouth(), 1.3 * breath * grown, 0);
        if (sheer && lead) {
            // Une vague de froid s'élargit au ras du sol
            for (int i = 0; i < 3; i++) {
                double done = (time - charge - i * 0.12) / 0.8;
                if (done > 0 && done < 1) {
                    double radius = girth(attacker) + done * (body(attacker, 0).distanceTo(body(target, 0)) + 1.5);
                    brush.bright().color(0xC8F0FF, 0.85 * (1 - done)).band(Ink.WIND, body(attacker, 0).add(0, 0.05, 0), radius, radius * 1.05, 0.5 * power, (int) Math.ceil(radius * 3), time);
                }
            }
        }
        if (!hit || time < arrive() || time >= arrive() + held) {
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
        double glint = (time - arrive()) / held;
        brush.color(0xFFFFFF, Math.sin(Math.PI * glint)).sprite(Ink.FLASH, 0, brush.closer(brush.slide(middle, -half * 0.5, tall * 0.5), half * 1.3), 0.6 * power, time * 3);
    }
}
