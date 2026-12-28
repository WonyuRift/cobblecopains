package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les poudres et Doux Parfum : un nuage sort de la fleur, flotte jusqu'à la cible et retombe sur elle. */
final class PowderAttack extends Attack {
    private static final float RAIN = 1.1F;

    enum Style {
        SLEEP(0x8FDDB0, 0xD8FFE4),
        POISON(0xB070DC, 0xF0C8FF),
        SCENT(0xFFA8D4, 0xFFE8F4),
        /** Danse Plumes : il tourne sur lui-même et des plumes tombent sur la cible. */
        FEATHER(0xF4F8FF, 0xFFFFFF),
        /** Para-Spore : une poudre jaune, et la cible crépite d'électricité. */
        STUN(0xE8D040, 0xFFF4A0),
        /** Spore Coton : des flocons de coton blanc flottent et collent à la cible. */
        COTTON(0xF4F4F0, 0xFFFFFF),
        /** Spore : un nuage de spores beiges qui endort. */
        SPORE(0xD8C8A0, 0xFFF4D8),
        /** Poudre Fureur : une poudre rouge qui attire les coups sur lui. */
        RAGE(0xE84830, 0xFFA080),
        /** Poudre Magique : une poudre violette qui change le type. */
        MAGIC_POWDER(0xC080F0, 0xF0D0FF),
        /** Nuée de Poudre : un nuage de poudre claire, prêt à s'enflammer. */
        POWDER(0xE8D0A0, 0xFFF4DC),
        /** Nappage : de la crème et des pépites roses et blanches. */
        DECORATE(0xFFB8DC, 0xFFFFFF);

        private final int cloud;
        private final int grain;

        Style(int cloud, int grain) {
            this.cloud = cloud;
            this.grain = grain;
        }
    }

    private final Style style;
    private final Vec3 feet;
    /** La poudre retombe sur le sol : champignons, fleurs, une fine couche colorée. */
    private final Garden garden = new Garden();
    private Spread spread;
    private boolean settled;

    PowderAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.feet = ground(aim());
    }

    @Override
    protected float end() {
        return charge + travel + RAIN + (hit ? 0.6F : 0);
    }

    /** D'où part la poudre : la fleur, ou les ailes pour les plumes. */
    private Vec3 source() {
        return style == Style.FEATHER ? body(attacker, 0.75) : top();
    }

    private Bit grain(Vec3 at, int life) {
        if (style == Style.FEATHER) {
            return Bit.flat(Ink.FEATHER, at, life + 10, random).color(0xFFFFFF, 1).lit().size(0.45 * power, 0.35 * power);
        }
        if (random.nextInt(3) == 0) {
            return Bit.sprite(Ink.SPARK, at, life, random).color(style.grain, 1).size(0.24 * power, 0.1 * power);
        }
        return style == Style.SCENT ? shard(Look.PETAL, at, life).size(0.3 * power, 0.2 * power)
                : shard(Look.NORMAL, at, life).color(random.nextBoolean() ? style.grain : style.cloud, 1).size(0.11 * power, 0.08 * power);
    }

    @Override
    protected void tick(float time) {
        Vec3 top = source();
        double tall = target.getBbHeight();
        boolean feathers = style == Style.FEATHER;
        if (feathers && time > 0.2F && time < charge + 0.3F) {
            Nudge.turn(attacker, 360 * ease((time - 0.2) / (charge + 0.1)) + 0.01);
        }
        if (time > 0.3F && time < charge) {
            // Le nuage se forme au-dessus de la fleur
            if (!feathers) {
                add(smoke(Look.NORMAL, top.add(anywhere(0).scale(0.2 * breath)), 14).speed(anywhere(0.2).scale(0.04)).color(style.cloud, 0.9).size(0.3 * breath, 0.7 * breath));
            }
            add(grain(top, 16).speed(anywhere(0.1).scale(0.09)).fall(0.004, 0.95));
        }
        if (time >= charge && time < charge + RAIN * 0.6F) {
            Vec3 over = feet.add(0, (hit ? tall : 0) + 0.9 * power, 0);
            int life = Math.max(4, Math.round(travel * 20));
            for (int i = 0; i < 3; i++) {
                Vec3 from = top.add(anywhere(-0.5).scale(0.25 * breath));
                Vec3 way = over.add(anywhere(-0.4).scale(girth(target) * 0.8)).subtract(from);
                // Une courbe : il monte d'abord, puis retombe
                double lift = 0.12;
                Vec3 speed = way.scale(1.0 / life).add(0, lift, 0);
                if (!feathers) {
                    add(smoke(Look.NORMAL, from, life).speed(speed).fall(2 * lift / life, 1).color(style.cloud, 0.85).size(0.4 * power, 0.95 * power));
                }
                add(grain(from, life).speed(speed).fall(2 * lift / life, 1));
            }
        }
        if (hit && lead && !settled && time > charge + travel) {
            settled = true;
            settle();
        }
        if (time >= charge + travel * 0.8F && time < charge + travel + RAIN - 0.2F) {
            // La poudre tombe sur la cible, jusqu'au sol
            double far = girth(target);
            double drop = (hit ? tall : 0) + 0.8 * power;
            for (int i = 0; i < 5; i++) {
                double angle = between(0, Math.PI * 2);
                double out = far * Math.sqrt(between(0, 1));
                Vec3 spot = feet.add(Math.cos(angle) * out, drop + between(-0.3, 0.3) * power, Math.sin(angle) * out);
                add(grain(spot, random.nextInt(18, 28)).speed(new Vec3(0, -drop / 20, 0)).whirl(feet, 0.04).fall(0.002, 0.98).floor(feet.y + 0.06));
                if (i < 2 && !feathers) {
                    add(smoke(Look.NORMAL, spot, 22).speed(new Vec3(0, -drop / 26, 0)).whirl(feet, 0.05).color(style.cloud, 0.8).size(0.7 * power, 1.1 * power));
                }
            }
            if (time > charge + travel && time < charge + travel + RAIN - 0.5F) {
                shiver(0.015);
            }
        }
    }

    /** Ce que la poudre fait au sol en retombant. */
    private void settle() {
        float at = charge + travel + 0.15F;
        float gone = end() - 0.3F;
        double inner = girth(target) * 0.4;
        double wide = girth(target) * 0.6 + 1.3 * Math.min(1.4, power);
        double size = 0.8 * Math.min(1.4, power);
        switch (style) {
            // Spore : des champignons sortent du sol ; Poudre Dodo : des fleurs pâles
            case SPORE -> garden.sprout(level, random, feet, inner, wide, 11, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM.defaultBlockState(), net.minecraft.world.level.block.Blocks.RED_MUSHROOM.defaultBlockState(), net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM.defaultBlockState()}, size, at, 0.45F, gone);
            case SLEEP -> garden.sprout(level, random, feet, inner, wide, 9, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.LILY_OF_THE_VALLEY.defaultBlockState(), net.minecraft.world.level.block.Blocks.AZURE_BLUET.defaultBlockState(), net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState()}, size, at, 0.45F, gone);
            case DECORATE -> garden.sprout(level, random, feet, inner, wide, 11, Garden.MEADOW, size, at, 0.4F, gone);
            case SCENT -> spread = new Spread(level, random, feet, wide, Spread.petals(), at, gone, 0.06).thin(random, 0.6).above();
            // Les autres poudres laissent une fine couche de leur couleur
            case STUN -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.YELLOW_CARPET.defaultBlockState()}, at, gone, 0.06).thin(random, 0.45).above();
            case RAGE -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.RED_CARPET.defaultBlockState()}, at, gone, 0.06).thin(random, 0.45).above();
            case COTTON, FEATHER -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.WHITE_CARPET.defaultBlockState()}, at, gone, 0.06).thin(random, 0.45).above();
            case MAGIC_POWDER -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.PURPLE_CARPET.defaultBlockState()}, at, gone, 0.06).thin(random, 0.45).above();
            case POWDER -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SAND.defaultBlockState()}, at, gone, 0.06).thin(random, 0.5);
            case POISON -> spread = new Spread(level, random, feet, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, at, gone, 0.07).thin(random, 0.7);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        double grown = pulse(time, 0.3, charge - 0.3, charge + 0.5, 0.3);
        brush.bright().color(style.cloud, 0.55 * grown).sprite(Ink.GLOW, 0, source(), 1.7 * grown * breath, 0);
        double shown = pulse(time, charge + travel * 0.7, 0.3, charge + travel + RAIN, 0.4);
        if (hit && shown > 0) {
            Vec3 middle = feet.add(0, target.getBbHeight() * 0.6, 0);
            brush.color(style.cloud, 0.4 * shown).sprite(Ink.GLOW, 0, middle, girth(target) * 2.8, 0);
            if (style == Style.STUN) {
                // Elle est paralysée : de petits éclairs courent sur elle
                Zap.crackle(brush, middle, girth(target) * 0.9, 3, 0.035 * power, shown, Zap.YELLOW, Zap.flicker(time, 30));
            }
        }
    }
}
