package fr.cobblecopains.client.attack;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Jet-Pierres, Éboulement, Anti-Air et Pouvoir Antique : des rochers sortent du sol et sont lancés, ou tombent du ciel. Dégommage lance un objet, Picots sème des pointes, Jackpot lance des pièces, Atout lance des cartes. */
final class RockAttack extends VolleyAttack {
    enum Style {
        ROCK_THROW(3, 0.15F),
        ROCK_SLIDE(9, 0.07F),
        /** Anti-Air : un seul gros rocher, qui plaque la cible au sol. */
        SMACK_DOWN(1, 0),
        /** Dégommage : il lance l'objet qu'il tient. */
        FLING(1, 0),
        /** Picots : des pointes lancées en cloche se plantent autour de la cible. */
        SPIKES(6, 0.06F),
        /** Pouvoir Antique : des rochers dorés s'élèvent en cercle autour de lui, puis filent vers la cible. */
        ANCIENT_POWER(5, 0.08F),
        /** Jackpot : une pluie de pièces d'or, qui restent un moment par terre. */
        PAY_DAY(8, 0.06F),
        /** Atout : des cartes à jouer, lancées en éventail. */
        TRUMP_CARD(5, 0.09F);

        private final int count;
        private final float gap;

        Style(int count, float gap) {
            this.count = count;
            this.gap = gap;
        }
    }

    /** La lueur de Pouvoir Antique. */
    private static final int GOLD = 0xFFDC90;
    private final Style style;
    private boolean cracked;

    RockAttack(Setup setup, Style style) {
        super(setup, style.count, style.gap);
        this.style = style;
    }

    /** Les rochers sortis du sol devant lui. */
    private boolean thrown() {
        return style == Style.ROCK_THROW || style == Style.SMACK_DOWN || style == Style.ANCIENT_POWER;
    }

    /** Ce qui tombe du ciel. */
    private boolean sky() {
        return style == Style.ROCK_SLIDE;
    }

    private double size(int index) {
        return switch (style) {
            case ROCK_THROW -> (0.5 + 0.1 * (index % 2)) * power;
            case SMACK_DOWN -> 0.75 * power;
            case FLING -> 0.32 * power;
            case SPIKES -> 0.22 * power;
            case PAY_DAY -> 0.34 * power;
            case TRUMP_CARD -> 0.4 * power;
            case ANCIENT_POWER -> 0.32 * power;
            case ROCK_SLIDE -> (0.45 + 0.2 * (index % 3)) * power;
        };
    }

    /** Jet-Pierres : où attend le rocher {@code index}, sorti du sol devant l'attaquant. */
    private Vec3 waiting(int index, float time) {
        if (style == Style.ANCIENT_POWER) {
            // En cercle autour de lui, ils tournent en montant
            double angle = Math.PI * 2 * index / style.count + time * 1.2;
            double far = girth(attacker) + 0.5 * breath;
            Vec3 feet = body(attacker, 0);
            double floor = groundBelow(level, feet.add(0, 1, 0));
            double risen = ease((time - 0.15 - 0.08 * index) / 0.4);
            double height = (0.5 + 0.25 * (index % 3)) * attacker.getBbHeight() + 0.1 * Math.sin(time * 5 + index);
            return new Vec3(feet.x + Math.cos(angle) * far, floor - 0.4 + (height + 0.4) * risen, feet.z + Math.sin(angle) * far);
        }
        Vec3 base = body(attacker, 0).add(forward.scale(girth(attacker) + 0.3)).add(side.scale((index - (style.count - 1) / 2.0) * 0.8 * breath));
        double floor = groundBelow(level, base.add(0, 1, 0));
        double risen = ease((time - 0.2 - 0.1 * index) / 0.35);
        double height = (0.7 + 0.35 * index) * breath + 0.12 * Math.sin(time * 6 + index);
        return new Vec3(base.x, floor - 0.4 + (height + 0.4) * risen, base.z);
    }

    @Override
    protected void tick(float time) {
        if (thrown() && !cracked && time > 0.2F) {
            cracked = true;
            Vec3 feet = waiting(1, 0);
            add(new Mark(level, Ink.CRACK, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), 1.1 * breath, 6, 70));
            for (int i = 0; i < 3; i++) {
                dust(waiting(i, 0), 0.4 * breath, 6);
            }
        }
        if (thrown() && time > 0.2F && time < charge) {
            for (int i = 0; i < style.count; i++) {
                if (style == Style.ANCIENT_POWER && random.nextInt(3) == 0) {
                    add(Bit.sprite(Ink.SPARK, waiting(i, time).add(anywhere(-1).scale(size(i) * 0.6)), 10, random).speed(new Vec3(0, 0.03, 0)).color(GOLD, 1).size(0.2 * power, 0.06));
                }
                if (random.nextInt(3) == 0) {
                    add(shard(Look.ROCK, waiting(i, time), 16).speed(anywhere(-0.5).scale(0.04)).fall(0.03, 0.97).size(0.1 * power, 0.04));
                }
            }
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        if (thrown()) {
            return shot(index, waiting(index, charge + index * gap), 0.05, 0.12);
        }
        if (style == Style.TRUMP_CARD) {
            return shot(index, body(attacker, 0.65).add(forward.scale(attacker.getBbWidth() * 0.5)), 0.12, 0.06);
        }
        if (style == Style.PAY_DAY) {
            return shot(index, body(attacker, 0.65).add(forward.scale(attacker.getBbWidth() * 0.5)), 0.04, between(0.1, 0.25));
        }
        if (style == Style.FLING) {
            return shot(index, body(attacker, 0.65).add(forward.scale(attacker.getBbWidth() * 0.5)), 0, 0.25);
        }
        if (style == Style.SPIKES) {
            // Elles retombent au sol, tout autour de la cible
            double angle = Math.PI * 2 * index / style.count + between(-0.3, 0.3);
            double far = (hit ? girth(target) : 0.3) + between(0.4, 1.1) * power;
            Vec3 spot = (hit ? body(target, 0) : aim()).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            Vec3 to = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)) + 0.1, spot.z);
            return shot(index, body(attacker, 0.7), to, 0.05, 0.35);
        }
        // Éboulement : ils tombent du ciel autour de la cible, et sur elle
        boolean last = index == style.count - 1;
        double wide = last ? 0 : target.getBbWidth() * 0.5 + 1.1;
        Vec3 to = aim().add(side.scale(between(-wide, wide))).add(forward.scale(between(-wide, wide) * 0.6));
        if (!last && index % 2 == 1) {
            to = new Vec3(to.x, groundBelow(level, new Vec3(to.x, body(target, 0).y + 1, to.z)) + size(index) * 0.4, to.z);
        }
        Vec3 from = to.add(side.scale(between(-0.6, 0.6))).add(0, 4.5 + target.getBbHeight() + index * 0.25, 0);
        for (int i = 0; i < 3; i++) {
            add(smoke(Look.ROCK, from.add(anywhere(-1).scale(0.5)), 16).speed(anywhere(-1).scale(0.03)).size(0.5 * power, 1.2 * power));
        }
        return shot(index, from, to, 0, 0);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (style == Style.PAY_DAY || style == Style.TRUMP_CARD) {
            add(Bit.sprite(Ink.SPARK, at, 8, random).color(0xFFE070, 1).size(0.2 * power, 0.05));
            return;
        }
        if (style == Style.FLING || style == Style.SPIKES) {
            add(Bit.sprite(Ink.SPARK, at, 8, random).color(0xFFFFFF, 0.8).size(0.18 * power, 0.05));
            return;
        }
        add(smoke(Look.ROCK, at.add(anywhere(-1).scale(size(shot.index) * 0.4)), 12).size(0.3 * power, 0.8 * power));
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        Vec3 ground = ground(shot.to);
        if (style == Style.SPIKES) {
            // Les pointes restent plantées
            for (int i = 0; i < 3; i++) {
                Vec3 way = anywhere(0).multiply(0.5, 0, 0.5).add(0, 1, 0).scale(between(0.25, 0.4) * power);
                add(Bit.spike(Ink.CRYSTAL, new Vec3(shot.to.x, groundBelow(level, shot.to.add(0, 1, 0)) - 0.02, shot.to.z), way, random.nextInt(50, 70), random).color(0xB0A088, 1).lit());
            }
            dust(ground, 0.3 * power, 4);
            return;
        }
        if (style == Style.TRUMP_CARD) {
            if (last) {
                impact(Look.STAR, shot.to, 1.5);
            } else {
                burst(shot.to, 0xFFF0D0, 0.7 * power);
                knock(0.06);
            }
            Ink sign = shot.index % 2 == 0 ? Ink.HEART : Ink.STAR;
            for (int i = 0; i < 4; i++) {
                add(Bit.sprite(sign, shot.to, random.nextInt(12, 20), random).speed(anywhere(0).scale(between(0.07, 0.14) * power)).fall(0.008, 0.92).color(sign == Ink.HEART ? 0xFFFFFF : 0xFFE070, 1).size(0.28 * power, 0.08));
            }
            return;
        }
        if (style == Style.PAY_DAY) {
            if (last) {
                impact(Look.STAR, shot.to, 1.3);
            } else {
                burst(shot.to, 0xFFE070, 0.6 * power);
                knock(0.04);
            }
            // Les pièces rebondissent et restent par terre
            for (int i = 0; i < 3; i++) {
                add(Bit.cube(Ink.KNUCKLE, shot.to, random.nextInt(35, 55), random).speed(anywhere(0.3).scale(between(0.08, 0.18) * power)).fall(0.035, 0.96)
                        .floor(ground.y + 0.05).color(0xFFCC30, 1).lit().size(0.12 * power, 0.1 * power));
            }
            return;
        }
        if (style == Style.FLING) {
            impact(Look.NORMAL, shot.to, 1.2);
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.STAR, shot.to, random.nextInt(10, 18), random).speed(anywhere(0).scale(between(0.06, 0.14) * power)).fall(0.01, 0.92).color(0xFFE890, 1).size(0.22 * power, 0.06));
            }
            return;
        }
        if (style == Style.SMACK_DOWN) {
            // La cible est plaquée au sol
            impact(Look.ROCK, shot.to, 1.6);
            Shake.at(shot.to, 1.1);
            knock(0.2);
            dust(ground, 1.2 * power, 14);
            add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + 0.8 * power, 4, 80));
            add(Bit.sprite(Ink.SLASH, shot.to, 7, random).turn(1.57).color(0xFFF0D0, 1).size(1.4 * power, 2.4 * power));
        }
        if (style == Style.ANCIENT_POWER) {
            burst(shot.to, GOLD, (last ? 1.2 : 0.7) * power);
        }
        if (last) {
            impact(Look.ROCK, shot.to, thrown() ? 1.4 : 1.8);
            dust(ground, 1.1 * power, 12);
        } else {
            burst(shot.to, Look.ROCK.glow, 0.8 * power);
            Shake.at(shot.to, 0.6);
            knock(0.1);
            dust(ground, 0.5 * power, 6);
        }
        for (int i = 0; i < (last ? 10 : 4); i++) {
            add(Bit.cube(Ink.ROCK_CUBE, shot.to, random.nextInt(18, 32), random).speed(anywhere(0.2).scale(between(0.1, 0.22) * power)).fall(0.035, 0.97)
                    .floor(ground.y + 0.06).lit().size(between(0.12, 0.26) * power, 0.06));
        }
        if (sky()) {
            // Le rocher roule encore un peu
            add(Bit.cube(Ink.ROCK_CUBE, shot.to, random.nextInt(24, 34), random).speed(forward.scale(0.06).add(side.scale(between(-0.05, 0.05)))).fall(0.03, 0.95)
                    .floor(ground.y + size(shot.index) * 0.4).lit().size(size(shot.index) * 0.8, size(shot.index) * 0.5));
        }
    }

    /** Atout : une carte blanche, avec un cœur ou une étoile sur chaque face. */
    private static void card(Brush brush, Vec3 at, double size, double turn, boolean heart) {
        Vec3 out = new Vec3(Math.cos(turn), 0.25, Math.sin(turn)).normalize();
        Vec3 across = Brush.across(out);
        Vec3 up = across.cross(out).normalize();
        brush.litAt(at).color(0xFFFFFF, 1).box(Ink.KNUCKLE, at, across.scale(size * 0.36), up.scale(size * 0.5), out.scale(size * 0.025));
        for (int face = -1; face <= 1; face += 2) {
            brush.bright().color(heart ? 0xFFFFFF : 0xFFC030, 1).plate(heart ? Ink.HEART : Ink.STAR, at.add(out.scale(face * size * 0.05)), out.scale(face), size * 0.5);
        }
    }

    /** Jackpot : une pièce d'or qui tourne sur sa tranche. */
    private static void coin(Brush brush, Vec3 at, double size, double turn) {
        Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
        double half = size / 2;
        brush.state(Blocks.GOLD_BLOCK.defaultBlockState(), at, new Vec3(-out.z, 0, out.x).scale(half), new Vec3(0, half, 0), out.scale(half * 0.22));
        brush.bright().color(0xFFE070, 0.35).sprite(Ink.GLOW, 0, at, size * 2.4, 0);
    }

    private static void boulder(Brush brush, Vec3 at, double size, float turn) {
        brush.litAt(at).color(0xFFFFFF, 1);
        brush.cube(Ink.ROCK_CUBE, at, size, new Quaternionf().rotationXYZ(turn, turn * 0.7F, 0.3F));
        brush.cube(Ink.ROCK_CUBE, at.add(0.18 * size, 0.12 * size, -0.1 * size), size * 0.78, new Quaternionf().rotationXYZ(0.6F + turn, 0.2F, turn));
        brush.cube(Ink.ROCK_CUBE, at.add(-0.2 * size, -0.08 * size, 0.15 * size), size * 0.7, new Quaternionf().rotationXYZ(1.1F, turn, 0.5F));
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (thrown()) {
            for (int i = 0; i < style.count; i++) {
                if (time > 0.2F && time < charge + i * gap) {
                    boulder(brush, waiting(i, time), size(i), time * 1.5F + i);
                    if (style == Style.ANCIENT_POWER) {
                        brush.bright().color(GOLD, 0.35).sprite(Ink.GLOW, 0, waiting(i, time), size(i) * 2.4, 0);
                    }
                }
            }
        }
        super.draw(brush, time);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        if (style == Style.FLING) {
            // Un objet qui tournoie
            double size = size(shot.index);
            brush.bright().color(0xFFF4C0, 0.6).sprite(Ink.GLOW, 0, at, size * 3, 0);
            brush.color(0xFFE08A, 1).bubble(Ink.BEAM_CORE, at, size * 0.55, size * 0.55, 1, 2, time * 3);
            brush.color(0xFFFFFF, 0.9).sprite(Ink.FLASH, 0, at, size * 1.6, time * 14);
            return;
        }
        if (style == Style.TRUMP_CARD) {
            card(brush, at, size(shot.index), time * 12 + shot.index, shot.index % 2 == 0);
            brush.bright().color(0xFFF0D0, 0.6).streak(Ink.HALO, at, at.subtract(way.scale(1.2 * power)), 0.3 * power);
            return;
        }
        if (style == Style.PAY_DAY) {
            coin(brush, at, size(shot.index), time * 16 + shot.index);
            return;
        }
        if (style == Style.SPIKES) {
            // Une boule de pointes
            double size = size(shot.index);
            brush.litAt(at).color(0xB0A088, 1);
            for (int k = 0; k < 3; k++) {
                Vec3 arm = new Vec3(k == 0 ? 1 : 0, k == 1 ? 1 : 0, k == 2 ? 1 : 0).scale(size);
                brush.crossed(Ink.CRYSTAL, 0, at.subtract(arm), at.add(arm), size * 0.5, time * 6 + k);
            }
            brush.bright();
            return;
        }
        boulder(brush, at, size(shot.index), time * 8 + shot.index);
        if (style == Style.ANCIENT_POWER) {
            brush.bright().color(GOLD, 0.35).sprite(Ink.GLOW, 0, at, size(shot.index) * 2.4, 0);
        }
        brush.bright().color(style == Style.ANCIENT_POWER ? GOLD : 0xE8DCC8, 0.5).streak(Ink.HALO, at, at.subtract(way.scale(1.4 * power)), size(shot.index) * 0.9);
    }
}
