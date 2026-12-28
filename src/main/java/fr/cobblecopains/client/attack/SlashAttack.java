package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les griffes, les ailes, les lames et la queue : l'attaquant bondit et de grandes entailles traversent la cible. */
final class SlashAttack extends RushAttack {
    enum Style {
        SCRATCH(Look.NORMAL, Ink.BEAM, 0xFFFFFF, 1, 3, 0.18F, 0.16, 1.2, 1),
        SLASH(Look.NORMAL, Ink.BEAM, 0xFFFFFF, 1, 1, 0.18F, 0.5, 2, 1.3),
        DRAGON_CLAW(Look.DRAGON, Ink.DRAGON_STREAM, 0xFFFFFF, 2, 3, 0.18F, 0.26, 1.7, 1.2),
        WING_ATTACK(Look.WIND, Ink.BEAM, 0xFFFFFF, 2, 1, 0.18F, 0.5, 2, 1),
        /** Aile d'Acier : deux coups d'ailes dures comme l'acier. */
        STEEL_WING(Look.STEEL, Ink.BEAM, 0xE0E8F8, 2, 1, 0.18F, 0.5, 2, 1.1),
        /** Double Volée : deux coups d'ailes rapides. */
        DUAL_WINGBEAT(Look.WIND, Ink.BEAM, 0xFFFFFF, 2, 1, 0.14F, 0.5, 2, 1),
        /** Lame Sainte : une grande lame de lumière dorée. */
        SACRED_SWORD(Look.FIGHT, Ink.BEAM, 0xFFF0B0, 1, 1, 0.18F, 0.8, 2.8, 1.6),
        /** Hache de Pierre : un grand coup de hache, des éclats de roche. */
        STONE_AXE(Look.ROCK, Ink.BEAM, 0xE8D4A8, 1, 1, 0.18F, 0.9, 2.8, 1.7),
        /** Griffes Funestes : trois griffes violettes, pleines de poison. */
        DIRE_CLAW(Look.POISON, Ink.DARK_STREAM, 0xD8A0FF, 1, 3, 0.18F, 0.3, 2, 1.4),
        /** Lame en Peine : une lame de flammes violettes. */
        BITTER_BLADE(Look.GHOST, Ink.DARK_STREAM, 0xB890FF, 1, 1, 0.18F, 0.85, 2.6, 1.5),
        /** Lame Psychique : une lame rose, nette et brillante. */
        PSYBLADE(Look.MAGIC, Ink.BEAM, 0xFF80D0, 1, 1, 0.18F, 0.85, 2.8, 1.5),
        /** Prosterno-Frappe : un grand coup de lame sombre. */
        KOWTOW_CLEAVE(Look.DARK, Ink.DARK_STREAM, 0xFFFFFF, 1, 1, 0.18F, 0.9, 2.8, 1.6),
        /** Lame Solaire : une lame de soleil, très longue. */
        SOLAR_BLADE(Look.GRASS, Ink.BEAM, 0xFFF890, 1, 1, 0.18F, 0.9, 3, 1.8),
        /** Plumo-Queue : une rafale de coups de queue. */
        TAIL_SLAP(Look.NORMAL, Ink.WIND, 0xFFF4E0, 3, 1, 0.13F, 0.5, 2, 0.8),
        /** Fouet de Feu : un fouet de flammes qui claque. */
        FIRE_LASH(Look.FIRE, Ink.WIND, 0xFFB060, 1, 1, 0.18F, 0.6, 2.4, 1.3),
        AQUA_TAIL(Look.WATER, Ink.STREAM, 0xFFFFFF, 1, 1, 0.18F, 0.85, 2.3, 1.6),
        /** Un grand coup de queue de haut en bas : la cible s'écrase. */
        SLAM(Look.NORMAL, Ink.WIND, 0xFFFFFF, 1, 1, 0.18F, 1.1, 2.5, 1.7),
        /** Chaque entaille est plus grande que la précédente. */
        FURY_CUTTER(Look.BUG, Ink.BEAM, 0xE4FFA0, 3, 1, 0.13F, 0.42, 1.5, 0.9),
        /** Le coup s'arrête avant la fin : il épargne la cible. */
        FALSE_SWIPE(Look.NORMAL, Ink.BEAM, 0xFFF2C8, 1, 1, 0.18F, 0.5, 2, 0.6),
        /** Deux entailles croisées qui restent un instant, puis éclatent. */
        X_SCISSOR(Look.BUG, Ink.BEAM, 0xD8FF8A, 2, 1, 0.04F, 0.62, 2.4, 0.8),
        /** Poison-Croix : deux griffes violettes en croix. */
        CROSS_POISON(Look.POISON, Ink.BEAM, 0xD8A0FF, 2, 1, 0.04F, 0.6, 2.3, 0.8),
        LEAF_BLADE(Look.GRASS, Ink.BEAM, 0xC8FF90, 1, 1, 0.18F, 0.75, 2.6, 1.6),
        /** La nuit tombe sur la cible le temps du coup. */
        NIGHT_SLASH(Look.DARK, Ink.DARK_STREAM, 0xFFFFFF, 1, 1, 0.18F, 0.85, 2.5, 1.5),
        /** Il file si vite qu'on ne voit que deux traits de vent. */
        AERIAL_ACE(Look.WIND, Ink.BEAM, 0xE8F8FF, 2, 1, 0.07F, 0.45, 2.1, 1.1),
        /** Trois coups de griffes, de plus en plus vite. */
        FURY_SWIPES(Look.NORMAL, Ink.BEAM, 0xFFFFFF, 3, 3, 0.14F, 0.16, 1.3, 0.8),
        /** Des griffes d'acier : des étincelles jaillissent. */
        METAL_CLAW(Look.STEEL, Ink.BEAM, 0xC8DCFF, 1, 3, 0.18F, 0.24, 1.6, 1.2),
        /** Griffe Ombre : trois griffes d'ombre violette sortent de son ombre. */
        SHADOW_CLAW(Look.GHOST, Ink.DARK_STREAM, 0xC8A8FF, 1, 3, 0.18F, 0.3, 1.9, 1.3),
        /** Éclate Griffe : trois grandes griffes qui écrasent. */
        CRUSH_CLAW(Look.NORMAL, Ink.BEAM, 0xFFFFFF, 1, 3, 0.18F, 0.3, 1.9, 1.4),
        /** Une lame d'eau sort du coquillage qu'il tient. */
        RAZOR_SHELL(Look.WATER, Ink.STREAM, 0xFFFFFF, 1, 1, 0.18F, 0.7, 2.4, 1.5),
        /** Queue de Fer : la queue devient du métal et s'abat sur la cible. */
        IRON_TAIL(Look.STEEL, Ink.WIND, 0xB0C8E8, 1, 1, 0.18F, 0.5, 2.2, 1.3),
        /** Queue-Poison : un coup de queue violet qui laisse du poison. */
        POISON_TAIL(Look.POISON, Ink.WIND, 0xC080F0, 1, 1, 0.18F, 0.45, 2, 1.2),
        /** Draco-Queue : un coup de queue violet qui projette la cible. */
        DRAGON_TAIL(Look.DRAGON, Ink.WIND, 0xC0A0FF, 1, 1, 0.18F, 0.55, 2.3, 1.5),
        /** Draco-Queue Frappe : un grand balayage de queue violet. */
        BREAKING_SWIPE(Look.DRAGON, Ink.WIND, 0xB088FF, 1, 1, 0.18F, 0.6, 2.6, 1.3);

        private final Look look;
        private final Ink ink;
        private final int tint;
        private final int strokes;
        /** Les entailles côte à côte d'un même coup. */
        private final int blades;
        /** Le temps entre deux coups. */
        private final float gap;
        private final double width;
        private final double size;
        private final double force;

        Style(Look look, Ink ink, int tint, int strokes, int blades, float gap, double width, double size, double force) {
            this.look = look;
            this.ink = ink;
            this.tint = tint;
            this.strokes = strokes;
            this.blades = blades;
            this.gap = gap;
            this.width = width;
            this.size = size;
            this.force = force;
        }
    }

    private final Style style;
    private int struck;
    private boolean burst;
    /** Lame Solaire, grand spectacle : le monde verdit, et la lame fend le sol. Null pour les autres. */
    private final Finale finale;
    /** Queue de Fer : les derniers points de sa queue pendant le salto, pour la traînée d'acier, et le cratère. */
    private final java.util.LinkedList<Vec3> trail = new java.util.LinkedList<>();
    private Crater crater;
    /** Aéropique : le sillage d'air qui soulève le sol de chaque côté de sa course. */
    private Crater wake;
    /** Ombre Griffe : l'ombre gagne le sol sous la cible. */
    private Spread spread;
    /** Lame Feuille : l'herbe pousse le long de l'entaille. */
    private final Garden garden = new Garden();
    /** Tranche-Nuit, Plaie-Croix : l'entaille que la lame ouvre dans le sol. */
    private Crater gash;
    /** Hydro-Queue : la vague qui court dans le sol autour du coup. */
    private Crater wave;

    /** Les coups qui fendent aussi le sol sous la cible. */
    private boolean gashed() {
        return switch (style) {
            case SLASH, SACRED_SWORD, STONE_AXE, BITTER_BLADE, PSYBLADE, KOWTOW_CLEAVE, CRUSH_CLAW, RAZOR_SHELL, DRAGON_TAIL, BREAKING_SWIPE,
                 FIRE_LASH, POISON_TAIL, DIRE_CLAW, SLAM -> true;
            default -> false;
        };
    }

    /** La lame fend le sol sous la cible, selon {@code along} : les blocs s'écartent de part et d'autre. */
    private void gash(Vec3 along, float at) {
        if (gash == null) {
            gash = new Crater();
        }
        Vec3 feet = body(target, 0);
        Vec3 middle = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        Vec3 across = new Vec3(-along.z, 0, along.x);
        double half = girth(target) * 0.5 + 1.2 * Math.min(1.3, power);
        int count = Math.max(3, (int) (2 * half / 0.55));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = middle.add(along.scale(-half + 2 * half * part));
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
            float born = at + 0.12F * (float) part;
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = across.scale(s);
                gash.heave(level, random, spot.add(out.scale(between(0.35, 0.6))), out, between(0.3, 0.5) * Math.min(1.3, power), between(25, 40), born, born + 0.7F);
            }
        }
        add(new Mark(level, Ink.CRACK, null, middle, half, 4, 70));
    }

    /** Aéropique : les blocs se soulèvent un à un derrière lui, au rythme de sa course. */
    private void wake() {
        wake = new Crater();
        // Pas ground() : il ramène tout aux pieds de la cible quand le coup touche
        Vec3 home = Nudge.home(attacker, 1);
        Vec3 end = placed(strike(), 0);
        Vec3 start = new Vec3(home.x, groundBelow(level, home.add(0, 0.5, 0)), home.z);
        Vec3 stop = new Vec3(end.x, groundBelow(level, end.add(0, 0.5, 0)), end.z);
        int count = Math.max(2, (int) (start.distanceTo(stop) / 0.6));
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 spot = start.lerp(stop, part);
            if (Math.abs(spot.y - start.y) > 2) {
                continue;
            }
            float born = charge + (strike() - charge) * (float) Math.pow(part, 1 / 1.7);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s);
                wake.heave(level, random, spot.add(out.scale(girth(attacker) * 0.5 + between(0.3, 0.7))), out, between(0.2, 0.4) * Math.min(1.3, power), between(14, 28), born, born + 0.4F);
            }
        }
    }

    SlashAttack(Setup setup, Style style) {
        super(setup, 0.1F + (style.strokes - 1) * style.gap + (style == Style.X_SCISSOR || style == Style.CROSS_POISON ? 0.2F : 0));
        this.style = style;
        this.finale = style == Style.SOLAR_BLADE ? new Finale(0x0A1404, 0xC8FF60, 0xF8FFD0) : null;
    }

    /** Combien de temps l'entaille reste entière avant de s'effacer. */
    private double hold() {
        return switch (style) {
            case X_SCISSOR, CROSS_POISON -> 0.2;
            case LEAF_BLADE, NIGHT_SLASH, SLAM, RAZOR_SHELL, IRON_TAIL, DRAGON_TAIL, BREAKING_SWIPE -> 0.05;
            default -> 0;
        };
    }

    private double roll(int stroke) {
        return switch (style) {
            case AQUA_TAIL -> 0.25;
            case SLAM -> 1.45;
            case IRON_TAIL, DRAGON_TAIL, BREAKING_SWIPE -> 1.3;
            case LEAF_BLADE -> 1.15;
            case RAZOR_SHELL -> 0.45;
            case NIGHT_SLASH -> Math.PI - 0.55;
            case FURY_CUTTER -> new double[]{0.8, Math.PI - 0.8, 0.1}[stroke];
            case FURY_SWIPES -> new double[]{0.7, Math.PI - 0.7, 0.2}[stroke];
            default -> stroke % 2 == 0 ? 0.8 : Math.PI - 0.8;
        };
    }

    @Override
    protected float end() {
        return Math.max(super.end(), strike() + style.strokes * style.gap + (float) hold() + (style == Style.IRON_TAIL || style == Style.SHADOW_CLAW || style == Style.NIGHT_SLASH || style == Style.X_SCISSOR || style == Style.CROSS_POISON || style == Style.LEAF_BLADE || style == Style.DRAGON_CLAW ? 0.9F : style == Style.AQUA_TAIL ? 0.7F : gashed() ? 0.9F : 0.3F));
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        if (style != Style.IRON_TAIL || !flips()) {
            return super.path(from, to, done);
        }
        // Queue de Fer : il bondit en l'air pour faire un salto
        double up = breath * 0.9 + target.getBbHeight() * 0.3;
        return from.lerp(to, done).add(0, 4 * up * done * (1 - done), 0);
    }

    private Vec3 hand() {
        Vec3 hand = style == Style.AQUA_TAIL || style == Style.SLAM || style == Style.IRON_TAIL || style == Style.DRAGON_TAIL || style == Style.BREAKING_SWIPE || style == Style.TAIL_SLAP ? locator("tail_tip", "tail") : locator("hand_primary", "physical");
        return hand != null ? hand : body(attacker, 0.5).add(forward.scale(attacker.getBbWidth() * 0.4));
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (style.look != Look.NORMAL && time > 0.3F) {
            gather(style.look, hand(), 0.8 * breath);
        }
    }

    @Override
    protected void land(Vec3 at) { }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (style == Style.IRON_TAIL) {
            ironTail(time);
        }
        if (style == Style.AERIAL_ACE && lead && wake == null && time > charge - 0.05F) {
            wake();
        }
        if (style == Style.AQUA_TAIL && hit && lead && struck == 0 && time >= strike()) {
            // L'eau frappe : une flaque, et une vague dans le sol qui part de la cible
            Vec3 floor = ground(aim());
            wave = Crater.wave(level, random, floor, forward, girth(target) * 0.4, girth(target) * 0.6 + 2.4 * Math.min(1.4, power), 0.42 * Math.min(1.3, power), strike(), 0.08);
            add(new Mark(level, Ink.PUDDLE, null, floor, girth(target) * 0.6 + 1.0 * power, 4, 90));
        }
        if (style == Style.LEAF_BLADE && hit && lead && struck == 0 && time >= strike()) {
            // La lame fend le sol, l'herbe jaillit de chaque côté
            gash(side, strike());
            garden.sprout(level, random, ground(aim()), girth(target) * 0.4, girth(target) * 0.5 + 1.6 * Math.min(1.4, power), 10, Garden.GRASS, 0.9 * Math.min(1.4, power), strike() + 0.1F, 0.25F, end() - 0.4F);
        }
        if (gashed() && hit && lead && struck == 0 && time >= strike()) {
            Vec3 floor = ground(aim());
            double wide = girth(target) * 0.6 + 1.4 * Math.min(1.4, power);
            if (style == Style.SLAM) {
                // Souplesse : le corps s'abat, le sol se creuse
                double inner = girth(target) * 0.5 + 0.2;
                crater = new Crater(level, random, floor, inner, inner + 1.5 * Math.min(1.4, power), 0.85, strike(), 0.4F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * power, 4, 80));
            } else {
                gash(style == Style.CRUSH_CLAW || style == Style.DIRE_CLAW ? side.add(forward).normalize() : side, strike());
            }
            switch (style) {
                case BITTER_BLADE, FIRE_LASH -> fires(Ink.FLAME, floor, girth(target) * 0.6 + 0.8 * power, 8);
                case DRAGON_TAIL, BREAKING_SWIPE -> fires(Ink.DRAGON_FLAME, floor, girth(target) * 0.6 + 0.8 * power, 7);
                case RAZOR_SHELL -> add(new Mark(level, Ink.PUDDLE, null, floor, girth(target) * 0.6 + 0.9 * power, 4, 80));
                case POISON_TAIL, DIRE_CLAW -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, strike(), strike() + 0.8F, 0.07);
                case PSYBLADE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState()}, strike(), strike() + 0.8F, 0.07).thin(random, 0.7);
                // Hache de Pierre : les éclats de pierre restent au sol
                case STONE_AXE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState(), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()}, strike(), strike() + 0.8F, 0.07).thin(random, 0.4);
                default -> { }
            }
            Shake.at(aim(), 0.6);
        }
        if (style == Style.NIGHT_SLASH && hit && lead && struck == 0 && time >= strike()) {
            // La lame d'ombre fend le sol en travers
            gash(side, strike());
            Shake.at(aim(), 0.7);
        }
        if ((style == Style.X_SCISSOR || style == Style.CROSS_POISON || style == Style.DRAGON_CLAW) && hit && lead && struck < 2 && time >= strike() + struck * style.gap) {
            if (style == Style.DRAGON_CLAW && struck == 0) {
                // Les griffes du dragon laissent des flammes violettes
                fires(Ink.DRAGON_FLAME, ground(aim()), girth(target) * 0.6 + 1.0 * power, 7);
            }
            // Les deux lames fendent le sol en X
            Vec3 cut = side.scale(struck == 0 ? 1 : -1).add(forward).normalize();
            gash(cut, strike() + struck * style.gap);
        }
        if (style == Style.SHADOW_CLAW && hit && lead && struck == 0 && time >= strike()) {
            // Le sol se couvre de sculk, l'ombre qui luit
            spread = new Spread(level, random, ground(aim()), girth(target) * 0.6 + 1.5 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, strike(), strike() + 0.8F, 0.07);
        }
        if (style == Style.AERIAL_ACE && hit && struck == 0 && time >= strike()) {
            // Le vent éclate autour de la cible : un anneau, puis des lames qui s'envolent
            Vec3 at = aim();
            Shake.at(at, 0.8);
            add(Bit.sprite(Ink.RING, at, 9, random).color(0xFFFFFF, 1).size(0.4 * power, 3.2 * power));
            for (int k = 0; k < 10; k++) {
                add(smoke(Look.WIND, at.add(anywhere(-0.5).scale(0.5 * power)), 16).speed(anywhere(-0.3).scale(0.25 * power)).size(0.3 * power, 0.8 * power));
            }
        }
        if (struck < style.strokes && time >= strike() + struck * style.gap) {
            struck++;
            double force = style.force * (style.strokes > 1 ? 0.8 : 1) * (style == Style.FURY_CUTTER ? 0.8 + 0.25 * struck : 1);
            if (hit) {
                impact(style.look, aim().add(0, struck == 2 ? 0.2 * target.getBbHeight() : 0, 0), force);
                if (finale != null && struck == style.strokes) {
                    finale.strike(aim(), time, 12);
                }
                if (style == Style.SLAM) {
                    dust(ground(aim()), 0.9 * power, 14);
                }
                if (style == Style.DRAGON_TAIL) {
                    // La cible est projetée
                    knock(0.45);
                    dust(ground(aim()), 0.8 * power, 12);
                }
                if (style == Style.METAL_CLAW || style == Style.IRON_TAIL) {
                    for (int i = 0; i < 14; i++) {
                        add(Bit.sprite(Ink.SPARK, aim(), random.nextInt(8, 16), random).speed(anywhere(-0.3).add(forward.scale(0.4)).scale(between(0.12, 0.28) * power)).fall(0.02, 0.92).color(i % 3 == 0 ? 0xFFFFFF : 0xFFC860, 1).size(0.3 * power, 0.06));
                    }
                }
            } else if (style.look != Look.NORMAL) {
                scatter(style.look, attacker.position().add(0, attacker.getBbHeight() * 0.5, 0).add(forward.scale(bulk)), 8, 0.16 * power, 0.12 * power);
            }
        }
        if ((style == Style.X_SCISSOR || style == Style.CROSS_POISON) && !burst && time >= strike() + style.gap + hold()) {
            // Le X éclate
            burst = true;
            if (hit) {
                impact(Look.BUG, aim(), 1.6);
            }
        }
        if (hit && style == Style.SLAM) {
            double squash = pulse(time, strike() - 0.02, 0.05, strike() + 0.3, 0.2);
            Nudge.swell(target, 0.22 * squash, -0.3 * squash);
        }
        if (style == Style.NIGHT_SLASH && time > charge - 0.2F && time < strike() + 0.35F) {
            // L'ombre l'entoure
            Vec3 feet = body(target, 0);
            double angle = between(0, Math.PI * 2);
            double far = girth(target) * between(0.6, 1.1);
            add(smoke(Look.DARK, feet.add(Math.cos(angle) * far, between(0.1, 1) * target.getBbHeight(), Math.sin(angle) * far), 18).speed(new Vec3(0, 0.02, 0)).whirl(feet, 0.08).size(0.5 * power, 1.1 * power));
        }
        if (style == Style.FALSE_SWIPE && hit && time > strike() + 0.15F && time < strike() + 0.6F) {
            // Il reste un souffle à la cible
            Vec3 away = anywhere(-0.3).scale(girth(target) * 0.7);
            add(Bit.sprite(Ink.SPARK, body(target, 0.6).add(away), 12, random).speed(new Vec3(0, 0.05, 0)).color(0xFFF2B0, 1).size(0.3 * power, 0.1));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (finale != null) {
            finale.draw(brush, time);
        }
        if (wake != null) {
            wake.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (gash != null) {
            gash.draw(brush, time);
        }
        if (wave != null) {
            wave.draw(brush, time);
        }
        if (crater != null && style != Style.IRON_TAIL) {
            crater.draw(brush, time);
        }
        Vec3 middle = hit ? body(target, 0.55) : body(target, 0.5).add(side.scale(target.getBbWidth() * 0.5 + 0.8));
        double size = style.size * power * 0.75 + target.getBbWidth() * 0.5;
        Vec3 at = brush.closer(middle, girth(target) * 0.9);
        if (style == Style.NIGHT_SLASH && hit) {
            // Un voile sombre sur la cible
            double dark = pulse(time, strike() - 0.1, 0.15, strike() + 0.4, 0.2);
            brush.color(0x1E1030, 0.6 * dark).sprite(Ink.PUFF, 1, brush.closer(middle, girth(target) * 0.6), girth(target) * 3, 0.3F);
        }
        for (int stroke = 0; stroke < style.strokes; stroke++) {
            double since = time - strike() - stroke * style.gap + 0.07;
            double to = ease(since / 0.13);
            double from = ease((since - 0.14 - hold()) / 0.22);
            if (style == Style.FALSE_SWIPE) {
                to *= 0.72;
            }
            if (since < 0 || to - from < 0.02) {
                continue;
            }
            double roll = roll(stroke);
            double grown = style == Style.FURY_CUTTER ? size * (1 + 0.22 * stroke) : size;
            for (int blade = 0; blade < style.blades; blade++) {
                // Les griffes sont côte à côte, en travers de l'entaille
                double beside = (blade - (style.blades - 1) / 2.0) * 0.3 * grown;
                Vec3 place = brush.slide(at, -Math.sin(roll) * beside, Math.cos(roll) * beside);
                double width = style.width * power * 0.75;
                brush.bright().color(style.look.glow, 0.7).cut(Ink.HALO, place, grown * 1.08, roll, from, to, width * 1.9, time * 2);
                brush.color(style.tint, 1).cut(style.ink, place, grown, roll, from, to, width, -time * 5);
                brush.color(0xFFFFFF, 1).cut(Ink.BEAM, place, grown, roll, from, to, width * 0.35, 0);
            }
            if (style == Style.FALSE_SWIPE && to > 0.7 && from < 0.6) {
                // L'entaille s'arrête net
                brush.bright().color(0xFFF2C8, 1 - from).sprite(Ink.FLASH, 0, brush.slide(at, Math.cos(roll) * grown * 0.2, Math.sin(roll) * grown * 0.2), 0.9 * power, time * 3);
            }
        }
        if ((style == Style.X_SCISSOR || style == Style.CROSS_POISON) && burst) {
            double done = (time - strike() - style.gap - hold()) / 0.3;
            if (done > 0 && done < 1) {
                brush.bright().color(style.tint, 1 - done).sprite(Ink.FLASH, 0, at, size * (0.8 + done), 0.78F);
            }
        }
        if (style == Style.LEAF_BLADE) {
            blade(brush, time);
        }
        if (style == Style.RAZOR_SHELL) {
            shell(brush, time);
        }
        if (style == Style.AERIAL_ACE && time > charge && time < strike() + 0.1F) {
            // Des traits de vitesse derrière lui
            Vec3 center = shown(attacker, 0.5, brush);
            for (int i = 0; i < 5; i++) {
                Vec3 start = center.add(side.scale((i - 2) * 0.22 * bulk)).add(0, ((i * 3) % 5 - 2) * 0.12 * attacker.getBbHeight(), 0);
                brush.bright().color(0xE8F8FF, 0.85).streak(Ink.BEAM, start, start.subtract(forward.scale((1.6 + 0.3 * (i % 2)) * breath)), 0.09 * breath);
            }
        }
        if (style == Style.IRON_TAIL) {
            ironTrail(brush, time);
        }
        if (style == Style.IRON_TAIL && time > 0.3F && time < strike()) {
            // Sa queue brille comme du métal
            Vec3 tail = locator("tail_tip", "tail");
            if (tail != null) {
                double grown = ease((time - 0.3) / (charge - 0.3));
                brush.bright().color(0xDCEBFF, 0.6 * grown).sprite(Ink.GLOW, 0, tail, 1.4 * grown * breath, 0);
                brush.color(0xFFFFFF, grown).sprite(Ink.FLASH, 0, tail, (0.5 + 0.15 * Math.sin(time * 20)) * grown * breath, time * 5);
            }
        }
        if ((style == Style.DRAGON_TAIL || style == Style.BREAKING_SWIPE) && time > 0.3F && time < strike()) {
            // Sa queue s'entoure de flammes de dragon
            Vec3 tail = locator("tail_tip", "tail");
            if (tail != null) {
                double grown = ease((time - 0.3) / (charge - 0.3));
                brush.bright().color(0x9A6CFF, 0.6 * grown).sprite(Ink.GLOW, 0, tail, 1.5 * grown * breath, 0);
                brush.color(0xFFFFFF, grown).crossed(Ink.DRAGON_FLAME, (int) (time * 16), tail.subtract(0, 0.2 * breath, 0), tail.add(0, 0.6 * breath * grown, 0), 0.6 * breath * grown, time * 3);
            }
        }
        if (style == Style.AQUA_TAIL && time > 0.3F && time < strike()) {
            Vec3 tail = locator("tail_tip", "tail");
            if (tail != null) {
                double grown = ease((time - 0.3) / (charge - 0.3));
                brush.bright().color(style.look.glow, 0.5 * grown).sprite(Ink.GLOW, 0, tail, 1.5 * grown * breath, 0);
                brush.color(0xFFFFFF, 0.9).bubble(Ink.STREAM, tail, 0.35 * grown * breath, 0.35 * grown * breath, 1, 2, time * 2);
            }
        }
    }

    /** Queue de Fer : les petits et moyens font un salto ; les géants s'abattent d'un grand coup penché. */
    private boolean flips() {
        return bulk < 1.8;
    }

    /** Queue de Fer : un salto en l'air, puis la queue s'abat sur la cible et le sol se soulève. */
    private void ironTail(float time) {
        if (time > charge && time < strike() + 0.1F) {
            // Il tourne sur lui-même, la tête en avant
            double done = Math.min(1, (time - charge) / (travel + 0.1));
            Nudge.tilt(attacker, side.reverse(), flips() ? 360 * ease(done) : 35 * Math.sin(Math.PI * done));
            Vec3 tail = locator("tail_tip", "tail");
            trail.addLast(tail != null ? tail : body(attacker, 0.5).subtract(forward.scale(bulk * 0.5)));
            if (trail.size() > 7) {
                trail.removeFirst();
            }
        } else if (!trail.isEmpty() && time > strike() + 0.25F) {
            trail.clear();
        }
        if (lead && time > charge && time < end()) {
            fr.cobblecopains.client.BattleCamera.showSky(breath * 0.9 + target.getBbHeight() + 1);
        }
        if (passed(strike())) {
            Vec3 ground = ground(hit ? aim() : placed(time, 0));
            double inner = (hit ? girth(target) * 0.5 : 0.3) + 0.15;
            crater = new Crater(level, random, ground, inner, inner + 1.5 * Math.min(1.4, power), 0.8, time, 0.45F);
            debris(ground, 8, 0.24 * power);
            Shake.at(ground, 1);
            add(new Mark(level, Ink.CRACK, null, ground, inner + 0.7 * power, 4, 80));
        }
    }

    /** Queue de Fer : la traînée d'acier derrière sa queue, et le cratère. */
    private void ironTrail(Brush brush, float time) {
        if (trail.size() >= 3) {
            Vec3[] path = trail.toArray(new Vec3[0]);
            double[] outer = new double[path.length];
            double[] inner = new double[path.length];
            double fade = 1 - ease((time - strike()) / 0.25);
            for (int i = 0; i < path.length; i++) {
                double part = (double) i / (path.length - 1);
                outer[i] = 0.22 * breath * part * fade + 0.005;
                inner[i] = outer[i] * 0.4;
            }
            brush.bright().color(0xB0C8E8, 0.7 * fade).tube(Ink.HALO, path, outer, 6, 1, 0);
            brush.color(0xFFFFFF, fade).tube(Ink.BEAM_CORE, path, inner, 5, 1, 0);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
    }

    /** Coqui-Lame : le coquillage brille, une lame d'eau en sort. */
    private void shell(Brush brush, float time) {
        double grown = pulse(time, 0.3, charge - 0.3, strike() + 0.12, 0.1);
        if (grown <= 0) {
            return;
        }
        Vec3 hand = hand();
        Vec3 tip = hand.add(0, 0.9 * breath * grown, 0).add(forward.scale(0.4 * breath * grown));
        brush.bright().color(Look.WATER.glow, 0.5 * grown).sprite(Ink.GLOW, 0, hand.lerp(tip, 0.4), 1.5 * breath * grown, 0);
        brush.color(0xFFFFFF, 0.9).tube(Ink.STREAM, new Vec3[]{hand, hand.lerp(tip, 0.5), tip}, new double[]{0.15 * breath * grown, 0.12 * breath * grown, 0.02}, 6, 0.8, -time * 6);
        brush.color(0xFFFFFF, 1).streak(Ink.BEAM, tip, hand, 0.05 * breath);
        // Le coquillage, une petite coque claire qui brille
        brush.color(0xE8F4FF, 0.9 * grown).bubble(Ink.BEAM_CORE, hand, 0.14 * breath, 0.1 * breath, grown, 2, time);
    }

    /** Lame Feuille : une grande feuille pousse le long du bras avant le coup. */
    private void blade(Brush brush, float time) {
        double grown = pulse(time, 0.3, charge - 0.3, strike() + 0.12, 0.1);
        if (grown <= 0) {
            return;
        }
        Vec3 hand = hand();
        Vec3 tip = hand.add(0, 1.1 * breath * grown, 0).add(forward.scale(0.3 * breath * grown));
        brush.bright().color(Look.GRASS.glow, 0.55 * grown).sprite(Ink.GLOW, 0, hand.lerp(tip, 0.5), 1.6 * breath * grown, 0);
        brush.color(0xFFFFFF, 1).crossed(Ink.LEAF, 0, hand, tip, 0.55 * breath * grown, time * 0.5);
        brush.color(0xE8FFD0, 0.9).streak(Ink.BEAM, tip, hand, 0.08 * breath);
    }
}
