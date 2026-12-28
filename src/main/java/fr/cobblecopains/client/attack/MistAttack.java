package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/**
 * Brume et Tourniquet : il s'entoure d'un brouillard froid, ou tourne sur lui-même en arrosant tout autour. Lance-Boue arrose de boue.
 * Les champs (Électrifié, Herbu, Brumeux, Psychique) partent de lui en une onde qui couvre tout le terrain ; le champ qui dure prend ensuite le relais ({@link Weather}).
 */
final class MistAttack extends Attack {
    private static final float SHOW = 1.4F;
    private static final int SPOUTS = 6;

    /** Buée Noire : jusqu'où s'étend la brume noire. */
    private static final double HAZE = 3.5;

    enum Style { MIST, WATER_SPORT, HAZE, MISTY_TERRAIN, GRASSY_TERRAIN, MUD_SPORT, ELECTRIC_TERRAIN, PSYCHIC_TERRAIN }

    /** Un champ qui couvre tout le terrain. */
    private boolean field() {
        return style == Style.MISTY_TERRAIN || style == Style.GRASSY_TERRAIN || style == Style.ELECTRIC_TERRAIN || style == Style.PSYCHIC_TERRAIN;
    }

    private final Style style;
    private boolean splashed;
    /** Le sol réagit : de la boue. */
    private Spread cover;
    private boolean marked;

    MistAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected float end() {
        return charge + (field() ? FieldWave.SPREAD + FieldWave.LINGER : SHOW);
    }

    /** L'onde du champ, qui part de ses pieds. */
    private FieldWave wave;

    private FieldWave.Kind kind() {
        return switch (style) {
            case ELECTRIC_TERRAIN -> FieldWave.Kind.ELECTRIC;
            case GRASSY_TERRAIN -> FieldWave.Kind.GRASSY;
            case PSYCHIC_TERRAIN -> FieldWave.Kind.PSYCHIC;
            default -> FieldWave.Kind.MISTY;
        };
    }

    private double shown(float time) {
        return pulse(time, charge - 0.15, 0.3, end(), 0.4);
    }

    /** Le rayon du brouillard ou de l'arrosage. */
    private double reach() {
        return girth(attacker) * 1.5 + 0.8 * breath;
    }

    @Override
    protected void tick(float time) {
        if (lead && !marked && time >= charge) {
            marked = true;
            Vec3 feet = body(attacker, 0);
            Vec3 under = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            if (field()) {
                wave = new FieldWave(level, under, charge, kind());
            }
            switch (style) {
                // Lance-Boue : la boue couvre le sol autour de lui
                case MUD_SPORT -> cover = new Spread(level, random, under, reach() + 0.6, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, charge, end() - 0.4F, 0.06);
                // Tourniquet : des flaques
                case WATER_SPORT -> {
                    double far = reach() + 0.6;
                    int life = (int) (20 * (end() - charge)) - 6;
                    for (int i = 0; i < 6; i++) {
                        double angle = between(0, Math.PI * 2);
                        double out = Math.sqrt(between(0.05, 1)) * far;
                        Vec3 spot = under.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                        spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
                        add(new Mark(level, Ink.PUDDLE, null, spot, between(0.6, 1.2), 4, life));
                    }
                }
                default -> { }
            }
        }
        if (time < 0.25F || time > end() - 0.3F) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        if (style == Style.MIST) {
            if (time < charge) {
                gather(Look.ICE, mouth(), 0.9 * breath);
                return;
            }
            // Le brouillard sort de sa bouche et s'étale au ras du sol tout autour de lui
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 spot = feet.add(out.scale(reach() * between(0.4, 1))).add(0, between(0.1, 0.7) * attacker.getBbHeight(), 0);
                add(Bit.sprite(Ink.PUFF, spot, random.nextInt(26, 40), random).speed(out.scale(0.015).add(0, 0.004, 0)).whirl(feet, 0.03).color(0xEAF6FF, 0.6).lit().size(0.7 * breath, 1.8 * breath));
            }
            if (random.nextInt(2) == 0) {
                add(Bit.sprite(Ink.SPARK, feet.add(anywhere(0).scale(reach())).add(0, 0.6 * attacker.getBbHeight(), 0), 12, random).color(0xFFFFFF, 1).size(0.2 * breath, 0.05));
            }
            return;
        }
        if (field()) {
            if (time < charge) {
                gather(style == Style.GRASSY_TERRAIN ? Look.GRASS : style == Style.ELECTRIC_TERRAIN ? Look.ELECTRIC : Look.MAGIC, body(attacker, 0.6), breath);
            } else if (wave != null) {
                wave.tick(time, random, this::add);
            }
            return;
        }
        if (style == Style.HAZE) {
            if (time < charge) {
                gather(Look.DARK, mouth(), 0.9 * breath);
                return;
            }
            // Une brume noire couvre tout le terrain, et les changements de stats s'effacent
            Vec3 middle = feet.add(forward.scale(2));
            for (int i = 0; i < 2; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 spot = middle.add(out.scale(HAZE * Math.sqrt(between(0, 1))));
                spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + between(0.2, 1.2), spot.z);
                add(Bit.sprite(Ink.PUFF, spot, random.nextInt(30, 46), random).speed(out.scale(0.01)).color(i % 2 == 0 ? 0x4A4458 : 0x6A6080, 0.32).lit().size(0.9, 1.9));
            }
            if (random.nextInt(2) == 0) {
                Vec3 spot = middle.add(anywhere(-1).multiply(1, 0, 1).scale(HAZE)).add(0, 0.5, 0);
                add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.05, 0)).color(random.nextBoolean() ? 0xFF8070 : 0x80B0FF, 0.9).size(0.3, 0.05));
            }
            return;
        }
        // Tourniquet : il tourne sur lui-même et l'eau jaillit de partout. Lance-Boue : de la boue
        boolean mud = style == Style.MUD_SPORT;
        Nudge.turn(attacker, 720 * ease((time - 0.3) / (end() - 0.6)));
        if (time < charge) {
            gather(mud ? Look.MUD : Look.WATER, body(attacker, 0.6), 0.9 * breath);
            return;
        }
        if (!splashed) {
            splashed = true;
            add(new Mark(level, mud ? Ink.MUD : Ink.PUDDLE, null, feet, reach() * 1.2, 12, 90));
        }
        for (int i = 0; i < 2; i++) {
            double angle = between(0, Math.PI * 2);
            Vec3 spot = feet.add(Math.cos(angle) * reach(), 1.6 * breath + attacker.getBbHeight(), Math.sin(angle) * reach());
            add(mud ? Bit.cube(Ink.MUD_CUBE, spot, 14, random).speed(new Vec3(0, -0.2, 0)).floor(feet.y + 0.05).lit().size(0.14 * breath, 0.08)
                    : Bit.sprite(Ink.RAIN, spot, 14, random).speed(new Vec3(0, -0.2, 0)).color(0xFFFFFF, 0.9).size(0.35 * breath, 0.3 * breath));
        }
        double angle = between(0, Math.PI * 2);
        Vec3 drop = feet.add(Math.cos(angle) * reach() * between(0.8, 1.1), 0.1, Math.sin(angle) * reach() * between(0.8, 1.1));
        add(puff(mud ? Look.MUD : Look.WATER, drop, random.nextInt(8, 14)).speed(new Vec3(0, 0.05, 0)).size(0.4 * breath, 0.15 * breath));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (cover != null) {
            cover.draw(brush, time);
        }
        double shown = shown(time);
        if (shown <= 0) {
            return;
        }
        if (style == Style.HAZE) {
            return;
        }
        if (field()) {
            if (wave != null) {
                wave.draw(brush, time);
            }
            return;
        }
        Vec3 feet = shown(attacker, 0, brush);
        double reach = reach();
        if (style == Style.MIST) {
            // Un dôme de brouillard qui scintille
            double grown = 0.5 + 0.5 * ease((time - charge + 0.15) / 0.5);
            brush.bright().color(0xC8ECFF, 0.28 * shown).bubble(Ink.HALO, feet, reach * grown, (attacker.getBbHeight() + 0.8 * breath) * grown, 1, 3, time * 0.4);
            brush.color(0xFFFFFF, 0.35 * shown).bubble(Ink.FROST, feet, reach * grown * 1.02, (attacker.getBbHeight() + 0.8 * breath) * grown, 1, 3, -time * 0.3);
            brush.color(0xE0F4FF, 0.6 * shown).band(Ink.WIND, feet.add(0, 0.05, 0), reach * grown * 0.8, reach * grown * 1.1, 0.5 * breath, 4, time * 1.5);
            return;
        }
        // Les jets d'eau, en fontaine
        Vec3 middle = shown(attacker, 0.6, brush);
        double spin = time * 4;
        int steps = 10;
        for (int k = 0; k < SPOUTS; k++) {
            double angle = spin + k * Math.PI * 2 / SPOUTS;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3[] path = new Vec3[steps + 1];
            double[] radius = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                double height = (1.1 * breath + 0.3 * attacker.getBbHeight()) * 4 * part * (1 - part) * 0.9 - part * part * (middle.y - feet.y);
                path[i] = middle.add(out.scale(reach * part * shown)).add(0, height * shown, 0);
                radius[i] = (0.05 + 0.06 * part) * breath * shown;
            }
            if (style == Style.MUD_SPORT) {
                // De la boue épaisse, qui reçoit la lumière du monde
                brush.litAt(middle).color(0xFFFFFF, 1).tube(Ink.MUD_STREAM, path, radius, 6, 1, -time * 8, 2, time);
                brush.bright();
                continue;
            }
            brush.color(0xFFFFFF, 0.9).tube(Ink.STREAM_CORE, path, radius, 6, 1, -time * 8);
            for (int i = 0; i <= steps; i++) {
                radius[i] *= 1.8;
            }
            brush.color(0xFFFFFF, 0.6).tube(Ink.STREAM, path, radius, 6, 1.2, -time * 7);
        }
        if (style == Style.MUD_SPORT) {
            brush.color(0xB08858, 0.7 * shown).band(Ink.SPRAY, feet.add(0, 0.03, 0), reach * 0.85, reach * 1.1, 0.4 * breath, 6, time * 3);
            return;
        }
        brush.bright().color(Look.WATER.glow, 0.35 * shown).sprite(Ink.GLOW, 0, middle, girth(attacker) * 2.6, 0);
        brush.color(0xFFFFFF, 0.7 * shown).band(Ink.SPRAY, feet.add(0, 0.03, 0), reach * 0.85, reach * 1.1, 0.4 * breath, 6, time * 3);
    }
}
