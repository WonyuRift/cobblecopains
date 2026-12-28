package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tranch'Herbe, Feuille Magik, Météores, Lame d'Air, Dard-Nuée, Choc Psy et Sheauriken : des feuilles, des étoiles, des lames, des aiguilles ou des éclats filent vers la cible. */
final class BladeAttack extends VolleyAttack {
    /** Les couleurs de Feuille Magik. */
    private static final int[] RAINBOW = {0xFF8AD0, 0x86ECFF, 0xB4FF8A, 0xFFE27A, 0xC8A0FF};

    enum Style {
        RAZOR_LEAF(Look.GRASS, 11, 0.055F, 0.62, 0.02, 0.16),
        MAGICAL_LEAF(Look.MAGIC, 10, 0.06F, 0.6, 0.2, 0.42),
        SWIFT(Look.STAR, 12, 0.05F, 0.7, 0.1, 0.36),
        AIR_SLASH(Look.WIND, 3, 0.17F, 1.9, 0.04, 0.04),
        /** Une poignée de feuilles lancée en cloche. */
        LEAFAGE(Look.GRASS, 7, 0.06F, 0.75, 0.02, 0.12),
        /** Des aiguilles tirées en rafale. */
        PIN_MISSILE(Look.BUG, 5, 0.12F, 0.5, 0.02, 0.07),
        /** Des éclats d'énergie psychique, roses et violets. */
        PSYSHOCK(Look.MAGIC, 7, 0.07F, 0.5, 0.05, 0.3),
        /** Des étoiles d'eau qui tournent sur elles-mêmes. */
        WATER_SHURIKEN(Look.WATER, 3, 0.16F, 0.75, 0.02, 0.05),
        /** Tisse Ombre : une flèche d'ombre qui cloue l'ombre de la cible au sol. */
        SPIRIT_SHACKLE(Look.GHOST, 1, 0, 0.9, 0.02, 0.04),
        /** Tir de Précision : une mire se pose sur la cible, puis un seul tir d'eau, droit et rapide. */
        SNIPE_SHOT(Look.WATER, 1, 0, 0.45, 0, 0),
        /** Tranch'Aqua : une lame d'eau en croissant, lancée d'un coup. */
        AQUA_CUTTER(Look.WATER, 1, 0, 1.7, 0.03, 0.03),
        /** Coupe Psycho : une lame d'esprit rose, en croissant, file vers la cible. */
        PSYCHO_CUT(Look.MAGIC, 1, 0, 1.5, 0.02, 0.02),
        /** Éclats Glace : des éclats de glace pointus, lancés très vite. */
        ICE_SHARD(Look.ICE, 4, 0.06F, 0.55, 0.02, 0.06),
        /** Dard-Venin : un seul dard violet, et le poison fait des bulles là où il pique. */
        POISON_STING(Look.POISON, 1, 0, 0.7, 0.02, 0.04),
        /** Tranch'Air : deux lames d'air, lancées l'une après l'autre. */
        /** Dard Mortel : un grand dard vert, qui frappe fort. */
        FELL_STINGER(Look.BUG, 1, 0, 0.9, 0.02, 0.04),
        AIR_CUTTER(Look.WIND, 2, 0.13F, 1.6, 0.03, 0.03),
        /** Coupe-Vent : il prend son élan un tour, puis trois grandes lames d'air partent. */
        RAZOR_WIND(Look.WIND, 3, 0.1F, 2, 0.03, 0.03),
        /** Picanon : des pointes blanches, tirées à la suite. */
        SPIKE_CANNON(Look.NORMAL, 4, 0.1F, 0.6, 0.02, 0.04),
        /** Stalagtite : des pics de glace, tirés à la suite. */
        ICICLE_SPEAR(Look.ICE, 4, 0.1F, 0.6, 0.02, 0.05),
        /** Double Dard : deux aiguilles vertes. */
        TWINEEDLE(Look.BUG, 2, 0.12F, 0.7, 0.02, 0.04),
        /** Lancécrou : deux engrenages d'acier qui tournent. */
        GEAR_GRIND(Look.STEEL, 2, 0.16F, 0.8, 0.02, 0.05),
        /** Draco Flèches : deux flèches de dragon. */
        DRAGON_DARTS(Look.DRAGON, 2, 0.14F, 0.7, 0.02, 0.04),
        /** Multi-Pointes : une volée de pointes empoisonnées. */
        BARB_BARRAGE(Look.POISON, 3, 0.12F, 0.7, 0.02, 0.04),
        /** Rafale Écailles : une rafale d'écailles de dragon. */
        SCALE_SHOT(Look.DRAGON, 4, 0.1F, 0.7, 0.02, 0.04);

        private final Look look;
        private final int shots;
        private final float gap;
        private final double size;
        /** De combien les trajets s'écartent sur le côté, au moins et au plus. */
        private final double straight;
        private final double curved;

        Style(Look look, int shots, float gap, double size, double straight, double curved) {
            this.look = look;
            this.shots = shots;
            this.gap = gap;
            this.size = size;
            this.straight = straight;
            this.curved = curved;
        }
    }

    private final Style style;

    BladeAttack(Setup setup, Style style) {
        super(setup, style.shots, style.gap);
        this.style = style;
    }

    /** Les lames qui laissent une marque au sol sous la cible. */
    private boolean marks() {
        return switch (style) {
            case RAZOR_LEAF, MAGICAL_LEAF, LEAFAGE, WATER_SHURIKEN, SNIPE_SHOT, AQUA_CUTTER, POISON_STING, BARB_BARRAGE, SPIRIT_SHACKLE, PSYSHOCK, PSYCHO_CUT,
                 PIN_MISSILE, TWINEEDLE, FELL_STINGER, SPIKE_CANNON, GEAR_GRIND, SCALE_SHOT, DRAGON_DARTS -> true;
            default -> false;
        };
    }

    /** La dernière lame tombe : le sol sous la cible garde sa marque. */
    private void settle() {
        Vec3 feet = body(target, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double inner = girth(target) * 0.5;
        double wide = girth(target) * 0.6 + 1.2 * Math.min(1.4, power);
        float at = now();
        float gone = end() - 0.2F;
        int life = (int) (20 * (gone - at));
        switch (style) {
            // Les feuilles retombent et l'herbe pousse là où elles tombent
            case RAZOR_LEAF, MAGICAL_LEAF, LEAFAGE -> garden.sprout(level, random, floor, inner, wide, 9, Garden.GRASS, 0.85 * Math.min(1.4, power), at, 0.3F, gone);
            case WATER_SHURIKEN, SNIPE_SHOT, AQUA_CUTTER -> add(new Mark(level, Ink.PUDDLE, null, floor, inner + 0.8 * power, 4, life));
            case POISON_STING, BARB_BARRAGE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, at, gone, 0.07).thin(random, 0.7);
            // L'ombre de la cible est clouée au sol
            case SPIRIT_SHACKLE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, at, gone, 0.07).thin(random, 0.8);
            case PSYSHOCK, PSYCHO_CUT -> {
                // L'onde psy soulève quelques blocs autour de la cible
                lift = new Crater();
                for (int i = 0; i < 7; i++) {
                    double angle = i * Math.PI * 2 / 7 + between(-0.25, 0.25);
                    double out = inner + 0.4 + between(0, 1.2) * Math.min(1.3, power);
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    lift.levitate(level, random, spot, between(0.7, 1.6) * Math.min(1.3, power), at + (float) between(0, 0.15), gone - (float) between(0, 0.1));
                }
            }
            // Les dards et les pointes fendent le sol
            default -> add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * power, 4, life));
        }
    }

    private boolean wind() {
        return style == Style.AIR_SLASH || style == Style.AIR_CUTTER || style == Style.RAZOR_WIND;
    }

    private int tint(int index) {
        return switch (style) {
            case RAZOR_LEAF, LEAFAGE -> 0xC8F58A;
            case SWIFT -> 0xFFE05A;
            case AIR_SLASH -> 0xBCE8FF;
            case MAGICAL_LEAF -> RAINBOW[index % RAINBOW.length];
            case PIN_MISSILE -> 0xE0FFB0;
            case PSYSHOCK -> index % 2 == 0 ? 0xFF80D0 : 0xB890FF;
            case WATER_SHURIKEN -> 0x8CD8FF;
            case SPIRIT_SHACKLE -> 0xA070F0;
            case SNIPE_SHOT -> 0x60D0FF;
            case AQUA_CUTTER -> 0x70D0FF;
            case PSYCHO_CUT -> 0xFF70C8;
            case ICE_SHARD -> 0x90DCFF;
            case POISON_STING -> 0xA050E0;
            case FELL_STINGER -> 0x98D040;
            case AIR_CUTTER -> 0xC8F0FF;
            case RAZOR_WIND -> 0xE0F4FF;
            case SPIKE_CANNON -> 0xFFF4E0;
            case ICICLE_SPEAR -> 0x90DCFF;
            case TWINEEDLE -> 0xE0FFB0;
            case GEAR_GRIND -> 0xC8D0E0;
            case DRAGON_DARTS -> 0xB088FF;
            case BARB_BARRAGE -> 0xC890F0;
            case SCALE_SHOT -> 0xC0A0FF;
        };
    }

    /** Un éclat de la bonne couleur. */
    private Bit piece(Vec3 at, int life, int index) {
        Bit bit = shard(style.look, at, life);
        return style == Style.MAGICAL_LEAF || style == Style.PSYSHOCK ? bit.color(tint(index), 1) : bit;
    }

    @Override
    protected void tick(float time) {
        if (lead && time > 0.1F && time < charge && style != Style.SNIPE_SHOT) {
            // Les feuilles, les étoiles ou le vent tournent autour de l'attaquant
            Vec3 feet = body(attacker, 0);
            double far = girth(attacker);
            for (int i = 0; i < 2; i++) {
                double angle = time * 8 + i * Math.PI;
                Vec3 spot = feet.add(Math.cos(angle) * far, between(0.1, 0.9) * attacker.getBbHeight(), Math.sin(angle) * far);
                Bit bit = wind() ? smoke(style.look, spot, 10).size(0.2 * breath, 0.45 * breath) : style == Style.PIN_MISSILE || style == Style.POISON_STING || style == Style.FELL_STINGER || style == Style.WATER_SHURIKEN || style == Style.SPIRIT_SHACKLE || style == Style.AQUA_CUTTER || style == Style.PSYCHO_CUT || style == Style.ICE_SHARD ? Bit.sprite(Ink.SPARK, spot, 12, random).color(tint(0), 1).size(0.3 * breath, 0.08) : piece(spot, 16, random.nextInt(5)).size(0.36 * breath, 0.3 * breath);
                add(bit.speed(new Vec3(0, 0.03, 0)).whirl(feet, 0.4));
            }
        }
        super.tick(time);
    }

    /** Lame d'Air : le sillon que le vent creuse sous la lame, de lui jusqu'à la cible. */
    private Crater groove;
    /** Éclats Glace : la glace prend le sol sous la cible. */
    private Spread ice;
    /** Ce que la dernière lame laisse au sol : feuilles, flaque, poison, ombre, blocs soulevés. */
    private Spread spread;
    private Crater lift;
    private final Garden garden = new Garden();
    private boolean settled;

    /** Le sol s'ouvre sous la lame au fil de son vol : les blocs s'écartent de part et d'autre. */
    private void groove() {
        groove = new Crater();
        Vec3 home = Nudge.home(attacker, 1).add(forward.scale(girth(attacker) * 0.6));
        Vec3 feet = body(target, 0);
        Vec3 start = new Vec3(home.x, groundBelow(level, home.add(0, 0.5, 0)), home.z);
        Vec3 stop = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        int count = Math.max(2, (int) (start.distanceTo(stop) / 0.6));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = start.lerp(stop, part);
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
            if (Math.abs(spot.y - start.y) > 2) {
                continue;
            }
            float born = charge + travel * (float) part;
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s);
                groove.heave(level, random, spot.add(out.scale(between(0.35, 0.55))), out, between(0.18, 0.32) * Math.min(1.3, power), between(18, 30), born, born + 0.5F);
            }
        }
    }

    @Override
    protected float end() {
        return super.end() + (wind() && hit ? 0.6F : 0) + ((style == Style.ICE_SHARD || style == Style.ICICLE_SPEAR) && hit ? 0.8F : 0) + (marks() && hit ? 1.1F : 0);
    }

    @Override
    protected Shot launch(int index) {
        if (wind() && index == 0 && lead && hit) {
            groove();
        }
        Vec3 from = wind() || style == Style.WATER_SHURIKEN || style == Style.SPIRIT_SHACKLE || style == Style.SNIPE_SHOT || style == Style.AQUA_CUTTER || style == Style.PSYCHO_CUT ? body(attacker, 0.6).add(forward.scale(attacker.getBbWidth() * 0.5))
                : body(attacker, between(0.5, 1.1)).add(side.scale(between(-0.6, 0.6) * attacker.getBbWidth()));
        double arch = switch (style) {
            case AIR_SLASH, AIR_CUTTER, RAZOR_WIND -> 0.02;
            case POISON_STING, FELL_STINGER -> 0.03;
            case RAZOR_LEAF -> between(0, 0.1);
            case LEAFAGE -> between(0.25, 0.4);
            case PIN_MISSILE, ICE_SHARD, SPIKE_CANNON, ICICLE_SPEAR, TWINEEDLE -> between(0, 0.05);
            case GEAR_GRIND -> 0.03;
            case DRAGON_DARTS -> 0.02;
            case BARB_BARRAGE -> 0.02;
            case SCALE_SHOT -> 0.02;
            case WATER_SHURIKEN -> 0.03;
            case SPIRIT_SHACKLE -> 0.04;
            case SNIPE_SHOT -> 0;
            case AQUA_CUTTER, PSYCHO_CUT -> 0.02;
            // Elles s'écartent, puis reviennent sur la cible : on ne peut pas les éviter
            case MAGICAL_LEAF, SWIFT, PSYSHOCK -> between(-0.05, 0.32);
        };
        return shot(index, from, between(style.straight, style.curved), arch);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (wind()) {
            add(smoke(style.look, at.add(anywhere(-1).scale(0.3 * power)), 9).color(0xF0FBFF, 0.5).size(0.2 * power, 0.5 * power));
        } else if (style.look.magic()) {
            add(Bit.sprite(Ink.SPARK, at, 10, random).color(tint(shot.index), 1).size(0.3 * power, 0.08));
        } else if (style == Style.WATER_SHURIKEN || style == Style.SNIPE_SHOT || style == Style.AQUA_CUTTER) {
            add(shard(Look.WATER, at, 10).size(0.1 * power, 0.05));
        } else if (style == Style.SPIRIT_SHACKLE) {
            add(smoke(Look.GHOST, at, 10).size(0.2 * power, 0.5 * power));
        }
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        if (marks() && lead && hit && last && !settled) {
            settled = true;
            settle();
        }
        if ((style == Style.ICE_SHARD || style == Style.ICICLE_SPEAR) && lead && hit && ice == null) {
            Vec3 feet = body(target, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            ice = new Spread(level, random, floor, girth(target) * 0.6 + 1.3 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, now(), end() - 0.35F, 0.06).thin(random, 0.7);
            add(new Mark(level, Ink.FROST, null, floor, girth(target) * 0.6 + 0.8 * power, 4, 70));
        }
        if (style == Style.SNIPE_SHOT) {
            add(Bit.sprite(Ink.RING, shot.to, 8, random).color(0xD8F4FF, 1).size(0.4 * power, 2 * power));
            scatter(Look.WATER, shot.to, 10, 0.2 * power, 0.2 * power);
        }
        if (style == Style.AQUA_CUTTER) {
            // La lame tranche, l'eau gicle
            add(Bit.sprite(Ink.SLASH, shot.to, 7, random).turn(0.3).color(0xD8F4FF, 1).size(1.5 * power, 2.6 * power));
            scatter(Look.WATER, shot.to, 12, 0.2 * power, 0.25 * power);
        }
        if (style == Style.PSYCHO_CUT) {
            // La lame tranche, une lueur rose
            add(Bit.sprite(Ink.SLASH, shot.to, 7, random).turn(-0.4).color(0xFFD8F0, 1).size(1.4 * power, 2.4 * power));
            burst(shot.to, 0xFF70C8, (hit ? 1 : 0.6) * power);
        }
        if (style == Style.FELL_STINGER && hit) {
            // Le dard s'enfonce : un éclat vert et une secousse
            burst(shot.to, 0xC8F070, 1.3 * power);
            Shake.at(shot.to, 0.6);
        }
        if (style == Style.POISON_STING) {
            // Le poison fait des bulles là où le dard a piqué
            for (int i = 0; i < 8; i++) {
                add(Bit.sprite(Ink.BUBBLE, shot.to.add(anywhere(-1).scale(0.3 * power)), random.nextInt(12, 22), random).speed(anywhere(-0.3).scale(0.03).add(0, 0.02, 0)).color(0xD0A0FF, 1).size(0.14 * power, 0.26 * power));
            }
        }
        if (style == Style.SPIRIT_SHACKLE && hit) {
            // La flèche cloue son ombre au sol
            Vec3 ground = ground(shot.to);
            add(Bit.flat(Ink.PUDDLE, ground.add(0, 0.03, 0), 40, random).color(0x2A1844, 0.9).size(girth(target) * 2.2, girth(target) * 1.6));
            add(Bit.spike(Ink.CRYSTAL, ground, new Vec3(0, 0.6 * power, 0), 40, random).color(0x9060E0, 1).lit());
            burst(shot.to, 0x9060E0, 1.3 * power);
        }
        if (wind() || last) {
            impact(style.look, shot.to, last ? 1.3 : 0.8);
            return;
        }
        add(Bit.sprite(style == Style.SWIFT || style == Style.PIN_MISSILE || style == Style.PSYSHOCK ? Ink.FLASH : Ink.SLASH, shot.to, 5, random).color(0xF8FFF0, 1).size(0.8 * power, 1.4 * power));
        add(Bit.sprite(Ink.GLOW, shot.to, 5, random).color(tint(shot.index), 0.7).size(0.8 * power, power));
        for (int i = 0; i < 2; i++) {
            add(piece(shot.to, random.nextInt(12, 22), shot.index).speed(anywhere(0).scale(between(0.07, 0.16) * power)).fall(0.012, 0.92).size(0.28 * power, 0.12 * power));
        }
        knock(0.06);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (groove != null) {
            groove.draw(brush, time);
        }
        if (ice != null) {
            ice.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (lift != null) {
            lift.draw(brush, time);
        }
        garden.draw(brush, time);
        if (style == Style.SNIPE_SHOT) {
            sight(brush, time);
        }
        super.draw(brush, time);
    }

    /** La mire de Tir de Précision : elle se resserre sur la cible, puis s'efface au tir. */
    private void sight(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.15, charge + travel, 0.15);
        if (shown <= 0 || !lead) {
            return;
        }
        Vec3 at = brush.closer(hit ? shown(target, 0.55, brush) : aim().add(0, 0.4, 0), girth(target) * 0.8 + 0.3);
        double lock = ease((time - 0.2) / Math.max(0.1, charge - 0.3));
        double size = (2.4 - 1.2 * lock) * power;
        brush.bright().color(0xFF6050, 0.9 * shown).sprite(Ink.RING, 0, at, size, time * 2);
        for (int k = 0; k < 4; k++) {
            double angle = Math.PI / 2 * k;
            Vec3 out = brush.slide(at, Math.cos(angle) * size * 0.55, Math.sin(angle) * size * 0.55);
            Vec3 in = brush.slide(at, Math.cos(angle) * size * 0.25, Math.sin(angle) * size * 0.25);
            brush.color(0xFF6050, 0.9 * shown).crossed(Ink.BEAM, 0, in, out, 0.06 * power, 0);
        }
        brush.color(0xFFFFFF, shown * lock).sprite(Ink.FLASH, 0, at, 0.25 * power, 0);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double size = style.size * power;
        int tint = tint(shot.index);
        float turn = time * 26 + shot.index;
        switch (style) {
            case RAZOR_LEAF, LEAFAGE -> leaf(brush.litAt(at).color(0xFFFFFF, 1), Ink.LEAF, at, size, turn);
            case MAGICAL_LEAF -> leaf(brush.bright().color(tint, 1), Ink.MAGIC_LEAF, at, size, turn);
            case SWIFT -> brush.bright().color(0xFFFFFF, 1).sprite(Ink.STAR, 0, at, size, time * 16 + shot.index);
            case PIN_MISSILE, POISON_STING, FELL_STINGER, SPIKE_CANNON, TWINEEDLE, DRAGON_DARTS, BARB_BARRAGE, SCALE_SHOT -> {
                // Une aiguille, la pointe en avant ; le Dard Mortel est plus long et plus épais
                double big = style == Style.FELL_STINGER ? 1.8 : 1;
                Vec3 back = at.subtract(way.scale(size * 1.3 * big));
                brush.bright().color(style == Style.POISON_STING ? 0xE8D0FF : 0xF4FFE0, 1).tube(Ink.BEAM_CORE, new Vec3[]{back, at}, new double[]{0.06 * power * big, 0.01}, 6, 0.6, 0);
                brush.color(tint, 0.6).sprite(Ink.GLOW, 0, at, size * 0.9, 0);
            }
            case ICE_SHARD, ICICLE_SPEAR -> {
                // Un éclat plein, pointu des deux bouts
                Vec3 back = at.subtract(way.scale(size * 1.7));
                brush.bright().color(0xA8E4FF, 1).tube(Ink.BEAM_CORE, new Vec3[]{back, at.subtract(way.scale(size * 0.55)), at}, new double[]{0, 0.17 * power, 0}, 5, 0.6, 0);
                brush.color(tint, 0.35).sprite(Ink.GLOW, 0, at.subtract(way.scale(size * 0.7)), size * 1.8, 0);
            }
            case PSYSHOCK -> brush.bright().color(tint, 1).sprite(Ink.RUNE, 0, at, size, time * 10 + shot.index);
            case SNIPE_SHOT -> {
                // Une balle d'eau, et sa traînée
                brush.bright().color(0xE8F8FF, 1).streak(Ink.BEAM, at, at.subtract(way.scale(1.4 * power)), 0.12 * power);
                brush.color(tint, 0.7).streak(Ink.HALO, at, at.subtract(way.scale(1.8 * power)), 0.3 * power);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, at, size, time * 20);
            }
            case SPIRIT_SHACKLE -> {
                // Une flèche d'ombre, l'empenne derrière
                Vec3 back = at.subtract(way.scale(size * 2.2));
                brush.bright().color(0xD8C0FF, 1).tube(Ink.BEAM_CORE, new Vec3[]{back, at}, new double[]{0.05 * power, 0.015}, 6, 0.6, 0);
                brush.color(0x9060E0, 0.9).crossed(Ink.SLASH, 0, back, back.add(way.scale(size * 0.6)), 0.3 * power, 0);
                brush.color(tint, 0.6).sprite(Ink.GLOW, 0, at, size * 0.8, 0);
            }
            case GEAR_GRIND -> {
                // Un engrenage : une roue pleine, ses dents tournent
                brush.litAt(at).color(0xD8DEE8, 1).sprite(Ink.FLASH, 0, at, size * 1.4, time * 30 + shot.index);
                brush.color(0x8890A8, 1).sprite(Ink.FLASH, 0, at, size * 1.1, time * 30 + 0.39F);
                brush.color(Look.STEEL.glow, 0.4).sprite(Ink.GLOW, 0, at, size * 1.8, 0);
            }
            case WATER_SHURIKEN -> {
                brush.bright().color(0xE8F8FF, 1).sprite(Ink.FLASH, 0, at, size * 1.3, time * 40 + shot.index);
                brush.color(tint, 0.9).sprite(Ink.FLASH, 0, at, size, time * 40 + 0.785F);
                brush.color(Look.WATER.glow, 0.5).sprite(Ink.GLOW, 0, at, size * 2, 0);
            }
            case AQUA_CUTTER -> {
                // Un croissant d'eau, un fil blanc au bord
                double roll = brush.rollOf(way) + 0.3;
                brush.bright().color(tint, 0.8).cut(Ink.HALO, at, size * 1.1, roll, 0, 1, 0.8 * power, time * 3);
                brush.color(0xFFFFFF, 1).cut(Ink.STREAM, at, size, roll, 0, 1, 0.5 * power, -time * 6);
                brush.color(0xE8F8FF, 1).cut(Ink.BEAM, at.add(way.scale(0.1 * power)), size * 0.95, roll, 0, 1, 0.15 * power, -time * 6);
                return;
            }
            case PSYCHO_CUT -> {
                // Un croissant rose, un fil clair au bord
                double roll = brush.rollOf(way) - 0.4;
                brush.bright().color(0xB070FF, 0.6).cut(Ink.HALO, at, size * 1.1, roll, 0, 1, 0.8 * power, time * 3);
                brush.color(tint, 0.9).cut(Ink.BEAM, at, size, roll, 0, 1, 0.45 * power, -time * 6);
                brush.color(0xFFF0FA, 1).cut(Ink.BEAM_CORE, at.add(way.scale(0.08 * power)), size * 0.95, roll, 0, 1, 0.12 * power, -time * 6);
                return;
            }
            case AIR_SLASH, AIR_CUTTER, RAZOR_WIND -> {
                double roll = brush.rollOf(way) + (shot.index - 1) * 0.35;
                brush.bright().color(tint, 0.8).cut(Ink.HALO, at, size * 1.1, roll, 0, 1, 0.8 * power, time * 3);
                brush.color(0xE6FAFF, 1).cut(Ink.BEAM, at, size, roll, 0, 1, 0.4 * power, -time * 6);
                brush.color(0xFFFFFF, 0.8).cut(Ink.WIND, at.subtract(way.scale(0.35 * power)), size * 0.95, roll, 0, 1, 0.9 * power, -time * 6);
                return;
            }
        }
        if (style.look.magic()) {
            brush.bright().color(tint, 0.6).sprite(Ink.GLOW, 0, at, size * 2, 0);
        }
        brush.bright().color(tint, 0.8).streak(Ink.HALO, at, at.subtract(way.scale((style.look.magic() ? 1.7 : 1.3) * power)), 0.3 * power);
    }

    private static void leaf(Brush brush, Ink ink, Vec3 at, double size, float turn) {
        brush.tumbling(ink, at, size, new Quaternionf().rotationXYZ(1.3F, 0, turn));
        brush.tumbling(ink, at, size, new Quaternionf().rotationXYZ(0.2F, turn, 0.8F));
    }
}
