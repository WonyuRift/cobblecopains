package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Giga Impact : la terre se soulève autour de lui dans une aura sombre, il fonce comme une comète violette, et le choc creuse un cratère. Il doit ensuite reprendre son souffle. */
final class GigaImpactAttack extends RushAttack {
    /** Les grandes charges : la forme de Giga Impact, avec leurs couleurs. */
    enum Comet {
        GIGA_IMPACT(Look.DARK, 0x9050E0, 0xE0C8FF, 0x120620, 0xF0E0FF, true),
        /** Charge Taurock : une comète rouge, cornes en avant. */
        RAGING_BULL(Look.FIGHT, 0xFF5A30, 0xFFC8A8, 0x1A0804, 0xFFE8DC, false),
        /** Assaut Frontal : une comète dorée, et il doit reprendre son souffle. */
        METEOR_ASSAULT(Look.FIGHT, 0xFFB030, 0xFFEAB8, 0x1A1004, 0xFFF4DC, true),
        /** Roue Libre : une roue d'électricité jaune. */
        AURA_WHEEL(Look.ELECTRIC, 0xFFD830, 0xFFF4B0, 0x141004, 0xFFFAE0, false),
        /** Électacle : une comète d'électricité. */
        VOLT_TACKLE(Look.ELECTRIC, 0xFFE040, 0xFFF8C8, 0x141004, 0xFFFBE0, false),
        /** Coup Victoire : une comète de feu en forme de V. */
        V_CREATE(Look.FIRE, 0xFF5020, 0xFFC890, 0x200800, 0xFFE8D0, false),
        /** Charge Foudre : une comète d'électricité bleue. */
        BOLT_STRIKE(Look.ELECTRIC, 0x60B0FF, 0xE0F0FF, 0x040A18, 0xF0F8FF, false),
        /** Éclair Croix : une comète d'électricité bleu foncé. */
        FUSION_BOLT(Look.ELECTRIC, 0x40A0FF, 0xD8ECFF, 0x020818, 0xEEF6FF, false),
        /** Choc Météore : une comète de soleil doré. */
        SUNSTEEL_STRIKE(Look.FIRE, 0xFFB040, 0xFFF0C8, 0x1A1004, 0xFFF8E4, false),
        /** Pré-Apocalypse : une comète rouge. */
        COLLISION_COURSE(Look.FIGHT, 0xFF4830, 0xFFC0A8, 0x1C0604, 0xFFE4D8, false),
        /** Électrodérive : une comète d'électricité turquoise. */
        ELECTRO_DRIFT(Look.ELECTRIC, 0x40E0FF, 0xD8FAFF, 0x04121A, 0xEEFDFF, false),
        /** Choc Martial : une comète d'acier bleu. */
        BEHEMOTH_BASH(Look.STEEL, 0x4870E0, 0xD0DCFF, 0x060A1A, 0xECF0FF, false),
        /** Glaive Charge : une comète de glace. */
        GLAIVE_RUSH(Look.ICE, 0x70C8FF, 0xE0F4FF, 0x04101A, 0xF0FAFF, false),
        /** Attaque Z : Breakneck Blitz. */
        Z_NORMAL(Look.NORMAL, 0xFFE8A0, 0xFFFFFF, 0x101014, 0xFFFFF0, false),
        /** Attaque Z : All-Out Pummeling. */
        Z_FIGHT(Look.FIGHT, 0xFF8030, 0xFFE0C0, 0x1A0804, 0xFFF0E0, false),
        /** Attaque Z : Supersonic Skystrike. */
        Z_FLYING(Look.WIND, 0x90D8FF, 0xF0FAFF, 0x061420, 0xF4FCFF, false),
        /** Attaque Z : Tectonic Rage. */
        Z_GROUND(Look.MUD, 0xD09050, 0xF8E0C0, 0x140A04, 0xFFF0E0, false),
        /** Attaque Z : Continental Crush. */
        Z_ROCK(Look.ROCK, 0xE0B070, 0xFFF0D0, 0x140C06, 0xFFF4E0, false),
        /** Attaque Z : Corkscrew Crash. */
        Z_STEEL(Look.STEEL, 0xB8C8E0, 0xF0F6FF, 0x0C1014, 0xF8FAFF, false);

        private final Look look;
        private final int main;
        private final int pale;
        private final int dim;
        private final int flash;
        /** Il doit reprendre son souffle ensuite. */
        private final boolean recharge;

        Comet(Look look, int main, int pale, int dim, int flash, boolean recharge) {
            this.look = look;
            this.main = main;
            this.pale = pale;
            this.dim = dim;
            this.flash = flash;
            this.recharge = recharge;
        }
    }

    private final Comet comet;
    private static final float AFTER = 1.2F;
    private static final int TRAIL = 8;

    private List<Vec3[]> cracks = List.of();
    private Vec3 impact;
    private float landed = -1;
    /** Le cratère de vrais blocs autour du choc. */
    private Crater crater;
    /** Le sol autour du cratère prend la marque du type. */
    private Spread spread;

    GigaImpactAttack(Setup setup) {
        this(setup, Comet.GIGA_IMPACT);
    }

    GigaImpactAttack(Setup setup, Comet comet) {
        super(setup, 0.3F);
        this.comet = comet;
    }

    @Override
    protected float end() {
        return super.end() + AFTER;
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time < charge) {
            return;
        }
        if (landed >= 0 && time - landed < 0.4F) {
            shiver(0.05);
        }
        if (lead && comet.recharge && landed >= 0 && time > landed + 0.5F && time < end() - 0.3F && random.nextInt(3) == 0) {
            // Il reprend son souffle
            add(Bit.sprite(Ink.PUFF, body(attacker, 0.9).add(anywhere(0).scale(0.2)), random.nextInt(12, 20), random).speed(new Vec3(0, 0.04, 0)).color(0xE8E0F0, 0.7).lit().size(0.2 * breath, 0.5 * breath));
        }
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (time < 0.15F) {
            return;
        }
        Vec3 feet = body(attacker, 0);
        // Des pierres se soulèvent autour de lui
        if (random.nextInt(2) == 0) {
            Vec3 at = feet.add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(0.8, 1.6) * bulk));
            at = new Vec3(at.x, groundBelow(level, at.add(0, 1, 0)) + 0.05, at.z);
            add(Bit.cube(Ink.ROCK_CUBE, at, random.nextInt(18, 28), random).speed(new Vec3(0, between(0.03, 0.07), 0)).fall(-0.0005, 0.97).lit().size(between(0.1, 0.22) * breath, 0.06));
        }
        Vec3 at = body(attacker, between(0, 1)).add(anywhere(-0.2).multiply(1, 0, 1).scale(girth(attacker)));
        add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 14), random).speed(new Vec3(0, between(0.05, 0.1), 0)).color(random.nextBoolean() ? comet.main : comet.pale, 1).size(0.3 * breath, 0.05));
        if (Math.abs(time - 0.45F) < 0.025F) {
            add(new Mark(level, Ink.CRACK, null, feet, bulk * 0.9, 6, 90));
            Shake.at(feet, 0.4);
        }
    }

    @Override
    protected void rush(Vec3 center) {
        super.rush(center);
        Vec3 feet = new Vec3(center.x, groundBelow(level, center), center.z);
        // La traînée brille pour le feu et l'électricité, gèle pour la glace
        switch (comet.look) {
            case FIRE, ELECTRIC -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, feet, 0.45 * bulk, 2, 80));
            case ICE -> add(new Mark(level, Ink.FROST, null, feet, 0.5 * bulk, 2, 90));
            default -> add(new Mark(level, Ink.SCORCH, null, feet, 0.4 * bulk, 2, 70));
        }
        for (int i = 0; i < 3; i++) {
            add(smoke(comet.look, center.add(anywhere(-1).scale(0.5 * bulk)), random.nextInt(10, 18)).speed(forward.scale(-0.08).add(0, 0.02, 0)).size(0.5 * bulk, 1.1 * bulk));
        }
    }

    @Override
    protected void land(Vec3 at) {
        impact = at;
        landed = strike();
        Vec3 ground = ground(at);
        Shake.at(at, hit ? 3 : 2);
        knock(0.45);
        add(Bit.sprite(Ink.FLASH, at, 7, random).color(0xFFFFFF, 1).size(2.8 * power, 0.6));
        burst(at, comet.main, 1.6 * power);
        add(new Mark(level, Ink.CRACK, null, ground, 2 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 120));
        debris(ground, 24, 0.4 * power);
        dust(ground, 2 * power, 22);
        for (int i = 0; i < 10; i++) {
            add(smoke(comet.look, at.add(anywhere(-0.3).scale(0.5 * power)), random.nextInt(22, 36)).speed(anywhere(0.1).scale(between(0.05, 0.14) * power).add(0, 0.03, 0)).fall(-0.001, 0.94).size(0.6 * power, 1.8 * power));
        }
        cracks = cracks(ground, 10, 3.2 * power);
        if (lead) {
            double inner = (hit ? girth(target) * 0.5 : girth(attacker) * 0.4) + 0.3;
            crater = new Crater(level, random, ground, inner, inner + 2.6 * Math.min(1.5, power), 1.3, strike(), 0.8F);
            scar(ground, inner + 2.6 * Math.min(1.5, power));
        }
    }

    /** Autour du cratère, la marque du type. */
    private void scar(Vec3 ground, double outer) {
        float at = strike();
        float gone = end() - 0.25F;
        double wide = outer + 0.9;
        switch (comet.look) {
            case FIRE -> fires(Ink.FLAME, ground, wide, 14);
            case ELECTRIC -> {
                for (int i = 0; i < 6; i++) {
                    double angle = Math.PI * 2 * i / 6 + between(-0.3, 0.3);
                    double far = between(outer * 0.7, wide);
                    Vec3 spot = ground.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
                    spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, spot, between(0.6, 1.0) * Math.min(1.4, power), 3, (int) (20 * (gone - at))));
                }
            }
            case ICE -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, at, gone, 0.08);
            case MUD -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, at, gone, 0.08);
            case ROCK -> spread = new Spread(level, random, ground, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState(), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()}, at, gone, 0.08).thin(random, 0.45);
            default -> { }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (comet.name().startsWith("Z_")) {
            zPower(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (crater != null) {
            crater.draw(brush, time);
        }
        double rushing = pulse(time, charge, 0.03, strike() + 0.05, 0.05);
        float since = landed < 0 ? -1 : time - landed;
        double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, comet.dim, 0.48 * pulse(time, 0.1, 0.5, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, comet.flash, 0.3 * boom);
        double power = pulse(time, 0.1, 0.4, strike() + 0.1, 0.15);
        aura(brush, comet.main, power, time);
        Vec3 center = placed(time, 0.5);
        if (time < charge && power > 0) {
            Zap.crackle(brush, center, girth(attacker) * 0.9, 3, 0.05 * breath, power, comet.pale, Zap.flicker(time, 4));
            brush.bright().color(comet.main, 0.4 * power).sprite(Ink.GLOW, 0, center, girth(attacker) * 3, 0);
        }
        if (rushing > 0) {
            comet(brush, time, center, rushing);
        }
        if (since < 0 || impact == null) {
            return;
        }
        Vec3 ground = ground(impact);
        double grown = ease(since / 0.45);
        double fading = pulse(since, 0, 0.03, AFTER, 0.5);
        brush.bright().color(comet.main, 0.5 * fading).bubble(Ink.HALO, impact, this.power * (0.6 + 1.4 * grown), this.power * (0.5 + 1.1 * grown), 1, 4, time * 2);
        brush.color(comet.pale, 0.8 * boom).sprite(Ink.GLOW, 0, brush.closer(impact, 0.5), 5.5 * this.power, 0);
        shockwave(brush, ground, since / 0.5, 4.6 * this.power, comet.pale);
        shockwave(brush, ground, (since - 0.12) / 0.6, 5.6 * this.power, comet.main);
        glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, AFTER - 0.1, 0.5), comet.main, 0.22 * this.power);
    }

    /** Une comète violette : une bulle d'énergie devant, une longue traînée et des anneaux derrière. */
    private void comet(Brush brush, float time, Vec3 center, double shown) {
        double size = girth(attacker);
        Vec3 nose = center.add(forward.scale(size * 0.5));
        brush.bright().color(comet.main, 0.55 * shown).bubble(Ink.HALO, center, size * 1.1, size * 1.0, 1, 3, time * 5);
        brush.color(comet.pale, 0.7 * shown).sprite(Ink.GLOW, 0, nose, size * 2.4, 0);
        Vec3[] path = new Vec3[TRAIL + 1];
        double[] outside = new double[TRAIL + 1];
        double[] inside = new double[TRAIL + 1];
        for (int i = 0; i <= TRAIL; i++) {
            double part = (double) i / TRAIL;
            path[i] = nose.subtract(forward.scale(size * 3.4 * part)).add(side.scale(0.08 * size * Math.sin(time * 30 + i)));
            outside[i] = size * 0.95 * (1 - part * 0.85);
            inside[i] = outside[i] * 0.4;
        }
        brush.color(comet.main, 0.6 * shown).tube(Ink.HALO, path, outside, 10, 1, 0);
        brush.color(0xFFFFFF, 0.8 * shown).tube(Ink.HALO, path, inside, 8, 1, 0);
        Vec3 up = new Vec3(0, 1, 0);
        for (int k = 0; k < 3; k++) {
            double along = (time * 4 + k / 3.0) % 1;
            brush.color(comet.pale, 0.7 * shown * (1 - along)).hoop(Ink.HALO, nose.subtract(forward.scale(size * 2.6 * along)), side, up, size * (0.9 + 0.5 * along), 0.05 * size, 1, 0);
        }
    }
}
