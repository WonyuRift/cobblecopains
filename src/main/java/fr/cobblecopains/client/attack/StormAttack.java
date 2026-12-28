package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Tempête de Sable et Chute de Neige : le vent se lève autour de lui, puis balaie tout le terrain. */
final class StormAttack extends Attack {
    private static final float BLOW = 2.2F;
    private static final double REACH = 6.5;

    enum Style {
        /** Tempête de Sable : un mur de sable tourne autour du combat. */
        SANDSTORM,
        /** Chute de Neige : des nuages, de gros flocons, et le givre prend au sol. */
        SNOWSCAPE
    }

    private final Style style;
    private final Look look;
    private boolean frozen;
    /** Le sable ou la neige recouvre peu à peu le terrain. */
    private Spread cover;

    StormAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.look = style == Style.SANDSTORM ? Look.SAND : Look.ICE;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + BLOW;
    }

    /** Le milieu du terrain. */
    private Vec3 middle() {
        return body(attacker, 0).lerp(body(target, 0), 0.5);
    }

    /** Un point au hasard sur le terrain. */
    private Vec3 field(double height) {
        double angle = between(0, Math.PI * 2);
        double far = REACH * Math.sqrt(between(0, 1));
        return middle().add(Math.cos(angle) * far, height, Math.sin(angle) * far);
    }

    @Override
    protected void tick(float time) {
        if (lead && cover == null && time >= arrive()) {
            Vec3 middle = middle();
            Vec3 floor = new Vec3(middle.x, groundBelow(level, middle.add(0, 1, 0)), middle.z);
            cover = new Spread(level, random, floor, REACH * 0.8, style == Style.SANDSTORM ? new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), net.minecraft.world.level.block.Blocks.SANDSTONE.defaultBlockState()} : new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState(), net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState(), net.minecraft.world.level.block.Blocks.POWDER_SNOW.defaultBlockState()}, arrive(), end() - 0.45F, BLOW * 0.3 / (REACH * 0.8)).thin(random, 0.7);
        }
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        if (time > 0.2F && time < arrive()) {
            // Le vent se lève autour de lui
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                add(puff(look, feet.add(Math.cos(angle) * far, between(0, 0.8) * attacker.getBbHeight(), Math.sin(angle) * far), 14).speed(new Vec3(0, 0.08, 0)).whirl(feet, 0.35).size(0.35 * breath, 0.6 * breath));
            }
        }
        if (time < arrive() || time > end() - 0.4F) {
            return;
        }
        if (style == Style.SANDSTORM) {
            Shake.at(middle(), 0.3);
            for (int i = 0; i < 24; i++) {
                // Le sable file à toute vitesse en travers du terrain
                Vec3 at = field(between(0.2, 3)).subtract(side.scale(2));
                if (i < 6) {
                    add(Bit.sprite(Ink.PUFF, at, random.nextInt(14, 22), random).speed(side.scale(0.45).add(0, 0.01, 0)).color(i % 2 == 0 ? 0xE4CC94 : 0xC8A468, 0.6).lit().size(0.8, 2));
                } else if (i < 8) {
                    // Des cailloux roulent et rebondissent
                    Vec3 low = new Vec3(at.x, groundBelow(level, at.add(0, 2, 0)) + 0.3, at.z);
                    add(Bit.cube(Ink.DUST_CUBE, low, 22, random).speed(side.scale(between(0.35, 0.5)).add(0, between(0.1, 0.2), 0)).fall(0.035, 0.99).floor(low.y - 0.24).color(0xA88458, 1).lit().size(0.13, 0.1));
                } else {
                    add(Bit.cube(Ink.DUST_CUBE, at, random.nextInt(10, 18), random).speed(side.scale(between(0.6, 0.95)).add(0, between(-0.03, 0.03), 0)).color(i % 3 == 0 ? 0xD4B070 : 0xE8CC88, 1).lit().size(0.08, 0.05));
                }
            }
            return;
        }
        if (!frozen) {
            frozen = true;
            for (int i = 0; i < 5; i++) {
                Vec3 at = field(1);
                add(new Mark(level, Ink.FROST, null, new Vec3(at.x, groundBelow(level, at), at.z), between(1.2, 2), 20, 80));
            }
        }
        if (time < arrive() + 0.6F) {
            for (int i = 0; i < 2; i++) {
                add(Bit.sprite(Ink.PUFF, field(5.6 + between(0, 0.8)), 50, random).speed(side.scale(between(0, 0.02))).color(i == 0 ? 0xC8D4E0 : 0xE4ECF4, 0.95).lit().size(2.2, 4));
            }
        }
        Shake.at(middle(), 0.15);
        for (int i = 0; i < 20; i++) {
            // Un blizzard : la neige file en biais, poussée par le vent
            Vec3 at = field(between(2.5, 5.4)).subtract(side.scale(2));
            add(Bit.cube(Ink.ICE_CUBE, at, random.nextInt(22, 32), random).speed(new Vec3(between(-0.02, 0.02), -between(0.12, 0.2), between(-0.02, 0.02)).add(side.scale(0.16))).color(0xFFFFFF, 1).lit().size(between(0.06, 0.09), 0.05));
        }
        for (int i = 0; i < 3; i++) {
            // De la poudreuse soulevée au ras du sol
            add(Bit.sprite(Ink.PUFF, field(between(0.2, 1.2)).subtract(side.scale(2)), random.nextInt(18, 26), random).speed(side.scale(0.3)).color(0xF0F6FF, 0.4).lit().size(0.8, 2.2));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (cover != null) {
            cover.draw(brush, time);
        }
        double shown = pulse(time, 0.2, 0.4, arrive() + 0.4, 0.4);
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        boolean sand = style == Style.SANDSTORM;
        brush.bright().color(look.glow, 0.4 * shown).sprite(Ink.GLOW, 0, body(attacker, 0.5), far * 3.2, 0);
        for (int i = 0; i < 2; i++) {
            brush.color(sand ? 0xF0D8A0 : 0xD8F0FF, 0.7 * shown).band(Ink.WIND, feet.add(0, attacker.getBbHeight() * (0.15 + 0.45 * i), 0), far, far * 1.15, 0.45 * breath, 5, time * (i == 0 ? 1.2 : -1.2));
        }
        double blow = pulse(time, arrive(), 0.4, end(), 0.5);
        if (!lead || blow <= 0) {
            return;
        }
        // Un mur de vent très large tourne autour du combat
        Vec3 middle = middle();
        for (int i = 0; i < 3; i++) {
            double radius = REACH * (0.72 + 0.16 * i);
            brush.litAt(middle.add(0, 1, 0)).color(sand ? 0xDCC088 : 0xE8F4FF, (sand ? 0.5 : 0.35) * blow).band(Ink.WIND, middle.add(0, 0.1 + 0.8 * i, 0), radius, radius * 1.05, 1.1, 10, time * (0.8 + 0.15 * i));
        }
        brush.bright();
    }
}
