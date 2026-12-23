package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Canicule, Vent Glace, Blizzard, Vent Féérique, Tempête Florale et Ébullilave : une grande vague part de l'attaquant et balaie tout devant elle, ou tout autour. */
final class WaveAttack extends Attack {
    private static final int WAVES = 4;
    private static final float GAP = 0.16F;

    enum Style {
        HEAT_WAVE, PETAL_BLIZZARD, LAVA_PLUME, ICY_WIND,
        /** Blizzard : le vent le plus froid, chargé de neige, qui gèle le sol. */
        BLIZZARD,
        /** Vent Féérique : un vent rose plein d'étincelles. */
        FAIRY_WIND,
        /** Poudreuse : un souffle doux, plein de flocons. */
        POWDER_SNOW
    }

    private final Style style;
    private final boolean petals;
    private final double reach;
    private int struck;

    WaveAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.petals = style == Style.PETAL_BLIZZARD;
        this.reach = body(attacker, 0).distanceTo(body(target, 0)) + target.getBbWidth();
    }

    private Look look() {
        return petals ? Look.PETAL : icy() ? Look.ICE : fairy() ? Look.MAGIC : Look.FIRE;
    }

    private boolean icy() {
        return style == Style.ICY_WIND || style == Style.BLIZZARD || style == Style.POWDER_SNOW;
    }

    private boolean fairy() {
        return style == Style.FAIRY_WIND;
    }

    @Override
    protected float end() {
        return charge + travel * 1.35F + WAVES * GAP;
    }

    private Vec3 feet() {
        return body(attacker, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = feet();
        if (lead && time > 0.2F && time < charge) {
            for (int i = 0; i < 4; i++) {
                double angle = between(0, Math.PI * 2);
                double far = girth(attacker) * between(0.8, 1.2);
                Vec3 spot = feet.add(Math.cos(angle) * far, between(0, 1) * attacker.getBbHeight(), Math.sin(angle) * far);
                Bit bit = petals ? shard(look(), spot, 18).size(0.36 * breath, 0.3 * breath) : puff(look(), spot, 10).size(0.4 * breath, 0.1);
                add(bit.speed(new Vec3(0, 0.05, 0)).whirl(feet, 0.35));
            }
        }
        if (lead && time > charge && time < charge + travel + WAVES * GAP) {
            double done = Math.min(1, (time - charge) / travel);
            for (int i = 0; i < 9; i++) {
                double angle = style == Style.HEAT_WAVE || icy() || fairy() ? between(-0.75, 0.75) : between(-Math.PI, Math.PI);
                Vec3 way = forward.yRot((float) angle);
                Vec3 spot = feet.add(way.scale((petals ? between(0.3, 1) : 1) * done * reach + attacker.getBbWidth() * 0.4));
                double ground = groundBelow(level, spot.add(0, 1.5, 0));
                spot = new Vec3(spot.x, ground + between(0.1, 1.5) * power, spot.z);
                Bit bit = petals ? shard(look(), spot, random.nextInt(14, 26)).whirl(feet, 0.16).speed(way.scale(0.1).add(0, 0.03, 0)).size(0.42 * power, 0.3 * power)
                        : puff(look(), spot, random.nextInt(8, 15)).speed(way.scale(0.25).add(0, 0.03, 0)).size(0.7 * power, 0.15);
                add(fairy() ? bit.color(i % 2 == 0 ? 0xFF8CD0 : 0xFFC0E8, 0.85) : bit);
                if (fairy() && i < 3) {
                    add(Bit.sprite(Ink.SPARK, spot, random.nextInt(12, 20), random).speed(way.scale(0.16).add(0, 0.03, 0)).color(i == 0 ? 0xFFFFFF : 0xFF90D8, 1).size(0.32 * power, 0.08));
                }
                if (style == Style.BLIZZARD || style == Style.POWDER_SNOW) {
                    // De la neige à l'horizontale
                    add(Bit.sprite(Ink.SPARK, spot.add(0, between(0, 1.2) * power, 0), random.nextInt(10, 16), random).speed(way.scale(between(0.35, 0.5)).add(0, -0.02, 0)).color(0xFFFFFF, 1).size(0.3 * power, 0.14 * power));
                }
            }
            if (style == Style.BLIZZARD) {
                Shake.at(aim(), 0.35);
            }
        }
        if (lead && style == Style.LAVA_PLUME && time > charge - 0.1F && time < charge + 0.5F) {
            // La lave gicle de tous les côtés
            for (int i = 0; i < 3; i++) {
                add(Bit.cube(Ink.MAGMA_CUBE, body(attacker, 0.4), 40, random).speed(anywhere(0.35).scale(between(0.2, 0.36) * Math.sqrt(breath))).fall(0.03, 0.985)
                        .floor(groundBelow(level, feet.add(0, 0.5, 0)) + 0.06).size(between(0.14, 0.3) * breath, 0.08));
            }
            Shake.at(feet, 0.6);
        }
        if (struck < WAVES && time >= charge + travel + struck * GAP) {
            struck++;
            if (hit) {
                impact(look(), aim().add(0, between(-0.2, 0.2) * target.getBbHeight(), 0), struck == 1 ? 1.5 : 0.6);
                if (struck == 1 && style == Style.BLIZZARD) {
                    add(new Mark(level, Ink.FROST, null, ground(aim()), target.getBbWidth() * 0.6 + 1.8 * power, 10, 90));
                    burst(aim(), 0xE0F6FF, 1.6 * power);
                }
                if (struck == 1 && icy()) {
                    // Le givre prend sur le sol
                    for (int i = 0; i < (style == Style.BLIZZARD ? 14 : style == Style.POWDER_SNOW ? 3 : 8); i++) {
                        Vec3 spot = ground(aim()).add(anywhere(-1).multiply(1, 0, 1).scale(target.getBbWidth() * 0.6 + 0.5 * power));
                        Vec3 way = anywhere(0).multiply(0.4, 0, 0.4).add(0, 1, 0).scale(between(0.3, 0.6) * power);
                        add(Bit.spike(Ink.CRYSTAL, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) - 0.02, spot.z), way, random.nextInt(30, 45), random).color(0xC8ECFF, 1).lit());
                    }
                } else if (struck == 1 && !petals && !fairy()) {
                    fires(Ink.FLAME, ground(aim()), target.getBbWidth() * 0.6 + 0.5 * power, 10);
                }
            }
        }
        if (struck > 0 && time < end()) {
            shiver(0.04);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead) {
            return;
        }
        Vec3 feet = feet();
        if (petals) {
            storm(brush, feet, time);
            return;
        }
        if (style == Style.LAVA_PLUME) {
            plume(brush, feet, time);
            return;
        }
        double grown = pulse(time, 0.3, charge - 0.3, charge + 0.3, 0.3);
        boolean icy = icy();
        boolean fairy = fairy();
        brush.bright().color(look().glow, 0.6 * grown).sprite(Ink.GLOW, 0, body(attacker, 0.5), girth(attacker) * 3.4 * grown, 0);
        for (int i = 0; i < WAVES; i++) {
            double done = (time - charge - i * GAP) / (travel * 1.3);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double radius = attacker.getBbWidth() * 0.5 + done * reach * 1.15;
            double fade = Math.min(1, done * 5) * Math.min(1, (1 - done) * 3);
            double height = (1 + 0.8 * done) * power * (style == Style.BLIZZARD ? 1.5 : style == Style.POWDER_SNOW ? 0.6 : 1);
            brush.color(icy ? 0xD8F4FF : fairy ? 0xFF9CDC : 0xFFFFFF, 0.8 * fade).wall(icy || fairy ? Ink.WIND : Ink.FIRE_STREAM, feet, forward, radius, 0.85, height, -time * 3);
            brush.color(icy ? 0x9CDCFF : fairy ? 0xFF80D0 : 0xFFC070, 0.5 * fade).wall(Ink.HALO, feet, forward, radius * 0.96, 0.8, height * 1.25, -time * 2);
        }
    }

    /** Une gerbe de lave autour de l'attaquant, puis des murs de feu qui s'élargissent en rond. */
    private void plume(Brush brush, Vec3 feet, float time) {
        double near = girth(attacker);
        double tall = attacker.getBbHeight() + breath;
        double rising = pulse(time, charge - 0.25, 0.25, charge + 0.75, 0.35);
        brush.bright().color(Look.FIRE.glow, 0.5 * pulse(time, 0.3, charge - 0.3, charge + 0.6, 0.3)).sprite(Ink.GLOW, 0, body(attacker, 0.5), near * 3, 0);
        if (rising > 0) {
            brush.color(0xFFFFFF, 0.9).band(Ink.FIRE_STREAM, feet, near * 0.8, near * (1 + 0.5 * rising), tall * rising, 4, time * 1.5);
            brush.color(0xFFFFFF, 0.7).band(Ink.FIRE_STREAM, feet, near * 0.95, near * (1.15 + 0.8 * rising), tall * 0.7 * rising, 5, -time);
        }
        for (int i = 0; i < WAVES; i++) {
            double done = (time - charge - i * GAP) / (travel * 1.3);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double radius = near * 0.8 + done * reach * 1.1;
            double fade = Math.min(1, done * 5) * Math.min(1, (1 - done) * 3);
            brush.color(0xFFFFFF, 0.85 * fade).band(Ink.FIRE_STREAM, feet, radius, radius + 0.35 * power, (0.8 + 0.5 * done) * power, (int) Math.ceil(radius * 3), time * 0.4);
            brush.color(0xFF9040, 0.4 * fade).band(Ink.HALO, feet, radius * 0.97, radius + 0.5 * power, (1 + 0.7 * done) * power, (int) Math.ceil(radius * 2), -time * 0.3);
        }
    }

    /** Des anneaux de vent rose qui s'élargissent jusqu'à la cible. */
    private void storm(Brush brush, Vec3 feet, float time) {
        double shown = pulse(time, 0.3, 0.4, end(), 0.35);
        double open = ease((time - charge) / travel);
        double near = girth(attacker);
        for (int i = 0; i < 5; i++) {
            double radius = near + (reach * 0.95 - near) * open * (0.35 + 0.16 * i);
            double level = (0.1 + 0.2 * i) * (attacker.getBbHeight() + 0.5 * power * open);
            // Plus ils sont larges, plus ils sont fins
            brush.bright().color(i % 2 == 0 ? 0xFFA0D4 : 0xFFD8EE, (0.75 - 0.4 * open) * shown).band(Ink.WIND, feet.add(0, level, 0), radius, radius * 1.04, 0.4 * power, (int) Math.ceil(radius * 5), time * (1.2 + 0.2 * i));
        }
        brush.color(Look.PETAL.glow, 0.5 * shown).sprite(Ink.GLOW, 0, body(attacker, 0.5), near * 4, 0);
    }
}
