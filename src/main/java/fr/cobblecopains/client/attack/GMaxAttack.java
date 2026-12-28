package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/**
 * Les attaques G-Max : bien plus grosses que les attaques Max, et chacune à part.
 * D'abord l'ouverture du Gigamax : le ciel s'assombrit, une couronne de nuages rouges tourne au-dessus de l'attaquant,
 * des éclairs rouges en tombent, le sol se fend sous son poids et un pilier d'énergie monte jusqu'au ciel.
 * Puis le final propre à chaque attaque, fait de vrais objets : feu sur tout le terrain, pièces d'or, mains d'ombre,
 * aurore, poings, lianes, tours, pomme géante… avec ce qui reste ensuite (flammes, pierres, pics d'acier).
 */
final class GMaxAttack extends GiantAttack {
    private static final int RED = MaxAttack.RED;
    private static final int DEEP = 0x2A0610;

    enum Move {
        WILDFIRE(Look.FIRE, 0xFF6A20),
        BEFUDDLE(Look.BUG, 0xE0C8FF),
        VOLTCRASH(Look.ELECTRIC, 0xFFE860),
        GOLDRUSH(Look.STAR, 0xFFD040),
        CHISTRIKE(Look.FIGHT, 0xFF8040),
        TERROR(Look.GHOST, 0x8050E0),
        RESONANCE(Look.ICE, 0x90E8FF),
        CUDDLE(Look.PETAL, 0xFFA0C8),
        REPLENISH(Look.NORMAL, 0xFF6080),
        MALODOR(Look.POISON, 0x90C040),
        MELTDOWN(Look.STEEL, 0xFF8030),
        DRUMSOLO(Look.GRASS, 0x80E040),
        FIREBALL(Look.FIRE, 0xFF5020),
        HYDROSNIPE(Look.WATER, 0x3C90FF),
        WINDRAGE(Look.WIND, 0xC8E8FF),
        GRAVITAS(Look.MAGIC, 0xB060FF),
        STONESURGE(Look.WATER, 0x50A8FF),
        VOLCALITH(Look.ROCK, 0xFF6020),
        TARTNESS(Look.GRASS, 0xD8F040),
        SWEETNESS(Look.SAND, 0xFFB030),
        SANDBLAST(Look.SAND, 0xE8C878),
        STUNSHOCK(Look.ELECTRIC, 0xC060FF),
        CENTIFERNO(Look.FIRE, 0xFF7020),
        SMITE(Look.PETAL, 0xFF80D0),
        SNOOZE(Look.DARK, 0x8A50D0),
        FINALE(Look.PETAL, 0xFFE0F0),
        STEELSURGE(Look.STEEL, 0xE8B080),
        DEPLETION(Look.DRAGON, 0x9A6CFF),
        ONEBLOW(Look.DARK, 0x7040B0),
        RAPIDFLOW(Look.WATER, 0x40A8FF),
        VINELASH(Look.GRASS, 0x60C040),
        CANNONADE(Look.WATER, 0x3070FF),
        FOAMBURST(Look.WATER, 0xC8F0FF);

        final Look look;
        final int glow;

        Move(Look look, int glow) {
            this.look = look;
            this.glow = glow;
        }
    }

    private static final BlockState[] GOLD = MaxAttack.blocks(Blocks.GOLD_BLOCK);
    private static final BlockState[] GARBAGE = MaxAttack.blocks(Blocks.MOSS_BLOCK, Blocks.MUD, Blocks.ROOTED_DIRT, Blocks.MOSSY_COBBLESTONE, Blocks.SLIME_BLOCK, Blocks.COMPOSTER);
    private static final BlockState[] IRON = MaxAttack.blocks(Blocks.IRON_BLOCK);
    private static final BlockState[] VOLCANO = MaxAttack.blocks(Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE, Blocks.COAL_BLOCK, Blocks.BASALT);
    private static final BlockState[] ACID = MaxAttack.blocks(Blocks.LIME_CONCRETE_POWDER, Blocks.GREEN_CONCRETE_POWDER, Blocks.MOSS_BLOCK);
    private static final BlockState[] HONEY = MaxAttack.blocks(Blocks.HONEY_BLOCK, Blocks.HONEYCOMB_BLOCK, Blocks.HONEY_BLOCK);
    private static final BlockState[] CREAM = MaxAttack.blocks(Blocks.WHITE_CONCRETE_POWDER, Blocks.PINK_CONCRETE_POWDER, Blocks.WHITE_CONCRETE_POWDER);
    private static final BlockState[] TOWER = MaxAttack.blocks(Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.IRON_BLOCK, Blocks.DEEPSLATE_BRICKS);
    private static final BlockState[] PINK = MaxAttack.blocks(Blocks.PINK_TULIP, Blocks.ALLIUM, Blocks.PINK_TULIP, Blocks.LILY_OF_THE_VALLEY);
    private static final BlockState[] BERRIES = {Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3)};
    private static final int[] PASTEL = {0xFFB0D8, 0xB0E0FF, 0xFFF0A0, 0xC8FFB0, 0xE0C0FF, 0xFFFFFF};

    private final Move move;
    private final Look look;
    private final int glow;
    private final Finale finale;
    /** Le sol sous la cible. */
    private final Vec3 g;
    private final Vec3 feet;
    private final double room;
    private List<Vec3[]> lines = List.of();
    private boolean struck;

    GMaxAttack(Setup setup, Move move) {
        super(setup);
        this.move = move;
        this.look = move.look;
        this.glow = move.glow;
        this.finale = new Finale(0x1A0410, glow, 0xFFF0F4);
        this.g = ground(aim());
        this.feet = floor(body(attacker, 0));
        this.room = Math.max(target.getBbWidth() * 0.6, 0.5);
        if (lead) {
            opening();
        }
        signature(strike());
    }

    /** L'instant où le final touche la cible. */
    private float strike() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return Math.max(strike() + 2.0F, piecesEnd());
    }

    /** Le cœur de la couronne de nuages, au-dessus de l'attaquant. */
    private Vec3 crown() {
        return body(attacker, 0).add(0, attacker.getBbHeight() + 2.2 * power, 0);
    }

    private double crownWide(float time) {
        return (0.9 + 1.1 * ease(time / 0.8)) * power + girth(attacker);
    }

    private void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch, false);
    }

    /** Un point du sol autour de la cible, entre {@code inner} et {@code outer}, jamais devant la caméra. */
    private Vec3 spot(double inner, double outer) {
        return around(g, aside(), inner + (outer - inner) * Math.sqrt(between(0, 1)));
    }

    /** L'ouverture du Gigamax : éclairs rouges de la couronne et sol qui cède sous l'attaquant. */
    private void opening() {
        Bolts bolts = piece(new Bolts(0xFF3050, 0.5F));
        Vec3 crown = crown();
        for (int k = 0; k < 5; k++) {
            double angle = between(0, Math.PI * 2);
            double far = girth(attacker) + between(1.2, 3);
            Vec3 foot = around(feet, angle, far);
            bolts.strike(crown.add(Math.cos(angle) * 1.5 * power, between(0, 0.5), Math.sin(angle) * 1.5 * power), foot, 0.5F + 0.32F * k, 0.22 * power);
        }
        crater(feet, girth(attacker) * 0.8, girth(attacker) + 2.4, 0.6, 0.3F, 1.2F);
    }

    // ---- Les finals ----

    private void signature(float s) {
        double p = power;
        Vec3 t = aim();
        switch (move) {
            case WILDFIRE -> {
                // Une tornade de feu enveloppe la cible, puis le feu gagne tout le terrain et y reste
                piece(new Twister(g, room + 0.8 * p, 6.5 * p, 0xFFB050, Ink.FIRE_STREAM, Look.FIRE, true, s, 1.5F));
                crater(g, room, room + 2.5 * p, 1.0, s, 1.2F);
                if (lead) {
                    cover(g, 7, MaxAttack.MAGMA, s + 0.1F, s + 3.2F, 0.07, 0.85, false);
                }
                for (int k = 0; k < 4; k++) {
                    double far = room + 1.5 + 1.6 * k;
                    float from = s + 0.15F + 0.25F * k;
                    every(from, from + 2.2F, time -> {
                        if (random.nextInt(3) == 0) {
                            fires(Ink.FLAME, g, far + between(-0.5, 0.5), 4);
                        }
                    });
                }
                every(s, s + 2.4F, time -> {
                    if (random.nextInt(2) == 0) {
                        add(smoke(Look.FIRE, spot(room + 1, 6).add(0, 0.6, 0), random.nextInt(30, 46)).speed(new Vec3(0, 0.05, 0)).fall(-0.001, 0.97).size(0.8 * power, 2.2 * power));
                    }
                });
                piece(new Blast(g, 3 * p, 0xFF6A20, s + 1.4F));
            }
            case BEFUDDLE -> {
                // Un nuage de poudres de trois couleurs tourne autour de la cible et retombe sur tout le terrain
                piece(new Twister(g, room + 0.8 * p, 5 * p, 0xF0E8FF, Ink.WIND, Look.WIND, true, s - 0.2F, 1.6F));
                int[] powder = {0xF0E040, 0xB060E8, 0x80A0FF};
                every(s - 0.2F, s + 1.6F, time -> {
                    for (int i = 0; i < 3; i++) {
                        double angle = between(0, Math.PI * 2);
                        double wide = room + between(0.8, 2.4);
                        Vec3 at = g.add(Math.cos(angle) * wide, between(0.3, 4 * power), Math.sin(angle) * wide);
                        add(Bit.sprite(Ink.PUFF, at, random.nextInt(20, 30), random).color(powder[i], 0.55).whirl(g, 0.25).speed(new Vec3(0, 0.03, 0)).size(0.7 * power, 1.4 * power));
                    }
                });
                every(s + 0.3F, s + 2.2F, time -> {
                    for (int i = 0; i < 3; i++) {
                        Vec3 at = spot(0, 6).add(0, between(3, 6), 0);
                        add(Bit.sprite(Ink.GLOW, at, random.nextInt(40, 60), random).color(powder[random.nextInt(3)], 0.95).speed(new Vec3(between(-0.02, 0.02), -0.06, between(-0.02, 0.02))).floor(g.y + 0.1).size(0.2 * power, 0.12 * power));
                    }
                });
                piece(new Blast(g, 2.6 * p, 0xD080FF, s + 1.2F));
            }
            case VOLTCRASH -> {
                // Une boule de foudre se forme puis s'abat ; des dizaines d'éclairs frappent le terrain
                Bolts bolts = piece(new Bolts(0xFFF070, s - 0.2F));
                for (int k = 0; k < 3; k++) {
                    bolts.strike(g.add(between(-1, 1), 14, between(-1, 1)), g, s + 0.5F * k, 0.6 * p);
                }
                for (int k = 0; k < 16; k++) {
                    Vec3 foot = spot(room + 1, 7);
                    bolts.strike(foot.add(between(-2, 2), 12, between(-2, 2)), foot, s - 0.2F + 0.095F * k, 0.3 * p);
                }
                Vec3 ball = g.add(0, target.getBbHeight() + 3.5 * p, 0);
                drawing(s - 0.8F, s, (brush, time) -> {
                    double grow = ease((time - s + 0.8) / 0.6);
                    Vec3 at = ball.lerp(t, ease((time - s + 0.15) / 0.15));
                    brush.bright().color(0xFFF070, 0.9).sprite(Ink.GLOW, 0, at, 2.4 * p * grow, 0);
                    brush.color(0xFFFFFF, 1).sprite(Ink.GLOW, 0, at, 1.1 * p * grow, 0);
                    Zap.crackle(brush, at, 1.2 * p * grow, 5, 0.06 * p, 1, 0xFFF070, Zap.flicker(time, 11));
                });
                drawing(s, s + 1.8F, (brush, time) -> Zap.crackle(brush, g.add(0, 0.2, 0), 5, 10, 0.07 * p, 1 - (time - s) / 1.8, 0xFFF070, Zap.flicker(time, 13)));
                crater(g, room, room + 2.6 * p, 1.1, s, 1.2F);
                piece(new Blast(g, 3 * p, 0xFFE860, s));
            }
            case GOLDRUSH -> {
                // Une pluie de pièces d'or géantes, qui tournent en tombant et s'entassent
                rain(GOLD, g, 0, 5.5, 40, 0.8 * p, s - 0.3F, s + 1.4F, 1.1F, 9, true, 0xFFD040);
                piece(new Fall(Blocks.GOLD_BLOCK.defaultBlockState(), g.add(0, 11, 0), g.add(0, 0.2, 0), 2.2 * p, s, 0.9F, true, 0xFFD040));
                every(s - 0.3F, s + 1.8F, time -> {
                    Vec3 at = spot(0, 5).add(0, between(0.2, 3), 0);
                    add(Bit.sprite(Ink.GLOW, at, 10, random).color(0xFFE880, 1).size(0.3 * power, 0.05));
                    if (random.nextInt(4) == 0) {
                        sound(SoundEvents.AMETHYST_BLOCK_CHIME, at, 0.8F, (float) between(1.4, 1.9));
                    }
                });
                crater(g, room, room + 2 * p, 0.8, s, 1F);
            }
            case CHISTRIKE -> {
                // Quatre poings géants frappent de quatre côtés, le dernier tombe du ciel
                drawing(s - 0.6F, s, (brush, time) -> {
                    double u = (time - s + 0.6) / 0.6;
                    double r = (room + 3.5) * (1 - 0.8 * u);
                    brush.bright().color(0xFF8040, 0.7 * u).band(Ink.HALO, g.add(0, 0.05, 0), r, r * 1.04, 0.3 * p, 10, time * 4);
                });
                for (int k = 0; k < 3; k++) {
                    double angle = aside();
                    Vec3 from = t.add(Math.cos(angle) * 4.5, 2 + k * 0.5, Math.sin(angle) * 4.5);
                    piece(new Hand(Limb.FIST, 0xFF8040, from, t, 1.6 * p, s + 0.22F * k, 0.12F));
                }
                piece(new Hand(Limb.FIST, 0xFF5020, t.add(forward.scale(-1)).add(0, 7, 0), t, 2.6 * p, s + 0.75F, 0.25F));
                piece(new Blast(g, 3 * p, 0xFF8040, s + 0.75F));
                quake(g, room + 1, room + 5 * p, 0.6, s + 0.78F, 0.035);
            }
            case TERROR -> {
                // Le sol devient une mare d'ombre, des mains géantes en sortent, deux yeux immenses regardent la cible
                if (lead) {
                    cover(g, 6, MaxAttack.SOUL, s - 0.5F, s + 2.8F, 0.05, 1, false);
                }
                for (int k = 0; k < 6; k++) {
                    double angle = Math.PI * 2 * k / 6 + between(-0.3, 0.3);
                    Vec3 from = around(g, angle, room + 2.4).subtract(0, 1.4, 0);
                    Vec3 to = body(target, between(0.3, 0.8)).add(Math.cos(angle) * room * 0.7, 0, Math.sin(angle) * room * 0.7);
                    piece(new Hand(Limb.HAND, 0x3A2A70, from, to, 1.3 * p, s - 0.1F + 0.1F * k, 1.1F));
                }
                Vec3 eyes = g.add(0, target.getBbHeight() + 2.6 * p, 0).subtract(forward.scale(room + 1.5));
                drawing(s - 0.7F, s + 1.8F, (brush, time) -> {
                    double open = pulse(time, s - 0.7, 0.4, s + 1.8, 0.4) * (0.85 + 0.15 * Math.sin(time * 20));
                    brush.bright().color(0xFF50FF, open).sprite(Ink.EYES, 0, eyes, 3.4 * p, 0);
                    brush.color(0x8040FF, 0.4 * open).sprite(Ink.GLOW, 0, eyes, 5 * p, 0);
                });
                every(s, s + 2.4F, time -> {
                    if (random.nextInt(3) == 0) {
                        fires(Ink.GHOST_FLAME, g, room + 2.4, 4);
                    }
                });
            }
            case RESONANCE -> {
                // Une aurore danse dans le ciel, des cristaux de glace chantent autour de la cible
                if (lead) {
                    drawing(s - 0.8F, s + 2.6F, (brush, time) -> {
                        double shown = pulse(time, s - 0.8, 0.6, s + 2.6, 0.6);
                        int[] colors = {0x60FFB0, 0x60D0FF, 0xC080FF};
                        for (int k = 0; k < 3; k++) {
                            double r = 6 + 1.4 * k;
                            double wave = 0.7 + 0.3 * Math.sin(time * 2.2 + k * 1.7);
                            brush.bright().color(colors[k], 0.35 * shown * wave).band(Ink.HALO, g.add(0, 6 + 0.8 * k, 0), r, r * 1.08, 3 * wave, 14, time * (0.4 + 0.15 * k));
                        }
                    });
                    cover(g, 5, MaxAttack.SNOW, s, s + 2.8F, 0.05, 0.9, false);
                    piece(new Shower(Ink.NOTE, 0xA0E8FF, g, 5, 40, 0.4 * p, s, s + 1.6F, 5, false));
                }
                piece(new Crown(Ink.ICE_CUBE, 0xE8FAFF, 4, s, 1.8F, 0x90E8FF).ring(g, room + 1, 12, 3 * p, 0.4 * p, 0.03));
                piece(new Crown(Ink.ICE_CUBE, 0xE8FAFF, 4, s + 0.3F, 1.6F, 0x90E8FF).ring(g, room + 4, 8, 2 * p, 0.32 * p, 0.04));
                every(s, s + 1.6F, time -> {
                    if (random.nextInt(5) == 0) {
                        sound(SoundEvents.AMETHYST_BLOCK_CHIME, g, 1, (float) between(0.8, 1.6));
                    }
                });
            }
            case CUDDLE -> {
                // Deux pattes géantes serrent la cible dans une bulle rose, des cœurs et des fleurs partout
                double hug = target.getBbHeight() * 0.6 + 0.8 * p;
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 from = body(target, 0.5).add(side.scale(k * (hug + 3))).add(0, 1.5, 0);
                    piece(new Hand(Limb.HAND, 0xC89058, from, body(target, 0.5).add(side.scale(k * (hug + 0.2))), 1.8 * p, s, 1.0F));
                }
                piece(new Bubbles(0xFFB0D0, s)).bubble(body(target, 0.5), hug, s - 0.1F, s + 1.3F);
                if (lead) {
                    piece(new Shower(Ink.HEART, 0xFFFFFF, g, 4.5, 50, 0.45 * p, s, s + 1.5F, 5, false));
                    cover(g, 4.5, Spread.petals(), s, s + 2.6F, 0.05, 0.7, true);
                }
                grow(g, room + 0.5, 5, 40, PINK, 0.9, s, 0.6F, s + 2.6F);
                piece(new Blast(g, 2.6 * p, 0xFFA0C8, s + 1.3F));
            }
            case REPLENISH -> {
                // Un plat ventre énorme fait trembler le terrain, puis il pleut des baies et des buissons poussent
                piece(new Blast(g, 3.2 * p, 0xFFE0B0, s));
                crater(g, room, room + 3 * p, 1.3, s, 1.2F);
                quake(g, room + 2.5, room + 5 * p, 0.5, s + 0.05F, 0.04);
                piece(new Shower(Ink.BERRY, 0xFFFFFF, g, 5, 50, 0.45 * p, s + 0.2F, s + 1.6F, 6, false));
                if (lead) {
                    piece(new Shower(Ink.BERRY, 0xFFFFFF, feet, 3.5, 30, 0.45 * p, s + 0.3F, s + 1.6F, 6, false));
                    grow(feet, girth(attacker) + 0.6, girth(attacker) + 4, 24, BERRIES, 1.0, s + 0.3F, 0.6F, s + 2.8F);
                    every(s + 0.3F, s + 2.2F, time -> {
                        Vec3 at = around(feet, between(0, Math.PI * 2), girth(attacker) + between(0, 1.5)).add(0, 0.2, 0);
                        add(Bit.sprite(Ink.GLOW, at, 26, random).color(0x90FF90, 0.9).speed(new Vec3(0, 0.07, 0)).size(0.25 * power, 0.05));
                    });
                }
            }
            case MALODOR -> {
                // Un tas d'ordures s'écrase, du gaz toxique jaillit et traîne sur tout le terrain
                rain(GARBAGE, g, 0.5, 4, 16, 0.8 * p, s - 0.2F, s + 0.8F, 1.6F, 8, false, 0);
                piece(new Geyser(g, s + 0.2F, 0.9F, room + 0.3 * p, 5 * p, Ink.BEAM_CORE, Ink.STREAM, 0x90C040, Look.POISON));
                if (lead) {
                    cover(g, 6, MaxAttack.TOXIC, s, s + 3F, 0.06, 0.9, false);
                }
                every(s, s + 2.6F, time -> {
                    for (int i = 0; i < 2; i++) {
                        Vec3 at = spot(0, 6).add(0, 0.3, 0);
                        add(Bit.sprite(Ink.PUFF, at, random.nextInt(30, 46), random).color(random.nextBoolean() ? 0x8AB040 : 0x9050C0, 0.55).speed(new Vec3(between(-0.02, 0.02), 0.015, between(-0.02, 0.02))).fall(-0.0005, 0.95).size(1 * power, 2.2 * power));
                    }
                });
            }
            case MELTDOWN -> {
                // Un poing de métal frappe, des blocs de fer brûlants tombent, l'acier fond en flaques
                piece(new Hand(Limb.FIST, 0xB8B8C4, t.add(forward.scale(-2)).add(0, 6, 0), t, 2.4 * p, s, 0.5F));
                rain(IRON, g, room + 0.8, 4.5, 9, 1.0 * p, s - 0.15F, s + 0.7F, 1.5F, 9, false, 0xFF7020);
                piece(new Crown(Ink.STEEL_CUBE, 0xFFC8A0, 4, s + 0.2F, 1.4F, 0xFF7020).ring(g, room + 1, 9, 2.6 * p, 0.42 * p, 0.03));
                when(s, () -> {
                    for (int k = 0; k < 6; k++) {
                        add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, spot(room, 4), between(0.8, 1.4) * p, 5, 80));
                    }
                });
                every(s, s + 1.8F, time -> {
                    Vec3 at = spot(0, 4).add(0, between(2, 4), 0);
                    add(Bit.sprite(Ink.GLOW, at, 30, random).color(0xFF8030, 1).speed(new Vec3(0, -0.05, 0)).fall(0.02, 0.98).floor(g.y + 0.1).size(0.3 * power, 0.2 * power));
                });
                piece(new Blast(g, 2.8 * p, 0xFF8030, s));
            }
            case DRUMSOLO -> {
                // Les coups de tambour font des ondes ; à chaque coup, des racines sortent plus loin ; au dernier, des racines géantes
                for (int k = 0; k < 4; k++) {
                    float beat = s - 0.6F + 0.3F * k;
                    piece(new Crown(Ink.BARK, 0xFFFFFF, 6, beat, 0.9F, 0).ring(g, room + 1.4 + 1.1 * k, 6 + 2 * k, (1.2 + 0.3 * k) * p, 0.26 * p, 0.015));
                    drawing(beat, beat + 0.5F, (brush, time) -> shockwave(brush, g, (time - beat) / 0.5, 6 * power, 0x90FF50));
                    every(beat, beat + 0.06F, time -> {
                        if (passed(beat)) {
                            Shake.at(g, 0.9);
                            sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), g, 2, 0.6F);
                            sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), feet, 2, 0.5F);
                        }
                    });
                }
                piece(new Crown(Ink.BARK, 0xFFFFFF, 6, s + 0.6F, 1.4F, 0).ring(g, room + 0.6, 7, 4 * p, 0.5 * p, 0.03));
                crater(g, room, room + 2.4 * p, 1.1, s + 0.6F, 1.2F);
                if (lead) {
                    cover(g, 6, MaxAttack.MOSS, s - 0.6F, s + 2.8F, 0.05, 1, false);
                    grow(g, room + 0.5, 6, 60, Garden.MEADOW, 0.9, s - 0.5F, 1.0F, s + 2.8F);
                }
            }
            case FIREBALL -> {
                // Une boule de feu géante tombe du ciel et explose : cratère, magma et flammes partout
                Vec3 top = t.add(forward.scale(-3)).add(0, 12, 0);
                drawing(s - 0.55F, s, (brush, time) -> {
                    double u = Mth.clamp((time - s + 0.55) / 0.55, 0, 1);
                    Vec3 at = top.lerp(t, u * u);
                    double r = 1.3 * p;
                    brush.bright().color(0xFFFFFF, 1).bubble(Ink.FIRE_STREAM, at, r, r, 1, 3, time * 4);
                    brush.color(0xFF8020, 0.9).sprite(Ink.GLOW, 0, at, r * 3.4, 0);
                    brush.color(0xFFFFD0, 1).sprite(Ink.GLOW, 0, at, r * 1.4, 0);
                });
                every(s - 0.55F, s, time -> {
                    double u = Mth.clamp((time - s + 0.55) / 0.55, 0, 1);
                    Vec3 at = top.lerp(t, u * u);
                    for (int i = 0; i < 3; i++) {
                        add(Bit.fire(Ink.FLAME, at.add(anywhere(-1).scale(1.2 * power)), 12, random).size(1.0 * power, 0.3 * power));
                    }
                    add(smoke(Look.FIRE, at, 30).size(1.2 * power, 2.4 * power));
                });
                piece(new Blast(g, 3.6 * p, 0xFF6020, s));
                crater(g, room, room + 3 * p, 1.5, s, 1.3F);
                quake(g, room + 2.5, room + 5.5 * p, 0.5, s + 0.05F, 0.035);
                if (lead) {
                    cover(g, 5.5, MaxAttack.MAGMA, s, s + 2.8F, 0.04, 0.9, false);
                }
                every(s, s + 1.8F, time -> {
                    if (random.nextInt(3) == 0) {
                        fires(Ink.FLAME, g, room + between(1.5, 4), 4);
                    }
                });
            }
            case HYDROSNIPE -> {
                // Un viseur se resserre sur la cible, un trait de visée, puis une balle d'eau et une explosion d'eau
                Vec3 muzzle = body(attacker, 0.75).add(forward.scale(girth(attacker)));
                drawing(s - 1.0F, s + 0.05F, (brush, time) -> {
                    double u = Mth.clamp((time - s + 1.0) / 0.9, 0, 1);
                    double r = room + 0.3 + 4 * (1 - ease(u));
                    int tint = u > 0.85 ? 0xFF3040 : 0x60C0FF;
                    brush.bright().color(tint, 0.8).band(Ink.HALO, g.add(0, 0.05, 0), r, r * 1.05, 0.12, 12, time * 3);
                    brush.color(tint, 0.6).band(Ink.HALO, g.add(0, 0.05, 0), r * 0.55, r * 0.58, 0.1, 10, -time * 3);
                    for (int k = 0; k < 4; k++) {
                        double angle = Math.PI / 2 * k + time;
                        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                        Vec3 a = g.add(out.scale(r * 0.7)).add(0, 0.08, 0);
                        Vec3 b = g.add(out.scale(r * 1.25)).add(0, 0.08, 0);
                        brush.tube(Ink.HALO, new Vec3[]{a, b}, new double[]{0.05, 0.05}, 4, 1, 0);
                    }
                    if (Zap.flicker(time, 4) % 3 != 0) {
                        brush.color(0xFF3040, 0.5).tube(Ink.HALO, new Vec3[]{muzzle, t}, new double[]{0.03, 0.03}, 4, 1, 0);
                    }
                });
                drawing(s - 0.08F, s, (brush, time) -> {
                    double u = (time - s + 0.08) / 0.08;
                    Vec3 head = muzzle.lerp(t, u);
                    Vec3 tail = muzzle.lerp(t, Math.max(0, u - 0.4));
                    brush.bright().color(0xFFFFFF, 1).tube(Ink.STREAM_CORE, new Vec3[]{tail, head}, new double[]{0.1 * power, 0.25 * power}, 6, 1, 0);
                });
                piece(new Geyser(g, s, 0.8F, room + 0.6 * p, 5.5 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                for (int k = 0; k < 4; k++) {
                    piece(new Geyser(spot(room + 1.5, 4), s + 0.15F + 0.1F * k, 0.5F, 0.4 * p, 3 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                }
                piece(new Blast(g, 2.8 * p, 0x50A0FF, s));
                when(s, () -> {
                    for (int k = 0; k < 5; k++) {
                        add(new Mark(level, Ink.PUDDLE, null, spot(0, 4), between(0.8, 1.4) * p, 6, 90));
                    }
                });
            }
            case WINDRAGE -> {
                // Deux tornades encadrent la cible, une rafale balaie tout, les plumes volent
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 base = around(g.add(side.scale(k * (room + 2.6))), 0, 0);
                    piece(new Twister(base, 0.9 * p, 6 * p, 0xE8F6FF, Ink.WIND, Look.WIND, false, s - 0.2F, 1.7F));
                }
                piece(new Twister(g, room + 0.5 * p, 4 * p, 0xFFFFFF, Ink.WIND, Look.WIND, false, s, 1.2F));
                drawing(s, s + 1.2F, (brush, time) -> {
                    double u = (time - s) / 1.2;
                    for (int k = 0; k < 2; k++) {
                        double r = 1 + 6.5 * ease(Mth.clamp(u * 1.4 - 0.25 * k, 0, 1));
                        brush.litAt(g.add(0, 1, 0)).color(0xF0FAFF, 0.5 * (1 - u)).band(Ink.WIND, g.add(0, 0.2 + 0.6 * k, 0), r, r * 1.1, 1.4, 12, time * 6);
                    }
                });
                if (lead) {
                    piece(new Shower(Ink.FEATHER, 0x50586A, g, 5, 40, 0.4 * p, s, s + 1.5F, 4, true));
                }
                lift(g, room + 1, 5, 16, 2.4, s, s + 1.4F);
            }
            case GRAVITAS -> {
                // Les blocs se soulèvent, des anneaux de gravité descendent du ciel et écrasent tout d'un coup
                lift(g, room + 0.5, 5.5, 26, 3, s - 0.6F, s + 0.35F);
                drawing(s - 0.7F, s + 1.6F, (brush, time) -> {
                    double shown = pulse(time, s - 0.7, 0.4, s + 1.6, 0.4);
                    brush.bright().color(0xB060FF, 0.5 * shown).plate(Ink.RUNE, g.add(0, 0.06, 0), new Vec3(0, 1, 0), 7 * power);
                });
                drawing(s - 0.3F, s + 0.45F, (brush, time) -> {
                    double u = (time - s + 0.3) / 0.75;
                    for (int k = 0; k < 3; k++) {
                        double high = 8 * (1 - ease(Mth.clamp(u * 1.3 - 0.15 * k, 0, 1)));
                        double r = 5.5 - 0.8 * k;
                        brush.bright().color(0xB060FF, 0.7).band(Ink.HALO, g.add(0, high, 0), r, r * 1.05, 0.35 * power, 12, time * (2 + k));
                    }
                });
                quake(g, 0, 6.5, 0.9, s + 0.4F, 0.03);
                crater(g, room, room + 2.6 * p, 1.2, s + 0.4F, 1.2F);
                piece(new Blast(g, 3 * p, 0xB060FF, s + 0.4F));
            }
            case STONESURGE -> {
                // Une colonne d'eau, puis des pierres pointues restent à flotter autour de la cible
                piece(new Geyser(g, s, 0.9F, room + 0.5 * p, 5 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                piece(new Crown(Ink.ROCK_CUBE, 0x9C969C, 5, s + 0.1F, 1.2F, 0).ring(g, room + 1.4, 8, 2.2 * p, 0.45 * p, 0.03));
                floating(s + 0.4F, s + 3F, Ink.ROCK_CUBE, 0x9C969C, 5);
            }
            case VOLCALITH -> {
                // La lave jaillit derrière la cible et des rochers brûlants pleuvent sur tout le terrain
                for (int k = 0; k < 3; k++) {
                    piece(new Geyser(around(g, behind(), room + between(2, 4)), s - 0.2F + 0.15F * k, 0.9F, 0.6 * p, 5 * p, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, Look.FIRE));
                }
                rain(VOLCANO, g, 0.5, 5, 14, 1.0 * p, s, s + 1.3F, 1.5F, 10, false, 0xFF6020);
                crater(g, room, room + 2.4 * p, 1.1, s, 1.2F);
                if (lead) {
                    cover(g, 6, MaxAttack.MAGMA, s, s + 3F, 0.05, 0.9, false);
                }
                every(s, s + 2.4F, time -> {
                    if (random.nextInt(2) == 0) {
                        add(smoke(Look.FIRE, spot(room, 5).add(0, 0.5, 0), random.nextInt(30, 46)).color(0x2A2420, 0.8).speed(new Vec3(0, 0.06, 0)).fall(-0.001, 0.97).size(0.9 * power, 2.4 * power));
                    }
                });
            }
            case TARTNESS -> {
                // Une pomme géante tombe sur la cible et éclate en acide
                apple(s, t);
                piece(new Blast(g, 2.6 * p, 0xD8F040, s));
                crater(g, room, room + 2.2 * p, 1.0, s, 1.1F);
                if (lead) {
                    cover(g, 5, ACID, s, s + 2.8F, 0.05, 0.9, false);
                }
                for (int k = 0; k < 4; k++) {
                    piece(new Geyser(spot(room + 1.2, 3.5), s + 0.1F + 0.12F * k, 0.5F, 0.35 * p, 2.4 * p, Ink.BEAM_CORE, Ink.STREAM, 0xC8F040, Look.GRASS));
                }
                every(s, s + 0.25F, time -> {
                    for (int i = 0; i < 6; i++) {
                        int tint = i % 3 == 0 ? 0xE02020 : i % 3 == 1 ? 0xFFF0C0 : 0xC8F040;
                        add(Bit.cube(Ink.ICE_CUBE, t, random.nextInt(20, 34), random).color(tint, 1).speed(anywhere(0.2).scale(between(0.2, 0.45) * power)).fall(0.035, 0.97).floor(g.y + 0.05).lit().size(0.25 * power, 0.1));
                    }
                });
                every(s, s + 2.2F, time -> add(Bit.sprite(Ink.PUFF, spot(0, 4.5).add(0, 0.2, 0), 30, random).color(0xC8F040, 0.5).speed(new Vec3(0, 0.04, 0)).size(0.6 * power, 1.6 * power)));
            }
            case SWEETNESS -> {
                // Du miel jaillit et inonde le terrain ; les alliés guérissent dans une lueur dorée
                piece(new Geyser(g, s, 1.0F, room + 0.5 * p, 5 * p, Ink.BEAM_CORE, Ink.STREAM, 0xFFB030, Look.SAND));
                if (lead) {
                    cover(g, 5.5, HONEY, s + 0.1F, s + 2.8F, 0.06, 0.9, false);
                    every(s + 0.2F, s + 2.2F, time -> {
                        Vec3 at = around(feet, between(0, Math.PI * 2), girth(attacker) + between(0, 1.5)).add(0, 0.2, 0);
                        add(Bit.sprite(Ink.GLOW, at, 26, random).color(random.nextBoolean() ? 0xFFD060 : 0xA0FF80, 0.9).speed(new Vec3(0, 0.07, 0)).size(0.25 * power, 0.05));
                    });
                    piece(new Shower(Ink.HEART, 0xFFFFFF, feet, 3, 16, 0.4 * p, s + 0.4F, s + 1.6F, 4, false));
                }
                Bubbles honey = piece(new Bubbles(0xFFC040, s));
                for (int k = 0; k < 5; k++) {
                    Vec3 at = spot(room + 0.5, 3).add(0, 0.5, 0);
                    float born = s + 0.2F + 0.15F * k;
                    honey.bubble(at, between(0.4, 0.8) * p, born, born + (float) between(0.8, 1.4));
                }
            }
            case SANDBLAST -> {
                // Un énorme tourbillon de sable emprisonne la cible et reste un moment
                piece(new Twister(g, room + 1.0 * p, 7.5 * p, 0xF0D8A0, Ink.WIND, Look.SAND, false, s - 0.1F, 2.2F));
                every(s - 0.1F, s + 2.1F, time -> {
                    for (int i = 0; i < 2; i++) {
                        double angle = between(0, Math.PI * 2);
                        double wide = room + between(0.6, 2.4);
                        Vec3 at = g.add(Math.cos(angle) * wide, between(0.2, 5 * power), Math.sin(angle) * wide);
                        add(Bit.sprite(Ink.PUFF, at, random.nextInt(18, 28), random).color(0xE8D0A0, 0.6).whirl(g, 0.4).speed(new Vec3(0, 0.05, 0)).size(0.9 * power, 1.8 * power));
                    }
                });
                if (lead) {
                    cover(g, 6, MaxAttack.SAND, s, s + 2.8F, 0.05, 1, false);
                }
                quake(g, room, room + 4 * p, 0.6, s, 0.04);
            }
            case STUNSHOCK -> {
                // Des éclairs violets et jaunes, du gaz toxique, le sol crépite des deux couleurs
                Bolts purple = piece(new Bolts(0xC060FF, s - 0.2F));
                Bolts yellow = piece(new Bolts(0xFFE860, s - 0.1F));
                purple.strike(g.add(0, 13, 0), g, s, 0.5 * p);
                yellow.strike(g.add(0.6, 13, 0.6), g, s + 0.05F, 0.4 * p);
                for (int k = 0; k < 8; k++) {
                    Vec3 a = spot(room + 1, 6);
                    Vec3 b = spot(room + 1, 6);
                    purple.strike(a.add(between(-2, 2), 12, between(-2, 2)), a, s - 0.2F + 0.18F * k, 0.28 * p);
                    yellow.strike(b.add(between(-2, 2), 12, between(-2, 2)), b, s - 0.1F + 0.18F * k, 0.28 * p);
                }
                drawing(s, s + 1.8F, (brush, time) -> {
                    double fade = 1 - (time - s) / 1.8;
                    Zap.crackle(brush, g.add(0, 0.2, 0), 4.5, 6, 0.06 * power, fade, 0xC060FF, Zap.flicker(time, 17));
                    Zap.crackle(brush, g.add(0, 0.25, 0), 4.5, 6, 0.06 * power, fade, 0xFFE860, Zap.flicker(time, 19));
                });
                every(s, s + 2.2F, time -> add(Bit.sprite(Ink.PUFF, spot(0, 5.5).add(0, 0.3, 0), 36, random).color(0x9050C0, 0.5).speed(new Vec3(0, 0.015, 0)).size(0.9 * power, 2 * power)));
                piece(new Blast(g, 2.8 * p, 0xD070FF, s));
                crater(g, room, room + 2.2 * p, 1.0, s, 1F);
            }
            case CENTIFERNO -> {
                // Un anneau de feu s'enroule autour de la cible et la serre, le sol brûle
                piece(new Helix(g, room + 1.2 * p, 3.5 * p, 0.45 * p, 3, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, s - 0.2F, 2.0F));
                every(s - 0.2F, s + 2.2F, time -> {
                    if (random.nextInt(2) == 0) {
                        fires(Ink.FLAME, g, room + 1.6, 5);
                    }
                });
                if (lead) {
                    cover(g, 4.5, MaxAttack.MAGMA, s, s + 2.6F, 0.05, 0.8, false);
                }
                crater(g, room, room + 2 * p, 0.9, s, 1F);
            }
            case SMITE -> {
                // Un pilier de lumière rose descend, un marteau géant s'abat, la cible ne sait plus où elle est
                drawing(s - 0.35F, s + 0.8F, (brush, time) -> {
                    double shown = pulse(time, s - 0.35, 0.2, s + 0.8, 0.35);
                    Vec3 top = g.add(0, 16, 0);
                    brush.bright().color(0xFFFFFF, shown).tube(Ink.BEAM_CORE, new Vec3[]{top, g}, new double[]{0.5 * power * shown, 0.6 * power * shown}, 8, 2, -time * 6);
                    brush.color(0xFF80D0, 0.7 * shown).tube(Ink.BEAM, new Vec3[]{top, g}, new double[]{1.1 * power * shown, 1.3 * power * shown}, 10, 2, -time * 7);
                    brush.color(0xFF80D0, 0.5 * shown).sprite(Ink.GLOW, 0, g.add(0, 0.5, 0), 4 * power, 0);
                });
                piece(new Hand(Limb.HAMMER, 0xFF90D0, t.add(forward.scale(-2)).add(0, 7, 0), t, 1.8 * p, s, 0.25F));
                piece(new Blast(g, 3 * p, 0xFF80D0, s));
                crater(g, room, room + 2.6 * p, 1.2, s, 1.2F);
                Vec3 head = body(target, 1).add(0, 0.6, 0);
                drawing(s + 0.2F, s + 2.2F, (brush, time) -> {
                    double shown = pulse(time, s + 0.2, 0.2, s + 2.2, 0.3);
                    for (int k = 0; k < 3; k++) {
                        double angle = time * 3 + Math.PI * 2 * k / 3;
                        Vec3 at = head.add(Math.cos(angle) * (room + 0.4), 0.2 * Math.sin(time * 5 + k), Math.sin(angle) * (room + 0.4));
                        brush.solid().litAt(at).color(0xFFFFFF, 1).sprite(Ink.QUESTION, 0, at, 0.5 * power * shown, 0);
                    }
                });
                if (lead) {
                    cover(g, 4.5, Spread.petals(), s, s + 2.4F, 0.05, 0.6, true);
                }
            }
            case SNOOZE -> {
                // Un poing de cheveux s'abat, une brume sombre et lourde de sommeil couvre le terrain, des bulles de bâillement montent
                piece(new Hand(Limb.FIST, 0x6A3AA0, t.add(side.scale(-3)).add(0, 6, 0), t, 2.6 * p, s, 0.5F));
                crater(g, room, room + 2.6 * p, 1.2, s, 1.2F);
                if (lead) {
                    cover(g, 5, MaxAttack.SHADOW, s, s + 2.6F, 0.05, 0.9, false);
                }
                every(s, s + 2.6F, time -> {
                    Vec3 at = spot(0, 6).add(0, 0.3, 0);
                    add(Bit.sprite(Ink.PUFF, at, random.nextInt(36, 50), random).color(0x5A3A8A, 0.5).speed(new Vec3(between(-0.015, 0.015), 0.01, between(-0.015, 0.015))).size(1.2 * power, 2.4 * power));
                });
                Bubbles yawn = piece(new Bubbles(0xB080FF, s + 0.4F));
                for (int k = 0; k < 4; k++) {
                    float born = s + 0.4F + 0.3F * k;
                    yawn.bubble(body(target, 1).add(between(-0.4, 0.4), 0.6 + 0.7 * k, between(-0.4, 0.4)), (0.35 + 0.1 * k) * p, born, born + 0.9F);
                }
            }
            case FINALE -> {
                // Une spirale de crème monte autour de la cible, il pleut des vermicelles de toutes les couleurs, les alliés guérissent
                piece(new Helix(g, room + 1.0 * p, 4 * p, 0.55 * p, 2.5, Ink.BEAM_CORE, Ink.STREAM, 0xFFF4F8, s - 0.3F, 1.8F));
                piece(new Helix(g, room + 0.7 * p, 4.6 * p, 0.4 * p, 2.5, Ink.BEAM_CORE, Ink.STREAM, 0xFFB0D8, s - 0.1F, 1.6F));
                every(s, s + 1.8F, time -> {
                    for (int i = 0; i < 3; i++) {
                        Vec3 at = spot(0, 5).add(0, between(4, 6), 0);
                        add(Bit.cube(Ink.ICE_CUBE, at, 50, random).color(PASTEL[random.nextInt(PASTEL.length)], 1).speed(new Vec3(0, -0.15, 0)).fall(0.01, 0.98).floor(g.y + 0.05).lit().size(0.14 * power, 0.12 * power));
                    }
                });
                if (lead) {
                    cover(g, 4.5, CREAM, s, s + 2.6F, 0.05, 0.8, false);
                    every(s + 0.2F, s + 2.2F, time -> {
                        Vec3 at = around(feet, between(0, Math.PI * 2), girth(attacker) + between(0, 1.5)).add(0, 0.2, 0);
                        add(Bit.sprite(Ink.GLOW, at, 26, random).color(PASTEL[random.nextInt(PASTEL.length)], 0.9).speed(new Vec3(0, 0.07, 0)).size(0.25 * power, 0.05));
                    });
                }
                piece(new Blast(g, 2.6 * p, 0xFFC0E0, s + 1.4F));
            }
            case STEELSURGE -> {
                // Une ligne de pics d'acier court jusqu'à la cible, une couronne d'acier l'entoure, des éclats d'acier restent à flotter
                Vec3 start = feet.add(forward.scale(girth(attacker) + 0.8));
                Vec3 stop = g.subtract(forward.scale(room + 0.6));
                piece(new Crown(Ink.STEEL_CUBE, 0xE8C8A8, 4, s - 0.4F, 1.6F, 0).line(start, stop, 11, 2.2 * p, 0.36 * p, 0.035));
                piece(new Crown(Ink.STEEL_CUBE, 0xE8C8A8, 4, s, 2.0F, 0).ring(g, room + 0.9, 12, 3.4 * p, 0.48 * p, 0.02));
                quake(g, room + 1.5, room + 5 * p, 0.5, s, 0.035);
                floating(s + 0.5F, s + 3F, Ink.STEEL_CUBE, 0xE8C8A8, 4);
            }
            case DEPLETION -> {
                // Des tours sortent du sol comme une ville ; l'énergie de la cible est aspirée vers le ciel, puis une colonne violette s'abat
                Pillars towers = piece(new Pillars(s - 0.7F, 2.0F));
                for (int k = 0; k < 9; k++) {
                    towers.pillar(TOWER[random.nextInt(TOWER.length)], around(g, behind(), room + between(2.2, 5)), between(0.8, 1.4) * p, between(2, 5) * p, s - 0.7F + 0.07F * k);
                }
                drawing(s - 0.5F, s + 0.1F, (brush, time) -> {
                    for (int k = 0; k < 3; k++) {
                        double angle = time * 4 + Math.PI * 2 * k / 3;
                        Vec3 from = body(target, 0.5);
                        Vec3 mid = from.add(Math.cos(angle) * 0.8, 3, Math.sin(angle) * 0.8);
                        Vec3 top = from.add(Math.cos(angle) * 0.3, 8, Math.sin(angle) * 0.3);
                        brush.bright().color(0x9A6CFF, 0.7).tube(Ink.HALO, new Vec3[]{from, mid, top}, new double[]{0.12, 0.08, 0}, 5, 1, 0);
                    }
                });
                every(s - 0.5F, s, time -> {
                    for (int i = 0; i < 3; i++) {
                        add(Bit.sprite(Ink.GLOW, body(target, between(0, 1)).add(anywhere(-1).scale(room)), 16, random).color(0xB090FF, 1).speed(new Vec3(0, 0.35, 0)).size(0.25 * power, 0.05));
                    }
                });
                drawing(s, s + 0.6F, (brush, time) -> {
                    double shown = pulse(time, s - 0.02, 0.05, s + 0.6, 0.3);
                    Vec3 top = g.add(0, 14, 0);
                    brush.bright().color(0xFFFFFF, 1).tube(Ink.DRAGON_CORE, new Vec3[]{top, g}, new double[]{0.5 * power * shown, 0.6 * power * shown}, 8, 2, -time * 6);
                    brush.color(0xFFFFFF, 0.85).tube(Ink.DRAGON_STREAM, new Vec3[]{top, g}, new double[]{1.0 * power * shown, 1.2 * power * shown}, 10, 2, -time * 7);
                });
                piece(new Blast(g, 3 * p, 0x9A6CFF, s));
                crater(g, room, room + 2.6 * p, 1.2, s, 1.2F);
                every(s, s + 1.6F, time -> {
                    if (random.nextInt(3) == 0) {
                        fires(Ink.DRAGON_FLAME, g, room + between(1, 3), 3);
                    }
                });
            }
            case ONEBLOW -> {
                // Un seul coup de poing d'ombre, énorme : la protection vole en éclats, le sol s'effondre
                Vec3 from = body(attacker, 1).add(0, 3, 0).add(forward.scale(0.5));
                drawing(s - 0.9F, s - 0.25F, (brush, time) -> {
                    double grow = ease((time - s + 0.9) / 0.6);
                    brush.bright().color(0x7040B0, 0.8).sprite(Ink.GLOW, 0, from, 3 * power * grow, 0);
                    brush.color(0xFFFFFF, 0.6).sprite(Ink.GLOW, 0, from, 1.2 * power * grow, 0);
                });
                piece(new Hand(Limb.FIST, 0x3A2A4A, from, t, 3.2 * p, s, 0.55F));
                every(s, s + 0.06F, time -> {
                    if (passed(s)) {
                        for (int i = 0; i < 22; i++) {
                            add(Bit.flat(Ink.PANE, t.add(anywhere(-1).scale(room + 0.5)), random.nextInt(18, 30), random).color(0xC8F0FF, 0.9).speed(anywhere(-0.2).scale(between(0.2, 0.5))).fall(0.02, 0.96).size(0.4 * power, 0.2 * power));
                        }
                        sound(SoundEvents.GLASS_BREAK, t, 1.4F, 0.6F);
                    }
                });
                crater(g, room, room + 3.5 * p, 1.6, s, 1.4F);
                quake(g, room + 3, 7, 0.5, s + 0.05F, 0.03);
                piece(new Blast(g, 3.4 * p, 0x7040B0, s));
            }
            case RAPIDFLOW -> {
                // Une volée de poings d'eau arrive de partout, puis un geyser
                for (int k = 0; k < 8; k++) {
                    double angle = aside();
                    Vec3 from = t.add(Math.cos(angle) * 3.8, between(1, 2.8), Math.sin(angle) * 3.8);
                    Vec3 to = t.add(anywhere(-1).scale(room * 0.4));
                    piece(new Hand(Limb.FIST, 0x40A8FF, from, to, 1.4 * p, s - 0.3F + 0.14F * k, 0.1F));
                }
                every(s - 0.3F, s + 0.9F, time -> add(shard(Look.WATER, t.add(anywhere(-1).scale(room)), 20).speed(anywhere(0).scale(0.2)).fall(0.03, 0.97).floor(g.y + 0.05).size(0.15 * power, 0.06)));
                piece(new Geyser(g, s + 0.9F, 0.8F, room + 0.5 * p, 5 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                piece(new Blast(g, 2.8 * p, 0x40A8FF, s + 0.9F));
            }
            case VINELASH -> {
                // Des lianes géantes sortent du sol tout autour et fouettent la cible, encore et encore
                Vines vines = piece(new Vines(Ink.VINE, 0xFFFFFF, t, s - 0.45F, 2.2F));
                for (int k = 0; k < 6; k++) {
                    double angle = Math.PI * 2 * k / 6 + between(-0.3, 0.3);
                    vines.vine(around(g, angle, room + between(2.2, 3.4)), 4 * p, s - 0.45F + 0.07F * k);
                }
                if (lead) {
                    cover(g, 5, MaxAttack.MOSS, s - 0.4F, s + 2.8F, 0.05, 1, false);
                    grow(g, room + 0.5, 5.5, 50, Garden.GRASS, 0.9, s - 0.3F, 0.8F, s + 2.8F);
                }
                crater(g, room, room + 1.8, 0.7, s, 1F);
            }
            case CANNONADE -> {
                // Deux jets d'eau partent des canons en arc, puis un tourbillon d'eau emprisonne la cible
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 cannon = body(attacker, 0.85).add(side.scale(k * girth(attacker) * 0.8)).add(0, 0.3, 0);
                    Vec3 mid = cannon.lerp(t, 0.5).add(0, 2 + cannon.distanceTo(t) * 0.25, 0);
                    drawing(s - 0.7F, s + 0.15F, (brush, time) -> {
                        double grow = Mth.clamp((time - s + 0.7) / 0.7, 0, 1);
                        double shown = 1 - ease((time - s) / 0.15);
                        int steps = 14;
                        int count = Math.max(2, (int) Math.ceil(steps * grow));
                        Vec3[] path = new Vec3[count + 1];
                        double[] core = new double[count + 1];
                        double[] jacket = new double[count + 1];
                        for (int i = 0; i <= count; i++) {
                            double u = (double) i / steps;
                            path[i] = cannon.lerp(mid, u).lerp(mid.lerp(t, u), u);
                            jacket[i] = 0.45 * power * shown * (0.8 + 0.2 * Math.sin(u * 12 - time * 30));
                            core[i] = jacket[i] * 0.5;
                        }
                        brush.bright().color(0xFFFFFF, 1).tube(Ink.STREAM_CORE, path, core, 8, 2, -time * 8);
                        brush.color(0xFFFFFF, 0.85).tube(Ink.STREAM, path, jacket, 10, 2, -time * 9);
                    });
                }
                piece(new Twister(g, room + 0.8 * p, 4.2 * p, 0x60B0FF, Ink.STREAM, Look.WATER, false, s, 1.6F));
                piece(new Geyser(g, s + 0.1F, 0.8F, room + 0.4 * p, 4.5 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                when(s, () -> {
                    for (int k = 0; k < 5; k++) {
                        add(new Mark(level, Ink.PUDDLE, null, spot(0, 4), between(0.8, 1.4) * p, 6, 100));
                    }
                });
            }
            case FOAMBURST -> {
                // Des dizaines de bulles géantes gonflent tout autour de la cible, puis éclatent l'une après l'autre
                Bubbles foam = piece(new Bubbles(0xD0F4FF, s - 0.3F));
                foam.bubble(body(target, 0.5), target.getBbHeight() * 0.6 + 0.8 * p, s - 0.3F, s + 1.4F);
                for (int k = 0; k < 20; k++) {
                    Vec3 at = spot(room + 0.4, 5).add(0, between(0.3, 2.5), 0);
                    float born = s - 0.3F + 0.04F * k;
                    foam.bubble(at, between(0.4, 1.3) * p, born, s + 0.7F + (float) between(0, 1.3));
                }
                every(s, s + 2.2F, time -> add(Bit.sprite(Ink.PUFF, spot(0, 5).add(0, 0.2, 0), 30, random).color(0xFFFFFF, 0.6).speed(new Vec3(0, 0.02, 0)).size(0.6 * power, 1.4 * power)));
                when(s, () -> {
                    for (int k = 0; k < 5; k++) {
                        add(new Mark(level, Ink.PUDDLE, null, spot(0, 4.5), between(0.8, 1.4) * p, 6, 100));
                    }
                });
            }
        }
    }

    /** Des pierres pointues (ou des éclats d'acier) qui flottent autour de la cible et y restent un moment. */
    private void floating(float from, float to, Ink ink, int tint, int sides) {
        int count = 8;
        double[] angles = new double[count];
        double[] seeds = new double[count];
        for (int k = 0; k < count; k++) {
            angles[k] = Math.PI * 2 * k / count + between(-0.2, 0.2);
            seeds[k] = between(0, 6);
        }
        drawing(from, to, (brush, time) -> {
            double shown = pulse(time, from, 0.3, to, 0.4);
            for (int k = 0; k < count; k++) {
                double angle = angles[k] + (time - from) * 0.3;
                double far = room + 2.2;
                Vec3 center = g.add(Math.cos(angle) * far, 1.2 + 0.25 * Math.sin(time * 2.5 + seeds[k]), Math.sin(angle) * far);
                Vec3 up = new Vec3(0.2 * Math.sin(seeds[k]), 1, 0.2 * Math.cos(seeds[k])).normalize().scale(0.7 * power * shown);
                double width = 0.25 * power * shown;
                Rocks.shard(brush, ink, tint, center, center.add(up), width, seeds[k] + time, sides);
                Rocks.shard(brush, ink, tint, center, center.subtract(up.scale(0.6)), width, seeds[k] + time, sides);
            }
        });
    }

    /** Une pomme géante, faite de blocs, qui tombe du ciel sur {@code onto} et éclate à {@code s}. */
    private void apple(float s, Vec3 onto) {
        Vec3 top = onto.add(forward.scale(-2)).add(0, 11, 0);
        double size = 2.4 * power;
        long seed = random.nextLong();
        drawing(s - 0.5F, s, (brush, time) -> {
            double u = Mth.clamp((time - s + 0.5) / 0.5, 0, 1);
            Vec3 at = top.lerp(onto.add(0, size * 0.3, 0), u * u);
            Quaternionf turn = new Quaternionf().rotationXYZ((float) (u * 0.6), (float) (u * 1.5), 0.2F);
            Rocks.boulder(brush, Blocks.RED_CONCRETE.defaultBlockState(), at, size, turn, seed);
            Vec3 stem = at.add(Rocks.turned(turn, 0, size * 0.55, 0));
            Rocks.slab(brush, Blocks.SPRUCE_LOG.defaultBlockState(), stem, turn, size * 0.06, size * 0.16, size * 0.06);
            Vec3 leafTip = stem.add(Rocks.turned(turn, size * 0.4, size * 0.12, 0));
            brush.solid().litAt(stem).color(0xFFFFFF, 1).crossed(Ink.LEAF, 0, stem, leafTip, size * 0.3, 0.4);
        });
    }

    @Override
    protected void tick(float time) {
        float s = strike();
        if (lead && time < s + 0.6F) {
            Vec3 crown = crown();
            double wide = crownWide(time);
            // La couronne de nuages rouges et noirs tourne au-dessus de l'attaquant
            for (int i = 0; i < 2; i++) {
                double turn = time * 3 + i * Math.PI + between(-0.4, 0.4);
                Vec3 cloud = crown.add(Math.cos(turn) * wide, between(-0.2, 0.3), Math.sin(turn) * wide);
                int tint = random.nextInt(3) == 0 ? DEEP : i == 0 ? RED : 0x701828;
                add(smoke(Look.DARK, cloud, random.nextInt(16, 26)).color(tint, 0.7).whirl(crown, 0.35).size(0.6 * power, 1.3 * power));
            }
            if (time < s && random.nextInt(3) == 0) {
                dust(feet, girth(attacker) + 1.2, 3);
            }
            if (time > 0.5F && time < s - 0.1F) {
                // L'énergie monte de l'attaquant jusqu'à la couronne
                Vec3 at = feet.add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker)));
                add(Bit.sprite(Ink.GLOW, at, 14, random).color(random.nextBoolean() ? RED : glow, 0.9).speed(new Vec3(0, 0.35, 0)).size(0.3 * breath, 0.05));
            }
            BattleCamera.showSky(Math.max(attacker.getBbHeight() + 2.5 * power, target.getBbHeight() + 4));
        }
        if (lead && passed(0.3F)) {
            lines = cracks(feet, 8, girth(attacker) + 2.2);
            Shake.at(feet, 1.0);
            Voice.close("boom", feet, 0.7F, 0.7F);
        }
        if (lead && passed(s - 0.3F)) {
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, crown(), 0.6F, 0.7F);
        }
        if (!struck && time >= s) {
            struck = true;
            Vec3 at = aim();
            impact(look, at, 2.6);
            burst(at, glow, 2.2 * power);
            knock(0.45);
            finale.strike(at, time, 12);
            scatter(look, at, 12, 0.25 * power, 0.3 * power);
            dust(g, 1.8 * power, 16);
        }
        if (struck && time < s + 0.5F) {
            shiver(0.05);
        }
        tickPieces(time);
    }

    @Override
    protected void draw(Brush brush, float time) {
        float s = strike();
        finale.draw(brush, time);
        drawPieces(brush, time);
        aura(brush, RED, pulse(time, 0.1, 0.3, s + 0.4, 0.4), time);
        if (!lead) {
            return;
        }
        // Le ciel s'assombrit en rouge sombre pendant tout le Gigamax
        dim(brush, DEEP, 0.35 * pulse(time, 0.05, 0.6, s + 1.6, 0.8));
        Vec3 crown = crown();
        double opened = pulse(time, 0.1, 0.6, s + 0.6, 0.5);
        if (opened > 0) {
            double wide = crownWide(time);
            brush.bright().color(RED, 0.65 * opened).band(Ink.HALO, crown, wide * 0.75, wide, 0.3 * power, 12, time * 2);
            brush.color(0xFF6080, 0.4 * opened).band(Ink.HALO, crown.add(0, 0.25, 0), wide * 0.45, wide * 0.65, 0.22 * power, 10, -time * 3);
            Zap.crackle(brush, crown, wide, 4, 0.06 * power, opened, 0xFF4060, Zap.flicker(time, 5));
        }
        // Les fissures rouges sous l'attaquant
        glowCracks(brush, lines, (time - 0.3) / 0.3, pulse(time, 0.3, 0.1, s + 0.8, 0.5), RED, 0.18 * power);
        // Le pilier d'énergie qui monte de l'attaquant et perce le ciel
        double rising = pulse(time, 0.6, 0.5, s + 0.1, 0.25);
        if (rising > 0.01) {
            double up = ease((time - 0.6) / 0.8);
            Vec3 low = feet;
            Vec3 high = crown.add(0, 8 * up, 0);
            double r = (0.35 + 0.25 * up) * power * rising;
            brush.bright().color(0xFFFFFF, rising).tube(Ink.BEAM_CORE, new Vec3[]{low, crown, high}, new double[]{r * 0.5, r * 0.45, r * 0.2}, 8, 2, -time * 8);
            brush.color(RED, 0.75 * rising).tube(Ink.BEAM, new Vec3[]{low, crown, high}, new double[]{r, r * 0.9, r * 0.4}, 10, 2, -time * 9, 2, time);
            brush.color(glow, 0.5 * rising).sprite(Ink.GLOW, 0, crown, 2.4 * power * rising, 0);
        }
        flash(brush, 0xFFE0E8, 0.25 * pulse(time, s - 0.3, 0.05, s - 0.15, 0.15));
    }
}
