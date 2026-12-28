package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Les jets, les souffles et les rayons : une boule gonfle, puis un flot continu frappe la cible. */
final class StreamAttack extends Attack {
    private static final int STEPS = 22;
    /** Détrempage : combien de temps la cible reste trempée. */
    private static final float DRENCH = 0.8F;

    enum Style {
        WATER_GUN(Look.WATER, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, 0.17, 0.65, 0.05, 0.85F, 1),
        HYDRO_PUMP(Look.WATER, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, 0.3, 0.5, 0.01, 1.2F, 1.6),
        FLAMETHROWER(Look.FIRE, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, 0.2, 2, 0.01, 1.2F, 1.4),
        /** Tout son feu d'un coup : il fume encore après. */
        OVERHEAT(Look.FIRE, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, 0.36, 1.7, 0, 1.3F, 2.4),
        DRAGON_BREATH(Look.DRAGON, Ink.DRAGON_CORE, Ink.DRAGON_STREAM, 0xFFFFFF, 0.2, 1.8, 0.01, 1, 1.3),
        FLASH_CANNON(Look.STEEL, Ink.BEAM_CORE, Ink.BEAM, 0x8CB8F4, 0.26, 0.4, 0, 0.8F, 1.4),
        /** Miroi-Tir : un rayon d'acier brillant comme un miroir. */
        /** Souffle Glacé : un souffle froid, plein de givre. */
        FROST_BREATH(Look.ICE, Ink.STREAM_CORE, Ink.STREAM, 0xD8F4FF, 0.2, 1.6, 0.01, 1, 1.2),
        /** Rayon Simple : un rayon blanc et doux. */
        SIMPLE_BEAM(Look.NORMAL, Ink.BEAM_CORE, Ink.BEAM, 0xFFF4D0, 0.18, 0.3, 0, 0.9F, 1.2),
        /** Rayon Signal : un rayon vert qui clignote. */
        SIGNAL_BEAM(Look.BUG, Ink.BEAM_CORE, Ink.BEAM, 0xD8FF90, 0.18, 0.3, 0, 0.9F, 1.3),
        /** Téra Explosion : un rayon de lumière cristalline. */
        TERA_BLAST(Look.STAR, Ink.BEAM_CORE, Ink.BEAM, 0xC8F4FF, 0.2, 0.3, 0, 0.95F, 1.4),
        /** Eau Revigorante : un jet d'eau glacée. */
        CHILLING_WATER(Look.WATER, Ink.STREAM_CORE, Ink.STREAM, 0xE0F6FF, 0.17, 0.65, 0.05, 0.85F, 1),
        /** Matcha Gotcha : un jet de thé vert, qui brûle. */
        MATCHA_GOTCHA(Look.GRASS, Ink.STREAM_CORE, Ink.STREAM, 0xD0F0A8, 0.24, 0.55, 0.03, 1.0F, 1.4),
        /** Ébullilave : un jet d'eau brûlante, qui fume. */
        SCALD(Look.WATER, Ink.STREAM_CORE, Ink.STREAM, 0xFFE8D8, 0.2, 0.6, 0.04, 0.9F, 1.2),
        /** Double Laser : deux rayons roses, l'un après l'autre. */
        TWIN_BEAM(Look.MAGIC, Ink.BEAM_CORE, Ink.BEAM, 0xFF90E0, 0.16, 0.3, 0, 0.9F, 1.2),
        MIRROR_SHOT(Look.STEEL, Ink.BEAM_CORE, Ink.BEAM, 0xE4EEFF, 0.2, 0.3, 0, 0.8F, 1.3),
        SOLAR_BEAM(Look.GRASS, Ink.BEAM_CORE, Ink.BEAM, 0xE8FFA0, 0.4, 0.4, 0, 1.15F, 2),
        /** Détrempage : un jet en cloche qui trempe la cible. Elle devient de type Eau. */
        SOAK(Look.WATER, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, 0.18, 1.3, 0.28, 0.9F, 0.6),
        /** Rafale Psy : un rayon rose, entouré d'anneaux de toutes les couleurs. */
        PSYBEAM(Look.MAGIC, Ink.BEAM_CORE, Ink.BEAM, 0xFF90E0, 0.2, 0.3, 0, 0.9F, 1.3),
        /** Feu Ensorcelé : un feu rose, semé d'étoiles. */
        MYSTICAL_FIRE(Look.FIRE, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFF84F0, 0.2, 1.6, 0.05, 1, 1.3),
        /** Calcination : un souffle de feu large et court, qui brûle ce que la cible tient. */
        INCINERATE(Look.FIRE, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, 0.24, 2.8, 0.02, 0.8F, 1.3),
        /** Vibrobscur : un flot sombre, entouré d'anneaux noirs et violets. */
        DARK_PULSE(Look.DARK, Ink.BEAM_CORE, Ink.DARK_STREAM, 0x8050C0, 0.22, 0.6, 0, 0.9F, 1.4),
        /** Ombre Nocturne : un flot d'ombre semé de flammes de spectre. */
        NIGHT_SHADE(Look.GHOST, Ink.BEAM_CORE, Ink.DARK_STREAM, 0xB090FF, 0.18, 0.4, 0, 0.9F, 1.2),
        /** Draco-Choc : une onde de dragon qui jaillit de sa bouche, entourée d'anneaux violets. */
        DRAGON_PULSE(Look.DRAGON, Ink.DRAGON_CORE, Ink.DRAGON_STREAM, 0xFFFFFF, 0.26, 0.9, 0, 1F, 1.5),
        /** Rayon Gemme : trois gemmes brillent devant lui, un rayon sort de chacune. */
        POWER_GEM(Look.ROCK, Ink.BEAM_CORE, Ink.BEAM, 0xFF70B8, 0.1, 0.4, 0, 0.9F, 1.4),
        /** Onde Boréale : un rayon froid, entouré d'anneaux aux couleurs de l'arc-en-ciel. */
        AURORA_BEAM(Look.ICE, Ink.BEAM_CORE, Ink.BEAM, 0x70D8FF, 0.18, 0.4, 0, 0.9F, 1.3),
        /** Rayon Chargé : un rayon jaune plein d'éclairs. */
        CHARGE_BEAM(Look.ELECTRIC, Ink.BEAM_CORE, Ink.BEAM, 0xFFE860, 0.18, 0.3, 0, 0.9F, 1.3),
        /** Laser Glace : un rayon bleu, et la glace prend où il touche. */
        ICE_BEAM(Look.ICE, Ink.BEAM_CORE, Ink.BEAM, 0x50C0FF, 0.2, 0.3, 0, 1F, 1.5),
        /** Regard Glaçant : deux rayons fins sortent de ses yeux. */
        FREEZING_GLARE(Look.ICE, Ink.BEAM_CORE, Ink.BEAM, 0xD070FF, 0.09, 0.4, 0, 0.9F, 1.5),
        /** Onde Originelle : six rayons bleus partent d'un cercle au-dessus de lui. */
        ORIGIN_PULSE(Look.WATER, Ink.BEAM_CORE, Ink.BEAM, 0x3088FF, 0.13, 0.4, 0, 1.1F, 2),
        /** Flamme Ultime : il brûle tout son feu d'un coup, il ne lui en reste plus. */
        BURN_UP(Look.FIRE, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, 0.42, 1.8, 0, 1.3F, 2.6);

        private final Look look;
        private final Ink core;
        private final Ink jacket;
        private final int tint;
        private final double radius;
        /** De combien il s'élargit en chemin. */
        private final double widening;
        /** La hauteur de sa courbe, en part de la distance. */
        private final double arch;
        /** Combien de temps il sort. */
        private final float duration;
        private final double force;

        Style(Look look, Ink core, Ink jacket, int tint, double radius, double widening, double arch, float duration, double force) {
            this.look = look;
            this.core = core;
            this.jacket = jacket;
            this.tint = tint;
            this.radius = radius;
            this.widening = widening;
            this.arch = arch;
            this.duration = duration;
            this.force = force;
        }

        /** Un rayon de lumière va tout droit et ne coule pas. */
        private boolean beam() {
            return jacket == Ink.BEAM;
        }

        /** Grand spectacle : le monde change de teinte, et le choc fend le sol. */
        private boolean grand() {
            return this == OVERHEAT || this == SOLAR_BEAM || this == ORIGIN_PULSE || this == HYDRO_PUMP;
        }

        /** Teinte du monde, lueur des fissures et pâleur du choc, pour le grand spectacle. */
        private int[] spectacle() {
            return switch (this) {
                case OVERHEAT -> new int[] {0x1E0800, 0xFF8030, 0xFFE0B0};
                case SOLAR_BEAM -> new int[] {0x0A1404, 0xC8FF60, 0xF8FFD0};
                case HYDRO_PUMP -> new int[] {0x021020, 0x50B8FF, 0xE0F4FF};
                default -> new int[] {0x020818, 0x3088FF, 0xD8ECFF};
            };
        }

        /** Un feu si fort qu'il fume encore après. */
        private boolean hot() {
            return this == OVERHEAT || this == BURN_UP;
        }

        /** La glace prend où il touche. */
        private boolean freezes() {
            return this == ICE_BEAM || this == FREEZING_GLARE;
        }
    }

    private final Style style;
    private List<Vec3> from = List.of();
    private Vec3 to;
    private boolean touched;
    /** Le temps que le grand choc se calme. */
    private static final float AFTER = 0.9F;
    private List<Vec3[]> struck = List.of();
    private Vec3 hitGround;
    private float now;
    private float struckAt = -1;
    /** Vibrobscur : l'ombre gagne le sol sous la cible. */
    private Spread spread;
    /** Luminocanon : le cratère que creuse le rayon d'acier. */
    private Crater crater;

    StreamAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    @Override
    protected void sounds() {
        chargeSound();
        if (voice.has("stream")) {
            if (passed(charge)) {
                // Le jet gronde tant qu'il coule, et son bruit avance de la bouche à la cible
                Vec3 from = mouth();
                voice.follow("stream", () -> from.lerp(body(target, 0.5), head(now())), style.duration + travel, true, 0.9F);
            }
        } else {
            travelSound();
        }
        if (passed(charge + travel)) {
            landSound(body(target, 0.5));
        }
    }

    @Override
    protected float end() {
        return charge + style.duration + travel + (style == Style.SOAK && hit ? DRENCH : 0) + (style.grand() ? AFTER : 0) + ((style == Style.DARK_PULSE || style == Style.SCALD || style == Style.FLASH_CANNON || style == Style.DRAGON_PULSE) && hit ? 0.5F : 0) + (reacts() && hit ? 0.6F : 0);
    }

    /** Les jets et rayons qui changent aussi le sol où ils frappent. */
    private boolean reacts() {
        return switch (style) {
            case FREEZING_GLARE, AURORA_BEAM, CHILLING_WATER, FROST_BREATH, MATCHA_GOTCHA, PSYBEAM, POWER_GEM, NIGHT_SHADE,
                 CHARGE_BEAM, TERA_BLAST, MIRROR_SHOT, SIGNAL_BEAM, TWIN_BEAM, MYSTICAL_FIRE, INCINERATE -> true;
            default -> false;
        };
    }

    /** Le sol a déjà réagi. */
    private boolean reacted;

    private final Garden garden = new Garden();

    /** D'où part le flot : les deux canons de Tortank, la fleur de Florizarre, ou la bouche. */
    private List<Vec3> muzzles() {
        if (style == Style.POWER_GEM) {
            // Un triangle de gemmes
            Vec3 front = body(attacker, 0.6).add(forward.scale(girth(attacker) + 0.35 * breath));
            double far = 0.45 * breath;
            return List.of(front.add(0, far, 0), front.add(side.scale(far)).add(0, -0.5 * far, 0), front.add(side.scale(-far)).add(0, -0.5 * far, 0));
        }
        if (style == Style.FREEZING_GLARE) {
            Vec3 face = mouth().add(0, 0.16 * breath, 0);
            return List.of(face.add(side.scale(0.13 * breath)), face.add(side.scale(-0.13 * breath)));
        }
        if (style == Style.ORIGIN_PULSE) {
            Vec3 middle = body(attacker, 1).add(0, 0.5 * breath, 0);
            List<Vec3> ring = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3 + 0.5;
                ring.add(middle.add(side.scale(Math.cos(angle) * 0.9 * breath)).add(0, Math.sin(angle) * 0.6 * breath, 0));
            }
            return ring;
        }
        if (style == Style.SOLAR_BEAM) {
            return List.of(top().add(0, 0.1 * breath, 0));
        }
        if (style == Style.HYDRO_PUMP || style == Style.FLASH_CANNON) {
            List<Vec3> cannons = new ArrayList<>();
            for (String name : new String[]{"cannon1", "cannon2"}) {
                Vec3 cannon = locator(name);
                if (cannon != null) {
                    cannons.add(cannon);
                }
            }
            if (cannons.size() == 2) {
                return cannons;
            }
        }
        return List.of(mouth());
    }

    /** Un point du flot, entre 0 et 1. */
    private Vec3 at(Vec3 start, double done) {
        return start.lerp(to, done).add(0, 4 * done * (1 - done) * start.distanceTo(to) * style.arch, 0);
    }

    /** Jusqu'où le flot est allé, de 0 à 1. */
    private double head(float time) {
        return Mth.clamp((time - charge) / travel, 0, 1);
    }

    /** D'où il part encore : 0 tant que la bouche crache. */
    private double tail(float time) {
        return Mth.clamp((time - charge - style.duration) / travel, 0, 1);
    }

    @Override
    protected void tick(float time) {
        now = time;
        if (style == Style.SCALD && hit && lead && spread == null && time > charge + travel) {
            // L'eau bouillante détrempe le sol : il devient de la boue
            spread = new Spread(level, random, ground(aim()), girth(target) * 0.6 + 1.5 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, charge + travel, charge + travel + style.duration + 0.25F, 0.07);
        }
        if (style == Style.SCALD && spread != null && time < charge + travel + style.duration + 0.5F && random.nextInt(2) == 0) {
            // La vapeur monte de la boue
            Vec3 spot = ground(aim()).add(anywhere(-1).multiply(1, 0, 1).scale(girth(target) * 0.6 + 1.2 * power));
            add(smoke(Look.WIND, spot, random.nextInt(18, 28)).speed(new Vec3(0, between(0.03, 0.06), 0)).color(0xFFFFFF, 0.55).size(0.3 * power, 1.0 * power));
        }
        if (style == Style.FLASH_CANNON && hit && lead && crater == null && time > charge + travel) {
            // Le rayon d'acier creuse le sol sous la cible
            Vec3 floor = ground(aim());
            double inner = girth(target) * 0.5 + 0.2;
            crater = new Crater(level, random, floor, inner, inner + 1.8 * Math.min(1.4, power), 0.9, charge + travel, style.duration + 0.2F);
            add(new Mark(level, Ink.CRACK, null, floor, inner + 0.8 * power, 4, 80));
            Shake.at(aim(), 0.8);
        }
        if (style == Style.DRAGON_PULSE && hit && lead && crater == null && time > charge + travel) {
            // Le souffle du dragon creuse le sol et y laisse des flammes violettes
            Vec3 floor = ground(aim());
            double inner = girth(target) * 0.5 + 0.2;
            crater = new Crater(level, random, floor, inner, inner + 1.7 * Math.min(1.4, power), 0.8, charge + travel, style.duration + 0.2F);
            fires(Ink.DRAGON_FLAME, floor, inner + 1.2 * power, 9);
            Shake.at(aim(), 0.7);
        }
        if (style == Style.DARK_PULSE && hit && lead && spread == null && time > charge + travel) {
            // Le sol se couvre de sculk, l'ombre qui luit
            spread = new Spread(level, random, ground(aim()), girth(target) * 0.6 + 1.8 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, charge + travel, charge + travel + style.duration + 0.1F, 0.08);
        }
        if (reacts() && hit && lead && !reacted && time > charge + travel) {
            reacted = true;
            react();
        }
        boolean water = style.look == Look.WATER;
        if (time > 0.25F && time < charge) {
            for (Vec3 muzzle : muzzles()) {
                if (style.beam()) {
                    Vec3 away = anywhere(-0.6).scale(between(0.9, 1.8) * breath);
                    add(Bit.sprite(Ink.SPARK, muzzle.add(away), 9, random).speed(away.scale(-1 / 9.5)).color(style.tint, 1).size(0.32 * breath, 0.14 * breath));
                } else {
                    gather(style.look, muzzle, breath);
                }
            }
        }
        if (style.hot()) {
            Vec3 feet = body(attacker, 0);
            double angle = between(0, Math.PI * 2);
            double far = girth(attacker) * 0.9;
            Vec3 spot = feet.add(Math.cos(angle) * far, between(0, 0.7) * attacker.getBbHeight(), Math.sin(angle) * far);
            if (time < charge) {
                Shake.at(feet, 0.35);
                add(puff(Look.FIRE, spot, 12).speed(new Vec3(0, 0.1, 0)).whirl(feet, 0.3).size(0.6 * breath, 0.15));
            } else if (time > charge + style.duration * 0.6F && time < end()) {
                add(smoke(Look.FIRE, spot, 22).speed(new Vec3(0, 0.07, 0)).size(0.35 * breath, 0.9 * breath));
            }
        }
        if (time < charge || time >= end()) {
            return;
        }
        if (tail(time) >= 1) {
            drench();
            return;
        }
        // La bouche bouge avec l'animation : le flot la suit
        from = muzzles();
        to = aim();
        for (Vec3 muzzle : from) {
            if (tail(time) == 0) {
                for (int i = 0; i < 2; i++) {
                    add(puff(style.look, muzzle, 7).speed(forward.scale(between(0.1, 0.2)).add(anywhere(-1).scale(0.05))).fall(0.005, 0.85).size(0.25 * power, 0.5 * power));
                }
            }
            Vec3 drop = at(muzzle, between(tail(time), head(time)));
            if (water) {
                // Quelques gouttes tombent du jet
                add(shard(Look.WATER, drop, 16).speed(forward.scale(0.1).add(anywhere(-0.5).scale(0.05))).fall(0.04, 0.98).floor(groundBelow(level, drop) + 0.04).size(0.11 * power, 0.06));
            } else if (style.look.shines()) {
                // Des flammes débordent du souffle
                for (int i = 0; i < 4; i++) {
                    double done = between(tail(time), head(time));
                    double wide = style.radius * power * (0.6 + style.widening * done);
                    add(puff(style.look, at(muzzle, done).add(anywhere(-1).scale(wide * 0.7)), 9).speed(forward.scale(0.22).add(0, 0.02, 0)).size(wide * 1.5, wide * 0.5));
                }
            } else {
                add(Bit.sprite(Ink.SPARK, drop.add(anywhere(-1).scale(style.radius * power)), 12, random).speed(anywhere(-1).scale(0.06)).color(style.tint, 1).size(0.3 * power, 0.1));
            }
        }
        if (head(time) >= 1) {
            splash(water);
        }
    }

    /** Détrempage : l'eau dégouline de la cible. */
    private void drench() {
        Vec3 floor = ground(to);
        for (int i = 0; i < 2; i++) {
            Vec3 drip = body(target, between(0.3, 1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(target) * 0.6));
            add(shard(Look.WATER, drip, 18).speed(new Vec3(0, -0.02, 0)).fall(0.03, 0.98).floor(floor.y + 0.04).size(0.1 * power, 0.06));
        }
    }

    /** Le sol réagit au coup : glace, herbe, blocs qui lévitent, gemmes, ombre, feu. */
    private void react() {
        Vec3 floor = ground(aim());
        float at = charge + travel;
        float gone = at + style.duration + 0.45F;
        double wide = girth(target) * 0.6 + 1.6 * Math.min(1.4, power);
        double inner = girth(target) * 0.5 + 0.2;
        switch (style) {
            // La glace prend vraiment le sol
            case FREEZING_GLARE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, at, gone, 0.07);
            case AURORA_BEAM, FROST_BREATH -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState()}, at, gone, 0.07).thin(random, 0.6);
            case CHILLING_WATER -> {
                spread = new Spread(level, random, floor, wide * 0.8, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState()}, at, gone, 0.07).thin(random, 0.45);
                add(new Mark(level, Ink.PUDDLE, null, floor, wide * 0.8, 4, 80));
            }
            // Le thé fait pousser l'herbe
            case MATCHA_GOTCHA -> garden.sprout(level, random, floor, girth(target) * 0.4, wide, 10, Garden.GRASS, 0.9 * Math.min(1.4, power), at + 0.1F, 0.3F, gone - 0.1F);
            case PSYBEAM -> {
                // Le rayon psy soulève quelques blocs autour de la cible
                crater = new Crater();
                for (int i = 0; i < 9; i++) {
                    double angle = i * Math.PI * 2 / 9 + between(-0.25, 0.25);
                    double out = inner + 0.3 + between(0, 1.4) * Math.min(1.3, power);
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    crater.levitate(level, random, spot, between(0.8, 1.9) * Math.min(1.3, power), at + (float) between(0, 0.2), gone - (float) between(0, 0.1));
                }
            }
            case POWER_GEM -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState()}, at, gone, 0.07).thin(random, 0.6);
            case NIGHT_SHADE -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, at, gone, 0.08).thin(random, 0.8);
            case CHARGE_BEAM -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, floor, inner + 0.9 * power, 4, 80));
            case TERA_BLAST, MIRROR_SHOT -> {
                // Le rayon creuse le sol sous la cible
                crater = new Crater(level, random, floor, inner, inner + 1.5 * Math.min(1.4, power), 0.8, at, style.duration + 0.2F);
                add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * power, 4, 80));
            }
            case SIGNAL_BEAM, TWIN_BEAM -> add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * power, 4, 80));
            // Le feu prend au sol
            case MYSTICAL_FIRE, INCINERATE -> fires(Ink.FLAME, floor, girth(target) * 0.6 + 0.9 * power, 9);
            default -> { }
        }
    }

    /** Pendant que le flot touche. */
    private void splash(boolean water) {
        Vec3 ground = ground(to);
        double force = style.force;
        if (!touched) {
            touched = true;
            burst(to, style.look.glow, 1.3 * force * power);
            knock(0.2 * force);
            if (style.look.mark != null && !style.beam()) {
                add(new Mark(level, style.look.mark, style.look.embers, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + 1.1 * Math.sqrt(force) * power, 18, 80));
            }
            if (style.grand()) {
                // Le grand choc : le sol se fend et tremble
                struckAt = now;
                hitGround = ground;
                struck = cracks(ground, 9, 2.4 * power);
                Shake.at(to, 1.4);
                if (style == Style.OVERHEAT) {
                    debris(ground, 14, 0.3 * power);
                }
            }
            if (style == Style.SOLAR_BEAM) {
                impact(Look.GRASS, to, 1.8);
            }
            if (style == Style.ORIGIN_PULSE) {
                impact(Look.WATER, to, 1.9);
            }
            if (style.freezes()) {
                // Le givre et des cristaux prennent au sol
                add(new Mark(level, Ink.FROST, null, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + power, 10, 90));
                for (int i = 0; i < 9; i++) {
                    Vec3 spot = ground.add(anywhere(-1).multiply(1, 0, 1).scale(target.getBbWidth() * 0.6 + 0.4 * power));
                    Vec3 way = anywhere(0).multiply(0.4, 0, 0.4).add(0, 1, 0).scale(between(0.35, 0.8) * power);
                    add(Bit.spike(Ink.CRYSTAL, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) - 0.02, spot.z), way, random.nextInt(30, 45), random).color(style == Style.ICE_BEAM ? 0xC8ECFF : 0xE8C8FF, 1).lit());
                }
            }
            if (style == Style.INCINERATE && hit) {
                // Ce qu'elle tient part en braises
                for (int i = 0; i < 10; i++) {
                    add(Bit.cube(Ink.FIRE_CUBE, to, random.nextInt(18, 30), random).speed(anywhere(0.3).scale(between(0.08, 0.18) * power)).fall(0.03, 0.97).floor(ground.y + 0.06).size(0.16 * power, 0.06));
                }
            }
            if (style.look.shines()) {
                fires(style.look.cloud, ground, target.getBbWidth() * 0.6 + 0.6 * power, 10);
            }
        } else if (force > 1) {
            shiver(0.025 * force);
        }
        Shake.at(to, 0.3 * force);
        Vec3 back = forward.scale(hit ? -1 : 0.3);
        int count = (int) Math.round(4 * Math.sqrt(force));
        for (int i = 0; i < count; i++) {
            Vec3 way = anywhere(-0.1).add(back.scale(0.5));
            if (style.beam()) {
                add(Bit.sprite(Ink.SPARK, to, random.nextInt(8, 15), random).speed(way.scale(between(0.1, 0.3) * power)).fall(0.01, 0.92).color(style.tint, 1).size(0.45 * power, 0.1));
            } else {
                add(shard(style.look, to, random.nextInt(12, 22)).speed(way.scale(between(0.1, 0.25) * power)).fall(0.04, 0.97).floor(ground.y + 0.05).size(between(0.1, 0.2) * power, 0.06));
            }
        }
        for (int i = 0; i < count - 1; i++) {
            add(puff(style.look, to.add(anywhere(-1).scale(0.2 * power)), random.nextInt(9, 15)).speed(anywhere(-0.2).add(back.scale(0.4)).scale(0.1 * power)).fall(water ? 0.008 : -0.004, 0.88).size((style.look.shines() ? 0.8 : 0.45) * power, (style.look.shines() ? 0.2 : 0.95) * power));
        }
        if (water) {
            // L'écume au ras du sol
            double angle = between(0, Math.PI * 2);
            Vec3 round = new Vec3(Math.cos(angle), 0, Math.sin(angle)).scale(between(0.3, 0.9) * power);
            add(puff(Look.WATER, ground.add(round).add(0, 0.12, 0), 12).speed(round.scale(0.05)).size(0.3 * power, 0.6 * power));
        }
    }

    /** Rayon Gemme : les trois gemmes, taillées en pointe des deux côtés. */
    private void gems(Brush brush, float time) {
        double shown = pulse(time, 0.15, 0.3, end(), 0.2);
        if (shown <= 0) {
            return;
        }
        int[] colors = {0xFF5AA8, 0x58C8FF, 0xFFC840};
        List<Vec3> spots = muzzles();
        for (int i = 0; i < spots.size(); i++) {
            Vec3 at = spots.get(i);
            Vec3 tall = new Vec3(0, 0.24 * breath * shown, 0);
            brush.bright().color(colors[i], 0.5 * shown).sprite(Ink.GLOW, 0, at, 0.9 * breath, 0);
            brush.color(colors[i], 1).tube(Ink.BEAM_CORE, new Vec3[]{at.subtract(tall), at.add(tall.scale(0.25)), at.add(tall)}, new double[]{0, 0.14 * breath * shown, 0}, 4, 1, 0, 1, time);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (style.grand()) {
            int[] c = style.spectacle();
            float since = struckAt < 0 ? -1 : time - struckAt;
            double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
            dim(brush, c[0], 0.45 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
            flash(brush, c[2], 0.28 * boom);
            if (since >= 0 && hitGround != null) {
                shockwave(brush, hitGround, since / 0.5, 4.2 * power, c[2]);
                shockwave(brush, hitGround, (since - 0.12) / 0.6, 5 * power, c[1]);
                glowCracks(brush, struck, since / 0.22, pulse(since, 0, 0.05, end() - struckAt - 0.1F, 0.5), c[1], 0.2 * power);
            }
        }
        double grown = ease((time - 0.25) / (charge - 0.25)) * (1 - ease((time - charge) / 0.15));
        if (grown > 0) {
            muzzles().forEach(muzzle -> ball(brush, muzzle, grown, time));
        }
        if (style == Style.POWER_GEM) {
            gems(brush, time);
        }
        double head = head(time);
        double tail = tail(time);
        if (head - tail >= 0.02) {
            from.forEach(start -> flow(brush, start, head, tail, time));
        }
        if ((style == Style.AURORA_BEAM || style == Style.PSYBEAM || style == Style.MYSTICAL_FIRE || style == Style.DARK_PULSE || style == Style.NIGHT_SHADE || style == Style.DRAGON_PULSE) && head - tail >= 0.02) {
            Vec3 start = from.getFirst();
            Vec3 way = to.subtract(start).normalize();
            Vec3 up = way.cross(side).normalize();
            int[] colors = {0xFF80D0, 0x80E0FF, 0xFFF080, 0xB890FF, 0x90FFB0};
            for (int i = 0; i < 6; i++) {
                double part = (time * 1.6 + i / 6.0) % 1;
                if (part < tail || part > head) {
                    continue;
                }
                Vec3 at = start.lerp(to, part);
                if (style == Style.PSYBEAM || style == Style.AURORA_BEAM) {
                    brush.bright().color(colors[i % colors.length], 0.9).hoop(Ink.BEAM, at, side, up, (0.3 + (style == Style.AURORA_BEAM ? 0.25 * part : 0) + 0.1 * Math.sin(time * 9 + i)) * power, (style == Style.AURORA_BEAM ? 0.05 : 0.035) * power, 1, time * 3);
                } else if (style == Style.DARK_PULSE) {
                    brush.bright().color(i % 2 == 0 ? 0x6030A0 : 0xC090FF, 0.9).hoop(Ink.DARK_STREAM, at, side, up, (0.35 + 0.08 * Math.sin(time * 9 + i)) * power, 0.06 * power, 1, time * 3);
                } else if (style == Style.DRAGON_PULSE) {
                    brush.bright().color(i % 2 == 0 ? 0xB890FF : 0xFFFFFF, 0.9).hoop(Ink.DRAGON_STREAM, at, side, up, (0.45 + 0.1 * Math.sin(time * 9 + i)) * power, 0.08 * power, 1, time * 3);
                } else if (style == Style.NIGHT_SHADE) {
                    brush.bright().color(0xE0C0FF, 0.9).crossed(Ink.GHOST_FLAME, (int) (time * 14) + i, at.subtract(0, 0.2 * power, 0), at.add(0, 0.35 * power, 0), 0.4 * power, time * 3 + i);
                } else {
                    brush.bright().color(0xFFD0F8, 1).sprite(Ink.FLASH, 0, at.add(up.scale(0.35 * power * Math.sin(time * 7 + i))), 0.55 * power, time * 8 + i);
                }
            }
        }
        if (style == Style.SOAK && hit) {
            // La cible change de type : une lueur bleue, des anneaux qui montent
            double soaked = pulse(time, charge + style.duration + travel - 0.2, 0.15, end(), 0.25);
            if (soaked > 0) {
                Vec3 feet = shown(target, 0, brush);
                double far = girth(target);
                brush.bright().color(0x60B0FF, 0.45 * soaked).sprite(Ink.GLOW, 0, brush.closer(shown(target, 0.5, brush), far * 0.6), far * 2.8, 0);
                for (int i = 0; i < 2; i++) {
                    double rise = (time * 1.6 + i / 2.0) % 1;
                    brush.color(0x8CD0FF, 0.85 * soaked * (1 - rise)).band(Ink.STREAM, feet.add(0, rise * target.getBbHeight() * 1.1, 0), far, far, 0.16 * power, 5, time);
                }
            }
        }
    }

    private void ball(Brush brush, Vec3 at, double grown, float time) {
        double size = grown * breath;
        Quaternionf turn = new Quaternionf().rotationXYZ(time * 4, time * 5, 0);
        if (style.beam()) {
            double radius = style.radius * 1.2 * size;
            brush.bright().color(style.tint, grown * 0.9).sprite(Ink.GLOW, 0, at, radius * (5 + 0.4 * Mth.sin(time * 34)), 0);
            brush.color(style.tint, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time);
            Vec3 front = brush.closer(at, radius * 1.1);
            brush.color(0xFFFFFF, 1).sprite(Ink.GLOW, 0, front, radius * 2.6, 0);
            brush.color(style.tint, 1).sprite(Ink.FLASH, 0, front, radius * 3.6, time * 2);
            return;
        }
        brush.bright().color(style.look.glow, grown * 0.5).sprite(Ink.GLOW, 0, at, 1.4 * size, 0);
        if (!style.look.shines()) {
            brush.litAt(at);
        }
        brush.color(0xFFFFFF, 1).cube(style.look.shard, at, (0.34 + 0.04 * Mth.sin(time * 22)) * size, turn);
        if (style.look.shines()) {
            brush.crossed(style.look.cloud, (int) (time * 14), at.subtract(0, 0.25 * size, 0), at.add(0, 0.6 * size, 0), 0.7 * size, time * 3);
        }
    }

    private void flow(Brush brush, Vec3 start, double head, double tail, float time) {
        double length = start.distanceTo(to);
        boolean beam = style.beam();
        Vec3[] path = new Vec3[STEPS + 1];
        double[] core = new double[STEPS + 1];
        double[] jacket = new double[STEPS + 1];
        double[] spray = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double done = Mth.lerp((double) i / STEPS, tail, head);
            path[i] = at(start, done);
            // Fin à la bouche, large à l'arrivée, pointu aux bouts qui sont en l'air
            double wave = beam ? 0.07 * Math.sin(time * 45) : 0.16 * Math.sin(done * length * 3.2 - time * 34);
            double radius = style.radius * power * (0.6 + style.widening * done) * (1 + wave);
            radius *= head < 1 ? Math.min(1, (STEPS - i + 0.4) / 4) : 1;
            radius *= tail > 0 ? Math.min(1, (i + 0.4) / 4) : 1;
            core[i] = radius * 0.6;
            jacket[i] = radius;
            spray[i] = radius * 1.4;
        }
        if (beam) {
            brush.bright().color(style.tint, 0.5).tube(Ink.HALO, path, spray, 10, 3, -time * 9, 1, time * 2);
            brush.color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, path, core, 8, 2.2, -time * 8);
            brush.color(style.tint, 0.8).tube(Ink.BEAM, path, jacket, 10, 2.6, -time * 10, 1, time);
            if (tail == 0) {
                // Le départ du rayon éblouit
                brush.color(style.tint, 1).sprite(Ink.GLOW, 0, brush.closer(start, 0.3 * power), style.radius * 6 * power, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, brush.closer(start, 0.3 * power), style.radius * 3.6 * power, time * 5);
            }
            for (int i = 1; i < 6; i++) {
                double done = Mth.lerp(i / 6.0, tail, head);
                brush.color(style.tint, 0.4).sprite(Ink.GLOW, 0, at(start, done), style.radius * 5 * power, 0);
            }
        } else if (style.look.shines()) {
            brush.bright().color(style.look.glow, 0.35).tube(Ink.HALO, path, spray, 8, 3, -time * 6);
            if (style.hot()) {
                // Le cœur est chauffé à blanc
                brush.color(0xFFF6C8, 1).tube(Ink.BEAM_CORE, path, core, 8, 2.4, -time * 8);
                brush.color(0xFFFFFF, 0.9).tube(Ink.FIRE_STREAM, path, spray, 10, 2.6, -time * 5, 1, -time);
            } else {
                brush.color(0xFFFFFF, 1).tube(style.core, path, core, 8, 2.4, -time * 5);
            }
            brush.color(0xFFFFFF, 0.85).tube(style.jacket, path, jacket, 8, 2, -time * 6.5, 1, time * 0.7);
        } else {
            brush.litAt(path[STEPS / 2]).color(0xFFFFFF, 1);
            brush.tube(style.core, path, core, 6, 2.2, -time * 5);
            brush.tube(style.jacket, path, jacket, 6, 1.7, -time * 6.5);
            brush.tube(Ink.SPRAY, path, spray, 6, 2.6, -time * 8);
        }
        if (!style.look.shines()) {
            // Des anneaux courent le long du jet
            for (int i = 0; i < 3; i++) {
                double done = (time * 1.9 + i / 3.0) % 1;
                if (done > tail && done < head) {
                    Vec3 half = at(start, done + 0.02).subtract(at(start, done - 0.02)).normalize().scale(0.07 * power);
                    double radius = style.radius * (beam ? 1.6 : 1.18 + 1.18 * done) * power;
                    brush.color(beam ? style.tint : 0xE2F6FF, 0.85).tube(style.jacket, new Vec3[]{at(start, done).subtract(half), at(start, done).add(half)}, new double[]{radius * 0.8, radius}, 8, 1.2, i * 0.3);
                }
            }
        }
    }
}
