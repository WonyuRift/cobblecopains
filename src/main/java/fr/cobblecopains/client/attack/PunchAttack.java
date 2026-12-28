package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Les coups de poing, de pied, de main et de bec : un grand membre fait de pavés jaillit et frappe la cible. */
final class PunchAttack extends RushAttack {
    /** Le temps que met le membre à arriver, puis à rester, puis à disparaître. */
    private static final float COME = 0.14F;
    private static final float HOLD = 0.07F;
    private static final float FADE = 0.12F;

    /** D'où vient le coup. */
    enum Move { STRAIGHT, SIDE, RISE, DROP, SWING }

    enum Style {
        POUND(Look.NORMAL, 0xFFE4C0, Limb.HAND, Move.SIDE, 1, 0, 1, 1),
        PECK(Look.WIND, 0xFFC848, Limb.BEAK, Move.STRAIGHT, 1, 0, 0.85, 0.9),
        FIRE_PUNCH(Look.FIRE, 0xFF8A3C, Limb.FIST, Move.STRAIGHT, 1, 0, 1.15, 1.4),
        ASSURANCE(Look.DARK, 0x7A58B0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.15, 1.3),
        ROCK_SMASH(Look.ROCK, 0xE89858, Limb.FIST, Move.STRAIGHT, 1, 0, 1.1, 1.3),
        REVERSAL(Look.FIGHT, 0xFF5A44, Limb.HAND, Move.STRAIGHT, 1, 0, 1.3, 1.6),
        SKY_UPPERCUT(Look.FIGHT, 0xFFB050, Limb.FIST, Move.RISE, 1, 0, 1.15, 1.5),
        HAMMER_ARM(Look.FIGHT, 0xE8A050, Limb.FIST, Move.DROP, 1, 0, 1.7, 1.8),
        DUAL_CHOP(Look.DRAGON, 0xA07CFF, Limb.HAND, Move.DROP, 2, 0.2F, 1.05, 1.1),
        DOUBLE_KICK(Look.FIGHT, 0xFFC070, Limb.FOOT, Move.STRAIGHT, 2, 0.2F, 1, 1),
        BLAZE_KICK(Look.FIRE, 0xFF7A30, Limb.FOOT, Move.SWING, 1, 0, 1.2, 1.5),
        HIGH_JUMP_KICK(Look.FIGHT, 0xFF8C40, Limb.FOOT, Move.DROP, 1, 0, 1.25, 1.7),
        /** Une pluie de coups, poings et pieds mêlés. */
        CLOSE_COMBAT(Look.FIGHT, 0xFF7040, Limb.FIST, Move.STRAIGHT, 12, 0.075F, 1, 0.9),
        /** Si vite qu'on ne voit que des traits. */
        MACH_PUNCH(Look.FIGHT, 0xFFD070, Limb.FIST, Move.STRAIGHT, 1, 0, 1, 1.2),
        /** Après le coup, sa force monte. */
        POWER_UP_PUNCH(Look.FIGHT, 0xFF7048, Limb.FIST, Move.STRAIGHT, 1, 0, 1.1, 1.3),
        PUNISHMENT(Look.DARK, 0x6A48A0, Limb.HAND, Move.SIDE, 1, 0, 1.25, 1.4),
        FURY_ATTACK(Look.NORMAL, 0xFFD890, Limb.BEAK, Move.STRAIGHT, 3, 0.15F, 0.8, 0.8),
        /** Un marteau de bûches qui s'abat sur la cible. L'attaquant se blesse aussi. */
        WOOD_HAMMER(Look.GRASS, 0xFFFFFF, Limb.HAMMER, Move.DROP, 1, 0, 1.5, 1.9),
        /** Des coups de paume, très vite, l'un après l'autre. */
        ARM_THRUST(Look.FIGHT, 0xFFD8A8, Limb.HAND, Move.STRAIGHT, 4, 0.11F, 0.95, 0.85),
        /** Un bras couvert d'épines, lancé de côté. */
        NEEDLE_ARM(Look.GRASS, 0xC8F070, Limb.HAND, Move.SWING, 1, 0, 1.2, 1.3),
        /** Picore : un coup de bec sec. */
        PLUCK(Look.WIND, 0xFFB850, Limb.BEAK, Move.STRAIGHT, 1, 0, 0.9, 1),
        /** Coup Bas : un poing d'ombre, porté avant que la cible bouge. */
        SUCKER_PUNCH(Look.DARK, 0x6A4AA8, Limb.FIST, Move.STRAIGHT, 1, 0, 1.1, 1.3),
        /** Exécu-Son : le tranchant de la main, à la gorge. */
        THROAT_CHOP(Look.DARK, 0x7A58C0, Limb.HAND, Move.SIDE, 1, 0, 1.2, 1.4),
        /** Coup Croix : les deux mains s'abattent en croix. */
        CROSS_CHOP(Look.FIGHT, 0xFF9050, Limb.HAND, Move.DROP, 2, 0.08F, 1.3, 1.6),
        /** Torgnoles : des gifles, l'une après l'autre. */
        DOUBLE_SLAP(Look.NORMAL, 0xFFD8E0, Limb.HAND, Move.SIDE, 3, 0.16F, 1, 0.9),
        /** Tapotige : un coup de branche. */
        BRANCH_POKE(Look.GRASS, 0xFFFFFF, Limb.STICK, Move.STRAIGHT, 1, 0, 1, 1),
        /** Sabotage : une gifle d'ombre, et ce qu'elle tient vole au loin. */
        KNOCK_OFF(Look.DARK, 0x6A50A8, Limb.HAND, Move.SWING, 1, 0, 1.2, 1.4),
        /** Coup Double : deux coups, l'un après l'autre. */
        DOUBLE_HIT(Look.NORMAL, 0xFFF0D0, Limb.HAND, Move.SIDE, 2, 0.16F, 1.1, 1.1),
        /** Riposte : il encaisse, puis rend le coup deux fois plus fort. */
        COUNTER(Look.FIGHT, 0xFF5040, Limb.FIST, Move.STRAIGHT, 1, 0, 1.35, 1.6),
        /** Balayette : un coup de pied au ras du sol, qui fauche la cible. */
        LOW_SWEEP(Look.FIGHT, 0xFFB060, Limb.FOOT, Move.SWING, 1, 0, 1.1, 1.2),
        /** Ultimawashi : un énorme coup de pied, droit devant. */
        MEGA_KICK(Look.NORMAL, 0xFFF0C8, Limb.FOOT, Move.STRAIGHT, 1, 0, 1.6, 1.9),
        /** Poing Éclair : le poing crépite d'éclairs. */
        THUNDER_PUNCH(Look.ELECTRIC, 0xFFE860, Limb.FIST, Move.STRAIGHT, 1, 0, 1.15, 1.4),
        /** Poing Glace : un poing couvert de givre, la glace éclate sur la cible. */
        /** Pince-Masse : une grosse pince pleine d'eau qui s'abat sur la cible. */
        CRABHAMMER(Look.WATER, 0x80D0FF, Limb.FIST, Move.DROP, 1, 0, 1.3, 1.5),
        /** Uppercut : un coup de poing qui fait tourner la tête, des étoiles tournent ensuite. */
        DIZZY_PUNCH(Look.NORMAL, 0xFFE8A0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.1, 1.2),
        /** Pied Sauté : il saute et retombe le pied en avant. */
        JUMP_KICK(Look.FIGHT, 0xFFA060, Limb.FOOT, Move.DROP, 1, 0, 1.15, 1.4),
        /** Passe-Passe : des coups sombres, venus de toute part. */
        BEAT_UP(Look.DARK, 0x7A5AB8, Limb.FIST, Move.STRAIGHT, 3, 0.16F, 0.9, 0.8),
        /** Mitra-Poing : il se concentre, puis frappe de toutes ses forces. */
        FOCUS_PUNCH(Look.FIGHT, 0xFFB040, Limb.FIST, Move.STRAIGHT, 1, 0, 1.9, 2.2),
        /** Poing Comète : une rafale de petits coups de poing. */
        COMET_PUNCH(Look.NORMAL, 0xFFE8A0, Limb.FIST, Move.STRAIGHT, 3, 0.14F, 0.9, 0.7),
        /** Ultimapoing : un gros coup de poing. */
        MEGA_PUNCH(Look.NORMAL, 0xFFF0C0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.4, 1.6),
        /** Vampipoing : un poing vert qui prend des forces à la cible. */
        DRAIN_PUNCH(Look.FIGHT, 0x9CF070, Limb.FIST, Move.STRAIGHT, 1, 0, 1.2, 1.3),
        /** Encornebois : sa corne verte prend des forces à la cible. */
        HORN_LEECH(Look.GRASS, 0x9CF070, Limb.BEAK, Move.STRAIGHT, 1, 0, 1.2, 1.3),
        /** Crève-Cœur : un petit coup rose, tout mignon. */
        HEART_STAMP(Look.MAGIC, 0xFF90C8, Limb.HAND, Move.DROP, 1, 0, 1.1, 1.2),
        /** Vindicte : il rend le coup reçu, plus fort. */
        COMEUPPANCE(Look.DARK, 0x7A5AB8, Limb.FIST, Move.STRAIGHT, 1, 0, 1.3, 1.5),
        /** Talon-Marteau : il lève la jambe et l'abat sur la cible. */
        AXE_KICK(Look.FIGHT, 0xFF8C40, Limb.FOOT, Move.DROP, 1, 0, 1.35, 1.8),
        /** Mawashi Geri : un coup de pied tournant. */
        ROLLING_KICK(Look.FIGHT, 0xFFA060, Limb.FOOT, Move.SWING, 1, 0, 1.15, 1.3),
        /** Poing de Colère : un poing d'ombre, gonflé de rage. */
        RAGE_FIST(Look.GHOST, 0xB080FF, Limb.FIST, Move.STRAIGHT, 1, 0, 1.6, 1.8),
        /** Massd'Os : un coup d'os sur la tête. */
        BONE_CLUB(Look.SAND, 0xE8D8B0, Limb.BONE, Move.DROP, 1, 0, 1.2, 1.3),
        /** Osmerang : l'os frappe à l'aller et au retour. */
        BONEMERANG(Look.SAND, 0xE8D8B0, Limb.BONE, Move.STRAIGHT, 2, 0.22F, 1.1, 1.1),
        /** Stimulant : une gifle qui réveille. */
        SMELLING_SALTS(Look.NORMAL, 0xFFF0C8, Limb.HAND, Move.SIDE, 1, 0, 1.1, 1.2),
        /** Triple Pied : trois coups de pied, de plus en plus forts. */
        TRIPLE_KICK(Look.FIGHT, 0xFFC070, Limb.FOOT, Move.STRAIGHT, 3, 0.16F, 1, 1),
        /** Marteau de Glace : un gros poing glacé qui s'abat. */
        ICE_HAMMER(Look.ICE, 0xB8E8FF, Limb.FIST, Move.DROP, 1, 0, 1.5, 1.8),
        /** Botte Sucrette : un coup de pied plein de fruits. */
        TROP_KICK(Look.GRASS, 0xC8F070, Limb.FOOT, Move.SWING, 1, 0, 1.2, 1.3),
        /** Choc Émotionnel : un coup rose, plein de magie. */
        SPIRIT_BREAK(Look.MAGIC, 0xFF90D0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.3, 1.5),
        /** Poing Jet : un poing d'eau très rapide. */
        JET_PUNCH(Look.WATER, 0x80D0FF, Limb.FIST, Move.STRAIGHT, 1, 0, 1.1, 1.2),
        /** Cent Rancunes : un coup plein de colère. */
        LASH_OUT(Look.DARK, 0xB080E0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.2, 1.4),
        /** Presse : il écrase la cible de tout son poids. */
        HARD_PRESS(Look.STEEL, 0xD0DCEC, Limb.HAND, Move.DROP, 1, 0, 1.4, 1.8),
        /** Triple Axel : trois coups de pied glacés, en tournant. */
        TRIPLE_AXEL(Look.ICE, 0xB8E8FF, Limb.FOOT, Move.SWING, 3, 0.16F, 1, 1),
        /** Draco-Marteau : sa tête s'abat comme un marteau de dragon. */
        DRAGON_HAMMER(Look.DRAGON, 0xB088FF, Limb.FIST, Move.DROP, 1, 0, 1.5, 1.8),
        /** Marteau Gigatonne : un énorme marteau d'acier s'abat sur la cible. */
        GIGATON_HAMMER(Look.STEEL, 0xD8E4F4, Limb.FIST, Move.DROP, 1, 0, 1.9, 2.2),
        ICE_PUNCH(Look.ICE, 0xA8E8FF, Limb.FIST, Move.STRAIGHT, 1, 0, 1.15, 1.4),
        /** Koud'Korne : il charge la corne en avant. */
        HORN_ATTACK(Look.NORMAL, 0xFFF4E0, Limb.BEAK, Move.STRAIGHT, 1, 0, 1.1, 1.2),
        /** Représailles : un coup de poing sombre, plus fort quand il frappe en second. */
        PAYBACK(Look.DARK, 0x6A48A0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.2, 1.5),
        /** Poing Ombre : un poing entouré de flammes de spectre. */
        SHADOW_PUNCH(Look.GHOST, 0x8070E0, Limb.FIST, Move.STRAIGHT, 1, 0, 1.15, 1.4),
        /** Forte-Paume : une paume chargée d'aura, l'onde traverse la cible et la paralyse. */
        FORCE_PALM(Look.AURA, 0xB8DCFF, Limb.HAND, Move.STRAIGHT, 1, 0, 1.25, 1.5),
        /** Poing Météore : un poing d'acier qui tombe comme une comète. */
        METEOR_MASH(Look.STEEL, 0xC8DCF0, Limb.FIST, Move.DROP, 1, 0, 1.3, 1.7),
        /** Charge Os : un os d'aura, plusieurs coups de suite. */
        BONE_RUSH(Look.AURA, 0x9CCBFF, Limb.BONE, Move.STRAIGHT, 4, 0.16F, 1.1, 1.1),
        /** Réveil Forcé : une grande gifle pour réveiller la cible. */
        WAKE_UP_SLAP(Look.FIGHT, 0xFFD0B0, Limb.HAND, Move.SIDE, 1, 0, 1.35, 1.6),
        /** Bluff : deux mains claquent devant le nez de la cible, qui sursaute. */
        FAKE_OUT(Look.NORMAL, 0xFFE4C8, Limb.HAND, Move.SIDE, 2, 0.05F, 1.05, 1),
        /** Casse-Brique : le tranchant de la main s'abat et brise tout, même un mur de lumière. */
        BRICK_BREAK(Look.FIGHT, 0xFFB878, Limb.HAND, Move.DROP, 1, 0, 1.4, 1.6),
        /** Coup Fulgurant : un coup de pied de foudre, la garde de la cible tombe. */
        THUNDEROUS_KICK(Look.ELECTRIC, 0xFFD850, Limb.FOOT, Move.SWING, 1, 0, 1.45, 1.7),
        /** Balayage : un coup de pied bas qui fauche la cible, plus fort contre les gros. */
        LOW_KICK(Look.FIGHT, 0xFFA058, Limb.FOOT, Move.SWING, 1, 0, 1.15, 1.3),
        /** Poing Karaté : le tranchant de la main, de haut en bas. */
        KARATE_CHOP(Look.FIGHT, 0xFFD098, Limb.HAND, Move.DROP, 1, 0, 1.1, 1.2),
        /** Vendetta : il encaisse, puis rend le coup, rouge de colère. */
        REVENGE(Look.FIGHT, 0xFF4030, Limb.FIST, Move.STRAIGHT, 1, 0, 1.35, 1.6),
        /** Dynamo-Poing : un poing énorme qui explose sur la cible, qui en reste tout étourdie. */
        DYNAMIC_PUNCH(Look.FIGHT, 0xFF7028, Limb.FIST, Move.STRAIGHT, 1, 0, 1.8, 2.1),
        /** Pisto-Poing : un poing d'acier, si vite qu'on ne voit que des traits. */
        BULLET_PUNCH(Look.STEEL, 0xD8E8FF, Limb.FIST, Move.STRAIGHT, 1, 0, 1, 1.2),
        /** Direct Toxik : une main violette qui pique, des bulles de poison. */
        POISON_JAB(Look.POISON, 0xC070F0, Limb.HAND, Move.STRAIGHT, 1, 0, 1.15, 1.3),
        /** Écrasement : un grand pied qui écrase la cible d'en haut. */
        STOMP(Look.NORMAL, 0xFFE4C0, Limb.FOOT, Move.DROP, 1, 0, 1.25, 1.4),
        /** Tricherie : une main d'ombre qui retourne la force de la cible contre elle. */
        FOUL_PLAY(Look.DARK, 0x7A50B8, Limb.HAND, Move.SIDE, 1, 0, 1.25, 1.5);

        private final Look look;
        private final int tint;
        private final Limb limb;
        private final Move move;
        private final int hits;
        private final float gap;
        private final double size;
        private final double force;

        Style(Look look, int tint, Limb limb, Move move, int hits, float gap, double size, double force) {
            this.look = look;
            this.tint = tint;
            this.limb = limb;
            this.move = move;
            this.hits = hits;
            this.gap = gap;
            this.size = size;
            this.force = force;
        }
    }

    private final Style style;
    /** La largeur du membre. */
    private final double width;
    /** D'où il part, derrière le point touché. */
    private final double reach;
    private int struck;
    private float crash = -1;
    /** Close Combat : le dernier coup, qui fend le sol. */
    private float finale = -1;
    private Vec3 finalAt;
    private List<Vec3[]> cracks = List.of();

    PunchAttack(Setup setup, Style style) {
        super(setup, (style.hits - 1) * style.gap + HOLD + 0.08F);
        this.style = style;
        this.width = style.size * (0.3 * power + 0.2 + 0.15 * Math.min(target.getBbWidth(), 2));
        this.reach = 0.9 + 0.5 * power;
    }

    private float hitAt(int i) {
        return strike() + i * style.gap;
    }

    private float last() {
        return hitAt(style.hits - 1);
    }

    @Override
    protected float end() {
        return Math.max(super.end(), last() + HOLD + FADE + (crash > 0 ? 0.7F : grand() ? 1.0F : style == Style.POWER_UP_PUNCH ? 0.8F : style == Style.SKY_UPPERCUT || style == Style.REVERSAL || style == Style.WOOD_HAMMER || style == Style.LOW_SWEEP || style == Style.LOW_KICK || style == Style.REVENGE || style == Style.MEGA_KICK ? 0.45F : style == Style.BRICK_BREAK ? 0.9F : style == Style.ICE_PUNCH ? 1.7F : style == Style.ICE_HAMMER || style == Style.TRIPLE_AXEL ? 1.5F : style == Style.FIRE_PUNCH ? 1.4F : style == Style.THUNDER_PUNCH ? 0.7F : style == Style.POISON_JAB ? 1.5F : style == Style.HAMMER_ARM || style == Style.WOOD_HAMMER || style == Style.METEOR_MASH || style == Style.HIGH_JUMP_KICK || style == Style.HORN_LEECH || style == Style.SUCKER_PUNCH || style == Style.KNOCK_OFF || style == Style.BONE_CLUB || style == Style.ROCK_SMASH || style == Style.BULLET_PUNCH || style == Style.MACH_PUNCH || style == Style.BONE_RUSH || style == Style.BONEMERANG || dents() ? 0.7F : 0.15F));
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        if (style != Style.HIGH_JUMP_KICK) {
            return super.path(from, to, done);
        }
        // Un grand saut : il retombe pied en avant
        double height = 1.1 * breath + 0.4 + target.getBbHeight() * 0.3;
        return from.lerp(to, done).add(0, 4 * height * done * (1 - done), 0);
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (style.look != Look.NORMAL && time > 0.3F) {
            Vec3 hand = style.limb == Limb.FOOT ? body(attacker, 0.15) : style.limb == Limb.BEAK ? mouth() : locator("hand_primary", "physical");
            gather(style.look, hand != null ? hand : body(attacker, 0.5), 0.8 * breath);
        }
    }

    @Override
    protected void land(Vec3 at) {
        if (!hit) {
            dust(ground(at), bulk * 0.6, 8);
        }
    }

    /** Poing Glace et Poing de Feu : ce que le coup laisse sur le vrai sol, glace ou feu. */
    private record Cover(BlockPos pos, BlockState state, float born, float gone) { }

    private final List<Cover> covers = new ArrayList<>();
    /** Poing Éclair : quand la foudre tombe sur la cible. */
    private float bolt = -1;
    private Crater crater;
    /** Direct Toxik : le poison gagne le sol autour de la cible. */
    private Spread spread;
    /** Encornebois : l'herbe pousse autour de la cible. */
    private final Garden garden = new Garden();

    /** Les blocs du sol autour de la cible, du plus près au plus loin, avec leur distance. */
    private void around(Vec3 ground, double radius, java.util.function.BiConsumer<BlockPos, Double> each) {
        int range = (int) Math.ceil(radius);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(ground.x) + x + 0.5;
                double cz = Math.floor(ground.z) + z + 0.5;
                double far = Math.hypot(cx - ground.x, cz - ground.z);
                double top = groundBelow(level, new Vec3(cx, ground.y + 2, cz));
                if (far <= radius && Math.abs(top - ground.y) < 2) {
                    each.accept(BlockPos.containing(cx, top - 0.01, cz), far);
                }
            }
        }
    }

    /** Poing Glace : le sol gèle en partant de la cible, puis fond. */
    private void freeze(Vec3 ground, float at) {
        double radius = girth(target) * 0.6 + 1.3 * Math.min(1.4, power);
        around(ground, radius, (pos, far) -> {
            // Un bord déchiqueté
            if (random.nextFloat() > far / radius * 0.6) {
                covers.add(new Cover(pos, random.nextInt(3) == 0 ? Blocks.ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState(), at + (float) (far * 0.07), at + 1.2F + random.nextFloat() * 0.2F));
            }
        });
        spikes(ground, girth(target) * 0.6 + 0.3, 8, 0.9 * power);
    }

    /** Poing de Feu : de vrais feux prennent autour de la cible. */
    private void ignite(Vec3 ground, float at) {
        double radius = girth(target) * 0.6 + 1.1 * Math.min(1.4, power);
        around(ground, radius, (pos, far) -> {
            if (far > girth(target) * 0.4 && random.nextFloat() < 0.55) {
                covers.add(new Cover(pos, Blocks.FIRE.defaultBlockState(), at + (float) (far * 0.06) + random.nextFloat() * 0.1F, at + 0.9F + random.nextFloat() * 0.35F));
            }
        });
    }

    /** La glace ou le feu sur le sol. */
    private void drawCovers(Brush brush, float time) {
        for (Cover cover : covers) {
            double grow = ease((time - cover.born) / (cover.state.is(Blocks.FIRE) ? 0.12 : 0.08)) * (1 - ease((time - cover.gone) / 0.35));
            if (grow <= 0.01) {
                continue;
            }
            double top = cover.pos.getY() + 1;
            Vec3 middle = Vec3.atCenterOf(cover.pos);
            if (cover.state.is(Blocks.FIRE)) {
                double h = 0.5 * grow;
                brush.state(cover.state, new Vec3(middle.x, top + h, middle.z), new Vec3(0.5 * grow, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.5 * grow));
            } else {
                // Une couche de glace qui s'épaissit vers le bas, puis s'amincit en fondant
                double h = 0.505 * grow;
                brush.state(cover.state, new Vec3(middle.x, top + 0.01 - h, middle.z), new Vec3(0.505, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.505));
            }
        }
    }

    /** Poing Éclair : la foudre tombe du ciel sur la cible au moment du coup. */
    private void drawBolt(Brush brush, float time) {
        double shown = pulse(time, bolt - 0.05, 0.03, bolt + 0.25, 0.12);
        if (shown <= 0) {
            return;
        }
        Vec3 to = aim();
        Vec3 from = to.add(side.scale(0.6)).add(0, 7 + target.getBbHeight(), 0);
        RandomSource shape = RandomSource.create(Zap.flicker(time, 60));
        Zap.draw(brush, Zap.path(from, to, 18, 0.6, shape.nextLong()), 0.32 * power, shown, Zap.YELLOW);
        for (int k = 0; k < 2; k++) {
            Zap.bolt(brush, from, to, 0.12 * power, shown, Zap.PALE, Zap.flicker(time, 61 + k));
        }
        brush.bright().color(Zap.YELLOW, 0.45 * shown).sprite(Ink.GLOW, 0, brush.closer(to, girth(target)), (0.8 + girth(target) * 0.6) * power, 0);
    }

    /** Casse-Brique : une brique du muret, d'abord à sa place, puis projetée par le coup. */
    private record Brick(Vec3 home, Vec3 speed, Vec3 axis, double spin) { }

    private static final net.minecraft.world.level.block.state.BlockState BRICKS = net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState();
    private final java.util.List<Brick> bricks = new java.util.ArrayList<>();
    private Vec3 wallAcross = Vec3.ZERO;
    private double brickWide;
    private double brickTall;

    /** Casse-Brique : le muret de vraies briques devant la cible, brique par brique. */
    private void buildWall() {
        Vec3 base = ground(aim()).subtract(forward.scale(girth(target) * 0.5 + 0.4));
        double wide = girth(target) * 1.2 + 0.6;
        double tall = Math.min(1.3, target.getBbHeight() * 0.55 + 0.3);
        int cols = Math.max(2, (int) Math.round(wide / 0.45));
        int rows = Math.max(2, (int) Math.round(tall / 0.4));
        brickWide = wide / cols;
        brickTall = tall / rows;
        wallAcross = side;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Vec3 home = base.add(side.scale((c + 0.5) * brickWide - wide / 2)).add(0, (r + 0.5) * brickTall, 0);
                Vec3 speed = forward.scale(between(2.5, 4.5)).add(0, between(1.5, 3.5) + r * 0.4, 0).add(side.scale(between(-1.5, 1.5)));
                bricks.add(new Brick(home, speed, anywhere(-1).normalize(), between(6, 12)));
            }
        }
    }

    /** Le muret sort du sol, puis vole en éclats au coup. */
    private void drawWall(Brush brush, float time) {
        float broken = hitAt(0);
        double rise = ease((time - (charge - 0.45F)) / 0.15);
        for (Brick brick : bricks) {
            double since = time - broken;
            Vec3 x = wallAcross.scale(brickWide * 0.48);
            Vec3 z = forward.scale(0.14);
            if (since < 0) {
                if (rise > 0.01) {
                    // Il sort du sol en montant
                    double h = brickTall * 0.48 * rise;
                    brush.state(BRICKS, brick.home.subtract(0, (1 - rise) * (brick.home.y - ground(aim()).y), 0), x, new Vec3(0, h, 0), z);
                }
                continue;
            }
            if (since > 0.9) {
                continue;
            }
            Vec3 at = brick.home.add(brick.speed.scale(since)).add(0, -6 * since * since, 0);
            if (at.y < ground(aim()).y - 0.2) {
                continue;
            }
            org.joml.Quaternionf q = new org.joml.Quaternionf().rotationAxis((float) (since * brick.spin), (float) brick.axis.x, (float) brick.axis.y, (float) brick.axis.z);
            double shrink = 1 - ease((since - 0.6) / 0.3);
            brush.state(BRICKS, at, Rocks.turned(q, brickWide * 0.45 * shrink, 0, 0), Rocks.turned(q, 0, brickTall * 0.45 * shrink, 0), Rocks.turned(q, 0, 0, 0.13 * shrink));
        }
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        move(time);
        if (lead && style == Style.BRICK_BREAK && bricks.isEmpty() && time > charge - 0.5F) {
            buildWall();
        }
        while (struck < style.hits && time >= hitAt(struck)) {
            struck++;
            if (hit) {
                strike(struck - 1);
            } else if (struck == 1 && style == Style.HIGH_JUMP_KICK) {
                crash(time);
            }
        }
        for (int i = 0; i < style.hits; i++) {
            double since = time - hitAt(i);
            if (since > -COME && since < HOLD) {
                trail(center(i, since));
            }
        }
    }

    /** Ce que font les corps : il saute, la cible décolle ou s'écrase. */
    private void move(float time) {
        switch (style) {
            case SKY_UPPERCUT -> {
                Nudge.move(attacker, new Vec3(0, 0.9 * breath * pulse(time, strike() - 0.05, 0.12, strike() + 0.45, 0.25), 0));
                if (hit) {
                    Nudge.move(target, new Vec3(0, (0.5 + 0.3 * power) * pulse(time, strike(), 0.1, strike() + 0.55, 0.3), 0));
                }
            }
            case HAMMER_ARM, WOOD_HAMMER -> {
                if (hit) {
                    double squash = pulse(time, strike() - 0.02, 0.05, strike() + 0.3, 0.2);
                    Nudge.swell(target, 0.25 * squash, -0.3 * squash);
                }
            }
            case FAKE_OUT -> {
                if (hit) {
                    Nudge.move(target, new Vec3(0, 0.35 * power * pulse(time, strike(), 0.07, strike() + 0.25, 0.15), 0));
                }
            }
            case CLOSE_COMBAT -> {
                if (time > strike() && time < last()) {
                    Nudge.move(attacker, forward.scale(0.15 * breath * Math.sin((time - strike()) * 40)));
                }
            }
            case LOW_KICK -> {
                if (hit) {
                    // Fauchée aux jambes, elle bascule
                    Nudge.tilt(target, forward, 24 * pulse(time, strike(), 0.08, strike() + 0.45, 0.25));
                }
            }
            case LOW_SWEEP -> {
                if (hit) {
                    // Fauchée, elle bascule
                    Nudge.tilt(target, forward, 30 * pulse(time, strike(), 0.08, strike() + 0.5, 0.25));
                }
            }
            case MEGA_KICK -> {
                if (hit) {
                    Nudge.move(target, forward.scale(0.35 * power * pulse(time, strike(), 0.06, strike() + 0.4, 0.3)));
                }
            }
            case HIGH_JUMP_KICK -> {
                if (crash > 0) {
                    // Il retombe lourdement et se fait mal
                    Nudge.tilt(attacker, side.reverse(), 75 * pulse(time, crash, 0.08, crash + 0.65, 0.25));
                }
            }
            default -> { }
        }
    }

    /** Les coups qui marquent le sol à la fin : un cratère, de l'ombre, des pétales ou des fleurs. */
    private boolean dents() {
        return switch (style) {
            case CROSS_CHOP, MEGA_PUNCH, CRABHAMMER, DRAGON_HAMMER, STOMP, HARD_PRESS, RAGE_FIST, DRAIN_PUNCH, JUMP_KICK, KARATE_CHOP, JET_PUNCH,
                 SHADOW_PUNCH, PAYBACK, FOUL_PLAY, SPIRIT_BREAK, TROP_KICK -> true;
            default -> false;
        };
    }

    /** Le sol se fend et se soulève sous la cible. */
    private void dent(Vec3 ground, float at, boolean heavy) {
        if (crater != null) {
            return;
        }
        double inner = girth(target) * 0.5 + 0.2;
        crater = new Crater(level, random, ground, inner, inner + (heavy ? 1.5 : 1.1) * Math.min(1.4, power), heavy ? 0.85 : 0.6, at, 0.4F);
        add(new Mark(level, Ink.CRACK, null, ground, inner + (heavy ? 0.7 : 0.5) * power, 4, 80));
        dust(ground, (heavy ? 1.0 : 0.7) * power, 10);
    }

    private void strike(int i) {
        Vec3 at = contact(i);
        boolean end = i == style.hits - 1;
        impact(style.look, at, style.force * (style.hits > 2 && !end ? 0.55 : end && style.hits > 2 ? 1.3 : 1));
        Vec3 ground = ground(at);
        if ((style == Style.METEOR_MASH || style == Style.HIGH_JUMP_KICK) && end && lead && hit && crater == null) {
            // Le coup s'abat : le sol se creuse sous la cible
            double inner = girth(target) * 0.5 + 0.2;
            crater = new Crater(level, random, ground, inner, inner + (style == Style.METEOR_MASH ? 1.9 : 1.6) * Math.min(1.4, power), 1.0, hitAt(i), 0.45F);
            add(new Mark(level, Ink.CRACK, null, ground, inner + 0.8 * power, 4, 80));
        }
        if (end && lead && hit) {
            switch (style) {
                case HORN_LEECH -> garden.sprout(level, random, ground, girth(target) * 0.4, girth(target) * 0.5 + 1.8 * Math.min(1.4, power), 15, Garden.MEADOW, 1.05 * Math.min(1.4, power), hitAt(i), 0.3F, end() - 0.3F);
                case SUCKER_PUNCH -> spread = new Spread(level, random, ground, girth(target) * 0.6 + 1.4 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, hitAt(i), hitAt(i) + 0.9F, 0.07);
                case BONE_CLUB, ROCK_SMASH, BULLET_PUNCH, MACH_PUNCH, BONE_RUSH, BONEMERANG -> {
                    if (crater == null) {
                        // Le dernier coup marque le sol : il se fend et se soulève
                        double inner = girth(target) * 0.5 + 0.2;
                        boolean heavy = style == Style.BONE_CLUB || style == Style.ROCK_SMASH;
                        crater = new Crater(level, random, ground, inner, inner + (heavy ? 1.5 : 1.1) * Math.min(1.4, power), heavy ? 0.85 : 0.6, hitAt(i), 0.4F);
                        add(new Mark(level, Ink.CRACK, null, ground, inner + (heavy ? 0.7 : 0.5) * power, 4, 80));
                        dust(ground, 0.8 * power, 10);
                    }
                }
                case CROSS_CHOP, MEGA_PUNCH, STOMP, HARD_PRESS, RAGE_FIST -> dent(ground, hitAt(i), true);
                case DRAIN_PUNCH, JUMP_KICK, KARATE_CHOP -> dent(ground, hitAt(i), false);
                case CRABHAMMER, JET_PUNCH -> {
                    // L'eau gicle et reste en flaque
                    dent(ground, hitAt(i), style == Style.CRABHAMMER);
                    add(new Mark(level, Ink.PUDDLE, null, ground, girth(target) * 0.6 + 0.9 * power, 4, 70));
                    scatter(Look.WATER, at, 10, 0.2 * power, 0.25 * power);
                }
                case DRAGON_HAMMER -> {
                    dent(ground, hitAt(i), true);
                    fires(Ink.DRAGON_FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 7);
                }
                case ICE_HAMMER, TRIPLE_AXEL -> {
                    if (style == Style.ICE_HAMMER) {
                        dent(ground, hitAt(i), true);
                    }
                    freeze(ground, hitAt(i));
                }
                case SHADOW_PUNCH, PAYBACK, FOUL_PLAY -> spread = new Spread(level, random, ground, girth(target) * 0.6 + 1.4 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, hitAt(i), hitAt(i) + 0.9F, 0.07);
                case SPIRIT_BREAK -> spread = new Spread(level, random, ground, girth(target) * 0.6 + 1.5 * Math.min(1.4, power), Spread.petals(), hitAt(i), hitAt(i) + 0.9F, 0.07).thin(random, 0.6).above();
                case TROP_KICK -> garden.sprout(level, random, ground, girth(target) * 0.4, girth(target) * 0.5 + 1.6 * Math.min(1.4, power), 12, Garden.MEADOW, Math.min(1.4, power), hitAt(i), 0.3F, end() - 0.3F);
                case KNOCK_OFF -> {
                    if (crater == null) {
                        double inner = girth(target) * 0.5 + 0.2;
                        crater = new Crater(level, random, ground, inner, inner + 1.4 * Math.min(1.4, power), 0.8, hitAt(i), 0.4F);
                        add(new Mark(level, Ink.CRACK, null, ground, inner + 0.6 * power, 4, 80));
                    }
                }
                default -> { }
            }
        }
        switch (style) {
            case FIRE_PUNCH, BLAZE_KICK -> {
                fires(Ink.FLAME, ground, target.getBbWidth() * 0.6 + 0.4 * power, 8);
                if (style == Style.FIRE_PUNCH && lead) {
                    ignite(ground, hitAt(i));
                }
            }
            case ICE_PUNCH -> {
                if (lead) {
                    freeze(ground, hitAt(i));
                }
            }
            case POISON_JAB -> {
                if (lead) {
                    // Le poison gagne le sol : il devient du mycélium violet
                    spread = new Spread(level, random, ground, girth(target) * 0.6 + 1.4 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, hitAt(i), hitAt(i) + 1.0F, 0.08);
                }
            }
            case THUNDER_PUNCH -> {
                if (lead) {
                    bolt = hitAt(i);
                    Shake.at(at, 1);
                    add(new Mark(level, Ink.SCORCH, null, ground, girth(target) * 0.7 + 0.6 * power, 4, 90));
                    crater = new Crater(level, random, ground, girth(target) * 0.5 + 0.2, girth(target) * 0.5 + 1.4 * Math.min(1.3, power), 0.7, hitAt(i), 0.35F);
                }
            }
            case DUAL_CHOP -> fires(Ink.DRAGON_FLAME, ground, target.getBbWidth() * 0.6 + 0.3 * power, 5);
            case ROCK_SMASH -> {
                for (int k = 0; k < 12; k++) {
                    Vec3 way = anywhere(-0.2).add(forward.scale(0.6));
                    add(Bit.cube(Ink.ROCK_CUBE, at, random.nextInt(18, 32), random).speed(way.scale(between(0.1, 0.22) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).lit().size(between(0.15, 0.3) * power, 0.08));
                }
            }
            case HAMMER_ARM -> {
                Shake.at(at, 1.4);
                if (lead && hit && crater == null) {
                    // Le poing s'abat : le sol se creuse autour de la cible
                    crater = new Crater(level, random, ground, girth(target) * 0.5 + 0.2, girth(target) * 0.5 + 1.8 * Math.min(1.4, power), 1.0, hitAt(i), 0.45F);
                }
                dust(ground, 1.2 * power, 16);
                add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.9 * power, 4, 90));
            }
            case WOOD_HAMMER -> {
                Shake.at(at, 1.6);
                if (lead && hit && crater == null) {
                    crater = new Crater(level, random, ground, girth(target) * 0.5 + 0.2, girth(target) * 0.5 + 2.0 * Math.min(1.4, power), 1.1, hitAt(i), 0.45F);
                }
                dust(ground, 1.3 * power, 16);
                add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.9 * power, 4, 90));
                // Des copeaux et des feuilles volent
                for (int k = 0; k < 14; k++) {
                    Vec3 way = anywhere(0.1);
                    add(shard(Look.GRASS, at, random.nextInt(20, 34)).speed(way.scale(between(0.1, 0.22) * power)).fall(0.02, 0.95).size(0.3 * power, 0.2 * power));
                }
                // Le choc lui revient aussi
                for (int k = 0; k < 10; k++) {
                    add(Bit.sprite(Ink.SPARK, placed(hitAt(i), 0.6), 12, random).speed(anywhere(-0.2).scale(between(0.1, 0.22) * breath)).fall(0.01, 0.9).color(0xFFD870, 1).size(0.4 * breath, 0.1));
                }
            }
            case REVERSAL -> Shake.at(at, 1.1);
            case LOW_SWEEP -> {
                // Le sol est balayé
                dust(ground, 0.9 * power, 12);
                Shake.at(at, 0.7);
            }
            case MEGA_KICK -> {
                Shake.at(at, 1.4);
                burst(at, 0xFFE8B0, 1.6 * power);
                add(Bit.sprite(Ink.RING, at, 9, random).color(0xFFF4D8, 1).size(0.5 * power, 3 * power));
                for (int k = 0; k < 5; k++) {
                    add(Bit.sprite(Ink.STAR, at, 18, random).speed(anywhere(0.3).scale(0.1 * power)).fall(0.004, 0.9).color(0xFFE070, 1).size(0.35 * power, 0.1));
                }
            }
            case BRANCH_POKE -> scatter(Look.GRASS, at, 6, 0.12 * power, 0.2 * power);
            case KNOCK_OFF -> {
                // Ce qu'elle tenait vole au loin en tournant
                Shake.at(at, 0.8);
                add(Bit.sprite(Ink.STAR, at, 26, random).speed(forward.scale(0.16).add(side.scale(0.08)).add(0, 0.24, 0)).fall(0.02, 0.97).color(0xFFE070, 1).size(0.45 * power, 0.35 * power));
                add(Bit.sprite(Ink.FLASH, at, 8, random).color(0xFFF0B0, 1).size(0.8 * power, 0.2));
            }
            case COUNTER -> {
                // Le coup rendu : une onde rouge
                Shake.at(at, 1.2);
                burst(at, 0xFF5040, 1.3 * power);
                add(Bit.sprite(Ink.RING, at, 9, random).color(0xFF7050, 1).size(0.5 * power, 2.8 * power));
            }
            case NEEDLE_ARM -> {
                // Les épines restent plantées un instant
                for (int k = 0; k < 12; k++) {
                    add(Bit.spike(Ink.CRYSTAL, at, anywhere(0).scale(between(0.3, 0.6) * power), random.nextInt(8, 14), random).color(0x9CD860, 1).lit());
                }
                scatter(Look.GRASS, at, 8, 0.15 * power, 0.25 * power);
            }
            case SKY_UPPERCUT -> {
                for (int k = 0; k < 10; k++) {
                    add(smoke(Look.WIND, at.add(anywhere(-0.5).scale(0.4 * power)), 14).speed(new Vec3(0, between(0.12, 0.25), 0)).size(0.3 * power, 0.7 * power));
                }
            }
            case BRICK_BREAK -> {
                Shake.at(at, 1.2);
                // Des briques volent
                for (int k = 0; k < 16; k++) {
                    add(Bit.cube(Ink.ROCK_CUBE, at, random.nextInt(20, 34), random).speed(anywhere(0).add(forward.scale(0.4)).scale(between(0.12, 0.26) * power)).fall(0.035, 0.97).floor(ground.y + 0.06).color(0xE88868, 1).lit().size(between(0.16, 0.32) * power, 0.08));
                }
                add(Bit.sprite(Ink.RING, at, 8, random).color(0xFFE0B0, 1).size(0.4 * power, 2.6 * power));
            }
            case THUNDEROUS_KICK -> {
                Shake.at(at, 1.3);
                burst(at, Zap.YELLOW, 1.5 * power);
                for (int k = 0; k < 12; k++) {
                    // Sa défense tombe
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = body(target, between(0.5, 1.1)).add(Math.cos(angle) * girth(target) * 0.9, 0, Math.sin(angle) * girth(target) * 0.9);
                    add(Bit.sprite(Ink.SPARK, spot, random.nextInt(12, 20), random).speed(new Vec3(0, -0.06, 0)).color(0x80B0FF, 1).size(0.32 * power, 0.1));
                }
            }
            case DYNAMIC_PUNCH -> {
                // Des étoiles tournent autour de sa tête : elle est confuse
                for (int k = 0; k < 10; k++) {
                    double angle = Math.PI * 2 * k / 10;
                    Vec3 spot = body(target, 1.05).add(Math.cos(angle) * girth(target) * 0.7, 0, Math.sin(angle) * girth(target) * 0.7);
                    add(Bit.sprite(Ink.STAR, spot, random.nextInt(20, 30), random).speed(new Vec3(-Math.sin(angle), 0.01, Math.cos(angle)).scale(0.05 * power)).color(k % 2 == 0 ? 0xFFFFFF : 0xFFE070, 1).size(0.3 * power, 0.08));
                }
            }
            case FORCE_PALM -> {
                Shake.at(at, 1.1);
                burst(at, 0x80C0FF, 1.3 * power);
            }
            case METEOR_MASH -> {
                Shake.at(at, 1.3);
                burst(at, 0xFFE8A0, 1.1 * power);
                add(Bit.sprite(Ink.RING, at, 9, random).color(0xE8F0FF, 1).size(0.5 * power, 3 * power));
                for (int k = 0; k < 8; k++) {
                    add(Bit.sprite(Ink.STAR, at, random.nextInt(14, 22), random).speed(anywhere(0.2).scale(between(0.08, 0.16) * power)).fall(0.004, 0.9).color(k % 2 == 0 ? 0xFFFFFF : 0xFFE070, 1).size(0.32 * power, 0.08));
                }
            }
            case BONE_RUSH -> add(Bit.sprite(Ink.RING, at, 7, random).color(0xB8DCFF, 1).size(0.3 * power, 1.6 * power));
            default -> { }
        }
        if (grand()) {
            // Chaque coup éclate, et le dernier fend le sol
            add(Bit.sprite(Ink.FLASH, at, 5, random).color(end ? 0xFFFFFF : palette()[2], 1).size((end ? 2.6 : 0.9) * power, 0.3));
            Shake.at(at, end ? 2.4 : 0.5);
            if (end) {
                finale = hitAt(i);
                finalAt = at;
                knock(0.45);
                burst(at, palette()[1], 1.7 * power);
                debris(ground, 18, 0.35 * power);
                dust(ground, 1.6 * power, 18);
                add(new Mark(level, Ink.CRACK, null, ground, 1.5 * power + target.getBbWidth() * 0.5, 3, 110));
                cracks = cracks(ground, 9, 2.6 * power);
            }
        }
        if (style == Style.CLOSE_COMBAT && end) {
            // Il baisse sa garde : sa défense tombe
            for (int k = 0; k < 10; k++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = placed(hitAt(i), between(0.6, 1.1)).add(Math.cos(angle) * girth(attacker) * 0.8, 0, Math.sin(angle) * girth(attacker) * 0.8);
                add(Bit.sprite(Ink.SPARK, spot, random.nextInt(12, 20), random).speed(new Vec3(0, -0.06, 0)).color(0x80B0FF, 1).size(0.3 * breath, 0.1));
            }
        }
    }

    /** Pied Voltige raté : il s'écrase au sol. */
    private void crash(float time) {
        crash = time;
        Vec3 feet = placed(time, 0);
        Shake.at(feet, 1);
        dust(new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), bulk * 0.8, 14);
        for (int k = 0; k < 10; k++) {
            add(Bit.sprite(Ink.SPARK, placed(time, 0.5), 12, random).speed(anywhere(-0.2).scale(between(0.1, 0.22) * breath)).fall(0.01, 0.9).color(0xFFD870, 1).size(0.4 * breath, 0.1));
        }
    }

    /** Ce que le membre laisse derrière lui. */
    private void trail(Vec3 at) {
        switch (style.look) {
            case FIRE -> add(puff(Look.FIRE, at.add(anywhere(-1).scale(width * 0.4)), 9).speed(new Vec3(0, 0.04, 0)).size(0.6 * width, 0.15));
            case DRAGON -> add(puff(Look.DRAGON, at.add(anywhere(-1).scale(width * 0.4)), 9).speed(new Vec3(0, 0.04, 0)).size(0.5 * width, 0.15));
            case GHOST -> add(smoke(Look.GHOST, at.add(anywhere(-1).scale(width * 0.4)), 14).size(0.5 * width, 1.1 * width));
            case DARK -> add(smoke(Look.DARK, at.add(anywhere(-1).scale(width * 0.4)), 14).size(0.5 * width, 1.1 * width));
            case AURA -> add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).scale(width * 0.5)), 8, random).speed(anywhere(-1).scale(0.03)).color(0x80C0FF, 1).size(0.25 * width, 0.05));
            case STEEL -> add(Bit.sprite(Ink.STAR, at.add(anywhere(-1).scale(width * 0.4)), 10, random).speed(new Vec3(0, 0.02, 0)).color(0xFFF0B0, 1).size(0.3 * width, 0.05));
            case ELECTRIC -> add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).scale(width * 0.5)), 7, random).speed(anywhere(-1).scale(0.05)).color(Zap.YELLOW, 1).size(0.3 * width, 0.05));
            case WATER -> add(Bit.sprite(Ink.BUBBLE, at.add(anywhere(-1).scale(width * 0.4)), 12, random).speed(new Vec3(0, 0.03, 0)).color(0xB8E8FF, 0.9).size(0.16 * width, 0.22 * width));
            case ICE -> add(Bit.sprite(Ink.SPARK, at.add(anywhere(-1).scale(width * 0.5)), 10, random).speed(new Vec3(0, -0.02, 0)).color(0xD8F6FF, 1).size(0.28 * width, 0.05));
            case POISON -> add(Bit.sprite(Ink.BUBBLE, at.add(anywhere(-1).scale(width * 0.4)), 12, random).speed(new Vec3(0, 0.03, 0)).color(0xC070F0, 0.9).size(0.18 * width, 0.25 * width));
            default -> { }
        }
    }

    /** Le point touché par le coup {@code i}. Raté, il frappe dans le vide à côté. */
    private Vec3 contact(int i) {
        if (!hit) {
            return body(target, 0.5).add(side.scale(target.getBbWidth() * 0.5 + 0.8));
        }
        double wide = target.getBbWidth();
        if (style == Style.LOW_SWEEP) {
            // Au ras du sol, dans les jambes
            return body(target, 0.12).subtract(forward.scale(wide * 0.4));
        }
        return switch (style.move) {
            case RISE -> body(target, 0.35).subtract(forward.scale(wide * 0.45));
            case DROP -> body(target, 0.92).subtract(forward.scale(wide * 0.25));
            default -> {
                if (style.hits <= 2) {
                    yield aim().add(side.scale((style.hits == 2 ? (i == 0 ? -0.22 : 0.22) : 0) * wide));
                }
                // Partout sur la cible
                double across = ((i * 5) % 7 / 3.0 - 1) * 0.35;
                double high = (i * 3) % 5 / 4.0 - 0.5;
                yield aim().add(side.scale(across * (wide + 0.3))).add(0, high * 0.5 * target.getBbHeight(), 0);
            }
        };
    }

    /** Dans quel sens va le coup {@code i}. */
    private Vec3 way(int i) {
        double turn = style.hits > 1 && i % 2 == 1 ? -1 : 1;
        return switch (style.move) {
            case STRAIGHT, SWING -> forward.add(side.scale(0.25 * turn)).normalize();
            case SIDE -> forward.scale(0.45).add(side.scale(turn)).normalize();
            case RISE -> forward.scale(0.45).add(0, 1, 0).normalize();
            case DROP -> forward.scale(style.limb == Limb.HAMMER ? 0.15 : 0.55).add(side.scale(style.hits > 1 ? 0.3 * turn : 0)).add(0, -1, 0).normalize();
        };
    }

    /** Le milieu du membre, {@code since} secondes après le choc, négatif avant. */
    private Vec3 center(int i, double since) {
        double coming = ease((since + COME) / COME);
        double going = ease((since - HOLD) / FADE);
        Vec3 contact = contact(i);
        if (style.move == Move.SWING) {
            // Un coup de pied circulaire, qui arrive par le côté
            double radius = reach * 0.9;
            Vec3 pivot = contact.subtract(forward.scale(radius));
            return pivot.add(forward.yRot((float) (1.7 * (1 - coming))).scale(radius * (1 - 0.2 * going))).subtract(heading(i, since).scale(0.45 * width));
        }
        Vec3 way = way(i);
        return contact.subtract(way.scale(reach * (1 - coming) + 0.25 * reach * going + 0.45 * width));
    }

    /** Où regarde le membre. Pour un coup circulaire, il suit sa courbe. */
    private Vec3 heading(int i, double since) {
        if (style.move != Move.SWING) {
            return way(i);
        }
        double coming = ease((since + COME) / COME);
        return forward.yRot((float) (1.7 * (1 - coming) - Math.PI / 2)).add(forward.scale(0.3)).normalize();
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (grand()) {
            spectacle(brush, time);
        }
        if (!bricks.isEmpty()) {
            drawWall(brush, time);
        }
        if (!covers.isEmpty()) {
            drawCovers(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (bolt >= 0) {
            drawBolt(brush, time);
        }
        if (style == Style.REVERSAL || style == Style.REVENGE || grand()) {
            aura(brush, style == Style.WOOD_HAMMER ? 0x9CFF50 : style.tint, pulse(time, 0.2, 0.3, last() + 0.25, 0.25), time);
        }
        for (int i = 0; i < style.hits; i++) {
            double since = time - hitAt(i);
            if (since < -COME || since > HOLD + FADE) {
                continue;
            }
            limb(brush, i, since, time);
        }
        if (style.move == Move.SWING) {
            ribbon(brush, time);
        }
        if ((style == Style.MACH_PUNCH || style == Style.BULLET_PUNCH) && time > charge && time < strike() + 0.08F) {
            // Des traits de vitesse derrière lui
            Vec3 center = shown(attacker, 0.5, brush);
            for (int i = 0; i < 6; i++) {
                Vec3 start = center.add(side.scale((i - 2.5) * 0.2 * bulk)).add(0, ((i * 3) % 5 - 2) * 0.13 * attacker.getBbHeight(), 0);
                brush.bright().color(i % 2 == 0 ? 0xFFFFFF : style.tint, 0.85).streak(Ink.BEAM, start, start.subtract(forward.scale((1.4 + 0.4 * (i % 3)) * breath)), 0.08 * breath);
            }
        }
        if (hit) {
            after(brush, time);
        }
        if (hit && (style.look == Look.ELECTRIC || style == Style.FORCE_PALM)) {
            // La cible est électrocutée un instant
            double zap = pulse(time, hitAt(0), 0.03, hitAt(0) + 0.45, 0.1);
            if (zap > 0) {
                Zap.crackle(brush, shown(target, 0.5, brush), girth(target) * 0.6, 3, 0.06 * power, zap, Zap.YELLOW, Zap.flicker(time, 40));
            }
        }
    }

    /** Ont droit au grand spectacle : Close Combat, Dynamo-Poing, Mitra-Poing, Martobois, Marteau Gigatonne, Pied Voltige, Ultimawashi et Talon-Marteau. */
    private boolean grand() {
        return style == Style.CLOSE_COMBAT || style == Style.DYNAMIC_PUNCH || style == Style.FOCUS_PUNCH || style == Style.GIGATON_HAMMER || style == Style.WOOD_HAMMER
                || style == Style.HIGH_JUMP_KICK || style == Style.MEGA_KICK || style == Style.AXE_KICK;
    }

    /** Les couleurs du grand spectacle : teinte du monde, lueur, pâleur du choc, onde. Martobois est vert. */
    private int[] palette() {
        return switch (style) {
            case WOOD_HAMMER -> new int[] {0x061404, 0x9CFF50, 0xF0FFD8, 0x60D040};
            case MEGA_KICK -> new int[] {0x101014, 0xFFE8A0, 0xFFFFFF, 0xFFD070};
            case AXE_KICK -> new int[] {0x140608, 0xFF6050, 0xFFE0D8, 0xFF5040};
            default -> new int[] {0x1A0804, 0xFF8030, 0xFFE0B0, 0xFF7030};
        };
    }

    /** Close Combat : le monde s'assombrit pendant la rafale, puis le dernier coup fait trembler tout le terrain. */
    private void spectacle(Brush brush, float time) {
        int[] c = palette();
        float since = finale < 0 ? -1 : time - finale;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, c[0], 0.42 * pulse(time, 0.2, 0.4, end(), 0.5) * (1 - 0.4 * boom));
        flash(brush, c[2], 0.28 * boom);
        if (hit && time > strike() && finale < 0) {
            // La cible prend coup sur coup : elle rougeoit
            brush.bright().color(c[3], 0.3).sprite(Ink.GLOW, 0, brush.closer(shown(target, 0.5, brush), girth(target)), girth(target) * 3, 0);
        }
        if (since < 0 || finalAt == null) {
            return;
        }
        Vec3 ground = ground(finalAt);
        double fading = pulse(since, 0, 0.03, 0.9, 0.5);
        double big = ease(since / 0.4);
        brush.bright().color(c[1], 0.45 * fading).bubble(Ink.HALO, finalAt, power * (0.5 + 1.2 * big), power * (0.4 + 0.9 * big), 1, 4, time * 2);
        brush.color(c[2], 0.8 * boom).sprite(Ink.GLOW, 0, brush.closer(finalAt, 0.5), 5 * power, 0);
        shockwave(brush, ground, since / 0.5, 4.2 * power, c[2]);
        shockwave(brush, ground, (since - 0.1) / 0.6, 5 * power, c[3]);
        glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, 0.8, 0.5), c[1], 0.2 * power);
    }

    private void limb(Brush brush, int i, double since, float time) {
        double coming = ease((since + COME) / COME);
        double going = ease((since - HOLD) / FADE);
        double size = width * (0.55 + 0.45 * coming) * (1 - going);
        if (size < 0.02) {
            return;
        }
        Vec3 way = heading(i, since);
        Vec3 middle = brush.closer(center(i, since), girth(target) * 0.9);
        Vec3 front = way;
        Vec3 up = Math.abs(way.y) > 0.7 ? forward : new Vec3(0, 1, 0);
        if (style.limb == Limb.HAND && style.move == Move.DROP) {
            // Un coup du tranchant de la main
            front = side.scale(i % 2 == 0 ? 1 : -1);
            up = forward;
        }
        Limb limb = style == Style.CLOSE_COMBAT && i % 3 == 1 ? Limb.FOOT : style.limb;
        double shown = coming * (1 - going);
        brush.bright().color(style.look.glow, 0.5 * shown).streak(Ink.HALO, middle, middle.subtract(way.scale(reach * 1.1)), size * 1.2);
        for (int k = -1; k <= 1; k++) {
            Vec3 start = middle.add(Brush.across(way).scale(k * 0.35 * size)).add(0, (k == 0 ? 0.3 : -0.2) * size, 0);
            brush.color(0xFFFFFF, 0.8 * shown).streak(Ink.BEAM, start, start.subtract(way.scale(reach * (1.2 + 0.2 * k))), 0.07 * size);
        }
        if (style.look == Look.FIRE || style.look == Look.DRAGON || style.look == Look.GHOST) {
            Ink flame = style.look == Look.FIRE ? Ink.FLAME : style.look == Look.GHOST ? Ink.GHOST_FLAME : Ink.DRAGON_FLAME;
            for (int k = 0; k < 3; k++) {
                double angle = k * 2.1 + time * 7;
                Vec3 base = middle.add(Brush.across(way).scale(Math.cos(angle) * 0.35 * size)).subtract(way.scale(0.3 * size)).add(0, -0.3 * size, 0);
                brush.color(0xFFFFFF, 1).crossed(flame, (int) (time * 18) + k, base, base.add(0, 1.1 * size, 0).subtract(way.scale(0.4 * size)), 0.8 * size, angle);
            }
        } else if (style.look == Look.DARK) {
            brush.color(0x3A1E5A, 0.7 * shown).sprite(Ink.PUFF, 2, middle, size * 2.4, time);
        } else if (style.look == Look.ELECTRIC) {
            Zap.crackle(brush, middle, size * 0.9, 3, 0.05 * size, shown, Zap.YELLOW, Zap.flicker(time, i));
        }
        if (style == Style.METEOR_MASH) {
            // Une comète : une longue traîne dorée et des étoiles
            brush.bright().color(0xFFD870, 0.6 * shown).streak(Ink.HALO, middle, middle.subtract(way.scale(reach * 2.2)), size * 1.9);
            for (int k = 0; k < 3; k++) {
                double back = (time * 3 + k / 3.0) % 1;
                Vec3 star = middle.subtract(way.scale(reach * 1.8 * back)).add(Brush.across(way).scale((k - 1) * 0.3 * size));
                brush.color(0xFFF4C0, shown * (1 - back)).sprite(Ink.STAR, 0, star, size * 0.6 * (1 - back), time * 5 + k);
            }
        }
        brush.bright().color(style.look.glow, 0.45 * shown).sprite(Ink.GLOW, 0, middle, size * 2.6, 0);
        int tint = style == Style.CLOSE_COMBAT && i % 2 == 1 ? 0xFFC070 : style.tint;
        limb.draw(brush.bright(), tint, middle, front, up, size);
    }

    /** Le ruban de feu du coup de pied circulaire. */
    private void ribbon(Brush brush, float time) {
        double since = time - hitAt(0);
        if (since < -COME + 0.03 || since > HOLD + FADE) {
            return;
        }
        int steps = 10;
        Vec3[] path = new Vec3[steps + 1];
        double[] radius = new double[steps + 1];
        for (int k = 0; k <= steps; k++) {
            double back = Math.min(since + COME, 0.14) * (steps - k) / steps;
            path[k] = brush.closer(center(0, since - back), girth(target) * 0.9);
            radius[k] = width * 0.5 * k / steps * (1 - ease((since - HOLD) / FADE));
        }
        brush.bright().color(0xFFFFFF, 0.9).tube(Ink.FIRE_STREAM, path, radius, 8, 1.4, -time * 6);
        brush.color(Look.FIRE.glow, 0.5).tube(Ink.HALO, path, radius, 8, 2, -time * 6);
    }

    /** Ce qui reste sur la cible après le coup. */
    private void after(Brush brush, float time) {
        double since = time - last();
        Vec3 at = contact(style.hits - 1);
        switch (style) {
            case ROCK_SMASH -> {
                double shown = pulse(time, last(), 0.04, last() + 0.6, 0.25);
                if (shown > 0) {
                    brush.color(0xFFFFFF, shown).sprite(Ink.CRACK, 0, brush.closer(at, girth(target)), (1.1 + 0.3 * power) * Math.min(1, since * 12), 0.4F);
                }
            }
            case HAMMER_ARM -> {
                Vec3 ground = ground(at).add(0, 0.06, 0);
                for (int k = 0; k < 2; k++) {
                    double done = (since - k * 0.1) / 0.45;
                    if (done > 0 && done < 1) {
                        double radius = target.getBbWidth() * 0.5 + (0.4 + 2.2 * ease(done)) * power;
                        brush.bright().color(0xFFD8A8, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
                    }
                }
            }
            case REVERSAL, FORCE_PALM -> {
                // L'onde traverse la cible
                for (int k = 0; k < 3; k++) {
                    double done = (since - k * 0.07) / 0.35;
                    if (done > 0 && done < 1) {
                        Vec3 ring = at.add(forward.scale((0.2 + 0.5 * k + done) * power));
                        Vec3 half = forward.scale(0.1 * power);
                        double radius = (0.4 + 0.3 * k + 0.9 * ease(done)) * power;
                        brush.bright().color(k % 2 == 0 ? 0xFFFFFF : style.tint, 1 - done).tube(Ink.BEAM, new Vec3[]{ring.subtract(half), ring.add(half)}, new double[]{radius, radius * 1.1}, 16, 0.5, 0, 5, time);
                    }
                }
            }
            case POWER_UP_PUNCH -> {
                // Sa force monte, en anneaux rouges
                double shown = pulse(time, last() + 0.05, 0.15, end(), 0.25);
                aura(brush, style.tint, shown, time);
                Vec3 feet = shown(attacker, 0, brush);
                double far = girth(attacker);
                for (int k = 0; k < 3 && shown > 0; k++) {
                    double rise = (time * 1.6 + k / 3.0) % 1;
                    brush.bright().color(style.tint, 0.9 * shown * (1 - rise)).band(Ink.BEAM, feet.add(0, rise * attacker.getBbHeight() * 1.3, 0), far, far, 0.14 * breath, 5, time);
                }
            }
            case WOOD_HAMMER -> {
                Vec3 ground = ground(at).add(0, 0.06, 0);
                for (int k = 0; k < 2; k++) {
                    double done = (since - k * 0.1) / 0.45;
                    if (done > 0 && done < 1) {
                        double radius = target.getBbWidth() * 0.5 + (0.4 + 2.3 * ease(done)) * power;
                        brush.bright().color(0xD8FFA8, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
                    }
                }
            }
            case SKY_UPPERCUT -> {
                double shown = pulse(time, last(), 0.05, last() + 0.5, 0.2);
                if (shown > 0) {
                    Vec3 feet = shown(target, 0, brush);
                    double rise = ease(since / 0.5);
                    double far = girth(target);
                    brush.bright().color(0xFFFFFF, 0.8 * shown).band(Ink.WIND, feet.add(0, rise * target.getBbHeight() * 0.8, 0), far * 0.9, far * 1.2, target.getBbHeight() * 0.9, 3, time * 4);
                }
            }
            default -> { }
        }
    }
}
