package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Les attaques Max (Dynamax) : l'énergie rouge monte de l'attaquant, un tourbillon rouge s'ouvre dans le ciel
 * au-dessus de la cible, une colonne d'énergie s'abat sur elle, puis le monde réagit avec de vrais objets
 * selon le type : rochers, geysers, racines, blocs de glace, éclairs, tornade, poing géant…
 * Celles qui changent la météo ou le champ lancent ensuite une onde sur tout le terrain.
 */
final class MaxAttack extends GiantAttack {
    /** Le rouge du Dynamax. */
    static final int RED = 0xFF2A5A;
    static final int PINK = 0xFFA0C0;
    /** Combien de temps la colonne reste. */
    private static final float POUR = 0.55F;
    /** Le temps que le choc se calme. */
    private static final float AFTER = 1.0F;
    private static final int STEPS = 12;

    static BlockState[] blocks(Block... blocks) {
        BlockState[] states = new BlockState[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            states[i] = blocks[i].defaultBlockState();
        }
        return states;
    }

    static final BlockState[] MAGMA = blocks(Blocks.MAGMA_BLOCK, Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK);
    static final BlockState[] ICE = blocks(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
    static final BlockState[] SNOW = blocks(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
    static final BlockState[] MOSS = blocks(Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
    static final BlockState[] TOXIC = blocks(Blocks.MYCELIUM, Blocks.MYCELIUM, Blocks.PURPLE_TERRACOTTA);
    static final BlockState[] SOUL = blocks(Blocks.SOUL_SOIL, Blocks.SOUL_SAND, Blocks.SOUL_SOIL);
    static final BlockState[] SHADOW = blocks(Blocks.SCULK, Blocks.BLACKSTONE, Blocks.SCULK, Blocks.OBSIDIAN);
    static final BlockState[] SAND = blocks(Blocks.SAND, Blocks.SANDSTONE, Blocks.SAND);
    static final BlockState[] MUD = blocks(Blocks.MUD, Blocks.PACKED_MUD, Blocks.COARSE_DIRT);

    /** Chaque attaque Max : son aspect, sa couleur, ce qu'elle installe. Ce que fait le monde est dans {@link #world}. */
    enum Kind {
        FLARE(Look.FIRE, 0xFF7A20, FieldWave.Kind.SUN),
        GEYSER(Look.WATER, 0x50B8FF, FieldWave.Kind.RAIN),
        OVERGROWTH(Look.GRASS, 0x9CFF50, FieldWave.Kind.GRASSY),
        LIGHTNING(Look.ELECTRIC, 0xFFE040, FieldWave.Kind.ELECTRIC),
        HAILSTORM(Look.ICE, 0x9CE0FF, FieldWave.Kind.SNOW),
        KNUCKLE(Look.FIGHT, 0xFF9A48, null),
        OOZE(Look.POISON, 0xB060E8, null),
        QUAKE(Look.MUD, 0xD0A468, null),
        AIRSTREAM(Look.WIND, 0xC8ECFF, null),
        MINDSTORM(Look.MAGIC, 0xFF70C8, FieldWave.Kind.PSYCHIC),
        FLUTTERBY(Look.BUG, 0xC8F060, null),
        ROCKFALL(Look.ROCK, 0xFFD9A0, FieldWave.Kind.SAND),
        PHANTASM(Look.GHOST, 0x7E70F4, null),
        WYRMWIND(Look.DRAGON, 0x9A6CFF, null),
        DARKNESS(Look.DARK, 0xA060D8, null),
        STEELSPIKE(Look.STEEL, 0xDCEBFF, null),
        STARFALL(Look.PETAL, 0xFFA0D4, FieldWave.Kind.MISTY),
        STRIKE(Look.NORMAL, 0xFFF0D0, null);

        final Look look;
        final int glow;
        final FieldWave.Kind sets;

        Kind(Look look, int glow, FieldWave.Kind sets) {
            this.look = look;
            this.glow = glow;
            this.sets = sets;
        }
    }

    private final Kind kind;
    private final Look look;
    private final int glow;
    private final Finale finale;
    private boolean struck;
    private FieldWave wave;

    MaxAttack(Setup setup, Kind kind) {
        super(setup);
        this.kind = kind;
        this.look = kind.look;
        this.glow = kind.glow;
        this.finale = new Finale(0x1A0410, glow, 0xFFF0F4);
        // Ce que fait le monde est prévu dès le début : certaines choses arrivent avant la colonne
        world(strike());
    }

    /** L'instant où la colonne touche le sol. */
    private float strike() {
        return charge + travel;
    }

    @Override
    protected float end() {
        float column = strike() + POUR + AFTER;
        float field = kind.sets == null ? 0 : strike() + POUR + FieldWave.SPREAD + FieldWave.LINGER;
        return Math.max(Math.max(column, field), piecesEnd());
    }

    /** Le cœur du tourbillon, haut au-dessus de la cible. */
    private Vec3 eye() {
        return ground(aim()).add(0, target.getBbHeight() + 3.2 * power, 0);
    }

    /** La place autour de la cible, selon sa taille. */
    private double room() {
        return Math.max(target.getBbWidth() * 0.6, 0.5);
    }

    /** Ce que fait le monde, selon le type. {@code s} : l'instant où la colonne touche le sol. */
    private void world(float s) {
        Vec3 g = ground(aim());
        double p = power;
        double room = room();
        switch (kind) {
            case FLARE -> {
                // Le sol fond en magma, des rochers brûlants volent, la lave jaillit autour
                crater(g, room, room + 2.6 * p, 1.0, s, 1.3F);
                cover(g, 3 + 1.4 * p, MAGMA, s, s + 2.4F, 0.05, 0.9, false);
                piece(new Blast(g, 2.4 * p, 0xFF7A20, s + 0.05F));
                for (int k = 0; k < 4; k++) {
                    piece(new Geyser(around(g, aside(), room + 2 + between(0, 1.5)), s + 0.25F + 0.15F * k, 0.55F, 0.35 * p, 2.6 * p, Ink.FIRE_CORE, Ink.FIRE_STREAM, 0xFFFFFF, Look.FIRE));
                }
                rain(MAGMA, g, room + 1.5, room + 4, 5, 0.55 * p, s + 0.2F, s + 0.9F, 1.0F, 6, false, 0xFF6A20);
                every(s, s + 1.6F, time -> {
                    if (random.nextInt(4) == 0) {
                        fires(Ink.FLAME, g, room + between(1, 3.5), 3);
                    }
                });
            }
            case GEYSER -> {
                // Une colonne d'eau jaillit sous la cible, puis d'autres tout autour
                piece(new Geyser(g, s, 1.0F, room + 0.5 * p, 6 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                for (int k = 0; k < 5; k++) {
                    piece(new Geyser(around(g, aside(), room + 2 + between(0, 2)), s + 0.2F + 0.14F * k, 0.6F, 0.45 * p, 3.5 * p, Ink.STREAM_CORE, Ink.STREAM, 0xFFFFFF, Look.WATER));
                }
                when(s, () -> {
                    for (int k = 0; k < 4; k++) {
                        add(new Mark(level, Ink.PUDDLE, null, around(g, aside(), between(1, 3.5)), between(0.8, 1.4) * p, 6, 90));
                    }
                });
            }
            case OVERGROWTH -> {
                // D'énormes racines percent le sol et le terrain se couvre d'herbe et de fleurs
                piece(new Crown(Ink.BARK, 0xFFFFFF, 6, s, 1.4F, 0).ring(g, room + 0.9, 7, 3 * p, 0.42 * p, 0.04));
                piece(new Crown(Ink.BARK, 0xFFFFFF, 6, s + 0.3F, 1.1F, 0).ring(g, room + 2.6, 9, 1.8 * p, 0.3 * p, 0.03));
                cover(g, 3 + 1.4 * p, MOSS, s, s + 2.5F, 0.06, 1, false);
                grow(g, room + 0.4, 3 + 1.4 * p, 50, Garden.MEADOW, 0.9, s + 0.1F, 0.6F, s + 2.4F);
                crater(g, room, room + 1.8, 0.7, s, 1.0F);
            }
            case LIGHTNING -> {
                // Des éclairs tombent du tourbillon tout autour de la cible
                Bolts bolts = piece(new Bolts(0xFFE860, s));
                Vec3 eye = eye();
                bolts.strike(eye, g, s, 0.45 * p);
                for (int k = 0; k < 9; k++) {
                    Vec3 foot = around(g, aside(), room + between(1, 4));
                    bolts.strike(eye.add(anywhere(-1).scale(1.5 * p)), foot, s + 0.1F + 0.11F * k, 0.25 * p);
                }
                crater(g, room, room + 1.6, 0.8, s, 0.8F);
                drawing(s, s + 1.4F, (brush, time) -> Zap.crackle(brush, g.add(0, 0.2, 0), room + 2.5, 6, 0.06 * p, 1 - (time - s) / 1.4, 0xFFE860, Zap.flicker(time, 7)));
            }
            case HAILSTORM -> {
                // De vrais blocs de glace tombent du ciel, des pics de glace sortent autour de la cible
                rain(ICE, g, room + 0.8, room + 4, 12, 0.75 * p, s - 0.15F, s + 1.0F, 1.1F, 8, false, 0);
                piece(new Crown(Ink.ICE_CUBE, 0xE8FAFF, 4, s + 0.05F, 1.4F, 0x90DCFF).ring(g, room + 0.8, 9, 2.6 * p, 0.38 * p, 0.03));
                cover(g, 3 + 1.4 * p, SNOW, s, s + 2.4F, 0.05, 1, false);
            }
            case KNUCKLE -> {
                // Un poing géant descend du tourbillon, la colonne le suit
                piece(new Hand(Limb.FIST, 0xFF9A48, eye(), body(target, 0.6), 2 * p, s, 0.45F));
                crater(g, room, room + 3 * p, 1.3, s, 1.2F);
                quake(g, room + 2, room + 4.5 * p, 0.5, s + 0.05F, 0.04);
            }
            case OOZE -> {
                // Du poison jaillit du sol, la terre pourrit tout autour
                piece(new Geyser(g, s, 0.9F, room + 0.4 * p, 5 * p, Ink.BEAM_CORE, Ink.STREAM, 0xB060E8, Look.POISON));
                for (int k = 0; k < 4; k++) {
                    piece(new Geyser(around(g, aside(), room + 1.8 + between(0, 2)), s + 0.25F + 0.15F * k, 0.6F, 0.4 * p, 3 * p, Ink.BEAM_CORE, Ink.STREAM, 0xB060E8, Look.POISON));
                }
                cover(g, 3 + 1.4 * p, TOXIC, s, s + 2.4F, 0.05, 1, false);
                every(s, s + 1.8F, time -> {
                    Vec3 spot = around(g, between(0, Math.PI * 2), between(room, 4 * p)).add(0, 0.2, 0);
                    add(Bit.sprite(Ink.PUFF, spot, random.nextInt(24, 40), random).color(random.nextBoolean() ? 0x9A50D0 : 0x6A8A30, 0.6).speed(new Vec3(0, 0.02, 0)).fall(-0.001, 0.94).size(0.8 * p, 1.8 * p));
                });
            }
            case QUAKE -> {
                // Le sol ondule en vague et des lames de roche se dressent autour de la cible
                quake(g, 0, 3 + 2.5 * p, 1.1, s, 0.045);
                piece(new Crown(Ink.ROCK_CUBE, 0x9C969C, 5, s + 0.1F, 1.2F, 0).ring(g, room + 1.4, 9, 2.4 * p, 0.5 * p, 0.03));
                cover(g, 2.5 + p, MUD, s, s + 2F, 0.05, 1, false);
            }
            case AIRSTREAM -> {
                // Une tornade enveloppe la cible et arrache des blocs du sol
                piece(new Twister(g, room + 0.6 * p, 5 * p, 0xE8F6FF, Ink.WIND, Look.WIND, false, s, 1.4F));
                lift(g, room + 1, room + 3.5, 12, 2.5, s + 0.1F, s + 1.3F);
            }
            case MINDSTORM -> {
                // Les blocs du sol se soulèvent, tournent, puis retombent d'un coup
                lift(g, room + 0.5, 3 + 1.5 * p, 20, 2.6, s - 0.2F, s + 1.0F);
                piece(new Blast(g, 2.6 * p, 0xFF70C8, s + 1.05F));
                drawing(s, s + 1.1F, (brush, time) -> {
                    double u = (time - s) / 1.1;
                    for (int k = 0; k < 3; k++) {
                        double r = (room + 1 + 1.2 * k) * (1 + 0.1 * Math.sin(time * 6 + k));
                        brush.bright().color(0xFF70C8, 0.45 * (1 - u)).band(Ink.HALO, g.add(0, 0.6 + 0.9 * k, 0), r, r * 1.05, 0.2 * p, 10, time * (2 - k));
                    }
                });
            }
            case FLUTTERBY -> {
                // Une tornade verte d'écailles brillantes et de feuilles
                piece(new Twister(g, room + 0.7 * p, 4.5 * p, 0xC8F060, Ink.WIND, Look.GRASS, true, s, 1.3F));
                every(s, s + 1.4F, time -> {
                    for (int i = 0; i < 2; i++) {
                        Vec3 spot = g.add(anywhere(-1).multiply(1, 0, 1).scale(room + 2)).add(0, between(0.3, 4 * p), 0);
                        add(Bit.sprite(Ink.GLOW, spot, 20, random).color(random.nextBoolean() ? 0xD8FF70 : 0xFFF0A0, 0.9).whirl(g, 0.3).speed(new Vec3(0, 0.02, 0)).size(0.18 * p, 0.05));
                    }
                });
                cover(g, 2.5 + p, MOSS, s, s + 2F, 0.05, 0.7, false);
            }
            case ROCKFALL -> {
                // De vrais rochers tombent du tourbillon tout autour de la cible
                rain(Rocks.STONES, g, room + 0.8, room + 4, 12, 1.0 * p, s - 0.15F, s + 0.9F, 1.3F, 9, false, 0);
                crater(g, room, room + 2.4 * p, 1.1, s, 1.2F);
            }
            case PHANTASM -> {
                // Le sol devient une mare d'âmes, des mains d'ombre en sortent et saisissent la cible
                cover(g, 3 + 1.4 * p, SOUL, s - 0.3F, s + 2.2F, 0.04, 1, false);
                for (int k = 0; k < 3; k++) {
                    double angle = aside();
                    Vec3 from = around(g, angle, room + 1.6).subtract(0, 1.2, 0);
                    Vec3 to = body(target, 0.5).add(Math.cos(angle) * room * 0.6, 0, Math.sin(angle) * room * 0.6);
                    piece(new Hand(Limb.HAND, 0x4A3A8A, from, to, 1.2 * p, s + 0.08F * k, 0.7F));
                }
                every(s, s + 1.4F, time -> {
                    if (random.nextInt(3) == 0) {
                        fires(Ink.GHOST_FLAME, g, room + between(1, 3), 2);
                    }
                });
            }
            case WYRMWIND -> {
                // Une tornade de feu de dragon
                piece(new Twister(g, room + 0.7 * p, 5.5 * p, 0x9A6CFF, Ink.DRAGON_STREAM, Look.DRAGON, true, s, 1.4F));
                every(s, s + 1.5F, time -> {
                    if (random.nextInt(3) == 0) {
                        fires(Ink.DRAGON_FLAME, g, room + between(1, 3), 3);
                    }
                });
                crater(g, room, room + 2, 0.8, s, 1F);
            }
            case DARKNESS -> {
                // Une explosion d'ombre, le sol noircit, des cristaux d'ombre sortent
                piece(new Blast(g, 3 * p, 0x8040D0, s));
                cover(g, 3 + 1.4 * p, SHADOW, s, s + 2.4F, 0.05, 1, false);
                piece(new Crown(Ink.DARK_CUBE, 0xFFFFFF, 5, s + 0.12F, 1.3F, 0x8040D0).ring(g, room + 1.2, 8, 2.4 * p, 0.42 * p, 0.03));
            }
            case STEELSPIKE -> {
                // Une ligne de pics d'acier court jusqu'à la cible, puis une couronne d'acier l'entoure
                Vec3 start = floor(body(attacker, 0)).add(forward.scale(girth(attacker) + 0.8));
                Vec3 stop = g.subtract(forward.scale(room + 0.6));
                piece(new Crown(Ink.STEEL_CUBE, 0xFFFFFF, 4, s - 0.35F, 1.3F, 0).line(start, stop, 9, 1.8 * p, 0.32 * p, 0.035));
                piece(new Crown(Ink.STEEL_CUBE, 0xFFFFFF, 4, s, 1.4F, 0).ring(g, room + 0.8, 10, 3.2 * p, 0.45 * p, 0.025));
            }
            case STARFALL -> {
                // Des comètes roses tombent tout autour de la cible
                Comets comets = piece(new Comets(0xFFA0D4, 0.55 * p, s - 0.2F));
                for (int k = 0; k < 10; k++) {
                    Vec3 foot = around(g, aside(), room + between(0.8, 4));
                    comets.comet(foot.add(between(-3, 3), 10, between(-3, 3)), foot, s - 0.2F + 0.12F * k);
                }
                crater(g, room, room + 1.8, 0.8, s, 1F);
            }
            case STRIKE -> {
                // Un choc pur : un dôme de lumière et un grand cratère
                piece(new Blast(g, 2.8 * p, 0xFFF0D0, s));
                crater(g, room, room + 3 * p, 1.2, s, 1.1F);
                quake(g, room + 2.5, room + 4.5 * p, 0.4, s + 0.05F, 0.04);
            }
        }
    }

    @Override
    protected void tick(float time) {
        Vec3 eye = eye();
        if (time > 0.15F && time < strike()) {
            // L'énergie Dynamax monte de l'attaquant : des lueurs rouges, pas des étoiles
            Vec3 feet = body(attacker, 0);
            double angle = between(0, Math.PI * 2);
            Vec3 spot = feet.add(Math.cos(angle) * girth(attacker), between(0, 0.6) * attacker.getBbHeight(), Math.sin(angle) * girth(attacker));
            add(Bit.sprite(Ink.GLOW, spot, random.nextInt(14, 22), random).speed(new Vec3(0, 0.09, 0)).color(random.nextBoolean() ? RED : PINK, 0.9).size(0.3 * breath, 0.05));
            if (lead) {
                // Des nuages rouges tournent au-dessus de la cible
                for (int i = 0; i < 2; i++) {
                    double turn = time * 4 + i * Math.PI + between(-0.3, 0.3);
                    double wide = (1.2 + 1.4 * time / strike()) * power;
                    Vec3 cloud = eye.add(Math.cos(turn) * wide, between(-0.2, 0.3), Math.sin(turn) * wide);
                    add(smoke(Look.DARK, cloud, random.nextInt(18, 28)).color(i == 0 ? RED : 0x40101C, 0.85).whirl(eye, 0.5).size(0.9 * power, 1.8 * power));
                }
                Shake.at(feet, 0.25 * time / strike());
            }
        }
        if (lead && time < strike() + POUR) {
            BattleCamera.showSky(target.getBbHeight() + 3.2 * power);
        }
        if (!struck && time >= strike()) {
            struck = true;
            Vec3 at = aim();
            Vec3 ground = ground(at);
            impact(look, at, 2.4);
            burst(at, glow, 2 * power);
            knock(0.4);
            finale.strike(at, time, 14);
            if (look.mark != null) {
                add(new Mark(level, look.mark, look.embers, ground, room() + 1.2 * power, 10, 100));
            }
            scatter(look, at, 14, 0.25 * power, 0.32 * power);
            dust(ground, 1.6 * power, 16);
            if (kind.sets != null && lead) {
                // Quand la colonne se retire, le champ ou la météo part du point d'impact et couvre le terrain
                wave = new FieldWave(level, ground, strike() + POUR, kind.sets);
            }
        }
        if (wave != null) {
            wave.tick(time, random, this::add);
        }
        if (struck && time < strike() + POUR) {
            // L'énergie ruisselle le long de la colonne
            Vec3 ground = ground(aim());
            Vec3 spot = ground.add(anywhere(-1).multiply(1, 0, 1).scale(0.9 * power)).add(0, between(0, 1) * (eye.y - ground.y), 0);
            add(puff(look, spot, random.nextInt(10, 16)).speed(new Vec3(0, -0.05, 0)).size(0.7 * power, 0.2 * power));
            shiver(0.05);
            Shake.at(ground, 0.6);
        }
        tickPieces(time);
    }

    @Override
    protected void draw(Brush brush, float time) {
        finale.draw(brush, time);
        if (wave != null) {
            wave.draw(brush, time);
        }
        drawPieces(brush, time);
        aura(brush, RED, pulse(time, 0.15, 0.3, strike() + 0.3, 0.3), time);
        if (!lead) {
            return;
        }
        Vec3 eye = eye();
        double opened = pulse(time, 0.2, 0.6, strike() + POUR, 0.4);
        if (opened > 0) {
            // Le tourbillon rouge dans le ciel, où crépitent des éclairs rouges
            double wide = (0.8 + 1.6 * opened) * power;
            brush.bright().color(RED, 0.7 * opened).band(Ink.HALO, eye, wide * 0.6, wide, 0.25 * power, 10, time * 3);
            brush.color(PINK, 0.5 * opened).band(Ink.HALO, eye.add(0, 0.15, 0), wide * 0.3, wide * 0.55, 0.2 * power, 8, -time * 4);
            brush.color(glow, 0.6 * opened).sprite(Ink.GLOW, 0, eye, 1.6 * power * opened, 0);
            Zap.crackle(brush, eye, wide * 0.9, 3, 0.05 * power, opened, RED, Zap.flicker(time, 3));
        }
        double falling = Mth.clamp((time - strike() + 0.12) / 0.12, 0, 1);
        double shown = falling * ease((strike() + POUR - time) / 0.25);
        if (shown <= 0.01) {
            return;
        }
        // La colonne s'abat du tourbillon jusqu'au sol
        Vec3 ground = ground(aim());
        Vec3 low = eye.lerp(ground, falling);
        Vec3[] path = new Vec3[STEPS + 1];
        double[] core = new double[STEPS + 1];
        double[] jacket = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double part = (double) i / STEPS;
            path[i] = eye.lerp(low, part);
            double radius = (0.55 + 0.25 * part + 0.08 * Math.sin(part * 10 - time * 30)) * power * shown;
            core[i] = radius * 0.5;
            jacket[i] = radius;
        }
        boolean fire = look == Look.FIRE;
        boolean water = look == Look.WATER || look == Look.ICE;
        brush.bright().color(0xFFFFFF, 1).tube(fire ? Ink.FIRE_CORE : water ? Ink.STREAM_CORE : Ink.BEAM_CORE, path, core, 8, 2, -time * 7);
        brush.color(fire || water ? 0xFFFFFF : glow, 0.85).tube(fire ? Ink.FIRE_STREAM : water ? Ink.STREAM : Ink.BEAM, path, jacket, 10, 2, -time * 8, 2, time);
        brush.color(glow, 0.5 * shown).sprite(Ink.GLOW, 0, ground.add(0, 0.4, 0), 3 * power, 0);
    }
}
