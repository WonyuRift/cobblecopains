package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Morsure, Mâchouille et les crocs : deux grandes mâchoires se referment sur la cible. */
final class BiteAttack extends RushAttack {
    private static final float OPEN = 0.45F;
    private static final float SHUT = 0.28F;
    /** Le temps entre deux coups de dents. */
    private static final float AGAIN = 0.3F;

    enum Style {
        BITE(Look.DARK, 1, 1, 0xF2E4FF, 0x8A50B8),
        FIRE_FANG(Look.FIRE, 1, 1, 0xFFD090, 0xFF8030),
        ICE_FANG(Look.ICE, 1, 1, 0xDCF6FF, 0x68BCF0),
        /** Deux fois, et plus fort. */
        CRUNCH(Look.DARK, 2, 1.25, 0xFFE8E8, 0x5A2C92),
        /** Crocs Éclair : des éclairs courent entre les crocs. */
        THUNDER_FANG(Look.ELECTRIC, 1, 1, 0xFFF8C0, 0xFFD020),
        /** Piqûre : des mandibules vertes qui pincent deux fois. */
        BUG_BITE(Look.BUG, 2, 0.9, 0xF0FFC8, 0x78A828),
        /** Crochet Venin : des crocs violets, le poison coule de la morsure. */
        POISON_FANG(Look.POISON, 1, 1, 0xF4E8FF, 0x8A40C0),
        /** Croc Fatal : deux énormes incisives, la cible perd la moitié de ses forces. */
        SUPER_FANG(Look.NORMAL, 1, 1.35, 0xFFFFFF, 0xE07888),
        /** Force Poigne : deux grosses pinces d'acier qui se referment et serrent. */
        VISE_GRIP(Look.STEEL, 1, 1.2, 0xF4F8FF, 0x8890A8),
        /** Guillotine : deux pinces géantes qui se referment d'un coup sec. */
        GUILLOTINE(Look.STEEL, 1, 1.7, 0xFFFFFF, 0x707890),
        /** Crocs Fatals : deux grandes incisives qui mordent fort. */
        HYPER_FANG(Look.NORMAL, 1, 1.25, 0xFFFFFF, 0xE89090),
        /** Claquoir : une coquille se referme sur la cible. */
        CLAMP(Look.WATER, 1, 1.2, 0xF0E8FF, 0x8070B0),
        /** Croque Fatale : des crocs sombres qui ne lâchent plus. */
        JAW_LOCK(Look.DARK, 2, 1.3, 0xFFE8E8, 0x5A2C92),
        /** Branchicrok : de grandes mâchoires d'eau. */
        FISHIOUS_REND(Look.WATER, 2, 1.4, 0xF0F8FF, 0x4880C0),
        /** Psycho-Croc : des crocs roses, psychiques. */
        PSYCHIC_FANGS(Look.MAGIC, 2, 1.3, 0xFFE8F8, 0xC060C0);

        private final Look look;
        private final int chomps;
        private final double size;
        private final int tooth;
        private final int gum;

        Style(Look look, int chomps, double size, int tooth, int gum) {
            this.look = look;
            this.chomps = chomps;
            this.size = size;
            this.tooth = tooth;
            this.gum = gum;
        }
    }

    private final Style style;
    private final double scale;
    private int bitten;
    /** Mâchouille et Croque Fatale : le sol se soulève quand la mâchoire du bas en sort. */
    private Crater crater;

    BiteAttack(Setup setup, Style style) {
        super(setup, SHUT + (style.chomps - 1) * AGAIN);
        this.style = style;
        this.scale = power * style.size;
    }

    /** Quand les mâchoires disparaissent. */
    private float gone() {
        return strike() + SHUT + (style.chomps - 1) * AGAIN;
    }

    private Vec3 middle() {
        return hit ? body(target, 0.5) : body(target, 0.5).add(side.scale(target.getBbWidth() + 0.8));
    }

    private double radius() {
        return target.getBbWidth() * 0.5 + 0.3 * scale;
    }

    /** Les crocs qui sortent du sol : Mâchouille et Croque Fatale. */
    private boolean fromGround() {
        return (style == Style.CRUNCH || style == Style.JAW_LOCK) && hit && target.getY() - groundBelow(level, body(target, 0.5)) < 0.6;
    }

    /** Crocs Feu, Givre, Éclair, Venin : le sol réagit autour de la morsure (flammes, glace, brûlure, poison). */
    private Spread cover;
    private Crater jolt;

    /** Les crocs élémentaires laissent leur marque sur le sol. */
    private boolean marks() {
        return style == Style.FIRE_FANG || style == Style.ICE_FANG || style == Style.THUNDER_FANG || style == Style.POISON_FANG;
    }

    /** Le sol réagit à la morsure, selon le type des crocs. */
    private void mark(Vec3 floor, double around, float at) {
        float gone = end() - 0.45F;
        switch (style) {
            case FIRE_FANG -> cover = new Spread(level, random, floor, around + 1.2 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState()}, at, gone, 0.05).thin(random, 0.35).above();
            case ICE_FANG -> cover = new Spread(level, random, floor, around + 1.1 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, at, gone, 0.06);
            case POISON_FANG -> cover = new Spread(level, random, floor, around + 1.0 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, at, gone, 0.07);
            case THUNDER_FANG -> {
                jolt = new Crater(level, random, floor, around * 0.8, around + 1.2 * Math.min(1.4, power), 0.65, at, 0.3F);
                add(new Mark(level, Ink.SCORCH, null, floor, around + 0.7 * power, 4, 80));
                Shake.at(floor, 0.6);
            }
            default -> { }
        }
    }

    @Override
    protected float end() {
        return super.end() + (fromGround() ? 0.6F : 0) + (hit && marks() ? 0.8F : 0);
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (crater == null && lead && fromGround() && time > strike() - OPEN) {
            // La mâchoire du bas monte du sol : il se bombe et se fend autour de la cible
            double inner = target.getBbWidth() * 0.5 + 0.2;
            crater = new Crater(level, random, ground(aim()), inner, inner + 1.8 * Math.min(1.4, power), 1.15, strike() - 0.12F, gone() - strike() + 0.25F);
        }
        if (bitten < style.chomps && time >= strike() + bitten * AGAIN) {
            bitten++;
            if (hit) {
                chomp(bitten == style.chomps);
            }
        }
        boolean fire = style == Style.FIRE_FANG;
        if ((fire || style == Style.ICE_FANG) && time > strike() - OPEN && time < gone()) {
            // Les crocs brûlent, ou fument de froid
            for (int i = 0; i < 4; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = middle().add(Math.cos(angle) * radius(), i % 2 == 0 ? gap(time) : -lowGap(time), Math.sin(angle) * radius());
                add(puff(style.look, spot, 10).speed(new Vec3(0, fire ? 0.05 : -0.03, 0)).size((fire ? 0.5 : 0.3) * scale, fire ? 0.1 : 0.6 * scale));
            }
        }
    }

    /** Crocs Éclair : des arcs entre les deux mâchoires, puis sur la cible. */
    private void zaps(Brush brush, float time, double size) {
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + time * 3;
            Vec3 at = middle().add(Math.cos(angle) * radius(), 0, Math.sin(angle) * radius());
            Zap.bolt(brush, at.add(0, gap(time), 0), at.subtract(0, lowGap(time), 0), 0.07 * scale, size, Zap.YELLOW, Zap.flicker(time, i));
        }
        if (hit && time > strike()) {
            Zap.crackle(brush, middle(), radius() * 1.2, 4, 0.06 * scale, size, Zap.YELLOW, Zap.flicker(time, 9));
        }
    }

    /** De combien les mâchoires sont écartées du milieu. */
    private double gap(float time) {
        double open = target.getBbHeight() * 0.5 + 0.75 * scale;
        double shut = 0.42 * scale;
        double since = time - strike();
        double last = since - (style.chomps - 1) * AGAIN;
        if (since > 0 && last < 0) {
            // Elles se rouvrent pour mordre encore
            return shut + (open - shut) * 0.8 * Math.sin(Math.PI * Math.pow(since % AGAIN / AGAIN, 0.7));
        }
        double done = Math.max(0, 1 - (strike() - time) / 0.14);
        // Elles rebondissent un peu en claquant
        double bounce = last > 0 ? 0.12 * scale * Math.exp(-last * 12) * Math.abs(Math.sin(last * 30)) : 0;
        return open + (shut - open) * Math.min(1, done * done) + bounce;
    }

    /** La mâchoire du bas part du sol, pas de dessous. */
    private double lowGap(float time) {
        return hit ? Math.min(gap(time), Math.max(0.42 * scale, target.getBbHeight() * 0.5 - 0.05)) : gap(time);
    }

    private void chomp(boolean last) {
        Vec3 at = aim();
        impact(style.look, at, !last ? 0.8 : style == Style.CRUNCH ? 1.6 : 1.1);
        double around = target.getBbWidth() * 0.5 + 0.4 * power;
        if (lead && hit && last && marks() && cover == null && jolt == null) {
            mark(ground(at), around, strike() + (style.chomps - 1) * AGAIN);
        }
        if (style == Style.FIRE_FANG) {
            fires(Ink.FLAME, ground(at), around, 7);
        } else if (style == Style.ICE_FANG) {
            add(new Mark(level, Ink.FROST, null, ground(at), around + 0.6 * power, 5, 90));
            spikes(ground(at), around, 8, 0.9 * power);
        } else if (style == Style.POISON_FANG) {
            // Le venin coule de la morsure et fait des bulles
            for (int i = 0; i < 8; i++) {
                add(Bit.sprite(Ink.GLOW, at.add(anywhere(-1).scale(0.2 * power)), random.nextInt(16, 26), random).speed(anywhere(-0.2).scale(0.05).add(0, -0.02, 0)).fall(0.015, 0.95).floor(ground(at).y + 0.04).color(0x8A40C0, 1).size(0.16 * power, 0.08 * power));
                add(Bit.sprite(Ink.BUBBLE, at.add(anywhere(-1).scale(0.35 * power)), random.nextInt(12, 20), random).speed(new Vec3(0, 0.03, 0)).color(0xD8A8FF, 1).size(0.14 * power, 0.26 * power));
            }
        } else if ((style == Style.CRUNCH || style == Style.JAW_LOCK) && last && fromGround()) {
            // Le dernier coup de dents fend le sol, des éclats sombres en sortent
            Shake.at(at, 1);
            add(new Mark(level, Ink.CRACK, null, ground(at), around + 1.0 * power, 4, 90));
            debris(ground(at), 12, 0.3 * power);
        } else if (style == Style.SUPER_FANG && last) {
            Shake.at(at, 0.8);
            knock(0.25);
        }
    }

    @Override
    protected void land(Vec3 at) { }

    @Override
    protected void draw(Brush brush, float time) {
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (cover != null) {
            cover.draw(brush, time);
        }
        if (jolt != null) {
            jolt.draw(brush, time);
        }
        double size = pulse(time, strike() - OPEN, 0.15, gone(), 0.1);
        if (size <= 0) {
            return;
        }
        Vec3 middle = middle();
        double radius = radius() * size;
        double tooth = 0.5 * scale * size;
        int tiles = Math.max(2, (int) Math.round(Math.PI * 2 * radius() / scale));
        brush.bright().color(style.look.glow, 0.65 * size).sprite(Ink.GLOW, 0, brush.closer(middle, radius), radius * 3.4, 0);
        if (style == Style.THUNDER_FANG) {
            zaps(brush, time, size);
        }
        for (int jaw = -1; jaw <= 1; jaw += 2) {
            Vec3 gum = middle.add(0, jaw > 0 ? gap(time) : -lowGap(time), 0);
            brush.bright().color(style.tooth, 1).band(Ink.JAW, gum, radius, radius * 0.86, -jaw * tooth, tiles, jaw > 0 ? 0 : 0.5);
            // La gencive
            brush.color(style.gum, 0.9).band(style == Style.FIRE_FANG ? Ink.FIRE_STREAM : Ink.BEAM, gum, radius * 1.03, radius * 0.9, jaw * 0.22 * scale * size, 3, time);
        }
    }
}
