package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Les attaques Max (Dynamax) et G-Max : l'énergie rouge monte de l'attaquant, un tourbillon rouge s'ouvre
 * dans le ciel au-dessus de la cible, puis une colonne d'énergie du type de l'attaque s'abat sur elle
 * et fait trembler tout le terrain. Celles qui changent la météo ou le champ lancent ensuite une onde sur tout le terrain.
 */
final class MaxAttack extends Attack {
    /** Le rouge du Dynamax. */
    private static final int RED = 0xFF2A5A;
    private static final int PINK = 0xFFA0C0;
    /** Combien de temps la colonne reste. */
    private static final float POUR = 0.55F;
    /** Le temps que le choc se calme. */
    private static final float AFTER = 1.0F;
    private static final int STEPS = 12;

    private final Look look;
    /** La couleur du type. */
    private final int glow;
    private final Finale finale;
    private boolean struck;
    /** Le champ ou la météo que l'attaque installe, ou null. */
    private final FieldWave.Kind sets;
    private FieldWave wave;

    MaxAttack(Setup setup, Look look, int glow) {
        this(setup, look, glow, null);
    }

    MaxAttack(Setup setup, Look look, int glow, FieldWave.Kind sets) {
        super(setup);
        this.look = look;
        this.glow = glow;
        this.sets = sets;
        this.finale = new Finale(0x1A0410, glow, 0xFFF0F4);
    }

    /** L'instant où la colonne touche le sol. */
    private float strike() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return strike() + (sets == null ? POUR + AFTER : Math.max(POUR + AFTER, POUR + FieldWave.SPREAD + FieldWave.LINGER));
    }

    /** Le cœur du tourbillon, haut au-dessus de la cible. */
    private Vec3 eye() {
        return ground(aim()).add(0, target.getBbHeight() + 3.2 * power, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 eye = eye();
        if (time > 0.15F && time < strike()) {
            // L'énergie Dynamax monte de l'attaquant
            Vec3 feet = body(attacker, 0);
            double angle = between(0, Math.PI * 2);
            Vec3 spot = feet.add(Math.cos(angle) * girth(attacker), between(0, 0.6) * attacker.getBbHeight(), Math.sin(angle) * girth(attacker));
            add(Bit.sprite(Ink.SPARK, spot, random.nextInt(14, 22), random).speed(new Vec3(0, 0.09, 0)).color(random.nextBoolean() ? RED : PINK, 1).size(0.36 * breath, 0.08));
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
        if (!struck && time >= strike()) {
            struck = true;
            Vec3 at = aim();
            Vec3 ground = ground(at);
            impact(look, at, 2.4);
            burst(at, glow, 2 * power);
            knock(0.4);
            finale.strike(at, time, 18);
            if (look.mark != null) {
                add(new Mark(level, look.mark, look.embers, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + 1.2 * power, 10, 100));
            }
            scatter(look, at, 18, 0.25 * power, 0.32 * power);
            dust(ground, 1.6 * power, 16);
            if (sets != null && lead) {
                // Quand la colonne se retire, le champ ou la météo part du point d'impact et couvre le terrain
                wave = new FieldWave(level, ground, strike() + POUR, sets);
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
    }

    @Override
    protected void draw(Brush brush, float time) {
        finale.draw(brush, time);
        if (wave != null) {
            wave.draw(brush, time);
        }
        aura(brush, RED, pulse(time, 0.15, 0.3, strike() + 0.3, 0.3), time);
        if (!lead) {
            return;
        }
        Vec3 eye = eye();
        double opened = pulse(time, 0.2, 0.6, strike() + POUR, 0.4);
        if (opened > 0) {
            // Le tourbillon rouge dans le ciel
            double wide = (0.8 + 1.6 * opened) * power;
            brush.bright().color(RED, 0.7 * opened).band(Ink.HALO, eye, wide * 0.6, wide, 0.25 * power, 10, time * 3);
            brush.color(PINK, 0.5 * opened).band(Ink.HALO, eye.add(0, 0.15, 0), wide * 0.3, wide * 0.55, 0.2 * power, 8, -time * 4);
            brush.color(glow, 0.6 * opened).sprite(Ink.GLOW, 0, eye, 1.6 * power * opened, 0);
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
