package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** Ultralaser : toute la lumière autour de lui est aspirée dans sa bouche, puis un rayon énorme part, creuse le sol et explose sur la cible. Il doit ensuite reprendre son souffle.
 * Les vrais blocs du sol se soulèvent en tranchée sous le rayon, puis en cratère à l'explosion. */
final class HyperBeamAttack extends Attack {
    /** Les grands rayons : la forme d'Ultralaser, avec leurs couleurs. */
    enum Beam {
        HYPER_BEAM(Look.FIRE, 0xFF9A30, 0xFFE0A0, 0x1A0E04, 0xFFF0D0, true),
        /** Laser Infinik : un rayon rouge sombre, et il doit reprendre son souffle. */
        ETERNABEAM(Look.DRAGON, 0xFF2058, 0xFFA8C4, 0x200010, 0xFFD8E4, true),
        /** Canon Dynamax : un rayon rouge. */
        DYNAMAX_CANNON(Look.DRAGON, 0xFF3048, 0xFFB4BC, 0x200008, 0xFFDCE0, false),
        /** Draco Énergie : un rayon vert, plein de force. */
        DRAGON_ENERGY(Look.DRAGON, 0x58D868, 0xD4FFCC, 0x061808, 0xE8FFE4, false),
        /** Lumi-Éclat : un rayon de lumière bleue. */
        LUSTER_PURGE(Look.MAGIC, 0x6CA4FF, 0xE0ECFF, 0x060A1C, 0xECF2FF, false),
        /** Aéroblast : un rayon d'air argenté. */
        AEROBLAST(Look.WIND, 0x8CCCFF, 0xF4FAFF, 0x0A1018, 0xF4FAFF, false),
        /** Feu Sacré : un torrent de flammes dorées. */
        SACRED_FIRE(Look.FIRE, 0xFF6010, 0xFFD070, 0x200800, 0xFFE8C0, false),
        /** Hydrovapeur : un jet d'eau brûlante. */
        HYDRO_STEAM(Look.WATER, 0x3898FF, 0xD4EEFF, 0x041020, 0xE4F6FF, false),
        /** Électrotir : un rayon électrique. */
        ELECTRO_SHOT(Look.ELECTRIC, 0xFFD830, 0xFFF6C0, 0x141004, 0xFFFBE0, false),
        /** Laser Capricieux : un rayon violet de dragon. */
        FICKLE_BEAM(Look.DRAGON, 0xA070FF, 0xE4D8FF, 0x0E0820, 0xF0E8FF, false),
        /** Canon Blindé : un boulet de feu. */
        ARMOR_CANNON(Look.FIRE, 0xFF5020, 0xFFC090, 0x1E0600, 0xFFE0C8, false),
        /** Lumino-Impact : une lumière rose et étrange. */
        LUMINA_CRASH(Look.MAGIC, 0xFF80E0, 0xFFE0F8, 0x18061A, 0xFFF0FC, false),
        /** Laser Météore : un rayon venu des étoiles. */
        METEOR_BEAM(Look.ROCK, 0xC890FF, 0xF8E8FF, 0x0C0618, 0xF8F0FF, false),
        /** Laser d'Acier : un rayon d'acier argenté. */
        STEEL_BEAM(Look.STEEL, 0xC8D8F0, 0xF4F8FF, 0x0A0C10, 0xF4F8FF, false),
        /** Hydroblast : un énorme canon d'eau, et il doit reprendre son souffle. */
        HYDRO_CANNON(Look.WATER, 0x2888FF, 0xC8E8FF, 0x040C20, 0xE0F2FF, true),
        /** Rafale Feu : une énorme explosion de feu, et il doit reprendre son souffle. */
        BLAST_BURN(Look.FIRE, 0xFF4010, 0xFFC060, 0x200600, 0xFFE0B0, true),
        /** Hurle-Temps : un rayon bleu qui fige le temps, et il doit reprendre son souffle. */
        ROAR_OF_TIME(Look.DRAGON, 0x4AA8FF, 0xD0ECFF, 0x040C1C, 0xE8F6FF, true),
        /** Laser Prisme : un rayon de lumière blanche et violette, et il doit reprendre son souffle. */
        PRISMATIC_LASER(Look.MAGIC, 0xD890FF, 0xFFF0FF, 0x100818, 0xFFF8FF, true),
        /** Rayon Spectral : un rayon de lune violet. */
        MOONGEIST_BEAM(Look.GHOST, 0x8060FF, 0xE0D8FF, 0x08061A, 0xF0ECFF, false),
        /** Photo-Geyser : un jet de lumière dorée. */
        PHOTON_GEYSER(Look.MAGIC, 0xFFE060, 0xFFFBE0, 0x141004, 0xFFFDF0, false),
        /** Canon Floral : un rayon de fleurs roses. */
        FLEUR_CANNON(Look.PETAL, 0xFF78C0, 0xFFE0F2, 0x1A0610, 0xFFF0F8, false),
        /** Téra Explosion Stellaire : un rayon d'étoiles turquoise. */
        TERA_STARSTORM(Look.STAR, 0x80E8FF, 0xF4FCFF, 0x06101A, 0xF8FEFF, false),
        /** Lune Rouge : un rayon rouge sang. */
        BLOOD_MOON(Look.DARK, 0xE02838, 0xFFB0B8, 0x1C0204, 0xFFD8DC, false),
        /** Chlorofusion : un rayon vert qui lui coûte des forces. */
        CHLOROBLAST(Look.GRASS, 0x58E050, 0xE0FFD0, 0x061806, 0xECFFE4, false),
        /** Jugement : un rayon de lumière blanche et dorée. */
        JUDGMENT(Look.MAGIC, 0xFFF0B0, 0xFFFFF4, 0x141208, 0xFFFFF8, false),
        /** Fulmigraine : un éclair de lumière verte. */
        SEED_FLARE(Look.GRASS, 0x9CF060, 0xF0FFD8, 0x0A1804, 0xF4FFE8, false),
        /** Flamme Bleue : des flammes bleues. */
        BLUE_FLARE(Look.FIRE, 0x3080FF, 0xC0DCFF, 0x020A20, 0xE0ECFF, false),
        /** Feu Glacé : un souffle de glace blanche. */
        ICE_BURN(Look.ICE, 0x9CE0FF, 0xF0FCFF, 0x06101A, 0xF4FEFF, false),
        /** Attaque Z : Inferno Overdrive. */
        Z_FIRE(Look.FIRE, 0xFF6A20, 0xFFE8B0, 0x200800, 0xFFF4D8, false),
        /** Attaque Z : Hydro Vortex. */
        Z_WATER(Look.WATER, 0x3090FF, 0xD8F0FF, 0x021020, 0xE8F6FF, false),
        /** Attaque Z : Bloom Doom. */
        Z_GRASS(Look.GRASS, 0x70E040, 0xF0FFD0, 0x061404, 0xF4FFE0, false),
        /** Attaque Z : Gigavolt Havoc. */
        Z_ELECTRIC(Look.ELECTRIC, 0xFFD020, 0xFFF8C0, 0x14100A, 0xFFFCE0, false),
        /** Attaque Z : Shattered Psyche. */
        Z_PSYCHIC(Look.MAGIC, 0xFF60C0, 0xFFE0F4, 0x18041A, 0xFFF0FA, false),
        /** Attaque Z : Subzero Slammer. */
        Z_ICE(Look.ICE, 0x80D8FF, 0xF0FCFF, 0x04101A, 0xF4FEFF, false),
        /** Attaque Z : Devastating Drake. */
        Z_DRAGON(Look.DRAGON, 0x8050FF, 0xE8DCFF, 0x0C0418, 0xF0E8FF, false),
        /** Attaque Z : Black Hole Eclipse. */
        Z_DARK(Look.DARK, 0x7030C0, 0xD8B8FF, 0x08020E, 0xE8D8FF, false),
        /** Attaque Z : Never-Ending Nightmare. */
        Z_GHOST(Look.GHOST, 0x6A50F0, 0xD8D0FF, 0x08041A, 0xECE8FF, false),
        /** Attaque Z : Acid Downpour. */
        Z_POISON(Look.POISON, 0xA040E0, 0xECD0FF, 0x0E0414, 0xF4E8FF, false),
        /** Attaque Z : Savage Spin-Out. */
        Z_BUG(Look.BUG, 0xA8E030, 0xF0FFC8, 0x0C1404, 0xF8FFE0, false),
        /** Attaque Z : Twinkle Tackle. */
        Z_FAIRY(Look.PETAL, 0xFF80C8, 0xFFE8F6, 0x180410, 0xFFF4FA, false);

        private final Look look;
        private final int main;
        private final int pale;
        private final int dim;
        private final int flash;
        /** Il doit reprendre son souffle ensuite. */
        private final boolean recharge;

        Beam(Look look, int main, int pale, int dim, int flash, boolean recharge) {
            this.look = look;
            this.main = main;
            this.pale = pale;
            this.dim = dim;
            this.flash = flash;
            this.recharge = recharge;
        }
    }

    /** Combien de temps le rayon reste. */
    private static final float LAST = 1.1F;
    private static final float AFTER = 1.3F;
    private static final int RINGS = 6;

    private final Beam palette;
    private final Vec3 end;
    /** Les traces de brûlure déjà posées le long du rayon. */
    private int burnt;
    private boolean blown;
    /** Les blocs soulevés sous le rayon, puis le cratère de l'explosion. */
    private final Crater trench = new Crater();
    private Crater crater;
    /** Autour du cratère, le sol prend la couleur du rayon : fleurs, glace, ombre, gemmes, feu. */
    private final Garden garden = new Garden();
    private Spread spread;

    HyperBeamAttack(Setup setup) {
        this(setup, Beam.HYPER_BEAM);
    }

    HyperBeamAttack(Setup setup, Beam beam) {
        super(setup);
        this.palette = beam;
        this.end = hit ? body(target, 0.5) : aim();
        if (lead) {
            dig();
        }
    }

    /** La tranchée : de chaque côté du rayon, les blocs se soulèvent quand il passe au-dessus. */
    private void dig() {
        Vec3 mouth = mouth();
        Vec3 start = body(attacker, 0).add(forward.scale(girth(attacker) * 0.6 + 0.3));
        Vec3 stop = ground(end);
        int count = Math.max(2, (int) (start.distanceTo(stop) / 0.7));
        double strength = Math.min(1.3, power);
        for (int i = 0; i < count; i++) {
            double part = (i + 0.5) / count;
            Vec3 above = mouth.lerp(end, part);
            Vec3 spot = start.lerp(stop, part);
            if (above.y - groundBelow(level, above.add(0, 0.5, 0)) > 3) {
                continue;
            }
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s);
                float born = fire() + travel * (float) part;
                trench.heave(level, random, spot.add(out.scale(between(0.4, 0.9) * strength)), out, between(0.15, 0.35) * strength, between(15, 30), born, stop() + 0.15F);
            }
        }
    }

    private float fire() {
        return charge;
    }

    private float arrive() {
        return charge + travel;
    }

    /** Le sol autour du cratère prend la couleur du rayon. */
    private void scorch(Vec3 ground, double outer, float time) {
        double wide = outer + 1.0;
        float gone = end() - 0.3F;
        switch (palette.look) {
            case GRASS -> garden.sprout(level, random, ground, outer * 0.8, wide + 0.5, 14, Garden.MEADOW, 1.0 * Math.min(1.4, power), time + 0.1F, 0.5F, gone);
            case ICE -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, time, gone, 0.08);
            case POISON -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, time, gone, 0.08);
            case DARK, GHOST -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, gone, 0.08).thin(random, 0.8);
            case MAGIC -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState()}, time, gone, 0.08).thin(random, 0.55);
            case PETAL -> spread = new Spread(level, random, ground, wide, Spread.petals(), time, gone, 0.07).thin(random, 0.7).above();
            case ROCK -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState(), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()}, time, gone, 0.08).thin(random, 0.45);
            case FIRE -> fires(Ink.FLAME, ground, wide, 14);
            case DRAGON -> fires(Ink.DRAGON_FLAME, ground, wide, 12);
            default -> { }
        }
    }

    /** La fin du rayon : la grande explosion. */
    private float stop() {
        return arrive() + LAST;
    }

    @Override
    protected float end() {
        return stop() + AFTER;
    }

    /** L'épaisseur du rayon : il s'amincit avant de s'éteindre. */
    private double thick(float time) {
        return pulse(time, fire(), 0.06, stop(), 0.25);
    }

    @Override
    protected void tick(float time) {
        Vec3 mouth = mouth();
        if (lead && time > 0.1F && time < fire()) {
            // La lumière autour de lui est aspirée
            for (int i = 0; i < 3; i++) {
                Vec3 from = mouth.add(anywhere(-0.4).scale(between(1.4, 2.8) * breath));
                add(Bit.sprite(Ink.SPARK, from, 9, random).speed(mouth.subtract(from).scale(1 / 9.0)).color(i == 0 ? 0xFFFFFF : palette.main, 1).size(0.32 * breath, 0.06 * breath));
            }
            if (random.nextInt(2) == 0) {
                Vec3 feet = body(attacker, 0).add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(1.5, 2.5) * breath));
                add(smoke(Look.NORMAL, feet.add(0, 0.1, 0), 12).speed(body(attacker, 0).subtract(feet).scale(1 / 14.0).add(0, 0.02, 0)).size(0.5 * breath, 0.2 * breath));
            }
        }
        if (time > fire() - 0.4F && time < stop()) {
            // Il tremble de toute sa force, et le rayon le repousse
            Vec3 shake = side.scale(((int) (time * 20) % 2 == 0 ? 1 : -1) * 0.02 * breath);
            Nudge.move(attacker, time < fire() ? shake : shake.add(forward.scale(-0.22 * breath * thick(time))));
        }
        if (time >= fire() && time < stop()) {
            double reached = Math.min(1, (time - fire()) / Math.max(travel, 0.05));
            int count = (int) (mouth.distanceTo(end) / 0.8);
            // Le sol brûle sous le rayon, à mesure qu'il avance
            while (burnt < count * reached) {
                Vec3 at = mouth.lerp(end, (burnt + 0.5) / count);
                Vec3 below = new Vec3(at.x, groundBelow(level, at.add(0, 0.5, 0)), at.z);
                if (at.y - below.y < 3 && palette.look.mark != null) {
                    add(new Mark(level, palette.look.mark, palette.look.embers, below, 0.45 * power, 3, 120));
                }
                burnt++;
            }
            if (lead && (int) (time * 20) % 3 == 0) {
                Shake.at(end, 0.5);
            }
            if (time >= arrive()) {
                if (hit) {
                    shiver(0.06);
                }
                if (random.nextInt(2) == 0) {
                    burst(end.add(anywhere(-1).scale(0.4 * power)), palette.main, 0.6 * power);
                }
                for (int i = 0; i < 3; i++) {
                    add(Bit.sprite(Ink.SPARK, end, random.nextInt(8, 16), random).speed(anywhere(-0.3).scale(between(0.15, 0.35) * power)).fall(0.02, 0.92).color(i == 0 ? 0xFFFFFF : palette.main, 1).size(0.3 * power, 0.05));
                }
                if (random.nextInt(3) == 0) {
                    add(smoke(palette.look, end.add(anywhere(0).scale(0.6 * power)), random.nextInt(16, 26)).speed(new Vec3(0, between(0.04, 0.08), 0)).fall(-0.001, 0.96).size(0.5 * power, 1.3 * power));
                }
            }
        }
        if (!blown && time >= stop()) {
            blown = true;
            Vec3 ground = ground(end);
            if (lead) {
                double inner = (hit ? girth(target) * 0.5 : 0.3) + 0.3;
                crater = new Crater(level, random, ground, inner, inner + 2.4 * Math.min(1.5, power), 1.2, time, 0.8F);
                if (palette != Beam.HYPER_BEAM) {
                    scorch(ground, inner + 2.4 * Math.min(1.5, power), time);
                }
            }
            Shake.at(end, hit ? 2.6 : 1.8);
            knock(0.4);
            add(Bit.sprite(Ink.FLASH, end, 7, random).color(0xFFFFFF, 1).size(3 * power, 0.6));
            if (palette.look.mark != null) {
                add(new Mark(level, palette.look.mark, palette.look.embers, ground, 1.8 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 120));
            }
            debris(ground, 22, 0.38 * power);
            dust(ground, 2 * power, 20);
            for (int i = 0; i < 10; i++) {
                add(smoke(palette.look, end.add(anywhere(-0.3).scale(0.5 * power)), random.nextInt(24, 40)).speed(anywhere(0.2).scale(between(0.04, 0.12) * power).add(0, 0.05, 0)).fall(-0.002, 0.95).size(0.7 * power, 1.9 * power));
            }
        }
        if (lead && palette.recharge && time > stop() + 0.1F && time < end() - 0.3F && random.nextInt(3) == 0) {
            // Il reprend son souffle
            add(Bit.sprite(Ink.PUFF, mouth.add(anywhere(0).scale(0.15)), random.nextInt(12, 20), random).speed(new Vec3(0, 0.04, 0).add(forward.scale(0.02))).color(0xF0F0F0, 0.7).lit().size(0.2 * breath, 0.5 * breath));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (palette.name().startsWith("Z_")) {
            zPower(brush, time);
        }
        trench.draw(brush, time);
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        double beam = thick(time);
        double blast = pulse(time, stop() - 0.02, 0.03, stop() + 0.35, 0.25);
        dim(brush, palette.dim, 0.45 * pulse(time, 0.1, 0.6, end(), 0.6) * (1 - 0.35 * Math.max(beam, blast)));
        flash(brush, palette.flash, 0.25 * pulse(time, fire() - 0.02, 0.03, fire() + 0.15, 0.1) + 0.35 * blast);
        Vec3 mouth = brush.closer(mouth(), 0.1);
        gather(brush, time, mouth);
        if (beam > 0) {
            double reached = ease((time - fire()) / Math.max(travel, 0.05));
            Vec3 front = mouth.lerp(end, reached);
            Vec3[] path = new Vec3[6];
            for (int i = 0; i < path.length; i++) {
                path[i] = mouth.lerp(front, (double) i / (path.length - 1));
            }
            double wobble = 1 + 0.08 * Math.sin(time * 47);
            brush.bright().color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, path, taper(0.2 * power * beam * wobble), 8, 1, 0);
            brush.color(palette.main, 0.9 * beam).tube(Ink.HALO, path, taper(0.42 * power * wobble), 10, 1, 0);
            brush.color(palette.pale, 0.35 * beam).tube(Ink.HALO, path, taper(0.75 * power), 12, 1, 0);
            // Des anneaux filent le long du rayon
            Vec3 axis = front.subtract(mouth);
            if (axis.lengthSqr() > 0.01) {
                Vec3 a = Brush.across(axis);
                Vec3 b = a.cross(axis.normalize());
                for (int k = 0; k < RINGS; k++) {
                    double along = ((time * 2.4 + (double) k / RINGS) % 1);
                    brush.color(palette.pale, 0.75 * beam * Math.sin(Math.PI * along)).hoop(Ink.HALO, mouth.lerp(front, along), a, b, 0.6 * power * beam * Math.min(1, along * 4), 0.04 * power, 1, 0);
                }
            }
            brush.color(palette.main, 0.8 * beam).sprite(Ink.GLOW, 0, mouth, 2.2 * breath, 0);
            if (time > arrive()) {
                Vec3 hitAt = brush.closer(end, 0.4);
                double swell = 1 + 0.15 * Math.sin(time * 31);
                brush.color(palette.main, 0.85 * beam).sprite(Ink.GLOW, 0, hitAt, 3.6 * power * swell, 0);
                brush.color(0xFFFFFF, beam).sprite(Ink.FLASH, 0, hitAt, 1.6 * power * swell, time * 9);
                brush.color(palette.pale, 0.4 * beam).bubble(Ink.HALO, end, 1.1 * power * swell, 1.1 * power * swell, 1, 4, time * 4);
            }
        }
        if (time > stop()) {
            // La grande explosion
            float since = time - stop();
            double grown = ease(since / 0.5);
            double fading = pulse(since, 0, 0.03, AFTER - 0.2, 0.6);
            brush.bright().color(palette.main, 0.5 * fading).bubble(Ink.HALO, end, power * (0.7 + 1.5 * grown), power * (0.5 + 1.2 * grown), 1, 4, time * 2);
            brush.color(0xFFF4E0, 0.8 * blast).sprite(Ink.GLOW, 0, brush.closer(end, 0.5), 6 * power, 0);
            shockwave(brush, ground(end), since / 0.55, 5 * power, palette.pale);
        }
    }

    /** La lumière se rassemble dans sa bouche : une boule qui grossit, des anneaux qui se referment. */
    private void gather(Brush brush, float time, Vec3 mouth) {
        double charging = pulse(time, 0.1, fire() - 0.1, fire() + 0.15, 0.1);
        if (!lead || charging <= 0) {
            return;
        }
        double size = ease((time - 0.1) / (fire() - 0.1));
        brush.bright().color(palette.main, 0.7 * charging).sprite(Ink.GLOW, 0, mouth, (0.6 + 1.8 * size) * breath, 0);
        brush.color(0xFFFFFF, charging).bubble(Ink.BEAM_CORE, mouth, (0.06 + 0.22 * size) * breath, (0.06 + 0.22 * size) * breath, 1, 2, time * 4);
        brush.color(0xFFFFFF, charging).sprite(Ink.FLASH, 0, mouth, (0.4 + 0.6 * size) * breath, time * 7);
        Vec3 a = side;
        Vec3 b = new Vec3(0, 1, 0);
        for (int k = 0; k < 2; k++) {
            double closing = (time * 3 + k * 0.5) % 1;
            brush.color(palette.pale, 0.7 * charging * closing).hoop(Ink.HALO, mouth, a, b, (1.5 - 1.2 * closing) * breath, 0.04 * breath, 1, 0);
        }
    }

    /** Fin à sa bouche, pour ne pas le cacher, puis de pleine taille. */
    private static double[] taper(double radius) {
        double[] around = new double[6];
        Arrays.fill(around, radius);
        around[0] = radius * 0.35;
        around[1] = radius * 0.8;
        return around;
    }
}
