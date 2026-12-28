package fr.cobblecopains.client.attack;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Une grosse boule qui gonfle devant la bouche et part d'un coup : Rebondifeu, Draco-Rage, Vibraqua, Brouillard, Purédpois, Suc Digestif. */
final class OrbAttack extends VolleyAttack {
    /** Combien de temps la fumée ou les ondes restent autour de la cible. */
    private static final float AFTER = 1.1F;
    /** Éco-Sphère : les vraies plantes qui poussent autour de la cible. */
    private static final BlockState[] PLANTS = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.DANDELION.defaultBlockState(),
            Blocks.SHORT_GRASS.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};

    /** Une plante qui pousse : où, sa taille, quand, et comment elle est tournée. */
    private record Plant(BlockState state, Vec3 base, double size, float born, double turn) { }

    private final List<Plant> plants = new ArrayList<>();
    /** Vibraqua : le sol ondule comme de l'eau autour de la cible. */
    private Crater ripple;
    /** Bomb-Beurk : le poison gagne le sol autour de la cible. */
    private Spread spread;

    /** Vibraqua : une vague de blocs qui montent et retombent, partie de la cible. */
    private void ripple(Vec3 ground) {
        ripple = new Crater();
        double radius = girth(target) * 0.6 + 2.6 * Math.min(1.4, power);
        int range = (int) Math.ceil(radius);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                Vec3 spot = new Vec3(Math.floor(ground.x) + x + 0.5, ground.y, Math.floor(ground.z) + z + 0.5);
                Vec3 out = new Vec3(spot.x - ground.x, 0, spot.z - ground.z);
                double far = out.length();
                if (far > radius || far < girth(target) * 0.4) {
                    continue;
                }
                float born = burstTime + (float) (far * 0.09);
                ripple.heave(level, random, spot, far < 1.0E-3 ? forward : out.normalize(), 0.38 * (1 - 0.6 * far / radius) * Math.min(1.3, power), 10 * (1 - far / radius), born, born + 0.14F);
            }
        }
    }

    enum Style {
        FLAME_BURST(Look.FIRE, 0.42),
        DRAGON_RAGE(Look.DRAGON, 0.5),
        WATER_PULSE(Look.WATER, 0.45),
        SMOKESCREEN(Look.DARK, 0.34),
        ENERGY_BALL(Look.GRASS, 0.48),
        MUD_BOMB(Look.MUD, 0.46),
        /** Saumure : une boule d'eau salée retombe sur la cible, le sel brille. */
        BRINE(Look.WATER, 0.5),
        /** Purédpois : une fumée violette, toxique. */
        SMOG(Look.DARK, 0.36),
        /** Gaz Toxik : un grand nuage violet pâle enveloppe la cible. */
        POISON_GAS(Look.DARK, 0.46),
        /** Bomb-Beurk : une grosse boule de boue toxique qui éclabousse. */
        SLUDGE_BOMB(Look.POISON, 0.4),
        /** Détritus : une boule de boue toxique. */
        SLUDGE(Look.POISON, 0.3),
        /** Détricanon : une énorme masse d'ordures toxiques. */
        GUNK_SHOT(Look.POISON, 0.52),
        /** Bain de Smog : une boule de fumée blanche qui efface tout. */
        CLEAR_SMOG(Look.DARK, 0.4),
        /** Suc Digestif : une goutte d'acide qui ronge la cible. */
        GASTRO_ACID(Look.GRASS, 0.3),
        /** Déflagration : une grosse boule de feu qui éclate en étoile à cinq branches. */
        FIRE_BLAST(Look.FIRE, 0.52),
        /** Ball'Ombre : une boule d'ombre violette. */
        SHADOW_BALL(Look.GHOST, 0.44),
        /** Pouvoir Lunaire : une lune pâle se forme au-dessus de lui. */
        MOONBLAST(Look.MAGIC, 0.5),
        /** Ballon Brûlant : un caillou prend feu à ses pieds, et il l'envoie d'un coup de pied. */
        PYRO_BALL(Look.FIRE, 0.34),
        /** Magie Florale : un bouquet lancé, qui éclate en pétales. */
        FLOWER_TRICK(Look.GRASS, 0.3),
        /** Bâillement : une grosse bulle de sommeil flotte jusqu'à la cible. */
        YAWN(Look.NORMAL, 0.36),
        /** Boule Élek : une boule d'électricité qui crépite, formée au bout de la queue. */
        ELECTRO_BALL(Look.ELECTRIC, 0.38),
        /** Aurasphère : une boule d'aura bleue, formée entre ses mains. */
        AURA_SPHERE(Look.AURA, 0.36),
        /** Force Ajoutée : une boule rose qui grossit avec ses bonus. */
        STORED_POWER(Look.MAGIC, 0.42),
        /** Arrogance : une boule sombre, gonflée par ses bonus. */
        POWER_TRIP(Look.DARK, 0.42),
        /** Ball'Météo : une boule claire, de la couleur du temps. */
        WEATHER_BALL(Look.NORMAL, 0.4),
        /** Bombe Aimant : une boule d'acier qui ne rate pas. */
        MAGNET_BOMB(Look.STEEL, 0.36),
        /** Bomb'Œuf : un gros œuf lancé sur la cible. */
        EGG_BOMB(Look.NORMAL, 0.42),
        /** Champlification : une onde de la couleur du terrain. */
        TERRAIN_PULSE(Look.NORMAL, 0.38),
        /** Octazooka : une boule d'encre noire. */
        OCTAZOOKA(Look.DARK, 0.42),
        /** Bonbon Sirupeux : une boule de sirop ambré, qui colle. */
        SYRUP_BOMB(Look.SAND, 0.42),
        /** Salaison : une boule de sel qui brille. */
        SALT_CURE(Look.ROCK, 0.36),
        /** Boule Pollen : une boule de pollen jaune. */
        POLLEN_PUFF(Look.PETAL, 0.4),
        /** Acide Malique : une boule d'acide vert. */
        APPLE_ACID(Look.GRASS, 0.4),
        /** Ball'Brume : une boule de brume rose et blanche. */
        MIST_BALL(Look.MAGIC, 0.46),
        /** Onde Vide : il fait tourner ses poings, un anneau d'air vide file vers la cible. */
        VACUUM_WAVE(Look.WIND, 0.36),
        /** Élecanon : une énorme boule de foudre, tirée comme un boulet. */
        ZAP_CANNON(Look.ELECTRIC, 0.56),
        /** Toxik : une grosse goutte de poison violet éclate sur la cible, qui reste ruisselante et pleine de bulles. */
        TOXIC(Look.POISON, 0.42),
        /** Acide : trois gouttes d'acide violet, crachées à la suite, qui rongent la cible. */
        ACID(Look.POISON, 0.2),
        /** Bombe Acide : une boule d'acide qui éclabousse tout autour de la cible. */
        ACID_SPRAY(Look.POISON, 0.32),
        /** Choc Venin : une boule de poison liquide qui inonde la cible. */
        VENOSHOCK(Look.POISON, 0.36);

        private final Look look;
        private final double radius;

        Style(Look look, double radius) {
            this.look = look;
            this.radius = radius;
        }
    }

    private static final int SMOKE = 0x2C2A34;
    private static final int POISON = 0x8A4CB0;
    private static final int ACID = 0xC8F048;
    /** Un violet sombre : la lumière s'additionne, un violet clair finirait en blanc. */
    private static final int POISON_GLOW = 0x9A48D8;

    private final Style style;
    /** Où et quand la boule a éclaté. */
    private Vec3 burst;
    private float burstTime;
    /** Grand spectacle : le temps que le choc se calme. */
    private static final float FINALE_AFTER = 0.8F;
    /** Le final du grand spectacle, ou null. */
    private final Finale finale;

    OrbAttack(Setup setup, Style style) {
        super(setup, style == Style.ACID ? 3 : 1, style == Style.ACID ? 0.12F : 0);
        this.style = style;
        this.finale = switch (style) {
            case FIRE_BLAST -> new Finale(0x200800, 0xFF7A20, 0xFFF0C8);
            case PYRO_BALL -> new Finale(0x200800, 0xFF9040, 0xFFF0C8);
            case AURA_SPHERE -> new Finale(0x040A1C, 0x60A0FF, 0xE0ECFF);
            case GUNK_SHOT -> new Finale(0x0E0414, 0xB060E0, 0xF0E0FF);
            case ZAP_CANNON -> new Finale(0x10100A, 0xFFE040, 0xFFFCE0);
            default -> null;
        };
    }

    /** Suc Digestif et les poisons : une goutte qui ronge, puis coule sur la cible. */
    /** Les boules qui marquent le sol en éclatant : boue, sirop, sel, pétales, cratère, poison, feu. */
    private boolean marks() {
        return switch (style) {
            case MUD_BOMB, SYRUP_BOMB, SALT_CURE, FLOWER_TRICK, POLLEN_PUFF, BRINE, MAGNET_BOMB, EGG_BOMB, ACID, ACID_SPRAY, VENOSHOCK, SLUDGE, TOXIC, DRAGON_RAGE, ELECTRO_BALL -> true;
            default -> false;
        };
    }

    private boolean acid() {
        return style == Style.GASTRO_ACID || style.look == Look.POISON;
    }

    /** Le vert de l'acide, ou le violet du poison. */
    private int acidColor() {
        return style == Style.GASTRO_ACID ? ACID : POISON_GLOW;
    }

    @Override
    protected float end() {
        return super.end() + (style == Style.WATER_PULSE || smoky() || (style == Style.MUD_BOMB || style == Style.BRINE || acid() || style == Style.FIRE_BLAST || style == Style.YAWN || style == Style.SHADOW_BALL || style == Style.MOONBLAST) && hit || marks() && hit || style == Style.ENERGY_BALL ? AFTER : 0) + (finale != null ? FINALE_AFTER : 0);
    }

    /** Déflagration : les cinq branches de l'étoile, tournées vers la caméra. */
    private Vec3[] arms() {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 right = eye.subtract(burst).cross(new Vec3(0, 1, 0)).normalize();
        Vec3[] arms = new Vec3[5];
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI / 2 + i * Math.PI * 2 / 5;
            arms[i] = right.scale(Math.cos(angle)).add(0, Math.sin(angle), 0);
        }
        return arms;
    }

    /** Où la boule se forme : devant la bouche, au-dessus de la tête pour la lune, à ses pieds pour le ballon. */
    private Vec3 home() {
        if (style == Style.FLOWER_TRICK) {
            Vec3 hand = locator("hand_primary", "physical");
            return hand != null ? hand : body(attacker, 0.6).add(forward.scale(attacker.getBbWidth() * 0.5)).add(side.scale(0.3 * breath));
        }
        if (style == Style.ELECTRO_BALL) {
            Vec3 tail = locator("tail_tip", "tail");
            return tail != null ? tail : mouth();
        }
        if (style == Style.PYRO_BALL) {
            return body(attacker, 0.1).add(forward.scale(attacker.getBbWidth() * 0.5 + 0.3 * breath));
        }
        if (style == Style.AURA_SPHERE || style == Style.VACUUM_WAVE) {
            return body(attacker, 0.55).add(forward.scale(girth(attacker) + 0.25 * breath));
        }
        return style == Style.MOONBLAST ? body(attacker, 1).add(0, 0.9 * breath, 0) : mouth();
    }

    /** Brouillard et Purédpois : de la fumée plutôt qu'une boule. */
    private boolean smoky() {
        return style == Style.SMOKESCREEN || style == Style.SMOG || style == Style.POISON_GAS || style == Style.CLEAR_SMOG;
    }

    /** Purédpois et Gaz Toxik : une fumée violette. */
    private boolean venom() {
        return style == Style.SMOG || style == Style.POISON_GAS;
    }

    private int smokeColor(int index) {
        if (style == Style.CLEAR_SMOG) {
            return index == 0 ? 0xF4F6F8 : 0xC8D0D8;
        }
        if (style == Style.POISON_GAS) {
            return index == 0 ? 0xC8A0E8 : 0x9868C8;
        }
        return style == Style.SMOG ? (index == 0 ? 0xB070DC : POISON) : (index == 0 ? 0x4A4658 : SMOKE);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            if (smoky()) {
                add(smoke(Look.DARK, mouth(), 10).speed(anywhere(-0.2).scale(0.05)).color(smokeColor(1), 0.9).size(0.25 * breath, 0.5 * breath));
            } else if (acid()) {
                Vec3 away = anywhere(-0.6).scale(between(0.6, 1.1) * breath);
                add(Bit.sprite(Ink.GLOW, mouth().add(away), 8, random).speed(away.scale(-1 / 8.5)).color(ACID, 1).size(0.2 * breath, 0.08 * breath));
            } else if (style == Style.YAWN) {
                // Il bâille, la tête en arrière
                Nudge.tilt(attacker, side.reverse(), -15 * pulse(time, 0.25, 0.3, charge, 0.15));
            } else {
                gather(style.look, home(), 1.2 * breath);
                if (style == Style.FLOWER_TRICK && random.nextInt(2) == 0) {
                    Vec3 away = anywhere(-0.5).scale(between(0.6, 1) * breath);
                    add(Bit.flat(Ink.PETAL, home().add(away), 10, random).speed(away.scale(-1 / 10.5)).lit().size(0.2 * breath, 0.15 * breath));
                }
            }
        }
        if (style == Style.VACUUM_WAVE && lead && time > 0.25F && time < charge) {
            // Il fait tourner ses poings
            Nudge.turn(attacker, 18 * Math.sin((time - 0.25) * 28));
        }
        super.tick(time);
        if (burst != null && style == Style.YAWN && hit && time < burstTime + AFTER - 0.15F) {
            // Elle a sommeil : elle se balance, des bulles montent de sa tête
            double since = time - burstTime;
            Nudge.tilt(target, forward, 8 * Math.sin(since * 5) * Math.min(1, since * 4));
            if (random.nextInt(3) == 0) {
                add(Bit.sprite(Ink.BUBBLE, body(target, 1).add(anywhere(-1).scale(0.2 * power)), 22, random).speed(new Vec3(0, 0.03, 0)).color(0xFFE0F0, 1).size(0.16 * power, 0.32 * power));
            }
        }
        if (burst != null && acid() && hit && time < burstTime + AFTER - 0.2F) {
            // L'acide coule et ronge : des gouttes tombent, une fumée pâle monte
            Vec3 drip = body(target, between(0.3, 0.9)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(target) * 0.6));
            add(Bit.sprite(Ink.GLOW, drip, 14, random).speed(new Vec3(0, -0.05, 0)).fall(0.01, 0.95).floor(ground(burst).y + 0.04).color(acidColor(), 1).size(0.16 * power, 0.1 * power));
            add(smoke(Look.NORMAL, body(target, between(0.4, 1)), 16).speed(new Vec3(0, 0.05, 0)).color(style == Style.GASTRO_ACID ? 0xE0F0B8 : 0xD8B8EC, 0.6).size(0.25 * power, 0.7 * power));
            if (random.nextInt(style == Style.TOXIC ? 1 : 3) == 0) {
                add(Bit.sprite(Ink.BUBBLE, body(target, between(0.2, 0.9)).add(anywhere(-1).scale(girth(target) * 0.5)), 10, random).speed(new Vec3(0, 0.02, 0)).color(style == Style.GASTRO_ACID ? 0xD8FF90 : 0xE0B0FF, 1).size(0.12 * power, 0.25 * power));
            }
        }
        if (burst != null && smoky() && time < burstTime + AFTER) {
            // La fumée enveloppe la cible et tourne lentement
            Vec3 feet = ground(burst);
            double far = girth(target);
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * far * between(0.3, 1), between(0.1, 1.1) * Math.max(1, target.getBbHeight()), Math.sin(angle) * far * between(0.3, 1));
                add(smoke(Look.DARK, spot, random.nextInt(24, 40)).speed(new Vec3(0, 0.008, 0)).whirl(feet, 0.05).color(smokeColor(i), 0.95).size(0.6 * power, 1.4 * power));
            }
            if (venom() && hit && random.nextInt(2) == 0) {
                // Des bulles de poison éclatent dans la fumée
                Vec3 spot = body(target, between(0.2, 1)).add(anywhere(-1).scale(girth(target) * 0.7));
                add(Bit.sprite(Ink.BUBBLE, spot, 12, random).speed(new Vec3(0, 0.03, 0)).color(0xD8A0FF, 1).size(0.15 * power, 0.3 * power));
            }
        }
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = home();
        for (int i = 0; i < (style.look == Look.ELECTRIC ? 2 : 6); i++) {
            add(puff(style.look, from, 9).speed(forward.scale(between(0.05, 0.2)).add(anywhere(-0.5).scale(0.1))).size(0.35 * power, 0.5 * power));
        }
        return shot(index, from, aim(), 0, style == Style.FLOWER_TRICK ? 0.25 : style == Style.YAWN ? 0.12 : style == Style.PYRO_BALL ? 0.1 : style == Style.ACID ? 0.1 : smoky() || style == Style.MUD_BOMB || acid() ? 0.22 : style == Style.BRINE ? 0.45 : 0.06);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (style == Style.VACUUM_WAVE) {
            if (random.nextInt(2) == 0) {
                add(smoke(Look.WIND, at, 8).color(0xE8F6FF, 0.25).size(0.2 * power, 0.5 * power));
            }
            return;
        }
        if (style == Style.AURA_SPHERE) {
            add(puff(Look.AURA, at.add(anywhere(-1).scale(0.2 * power)), 10).speed(anywhere(0).scale(0.02)).size(0.4 * power, 0.7 * power));
            add(Bit.sprite(Ink.SPARK, at, 10, random).speed(anywhere(-1).scale(0.05)).color(0x80C0FF, 1).size(0.25 * power, 0.05));
            return;
        }
        if (smoky()) {
            add(smoke(Look.DARK, at, 18).color(smokeColor(1), 0.9).size(0.4 * power, 0.9 * power));
            return;
        }
        if (acid()) {
            add(Bit.sprite(Ink.GLOW, at, 12, random).speed(new Vec3(0, -0.02, 0)).fall(0.02, 0.95).color(acidColor(), 1).size(0.18 * power, 0.06));
            return;
        }
        if (style == Style.FLOWER_TRICK) {
            add(Bit.flat(Ink.PETAL, at.add(anywhere(-1).scale(0.2 * power)), 18, random).speed(anywhere(0).scale(0.03)).fall(0.004, 0.95).lit().size(0.18 * power, 0.14 * power));
            return;
        }
        if (style == Style.YAWN) {
            if (random.nextInt(3) == 0) {
                add(Bit.sprite(Ink.BUBBLE, at.add(anywhere(-1).scale(0.2 * power)), 12, random).speed(new Vec3(0, 0.02, 0)).color(0xFFE8F4, 1).size(0.1 * power, 0.05));
            }
            return;
        }
        for (int i = 0; i < 3; i++) {
            add(puff(style.look, at.add(anywhere(-1).scale(style.radius * 0.5 * power)), 11).speed(anywhere(0).scale(0.03)).size(0.55 * power, style.look.shines() ? 0.12 : 0.8 * power));
        }
        add(shard(style.look, at, 16).speed(anywhere(-0.2).scale(0.08)).fall(0.03, 0.97).size(0.13 * power, 0.05));
    }

    @Override
    protected void land(Shot shot) {
        burst = shot.to;
        burstTime = charge + shot.index * gap + travel;
        Vec3 ground = ground(burst);
        if (finale != null) {
            // Le choc fend le sol
            finale.strike(burst, burstTime, 10);
        }
        if (marks() && lead && hit && spread == null && ripple == null) {
            double wide = girth(target) * 0.6 + 1.5 * Math.min(1.4, power);
            float gone = burstTime + AFTER - 0.35F;
            switch (style) {
                case MUD_BOMB -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, burstTime, gone, 0.07);
                // Bombe au Sirop : le sirop colle au sol ; Salaison : le sel le blanchit
                case SYRUP_BOMB -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.HONEY_BLOCK.defaultBlockState()}, burstTime, gone, 0.07).thin(random, 0.6);
                case SALT_CURE -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState()}, burstTime, gone, 0.07);
                case FLOWER_TRICK, POLLEN_PUFF -> spread = new Spread(level, random, ground, wide, Spread.petals(), burstTime, gone, 0.06).thin(random, 0.7).above();
                case ACID, ACID_SPRAY, VENOSHOCK, SLUDGE, TOXIC -> spread = new Spread(level, random, ground, wide * 0.85, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, burstTime, gone, 0.07);
                case BRINE -> {
                    ripple(ground);
                    add(new Mark(level, Ink.PUDDLE, null, ground, girth(target) * 0.6 + 0.9 * power, 4, 70));
                }
                case MAGNET_BOMB, EGG_BOMB -> {
                    double inner = girth(target) * 0.5 + 0.2;
                    ripple = new Crater(level, random, ground, inner, inner + 1.4 * Math.min(1.4, power), 0.8, burstTime, 0.4F);
                    add(new Mark(level, Ink.CRACK, null, ground, inner + 0.6 * power, 4, 70));
                }
                case DRAGON_RAGE -> fires(Ink.DRAGON_FLAME, ground, girth(target) * 0.6 + 0.7 * power, 8);
                case ELECTRO_BALL -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, girth(target) * 0.6 + 0.7 * power, 4, 70));
                default -> { }
            }
        }
        switch (style) {
            case FLAME_BURST -> {
                impact(Look.FIRE, burst, 1.6);
                // Des braises rebondissent tout autour
                for (int i = 0; i < 16; i++) {
                    double angle = Math.PI * 2 * i / 16;
                    Vec3 way = new Vec3(Math.cos(angle), between(0.8, 1.4), Math.sin(angle)).scale(0.15 * power);
                    add(Bit.cube(Ink.FIRE_CUBE, burst, random.nextInt(26, 40), random).speed(way).fall(0.035, 0.98).floor(ground.y + 0.08).size(0.26 * power, 0.1));
                    add(Bit.sprite(Ink.FLAME, burst, 16, random).speed(way).fall(0.03, 0.97).size(0.6 * power, 0.2));
                }
                fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.7 * power, 10);
            }
            case FIRE_BLAST -> {
                impact(Look.FIRE, burst, 2);
                Shake.at(burst, 1.1);
                // Le feu part en cinq branches
                for (Vec3 arm : arms()) {
                    for (int i = 0; i < 5; i++) {
                        add(Bit.sprite(Ink.FLAME, burst.add(arm.scale(i * 0.3 * power)), random.nextInt(14, 22), random).speed(arm.scale(0.07 * power)).size(0.9 * power, 0.3));
                    }
                }
                fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.8 * power, 12);
            }
            case SHADOW_BALL -> {
                impact(Look.GHOST, burst, 1.6);
                Shake.at(burst, 0.6);
                for (int i = 0; i < 10; i++) {
                    add(puff(Look.GHOST, burst, random.nextInt(10, 18)).speed(anywhere(-0.1).scale(between(0.06, 0.14) * power)).fall(-0.004, 0.9).size(0.6 * power, 0.12));
                }
            }
            case PYRO_BALL -> {
                impact(Look.FIRE, burst, 1.8);
                Shake.at(burst, 0.9);
                fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.6 * power, 10);
                for (int i = 0; i < 8; i++) {
                    add(Bit.cube(Ink.MAGMA_CUBE, burst, random.nextInt(20, 32), random).speed(anywhere(0.2).scale(between(0.1, 0.2) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).lit().size(0.2 * power, 0.08));
                }
            }
            case FLOWER_TRICK -> {
                // Le bouquet éclate en pétales, et un éclair blanc : le coup est toujours critique
                impact(Look.GRASS, burst, 1.6);
                Shake.at(burst, 0.9);
                add(Bit.sprite(Ink.RING, burst, 10, random).color(0xFFA8D8, 1).size(0.5 * power, 3 * power));
                add(Bit.sprite(Ink.FLASH, burst, 6, random).color(0xFFFFFF, 1).size(2.2 * power, 0.3));
                for (int i = 0; i < 18; i++) {
                    add(Bit.flat(Ink.PETAL, burst, random.nextInt(20, 34), random).speed(anywhere(0.2).scale(between(0.1, 0.24) * power)).fall(0.01, 0.95).floor(ground.y + 0.03).lit().size(0.24 * power, 0.18 * power));
                }
            }
            case ELECTRO_BALL, ZAP_CANNON -> {
                if (style == Style.ZAP_CANNON) {
                    // Le sol est brûlé, une seconde onde s'élargit
                    Shake.at(burst, 1.3);
                    add(new Mark(level, Ink.SCORCH, null, ground, target.getBbWidth() * 0.6 + power, 6, 80));
                    add(Bit.sprite(Ink.RING, burst, 13, random).color(0xFFFFFF, 1).size(0.5 * power, 4.2 * power));
                }
                impact(Look.ELECTRIC, burst, style == Style.ZAP_CANNON ? 2.1 : 1.6);
                Shake.at(burst, 0.7);
                add(Bit.sprite(Ink.RING, burst, 9, random).color(Zap.YELLOW, 1).size(0.5 * power, 2.8 * power));
                for (int i = 0; i < 12; i++) {
                    add(Bit.sprite(Ink.SPARK, burst, random.nextInt(8, 16), random).speed(anywhere(-0.3).scale(between(0.12, 0.26) * power)).fall(0.02, 0.9).color(i % 3 == 0 ? 0xFFFFFF : Zap.YELLOW, 1).size(0.32 * power, 0.06));
                }
            }
            case AURA_SPHERE -> {
                impact(Look.AURA, burst, 1.7);
                Shake.at(burst, 0.8);
                add(Bit.sprite(Ink.RING, burst, 10, random).color(0x9CCBFF, 1).size(0.5 * power, 3.2 * power));
                for (int i = 0; i < 10; i++) {
                    add(Bit.sprite(Ink.SPARK, burst, random.nextInt(10, 18), random).speed(anywhere(-0.3).scale(between(0.1, 0.22) * power)).fall(0.005, 0.9).color(i % 3 == 0 ? 0xFFFFFF : 0x6AA8FF, 1).size(0.35 * power, 0.08));
                }
            }
            case VACUUM_WAVE -> {
                impact(Look.WIND, burst, 1);
                add(Bit.sprite(Ink.RING, burst, 8, random).color(0xC8ECFF, 0.8).size(0.3 * power, 2.2 * power));
            }
            case YAWN -> {
                // La bulle éclate doucement
                add(Bit.sprite(Ink.RING, burst, 8, random).color(0xFFE8F4, 1).size(0.3 * power, 1.6 * power));
                for (int i = 0; i < 8; i++) {
                    add(Bit.sprite(Ink.BUBBLE, burst, random.nextInt(12, 20), random).speed(anywhere(0).scale(between(0.04, 0.09) * power)).fall(-0.002, 0.92).color(0xFFF0F8, 1).size(0.14 * power, 0.06));
                }
            }
            case MOONBLAST -> {
                impact(Look.MAGIC, burst, 1.7);
                Shake.at(burst, 0.7);
                add(Bit.sprite(Ink.RING, burst, 10, random).color(0xFFB8E8, 1).size(0.5 * power, 3.2 * power));
                if (lead && hit) {
                    // Le sol se couvre de pétales roses
                    spread = new Spread(level, random, ground, girth(target) * 0.6 + 2.0 * Math.min(1.4, power), Spread.petals(), burstTime, burstTime + AFTER - 0.35F, 0.06).above();
                }
                for (int i = 0; i < 12; i++) {
                    add(Bit.sprite(Ink.STAR, burst, random.nextInt(12, 20), random).speed(anywhere(-0.3).scale(between(0.08, 0.2) * power)).fall(0.005, 0.9).color(i % 2 == 0 ? 0xFFFFFF : 0xFFA8DC, 1).size(0.35 * power, 0.08));
                }
            }
            case DRAGON_RAGE -> {
                impact(Look.DRAGON, burst, 1.8);
                fires(Ink.DRAGON_FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 11);
            }
            case WATER_PULSE -> {
                impact(Look.WATER, burst, 1.4);
                if (lead && hit) {
                    ripple(ground);
                    add(new Mark(level, Ink.PUDDLE, null, ground, girth(target) * 0.6 + 0.9 * power, 4, 90));
                }
            }
            case BRINE -> {
                impact(Look.WATER, burst, 1.7);
                // Des grains de sel rebondissent
                for (int i = 0; i < 16; i++) {
                    add(Bit.cube(Ink.ICE_CUBE, burst, random.nextInt(18, 32), random).speed(anywhere(0.1).scale(between(0.1, 0.24) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).color(0xFFFFFF, 1).lit().size(between(0.08, 0.16) * power, 0.05));
                }
            }
            case ENERGY_BALL -> {
                impact(Look.GRASS, burst, 1.5);
                if (lead) {
                    // Des herbes et des fleurs jaillissent du sol autour d'elle
                    for (int k = 0; k < 12; k++) {
                        double angle = Math.toRadians(25 + 310.0 * (k + between(0.1, 0.9)) / 12);
                        Vec3 out = forward.reverse().yRot((float) angle);
                        Vec3 spot = ground.add(out.scale(girth(target) * 0.6 + between(0.3, 1.5)));
                        spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
                        plants.add(new Plant(PLANTS[k % PLANTS.length], spot, between(0.7, 1.1) * Math.min(1.4, power), burstTime + 0.03F * k, between(0, Math.PI)));
                    }
                }
                add(Bit.sprite(Ink.RING, burst, 10, random).color(0xB8FF80, 1).size(0.5 * power, 3 * power));
                for (int i = 0; i < 10; i++) {
                    add(Bit.sprite(Ink.SPARK, burst, random.nextInt(10, 18), random).speed(anywhere(-0.3).scale(between(0.1, 0.25) * power)).fall(0.005, 0.9).color(0xB8FF80, 1).size(0.45 * power, 0.1));
                }
            }
            case MUD_BOMB -> {
                impact(Look.MUD, burst, 1.5);
                for (int i = 0; i < 14; i++) {
                    add(Bit.cube(Ink.MUD_CUBE, burst, random.nextInt(18, 32), random).speed(anywhere(0.1).scale(between(0.1, 0.24) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).lit().size(between(0.14, 0.28) * power, 0.08));
                }
            }
            case SMOKESCREEN, SMOG, POISON_GAS, CLEAR_SMOG -> {
                for (int i = 0; i < 16; i++) {
                    add(smoke(Look.DARK, burst, random.nextInt(20, 34)).speed(anywhere(-0.3).scale(between(0.08, 0.16) * power)).fall(0, 0.85).color(smokeColor(i % 2), 0.95).size(0.5 * power, 1.5 * power));
                }
            }
            case GASTRO_ACID, TOXIC, ACID, ACID_SPRAY, VENOSHOCK, SLUDGE_BOMB, SLUDGE, GUNK_SHOT -> {
                burst(burst, acidColor(), (style == Style.ACID ? 0.6 : style == Style.GUNK_SHOT ? 1.6 : style == Style.TOXIC || style == Style.VENOSHOCK || style == Style.SLUDGE_BOMB ? 1.2 : 0.9) * power);
                if (style == Style.SLUDGE_BOMB && lead && hit) {
                    // Le sol devient du mycélium violet, empoisonné
                    spread = new Spread(level, random, ground, girth(target) * 0.6 + 1.7 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, burstTime, burstTime + 0.6F, 0.07);
                }
                if (style == Style.GUNK_SHOT || style == Style.SLUDGE_BOMB) {
                    Shake.at(burst, style == Style.GUNK_SHOT ? 0.9 : 0.5);
                    for (int i = 0; i < (style == Style.GUNK_SHOT ? 14 : 8); i++) {
                        add(Bit.cube(Ink.MUD_CUBE, burst, random.nextInt(18, 30), random).speed(anywhere(0.1).scale(between(0.1, 0.22) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).color(0xA060D0, 1).lit().size(between(0.12, 0.26) * power, 0.08));
                    }
                }
                knock(0.08);
                for (int i = 0; i < (style == Style.ACID ? 6 : style == Style.ACID_SPRAY ? 20 : 14); i++) {
                    add(Bit.sprite(Ink.GLOW, burst, random.nextInt(14, 24), random).speed(anywhere(0).scale(between(0.08, 0.18) * power)).fall(0.03, 0.96).floor(ground.y + 0.04).color(i % 3 == 0 ? (style == Style.GASTRO_ACID ? 0xF4FFC0 : 0xE8C8FF) : acidColor(), 1).size(0.2 * power, 0.12 * power));
                }
                if (style != Style.GASTRO_ACID && style != Style.ACID) {
                    // Le poison éclabousse le sol et y bouillonne
                    for (int i = 0; i < 6; i++) {
                        Vec3 spot = ground.add(anywhere(-1).multiply(1, 0, 1).normalize().scale((girth(target) + 0.3) * between(0.4, 1.1)));
                        add(Bit.flat(Ink.PUDDLE, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) + 0.03, spot.z), random.nextInt(30, 46), random).color(0x8A40C0, 0.85).size(between(0.4, 0.7) * power, 0.3 * power));
                    }
                }
            }
        }
    }

    /** Couleur du cœur et du bord des boules récentes, ou null pour l'ancien rendu. */
    private int[] tint() {
        return switch (style) {
            case SYRUP_BOMB -> new int[] {0xF09430, 0xB85010};
            case SALT_CURE -> new int[] {0xFFF8EC, 0xE0D0A8};
            case EGG_BOMB -> new int[] {0xFFF4DC, 0xE8C890};
            case TERRAIN_PULSE -> new int[] {0xF4F0E8, 0xB8B0A0};
            case OCTAZOOKA -> new int[] {0x2A2430, 0x6A4A90};
            case POLLEN_PUFF -> new int[] {0xFFE060, 0xFFB0D8};
            case APPLE_ACID -> new int[] {0xB8E848, 0x5A9A20};
            case MIST_BALL -> new int[] {0xFFE4F2, 0xFFA8D0};
            default -> null;
        };
    }

    private void ball(Brush brush, Vec3 at, double size, float time) {
        double radius = style.radius * size;
        boolean shines = style.look.shines();
        if (smoky()) {
            brush.litAt(at).color(venom() ? 0xD8A8FF : 0xFFFFFF, 1).cube(Ink.DARK_CUBE, at, radius, new Quaternionf().rotationXYZ(time * 9, time * 7, 0));
            return;
        }
        if (acid()) {
            // Une goutte d'acide qui bouillonne
            brush.bright().color(acidColor(), 0.6).sprite(Ink.GLOW, 0, at, radius * (4 + 0.5 * Mth.sin(time * 30)), 0);
            brush.color(style == Style.GASTRO_ACID ? ACID : 0xC890F0, 1).bubble(Ink.BEAM_CORE, at, radius, radius * 1.15, 1, 2, time * 2);
            brush.color(style == Style.GASTRO_ACID ? 0x9A50C8 : 0x5A2A88, 0.5).bubble(Ink.HALO, at, radius * 1.3, radius * 1.4, 1, 3, -time * 3);
            return;
        }
        if (style.look == Look.ELECTRIC) {
            // Une boule jaune qui crépite d'éclairs
            brush.bright().color(Zap.YELLOW, 0.7).sprite(Ink.GLOW, 0, at, radius * (4.4 + 0.6 * Mth.sin(time * 40)), 0);
            brush.color(0xFFF4A0, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time * 3);
            brush.color(Zap.YELLOW, 0.6).bubble(Ink.HALO, at, radius * 1.25, radius * 1.25, 1, 3, -time * 4);
            Zap.crackle(brush, at, radius * 1.6, 3, 0.05 * power, 1, Zap.YELLOW, Zap.flicker(time, 50));
            return;
        }
        if (style == Style.AURA_SPHERE) {
            // Une boule d'aura : un cœur clair, des bandes bleues qui tournent autour
            brush.bright().color(0x4A90FF, 0.65).sprite(Ink.GLOW, 0, at, radius * (4.6 + 0.5 * Mth.sin(time * 30)), 0);
            brush.color(0xD8ECFF, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time * 3);
            brush.color(0x5A9CFF, 0.6).bubble(Ink.HALO, at, radius * 1.3, radius * 1.3, 1, 3, -time * 4);
            for (int i = 0; i < 3; i++) {
                double tilt = time * (3 + i) + i * 2.1;
                Vec3 a = new Vec3(Math.cos(tilt), Math.sin(tilt) * 0.6, Math.sin(tilt) * 0.8).normalize();
                Vec3 b = a.cross(i == 1 ? side : new Vec3(0, 1, 0)).normalize();
                brush.color(i == 0 ? 0xFFFFFF : 0x8CC4FF, 0.9).hoop(Ink.BEAM, at, a, b, radius * (1.45 + 0.1 * i), 0.035 * size, 1, time * 6);
            }
            return;
        }
        if (style == Style.VACUUM_WAVE) {
            vacuum(brush, at, forward, size, time);
            return;
        }
        if (style == Style.SHADOW_BALL) {
            // Une boule d'ombre, et des éclats noirs qui tournent autour
            brush.bright().color(0x9060E0, 0.7).sprite(Ink.GLOW, 0, at, radius * (4.4 + 0.4 * Mth.sin(time * 30)), 0);
            brush.color(0x4A2A80, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time * 2);
            brush.color(0xB080FF, 0.7).bubble(Ink.HALO, at, radius * 1.25, radius * 1.25, 1, 3, -time * 4);
            for (int i = 0; i < 3; i++) {
                double angle = time * 12 + i * Math.PI * 2 / 3;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.5)).add(0, Math.sin(angle) * radius * 1.5, 0);
                brush.color(0x201030, 1).sprite(Ink.GLOW, 0, spot, radius * 0.9, 0);
            }
            return;
        }
        if (style == Style.PYRO_BALL) {
            // Un caillou brûlant, et des flammes qui tournent autour
            brush.bright().color(0xFF8030, 0.75).sprite(Ink.GLOW, 0, at, radius * (4.4 + 0.5 * Mth.sin(time * 30)), 0);
            brush.color(0xFFFFFF, 1).bubble(Ink.FIRE_CORE, at, radius, radius, 1, 2, time * 4);
            for (int i = 0; i < 5; i++) {
                double angle = time * 9 + i * Math.PI * 2 / 5;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.1)).add(0, Math.sin(angle) * radius * 1.1, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLAME, 0, spot, radius * 1.6, (float) angle);
            }
            return;
        }
        if (style == Style.FLOWER_TRICK) {
            // Un bouquet : un cœur jaune, des pétales roses et des feuilles qui tournent
            brush.bright().color(0xFF90C8, 0.6).sprite(Ink.GLOW, 0, at, radius * (4 + 0.4 * Mth.sin(time * 20)), 0);
            brush.color(0xFFE070, 1).bubble(Ink.BEAM_CORE, at, radius * 0.45, radius * 0.45, 1, 2, time * 2);
            for (int i = 0; i < 6; i++) {
                double angle = time * 6 + i * Math.PI * 2 / 6;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 0.9)).add(0, Math.sin(angle) * radius * 0.9, 0);
                brush.litAt(spot).color(0xFFFFFF, 1).tumbling(Ink.PETAL, spot, radius * 1.1, new Quaternionf().rotationXYZ(1.3F, 0, (float) angle * 2));
            }
            for (int i = 0; i < 3; i++) {
                double angle = -time * 4 + i * Math.PI * 2 / 3;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.5)).add(0, Math.sin(angle) * radius * 1.5, 0);
                brush.litAt(spot).color(0xFFFFFF, 1).tumbling(Ink.LEAF, spot, radius * 0.9, new Quaternionf().rotationXYZ(0.4F, (float) angle, 0.8F));
            }
            brush.bright();
            return;
        }
        int[] tint = tint();
        if (tint != null) {
            // Boules récentes : leur propre couleur plutôt que la texture d'eau
            double wobble = style == Style.SYRUP_BOMB ? 1 + 0.07 * Mth.sin(time * 11) : 1;
            double tall = style == Style.EGG_BOMB ? 1.3 : 1;
            brush.bright().color(tint[0], 0.6).sprite(Ink.GLOW, 0, at, radius * (4.2 + 0.4 * Mth.sin(time * 30)), 0);
            brush.color(tint[0], 1).bubble(Ink.BEAM_CORE, at, radius * wobble, radius * tall / wobble, 1, 2, time * 2);
            brush.color(tint[1], 0.6).bubble(Ink.HALO, at, radius * 1.25, radius * 1.25 * tall, 1, 3, -time * 3);
            if (style == Style.SALT_CURE || style == Style.MIST_BALL || style == Style.POLLEN_PUFF) {
                for (int i = 0; i < 5; i++) {
                    double angle = time * 7 + i * Math.PI * 2 / 5;
                    Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.6)).add(0, Math.sin(angle) * radius * 1.6, 0);
                    brush.color(style == Style.POLLEN_PUFF ? 0xFFF4A0 : 0xFFFFFF, 1).sprite(Ink.STAR, 0, spot, radius * 0.45, (float) angle);
                }
            }
            return;
        }
        if (style == Style.YAWN) {
            // Une grosse bulle pâle qui ondule
            double wobble = 1 + 0.08 * Mth.sin(time * 9);
            brush.bright().color(0xFFD8EC, 0.35).sprite(Ink.GLOW, 0, at, radius * 3.5, 0);
            brush.color(0xFFFFFF, 0.9).sprite(Ink.BUBBLE, 0, at, radius * 2.4 * wobble, 0);
            return;
        }
        if (style == Style.MOONBLAST) {
            // Une lune pâle, rose et blanche, et des étoiles autour
            brush.bright().color(0xFFB8E8, 0.7).sprite(Ink.GLOW, 0, at, radius * (4.6 + 0.4 * Mth.sin(time * 20)), 0);
            brush.color(0xFFF4FA, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time);
            brush.color(0xFFA8DC, 0.6).bubble(Ink.HALO, at, radius * 1.3, radius * 1.3, 1, 3, -time * 2);
            for (int i = 0; i < 4; i++) {
                double angle = time * 5 + i * Math.PI / 2;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.8)).add(0, Math.sin(angle) * radius * 1.8, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.STAR, 0, spot, radius * 0.6, (float) angle);
            }
            return;
        }
        if (style == Style.ENERGY_BALL) {
            // Une boule de lumière verte, et des feuilles qui tournent autour
            brush.bright().color(0x9CF070, 0.7).sprite(Ink.GLOW, 0, at, radius * (4.4 + 0.4 * Mth.sin(time * 30)), 0);
            brush.color(0xB8FF80, 1).bubble(Ink.BEAM_CORE, at, radius, radius, 1, 2, time * 2);
            brush.color(0x9CF070, 0.6).bubble(Ink.HALO, at, radius * 1.3, radius * 1.3, 1, 3, -time * 3);
            for (int i = 0; i < 4; i++) {
                double angle = time * 9 + i * Math.PI / 2;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * radius * 1.6)).add(0, Math.sin(angle) * radius * 1.6, 0);
                brush.litAt(spot).color(0xFFFFFF, 1).tumbling(Ink.LEAF, spot, radius * 0.9, new Quaternionf().rotationXYZ(1.3F, 0, (float) angle * 2));
            }
            brush.bright();
            return;
        }
        if (style.look != Look.MUD) {
            brush.bright().color(style.look.glow, 0.75).sprite(Ink.GLOW, 0, at, radius * (4.2 + 0.4 * Mth.sin(time * 30)), 0);
        }
        if (!shines) {
            brush.litAt(at);
        }
        brush.color(0xFFFFFF, 1).cube(style.look.shard, at, radius * 1.05, new Quaternionf().rotationXYZ(time * 8, time * 10, 0));
        brush.cube(style.look.shard, at, radius * 0.9, new Quaternionf().rotationXYZ(-time * 9, time * 6, 1));
        Ink skin = shines ? style == Style.DRAGON_RAGE ? Ink.DRAGON_STREAM : Ink.FIRE_STREAM : style.look == Look.MUD ? Ink.MUD_STREAM : Ink.STREAM;
        brush.color(0xFFFFFF, 0.85).bubble(skin, at, radius, radius, 1, 2, time * 1.5);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (finale != null) {
            finale.draw(brush, time);
        }
        double grown = ease((time - 0.25) / (charge - 0.25));
        if (grown > 0 && time < charge) {
            ball(brush, home(), grown * breath, time);
        }
        if (style == Style.AURA_SPHERE) {
            aura(brush, 0x5AA0FF, pulse(time, 0.2, 0.3, charge + 0.2, 0.2), time);
        }
        super.draw(brush, time);
        if (burst != null && style == Style.MUD_BOMB && hit) {
            // La boue colle à la cible et coule
            double since = time - burstTime;
            double shown = Math.min(1, (AFTER - since) * 3);
            for (int i = 0; i < 3 && shown > 0; i++) {
                Vec3 spot = body(target, 0.75 - 0.2 * i - 0.12 * since).add(side.scale((i - 1) * 0.35 * target.getBbWidth()));
                brush.litAt(spot).color(0xFFFFFF, shown).sprite(Ink.MUD, 0, brush.closer(spot, girth(target) * 0.9), (0.6 + 0.15 * i) * power, i * 2.1F);
            }
        }
        if (burst != null && style == Style.FIRE_BLAST && hit) {
            // L'étoile de feu reste un instant devant la cible
            double since = time - burstTime;
            double shown = Math.min(1, (AFTER - since) * 3) * Math.min(1, since * 8);
            if (shown > 0) {
                Vec3 middle = brush.closer(burst, girth(target) * 0.8);
                for (Vec3 arm : arms()) {
                    double length = (0.6 + 0.9 * ease(since / 0.3)) * power;
                    Vec3[] path = {middle, middle.add(arm.scale(length * 0.5)), middle.add(arm.scale(length))};
                    brush.bright().color(0xFFFFFF, shown).tube(Ink.FIRE_CORE, path, new double[]{0.22 * power, 0.18 * power, 0.04}, 6, 1, -time * 4);
                    brush.color(0xFFFFFF, 0.8 * shown).tube(Ink.FIRE_STREAM, path, new double[]{0.36 * power, 0.3 * power, 0.08}, 6, 1.2, -time * 5);
                }
            }
        }
        if (ripple != null) {
            ripple.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        for (Plant plant : plants) {
            // Elle pousse d'un coup, puis se fane et rentre dans le sol
            double grow = ease((time - plant.born) / 0.2) * (1 - ease((time - burstTime - AFTER + 0.4) / 0.3));
            if (grow > 0.01) {
                double s = plant.size * grow;
                Vec3 x = new Vec3(Math.cos(plant.turn), 0, Math.sin(plant.turn)).scale(s / 2);
                Vec3 z = new Vec3(-Math.sin(plant.turn), 0, Math.cos(plant.turn)).scale(s / 2);
                brush.state(plant.state, plant.base.add(0, s / 2, 0), x, new Vec3(0, s / 2, 0), z);
            }
        }
        if (burst != null && style == Style.SHADOW_BALL && hit) {
            // Un dôme d'ombre s'ouvre sur la cible, puis s'efface
            double since = time - burstTime;
            double shown = Math.max(0, 1 - since / 0.6) * Math.min(1, since * 12);
            if (shown > 0) {
                double r = (girth(target) * 0.8 + 0.6 + 0.6 * power) * (0.3 + 0.7 * ease(since / 0.35));
                brush.bright().color(0x9060E0, 0.45 * shown).bubble(Ink.HALO, burst, r, r, 1, 3, time * 3);
                brush.color(0x2A1048, 0.22 * shown).bubble(Ink.BEAM_CORE, burst, r * 0.7, r * 0.7, 1, 2, -time * 2);
            }
        }
        if (burst != null && acid() && hit) {
            // L'acide luit sur la cible
            double since = time - burstTime;
            double shown = Math.min(1, (AFTER - since) * 3) * Math.min(1, since * 6);
            brush.bright().color(acidColor(), 0.4 * shown).sprite(Ink.GLOW, 0, brush.closer(body(target, 0.5), girth(target) * 0.6), girth(target) * 2.4, 0);
        }
        if (burst != null && style == Style.BRINE && hit) {
            // Le sel scintille sur la cible
            double since = time - burstTime;
            double shown = Math.min(1, (AFTER - since) * 3);
            for (int i = 0; i < 6 && shown > 0; i++) {
                double twinkle = Math.max(0, Math.sin(time * 9 + i * 2.3));
                Vec3 spot = body(target, 0.2 + 0.14 * i).add(side.scale(((i * 5) % 6 / 2.5 - 1) * 0.45 * target.getBbWidth()));
                brush.bright().color(0xFFFFFF, shown * twinkle).sprite(Ink.FLASH, 0, brush.closer(spot, girth(target) * 0.9), 0.5 * power * twinkle, i);
            }
        }
        if (burst != null && style == Style.WATER_PULSE) {
            // L'onde qui donne son nom à l'attaque
            Vec3 ground = ground(burst).add(0, 0.12, 0);
            for (int i = 0; i < 4; i++) {
                double done = (time - burstTime - i * 0.14) / 0.6;
                if (done > 0 && done < 1) {
                    double radius = (0.4 + 2.2 * ease(done)) * power;
                    brush.bright().color(0xFFFFFF, 1 - done).band(Ink.STREAM, ground.add(0, target.getBbHeight() * 0.22 * i, 0), radius, radius * 1.06, 0.32 * power * (1 - done * 0.6), 6, time);
                }
            }
        }
    }

    /** Ball'Ombre : trois filaments d'ombre qui tournent en spirale derrière la boule. */
    private void tendrils(Brush brush, Vec3 at, Vec3 way, float time) {
        Vec3 along = way.lengthSqr() < 1.0E-6 ? forward : way.normalize();
        Vec3 across = along.cross(new Vec3(0, 1, 0));
        across = across.lengthSqr() < 1.0E-6 ? side : across.normalize();
        Vec3 lift = across.cross(along).normalize();
        for (int k = 0; k < 3; k++) {
            Vec3[] path = new Vec3[8];
            double[] outer = new double[8];
            double[] inner = new double[8];
            for (int i = 0; i < 8; i++) {
                double part = i / 7.0;
                double angle = time * 14 + k * Math.PI * 2 / 3 + part * 5;
                double spread = style.radius * power * (0.6 + 1.2 * part);
                path[i] = at.subtract(along.scale(part * 2.2 * power)).add(across.scale(Math.cos(angle) * spread)).add(lift.scale(Math.sin(angle) * spread));
                outer[i] = 0.09 * power * (1 - part) + 0.01;
                inner[i] = outer[i] * 0.5;
            }
            brush.bright().color(0x9A6AF0, 0.6).tube(Ink.HALO, path, outer, 6, 1.5, -time * 6);
            brush.color(0x301850, 0.8).tube(Ink.BEAM_CORE, path, inner, 5, 1.5, -time * 6);
        }
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        if (style == Style.VACUUM_WAVE) {
            vacuum(brush, at, way, power, time);
            return;
        }
        ball(brush, at, power, time);
        if (style == Style.SHADOW_BALL) {
            tendrils(brush, at, way, time);
        }
        if (style.look == Look.ELECTRIC) {
            for (int k = 0; k < 2; k++) {
                Zap.bolt(brush, at, at.subtract(way.scale(1.6 * power)).add(0, (k - 0.5) * 0.3 * power, 0), 0.07 * power, 1, Zap.YELLOW, Zap.flicker(time, 51 + k));
            }
        } else if (style.look.shines()) {
            Ink flame = style.look.cloud;
            brush.bright().color(0xFFFFFF, 1).crossed(flame, (int) (time * 20), at.add(way.scale(0.45 * power)), at.subtract(way.scale(2 * power)), 1.15 * power, time * 6);
        } else if (style == Style.BRINE) {
            // Des grains de sel tournent autour de la boule
            for (int i = 0; i < 5; i++) {
                double angle = time * 8 + i * Math.PI * 2 / 5;
                Vec3 spot = at.add(side.scale(Math.cos(angle) * style.radius * power * 1.5)).add(0, Math.sin(angle) * style.radius * power * 1.5, 0);
                brush.litAt(spot).color(0xFFFFFF, 1).cube(Ink.ICE_CUBE, spot, 0.07 * power, new Quaternionf().rotationXYZ(time * 6 + i, time * 4, 0));
            }
            brush.bright();
        } else if (style == Style.WATER_PULSE) {
            for (int i = 0; i < 2; i++) {
                Vec3 half = way.scale(0.06 * power);
                Vec3 center = at.subtract(way.scale(0.25 * i * power));
                double radius = style.radius * power * (1.5 + 0.4 * i + 0.15 * Math.sin(time * 25 + i));
                brush.bright().color(0xFFFFFF, 0.85).tube(Ink.STREAM, new Vec3[]{center.subtract(half), center.add(half)}, new double[]{radius, radius * 0.92}, 12, 0.5, time * 2, 3, time * 2);
            }
        }
    }

    /** Onde Vide : des anneaux d'air, l'un derrière l'autre, tournés vers où ils vont. */
    private void vacuum(Brush brush, Vec3 at, Vec3 way, double size, float time) {
        Vec3 a = Brush.across(way);
        Vec3 b = way.cross(a).normalize();
        double radius = style.radius * size;
        brush.bright().color(0xD8F0FF, 0.12).sprite(Ink.GLOW, 0, at, radius * 3, 0);
        for (int i = 0; i < 3; i++) {
            Vec3 center = at.subtract(way.scale(0.3 * i * size));
            double wide = radius * (1.3 - 0.25 * i) * (1 + 0.08 * Math.sin(time * 30 + i));
            brush.color(0xDCF4FF, 0.75 - 0.2 * i).hoop(Ink.WIND, center, a, b, wide, 0.05 * size, 1, time * 8 + i);
            brush.color(0x9CD8FF, 0.3 - 0.08 * i).hoop(Ink.HALO, center, a, b, wide, 0.1 * size, 1, 0);
        }
    }
}
