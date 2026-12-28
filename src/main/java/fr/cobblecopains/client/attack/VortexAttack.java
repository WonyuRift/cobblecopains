package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Danse Flammes, Feu d'Enfer, Siphon, Phytomixeur, Ouragan, Vent Violent et Tourbi-Sable : le feu, l'eau, les feuilles ou le sable entourent la cible en tournant, ou le feu jaillit du sol sous elle. */
final class VortexAttack extends Attack {
    private static final float DURATION = 1.15F;

    enum Style {
        FIRE_SPIN,
        /** Feu d'Enfer : une colonne qui explose, au lieu d'anneaux. */
        INFERNO,
        /** Siphon : un tourbillon d'eau en entonnoir. */
        WHIRLPOOL,
        /** Phytomixeur : une tornade de vent et de feuilles. */
        LEAF_TORNADO,
        /** Ouragan : une tornade verte, des flammes de dragon y tournent. */
        TWISTER,
        /** Vent Violent : une énorme tornade grise qui enferme la cible. */
        HURRICANE,
        /** Tourbi-Sable : un entonnoir de sable qui l'aspire vers le bas. */
        SAND_TOMB,
        /** Tornade : une petite tornade claire, pleine de plumes. */
        GUST,
        /** Fureur Ardente : une colonne de flammes sombres jaillit sous la cible. */
        FIERY_WRATH,
        /** Cyclone : une bourrasque claire tourne autour de la cible, la soulève et la repousse. */
        WHIRLWIND,
        /** Harcèlement : un essaim d'insectes tourne autour de la cible et la harcèle. */
        INFESTATION
    }

    private final Style style;
    private final boolean pillar;
    private final boolean water;
    private final boolean leaf;
    /** Ouragan, Vent Violent et Tourbi-Sable : du vent seul, ou chargé de sable. */
    private final boolean wind;
    private final boolean sand;
    private final Look look;
    private Vec3 feet;
    private boolean lit;
    private boolean erupted;
    /** Le sol sous le tourbillon : du sable, des flammes, du magma… */
    private Spread cover;
    private Spread flames;
    /** Siphon : la vague qui court dans le sol autour du tourbillon. */
    private Crater wave;

    /** Le sol réagit quand le tourbillon se referme sur la cible. */
    private void mark() {
        double far = radius() + 0.9 * Math.min(1.4, power);
        float gone = end() - 0.35F;
        switch (style) {
            case SAND_TOMB -> cover = new Spread(level, random, feet, far + 0.8 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), net.minecraft.world.level.block.Blocks.SANDSTONE.defaultBlockState()}, start(), gone, 0.06);
            case FIRE_SPIN -> flames = new Spread(level, random, feet, far, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState()}, start(), gone, 0.04).thin(random, 0.35).above();
            case INFERNO -> {
                cover = new Spread(level, random, feet, far, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState()}, start(), gone, 0.05);
                flames = new Spread(level, random, feet, far + 0.6, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState()}, start() + 0.1F, gone, 0.05).thin(random, 0.3).above();
            }
            case WHIRLPOOL -> {
                wave = Crater.wave(level, random, feet, forward, radius() * 0.5, far + 1.2, 0.35 * Math.min(1.3, power), start(), 0.07);
                add(new Mark(level, Ink.PUDDLE, null, feet, far, 4, (int) (20 * (end() - start())) + 20));
            }
            default -> { }
        }
    }

    VortexAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.pillar = style == Style.INFERNO || style == Style.FIERY_WRATH;
        this.water = style == Style.WHIRLPOOL;
        this.leaf = style == Style.LEAF_TORNADO;
        this.sand = style == Style.SAND_TOMB;
        this.wind = style == Style.TWISTER || style == Style.HURRICANE || breeze() || sand || style == Style.INFESTATION;
        this.look = water ? Look.WATER : leaf ? Look.GRASS : sand ? Look.SAND : style == Style.INFESTATION ? Look.BUG : wind ? Look.WIND : style == Style.FIERY_WRATH ? Look.GHOST : Look.FIRE;
    }

    /** Tornade et Cyclone : un vent clair, léger. */
    private boolean breeze() {
        return style == Style.GUST || style == Style.WHIRLWIND;
    }

    /** Quand le feu se referme sur la cible. */
    private float start() {
        return charge + travel;
    }

    /** Quand le tourbillon se dissipe ; le sol, lui, reste encore un peu. */
    private float over() {
        return start() + DURATION;
    }

    @Override
    protected float end() {
        return over() + (style == Style.SAND_TOMB || style == Style.INFERNO ? 0.9F : style == Style.FIRE_SPIN || style == Style.WHIRLPOOL ? 0.4F : 0);
    }

    private double radius() {
        return (girth(target) * 0.9 + 0.25 * power) * (style == Style.HURRICANE ? 1.15 : 1);
    }

    private double height() {
        return sand ? target.getBbHeight() * 0.7 + 0.35 * power : pillar ? target.getBbHeight() + 2.4 * power : leaf || wind ? target.getBbHeight() * 1.2 + (style == Style.HURRICANE ? 0.8 : 0.7) * power : target.getBbHeight() * (water ? 1.1 : 0.9) + 0.5 * power;
    }

    /** La couleur du vent : verte pour Ouragan, grise pour Vent Violent. */
    private int windTint() {
        return sand ? 0xD0AC68 : style == Style.INFESTATION ? 0x84B030 : style == Style.TWISTER ? 0x70E8C8 : breeze() ? 0x86B4D8 : 0x56668A;
    }

    private int windCore() {
        return sand ? 0xE8CC90 : style == Style.INFESTATION ? 0xD8F0A0 : style == Style.TWISTER ? 0xE8FFF8 : breeze() ? 0xC8E0F0 : 0x8494B0;
    }

    @Override
    protected void tick(float time) {
        if (feet == null) {
            feet = ground(aim());
        }
        if (lead && cover == null && flames == null && wave == null && time >= start()) {
            mark();
        }
        if (time > 0.25F && time < charge) {
            gather(look, mouth(), 1.1 * breath);
        }
        if (style == Style.WHIRLWIND && hit && time > start() && time < over()) {
            // La bourrasque la soulève, la fait tourner et la repousse
            double blown = pulse(time, start(), 0.3, over() - 0.3, 0.25);
            Nudge.move(target, forward.scale(0.8 * power * blown).add(0, 0.45 * power * blown, 0));
            Nudge.turn(target, 200 * blown * Math.sin((time - start()) * 6));
        }
        if (pillar && !lit && time > charge - 0.35F) {
            // Le sol rougit avant l'éruption
            lit = true;
            add(new Mark(level, Ink.SCORCH, look.embers, feet, radius() * 1.7, 10, 110));
        }
        if (time >= charge && time < start()) {
            // Une traînée court au ras du sol jusqu'à la cible
            double done = (time - charge) / travel;
            Vec3 spot = body(attacker, 0).lerp(feet, done);
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
            for (int i = 0; i < 2; i++) {
                Vec3 at = spot.add(side.scale(between(-0.25, 0.25)));
                if (water) {
                    add(puff(Look.WATER, at.add(0, 0.1, 0), random.nextInt(10, 16)).speed(new Vec3(0, 0.06, 0)).size(0.5 * power, 0.2 * power));
                    add(Bit.sprite(Ink.BUBBLE, at.add(0, 0.2, 0), 14, random).speed(new Vec3(0, 0.04, 0)).size(0.2 * power, 0.08));
                } else if (wind) {
                    add(smoke(Look.WIND, at.add(0, 0.1, 0), 10).color(windCore(), breeze() ? 0.3 : 0.6).size(0.3 * power, 0.7 * power));
                    if (style == Style.TWISTER && random.nextInt(2) == 0) {
                        add(Bit.fire(Ink.DRAGON_FLAME, at, random.nextInt(10, 16), random).size(0.5 * power, 0.15 * power));
                    }
                } else if (leaf) {
                    add(Bit.flat(Ink.LEAF, at.add(0, 0.15, 0), random.nextInt(12, 18), random).speed(new Vec3(0, 0.05, 0)).whirl(at, 0.4).lit().size(0.3 * power, 0.2 * power));
                    add(smoke(Look.WIND, at.add(0, 0.1, 0), 10).size(0.3 * power, 0.6 * power));
                } else {
                    add(Bit.fire(look.cloud, at, random.nextInt(12, 20), random).size(between(0.6, 1) * power, 0.2 * power));
                }
            }
        }
        if (time < start() || time >= over()) {
            return;
        }
        if (!erupted) {
            erupted = true;
            if (style == Style.HURRICANE && feet != null) {
                Shake.at(feet, 1.2);
            }
            if (pillar) {
                impact(look, feet.add(0, 0.3, 0), 2);
                dust(feet, radius() * 1.3, 14);
            } else {
                knock(0.12);
                if (!leaf && !wind) {
                    add(water ? new Mark(level, Ink.PUDDLE, null, feet, radius() * 1.5, 10, 80) : new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, feet, radius() * 1.4, 10, 80));
                }
            }
            if (water || leaf || wind) {
                scatter(look, feet.add(0, 0.3, 0), 12, 0.2 * power, 0.2 * power);
            } else {
                fires(look.cloud, feet, radius() * 1.15, pillar ? 14 : 9);
            }
        }
        shiver(pillar ? 0.06 : 0.035);
        if (sand) {
            // Le sable l'aspire vers le bas
            if (hit) {
                Nudge.move(target, new Vec3(0, -0.3 * target.getBbHeight() * pulse(time, start(), 0.3, over() - 0.05, 0.25), 0));
            }
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                double far = radius() * between(0.8, 1.6);
                add(Bit.cube(Ink.DUST_CUBE, feet.add(Math.cos(angle) * far, between(0.05, 0.5) * height(), Math.sin(angle) * far), random.nextInt(12, 20), random).whirl(feet, 0.45).color(0xE8CC88, 1).lit().size(0.12 * power, 0.05));
            }
        }
        Shake.at(feet, pillar ? 0.8 : 0.3);
        // Tornade : peu de nuages et bleutés, sinon ils font un mur blanc
        boolean gust = breeze();
        for (int i = 0; i < (pillar ? 6 : gust ? 1 : 4); i++) {
            double angle = between(0, Math.PI * 2);
            double far = radius() * (pillar ? between(0.3, 1) : between(0.9, 1.15));
            Vec3 spot = feet.add(Math.cos(angle) * far, between(0, pillar ? 0.4 : 1) * height(), Math.sin(angle) * far);
            Bit cloud = puff(look, spot, random.nextInt(9, 16)).speed(new Vec3(0, pillar ? 0.22 : 0.05, 0)).whirl(feet, water ? 0.5 : 0.35).size((gust ? 0.55 : 0.8) * power, 0.2 * power);
            add(gust ? cloud.color(windTint(), 0.4) : cloud);
        }
        for (int i = 0; style == Style.TWISTER && i < 2; i++) {
            double angle = between(0, Math.PI * 2);
            Vec3 spot = feet.add(Math.cos(angle) * radius(), between(0, 0.8) * height(), Math.sin(angle) * radius());
            add(Bit.fire(Ink.DRAGON_FLAME, spot, random.nextInt(10, 16), random).speed(new Vec3(0, 0.06, 0)).whirl(feet, 0.5).size(0.5 * power, 0.15 * power));
        }
        if (style == Style.GUST) {
            double angle = between(0, Math.PI * 2);
            add(Bit.flat(Ink.FEATHER, feet.add(Math.cos(angle) * radius(), between(0, 1) * height(), Math.sin(angle) * radius()), random.nextInt(14, 22), random).speed(new Vec3(0, 0.05, 0)).whirl(feet, 0.5).lit().size(0.3 * power, 0.2 * power));
        }
        for (int i = 0; leaf && i < 3; i++) {
            double angle = between(0, Math.PI * 2);
            double far = radius() * between(0.7, 1.2);
            Vec3 spot = feet.add(Math.cos(angle) * far, between(0, 1) * height(), Math.sin(angle) * far);
            add(Bit.flat(Ink.LEAF, spot, random.nextInt(14, 22), random).speed(new Vec3(0, 0.06, 0)).whirl(feet, 0.5).lit().size(0.32 * power, 0.24 * power));
        }
        Vec3 top = feet.add(0, height(), 0);
        if (leaf || wind) {
            // Du vent clair, pas de fumée
            if (!breeze() || random.nextInt(3) == 0) {
                add(smoke(Look.WIND, top.add(anywhere(-0.2).scale(radius() * 0.5)), 16).speed(new Vec3(0, 0.05, 0)).whirl(feet, 0.1).color(wind ? windCore() : 0xF0FFE8, breeze() ? 0.35 : 0.6).size(0.4 * power, 0.9 * power));
            }
            return;
        }
        add(smoke(look, top.add(anywhere(-0.2).scale(radius() * 0.6)), 24).speed(new Vec3(0, 0.06, 0)).whirl(feet, 0.1).size(0.6 * power, 1.4 * power));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (cover != null) {
            cover.draw(brush, time);
        }
        if (flames != null) {
            flames.draw(brush, time);
        }
        if (wave != null) {
            wave.draw(brush, time);
        }
        if (style == Style.HURRICANE && feet != null) {
            // Grand spectacle : le ciel devient un ciel d'orage, et la tempête qui se referme souffle deux ondes
            float since = time - start();
            double boom = pulse(since, -0.02, 0.03, 0.3, 0.2);
            dim(brush, 0x081420, 0.5 * pulse(time, 0.1, 0.5, over(), 0.5) * (1 - 0.4 * boom));
            flash(brush, 0xE8F6FF, 0.25 * boom);
            shockwave(brush, feet, since / 0.5, 4.4 * power, 0xF0FAFF);
            shockwave(brush, feet, (since - 0.15) / 0.6, 5.4 * power, 0x9CD8FF);
        }
        double grown = ease((time - 0.25) / (charge - 0.25)) * (1 - ease((time - charge) / 0.15));
        if (grown > 0) {
            Vec3 mouth = mouth();
            double size = grown * breath;
            brush.bright().color(look.glow, grown * 0.8).sprite(Ink.GLOW, 0, mouth, 1.6 * size, 0);
            if (leaf) {
                // Des feuilles tournent devant sa bouche
                for (int i = 0; i < 4; i++) {
                    double angle = time * 10 + i * Math.PI / 2;
                    Vec3 spot = mouth.add(side.scale(Math.cos(angle) * 0.4 * size)).add(0, Math.sin(angle) * 0.4 * size, 0);
                    brush.litAt(spot).color(0xFFFFFF, 1).tumbling(Ink.LEAF, spot, 0.3 * size, new Quaternionf().rotationXYZ(1.3F, 0, (float) angle * 2));
                }
                brush.bright().color(0xE8FFD0, 0.8 * grown).band(Ink.WIND, mouth.subtract(0, 0.2 * size, 0), 0.25 * size, 0.45 * size, 0.4 * size, 2, time * 8);
            } else if (wind) {
                brush.bright().color(windCore(), 0.8 * grown).band(Ink.WIND, mouth.subtract(0, 0.2 * size, 0), 0.25 * size, 0.45 * size, 0.4 * size, 2, time * 8);
                brush.color(windTint(), 0.5 * grown).band(Ink.HALO, mouth.subtract(0, 0.2 * size, 0), 0.3 * size, 0.5 * size, 0.4 * size, 2, time * 6);
            } else if (water) {
                brush.color(0xFFFFFF, 1).cube(Ink.WATER_CUBE, mouth, 0.3 * size, new Quaternionf().rotationXYZ(time * 7, time * 9, 0));
                brush.color(0xFFFFFF, 0.9).bubble(Ink.STREAM, mouth, 0.4 * size, 0.4 * size, 1, 2, time * 4);
            } else {
                brush.color(0xFFFFFF, 1).cube(look.shard, mouth, 0.34 * size, new Quaternionf().rotationXYZ(time * 7, time * 9, 0));
                brush.crossed(look.cloud, (int) (time * 14), mouth.subtract(0, 0.2 * size, 0), mouth.add(0, 0.65 * size, 0), 0.7 * size, time * 3);
            }
        }
        double shown = feet == null ? 0 : pulse(time, start(), 0.22, over(), 0.3);
        if (shown <= 0) {
            return;
        }
        brush.bright().color(look.glow, (water || leaf ? 0.3 : wind ? 0.2 : 0.45) * shown).sprite(Ink.GLOW, 0, feet.add(0, height() * 0.4, 0), radius() * (pillar ? 3.8 : 3.2), 0);
        if (pillar) {
            column(brush, time, shown);
        } else {
            rings(brush, time, shown);
        }
    }

    /** Des anneaux qui montent et descendent autour de la cible. L'eau tourne plus vite et s'évase vers le haut. */
    private void rings(Brush brush, float time, double shown) {
        int steps = 20;
        boolean funnel = water || leaf || wind;
        boolean airy = leaf || wind;
        int count = style == Style.HURRICANE ? 5 : funnel ? 4 : 3;
        // Le sable est opaque : de la lumière le rendrait blanc
        Ink core = water ? Ink.STREAM_CORE : sand ? Ink.BEAM_CORE : airy ? Ink.WIND : Ink.FIRE_CORE;
        Ink jacket = water ? Ink.STREAM : sand ? Ink.WIND : airy ? Ink.HALO : Ink.FIRE_STREAM;
        if (style == Style.HURRICANE || breeze() || sand) {
            // Un vent gris ou du sable, opaque : la lumière ne s'additionne pas en blanc
            brush.litAt(feet.add(0, height() * 0.5, 0));
        }
        for (int ring = 0; ring < count; ring++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thick = new double[steps + 1];
            double level = height() * (funnel ? 0.08 + 0.3 * ring : 0.15 + 0.35 * ring);
            double open = funnel ? 0.8 + 0.22 * ring : 1;
            for (int i = 0; i <= steps; i++) {
                double angle = Math.PI * 2 * i / steps + time * (funnel ? 10 + 2 * ring : 7 + ring);
                double far = radius() * open * (1 + 0.12 * Math.sin(angle * 2 + ring));
                path[i] = feet.add(Math.cos(angle) * far, level + 0.22 * power * Math.sin(angle + ring * 2), Math.sin(angle) * far);
                // La tête de l'anneau est épaisse, sa queue se referme dessus
                thick[i] = 0.2 * power * shown * (0.35 + 0.65 * Math.sin(Math.PI * i / steps)) * (style == Style.HURRICANE ? 0.6 : 1);
            }
            brush.color(leaf ? 0xF0FFE0 : wind ? windCore() : 0xFFFFFF, style == Style.HURRICANE ? 0.45 : airy ? 0.9 : 1).tube(core, path, thick, 6, 1.6, -time * 4);
            if (style == Style.HURRICANE && feet != null) {
                // Du vent gris, pas un mur blanc
                brush.color(0x5A6A88, 0.35).tube(Ink.HALO, path, thick, 6, 2.2, -time * 7);
            }
            for (int i = 0; i <= steps; i++) {
                thick[i] *= 1.6;
            }
            brush.color(leaf ? 0x9CE070 : wind ? windTint() : 0xFFFFFF, airy ? 0.6 : 0.8).tube(jacket, path, thick, 6, 1.8, -time * 5);
            for (int i = 3; style == Style.TWISTER && i < steps; i += 6) {
                // Des flammes de dragon emportées par le vent
                brush.color(0xFFFFFF, 1).crossed(Ink.DRAGON_FLAME, (int) (time * 14) + i, path[i], path[i].add(0, 0.4 * power, 0), 0.35 * power, time * 3 + i);
            }
            for (int i = 2; leaf && i < steps; i += 4) {
                // Les feuilles emportées par le vent
                brush.litAt(path[i]).color(0xFFFFFF, 1).tumbling(Ink.LEAF, path[i], 0.3 * power, new Quaternionf().rotationXYZ(time * 6 + i, time * 4 + ring, 0));
                brush.bright();
            }
        }
        brush.bright();
        if (leaf || wind) {
            brush.color(wind ? windCore() : 0xE8FFD0, 0.6 * shown).band(Ink.WIND, feet.add(0, 0.02, 0), radius() * 0.7, radius() * 1.1, 0.4 * power, 4, time * 6);
        }
        if (water) {
            // L'écume au pied du tourbillon
            brush.color(0xFFFFFF, 0.7 * shown).band(Ink.SPRAY, feet.add(0, 0.02, 0), radius() * 0.7, radius() * 1.05, 0.35 * power, 5, time * 6);
        }
    }

    /** Une colonne qui s'évase vers le haut. */
    private void column(Brush brush, float time, double shown) {
        int steps = 12;
        Vec3[] path = new Vec3[steps + 1];
        double[] inside = new double[steps + 1];
        double[] outside = new double[steps + 1];
        double tall = height() * ease((time - start()) / 0.25);
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = feet.add(0.12 * Mth.sin((float) (time * 9 + part * 5)) * part * power, part * tall, 0.12 * Mth.cos((float) (time * 8 + part * 5)) * part * power);
            double radius = radius() * shown * (0.85 + 0.35 * part) * (1 + 0.1 * Math.sin(part * 12 - time * 30));
            outside[i] = radius;
            inside[i] = radius * 0.72;
        }
        boolean wrath = style == Style.FIERY_WRATH;
        brush.color(0xFFFFFF, 0.9).tube(wrath ? Ink.DRAGON_STREAM : Ink.FIRE_STREAM, path, inside, 12, 2.4, -time * 5, 2, -time);
        brush.color(wrath ? 0xD088FF : 0xFFFFFF, 0.75).tube(wrath ? Ink.DARK_STREAM : Ink.FIRE_STREAM, path, outside, 12, 2.8, -time * 4, 3, time * 1.4);
        brush.color(look.glow, 0.35 * shown).tube(Ink.HALO, path, outside, 12, 4, -time * 6, 2, time);
    }
}
