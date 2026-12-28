package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Surf et Ocroupi : une grande vague se lève sous l'attaquant, qui la chevauche, puis elle roule jusqu'à la cible et s'écrase sur elle.
 * Surf a droit au grand spectacle : une vague géante, le monde bleuit et l'eau jaillit au choc.
 * Son dos est raccourci, pour ne pas cacher la caméra qui est derrière l'attaquant.
 */
final class SurfAttack extends Attack {
    private static final int COLUMNS = 16;
    /** Le profil d'une vague qui déferle, de l'arrière vers l'avant : en avant et en haut, en part de sa taille. */
    private static final double[][] PROFILE = {{-1.25, 0}, {-0.9, 0.3}, {-0.55, 0.72}, {-0.2, 0.98}, {0.18, 1.05}, {0.5, 0.95}, {0.7, 0.74},
            {0.66, 0.52}, {0.46, 0.44}, {0.38, 0.24}, {0.55, 0}};
    private static final double[] LIGHT = {0.7, 0.78, 0.88, 0.98, 1.05, 1.05, 0.98, 0.86, 0.74, 0.7, 0.72};
    /** La crête, sur le profil. */
    private static final int CREST = 4;
    private static final int LIP = 6;
    private static final float RISE = 0.45F;
    private static final float CRASH = 0.45F;
    /** Où l'attaquant se tient sur le dos de la vague, en part de sa longueur derrière la crête. */
    private static final double RIDE = -0.55;
    /** Le temps du saut qui le ramène à sa place. */
    private static final float BACK = 0.55F;

    enum Style {
        SURF(Look.WATER, Ink.STREAM_CORE, 0xFFFFFF),
        MUDDY_WATER(Look.MUD, Ink.MUD_CORE, 0xE0C8A4);

        private final Look look;
        private final Ink water;
        private final int foam;

        Style(Look look, Ink water, int foam) {
            this.look = look;
            this.water = water;
            this.foam = foam;
        }
    }

    private final Style style;
    /** Ocroupi : la boue que la vague laisse sur le sol, à mi-chemin puis autour de la cible. */
    private Spread mudway;
    private Spread mudpool;
    /** La hauteur de la vague et sa longueur. */
    private final double tall;
    private final double length;
    private final double wide;
    /** Où est la crête au départ et à l'arrivée. */
    private final Vec3 from;
    private final Vec3 to;
    private boolean crashed;
    private final boolean grand;
    /** Le dos de la vague, raccourci pour la grande vague. */
    private final double back;
    private final Finale finale = new Finale(0x0E3060, 0x58B8FF, 0xE8F8FF);

    SurfAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.grand = style == Style.SURF;
        this.back = grand ? 0.55 : 1;
        this.tall = grand ? Math.min(5.5, Math.max(2.2 + 0.7 * power, target.getBbHeight() * 1.5))
                : Math.min(4, Math.max(1.3 + 0.5 * power, target.getBbHeight() * 1.1)) * 0.85;
        this.length = Math.max(tall, 1);
        this.wide = (grand ? 2 + 0.7 * power + target.getBbWidth() * 0.5 : 1.3 + 0.5 * power + target.getBbWidth() * 0.4);
        Vec3 feet = body(attacker, 0);
        Vec3 there = body(target, 0);
        double distance = Math.hypot(there.x - feet.x, there.z - feet.z);
        // La vague se lève sous lui : il est sur son dos
        this.from = feet.subtract(forward.scale(RIDE * back * length));
        this.to = feet.add(forward.scale(Math.max(-RIDE * back * length + 0.3, distance - 0.62 * length - target.getBbWidth() * 0.3)));
    }

    private float arrival() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrival() + CRASH + 0.35F + (style == Style.MUDDY_WATER ? 0.6F : 0);
    }

    /** La crête, au ras du sol. */
    private Vec3 crest(float time) {
        return from.lerp(to, ease((time - charge) / travel * 0.85 + 0.075));
    }

    /** La hauteur de la vague : elle se lève, puis s'écrase. */
    private double height(float time) {
        return tall * ease((time - charge + RISE) / RISE) * (1 - 0.85 * crash(time));
    }

    private double crash(float time) {
        return ease((time - arrival()) / CRASH);
    }

    /** La hauteur de l'eau sous l'attaquant, en part de la vague : il glisse le long de son dos. */
    private double under(double ahead) {
        if (ahead <= PROFILE[0][0]) {
            return 0;
        }
        for (int i = 1; i <= CREST; i++) {
            if (ahead <= PROFILE[i][0]) {
                double part = (ahead - PROFILE[i - 1][0]) / (PROFILE[i][0] - PROFILE[i - 1][0]);
                return Mth.lerp(part, PROFILE[i - 1][1], PROFILE[i][1]);
            }
        }
        return PROFILE[CREST][1];
    }

    /** Où l'attaquant chevauche la vague, par rapport à sa place, ou {@code null} s'il est à sa place. */
    private Vec3 ride(float time) {
        if (time < charge - RISE || time > arrival() + BACK) {
            return null;
        }
        float until = Math.min(time, arrival());
        Vec3 moved = crest(until).subtract(from);
        Vec3 on = new Vec3(moved.x, 0.75 * height(until) * under(RIDE), moved.z);
        if (time <= arrival()) {
            return on;
        }
        // Quand elle s'écrase, il saute en arrière jusqu'à sa place
        double back = ease((time - arrival()) / BACK);
        return on.scale(1 - back).add(0, Math.sin(Math.PI * back) * 0.9 * breath, 0);
    }

    @Override
    protected void tick(float time) {
        if (style == Style.MUDDY_WATER && lead && mudway == null && time > charge + travel * 0.5F) {
            // La vague de boue détrempe le sol sur son passage
            Vec3 mid = from.lerp(to, 0.55);
            mudway = new Spread(level, random, new Vec3(mid.x, groundBelow(level, mid.add(0, 1, 0)), mid.z), 1.2 + 0.6 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, time, end() - 0.45F, 0.05);
        }
        if (style == Style.MUDDY_WATER && lead && mudpool == null && time >= arrival()) {
            Vec3 feet = body(target, 0);
            mudpool = new Spread(level, random, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(target) * 0.6 + 2.0 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()}, time, end() - 0.4F, 0.06);
        }
        if (grand && lead && time < end()) {
            BattleCamera.showSky(tall + 1);
        }
        if (grand && lead && time > charge - RISE && time < arrival()) {
            // Une pluie d'embruns tombe de la crête
            Vec3 lip = point(crest(time), between(-1, 1), CREST, time);
            add(Bit.cube(Ink.WATER_CUBE, lip, random.nextInt(14, 22), random).speed(forward.scale(0.12).add(anywhere(0).scale(0.08))).fall(0.03, 0.97).floor(groundBelow(level, lip) + 0.05).lit().size(between(0.08, 0.15) * power, 0.04));
            if (random.nextInt(3) == 0) {
                Vec3 foot = point(crest(time), between(-1, 1), PROFILE.length - 1, time);
                add(new Mark(level, Ink.PUDDLE, null, foot, 0.8 + 0.3 * power, 6, (int) (20 * (end() - time)) + 40));
            }
        }
        Vec3 ride = lead ? ride(time) : null;
        if (ride != null) {
            Nudge.move(attacker, ride);
        }
        if (lead && time > charge - RISE && time < arrival()) {
            Vec3 crest = crest(time);
            // De l'écume s'envole de la crête
            double across = between(-1, 1);
            Vec3 lip = point(crest, across, LIP, time);
            add(puff(style.look, lip, random.nextInt(9, 15)).speed(forward.scale(0.08).add(0, 0.05, 0)).fall(0.006, 0.9).size(0.4 * power, 0.9 * power));
            add(shard(style.look, lip, 16).speed(forward.scale(0.1).add(anywhere(-0.3).scale(0.05))).fall(0.035, 0.97).floor(groundBelow(level, lip) + 0.05).size(0.12 * power, 0.05));
        }
        if (!crashed && time >= arrival()) {
            crashed = true;
            if (hit) {
                impact(style.look, aim(), 1.8);
                knock(0.35);
            }
            if (grand) {
                finale.strike(to, time, 0);
                Vec3 spot = hit ? aim() : to;
                for (int i = 0; i < 30; i++) {
                    add(Bit.cube(Ink.WATER_CUBE, spot.add(anywhere(-0.5).scale(0.5)), random.nextInt(20, 34), random).speed(anywhere(0.3).scale(between(0.25, 0.5) * power)).fall(0.035, 0.97).floor(groundBelow(level, spot.add(0, 1, 0)) + 0.05).lit().size(between(0.1, 0.2) * power, 0.05));
                }
                add(new Mark(level, Ink.PUDDLE, null, ground(aim()), girth(target) + 1.8, 8, 90));
            }
            if (lead) {
                Shake.at(to, 0.9);
                for (int i = 0; i < 18; i++) {
                    Vec3 spot = point(crest(time), between(-1, 1), CREST, time);
                    add(puff(style.look, spot, random.nextInt(12, 22)).speed(forward.scale(between(0.05, 0.15)).add(anywhere(0).scale(0.08))).fall(0.006, 0.9).size(0.6 * power, 1.3 * power));
                }
            }
        }
        if (time >= arrival() && time < arrival() + 0.6F) {
            double bump = Math.sin(Math.PI * (time - arrival()) / 0.6);
            if (hit) {
                Nudge.move(target, new Vec3(0, 0.35 * tall * bump, 0).add(forward.scale(0.4 * bump)));
                shiver(0.05);
            } else {
                Nudge.move(target, new Vec3(0, (tall + 0.3) * bump, 0));
            }
        }
    }

    /** Un point de la vague : {@code across} de -1 à 1 sur sa largeur, {@code row} sur son profil. */
    private Vec3 point(Vec3 crest, double across, int row, float time) {
        return point(crest, across, row, time, 1);
    }

    /** Pareil, pour une vague {@code scale} fois plus petite. */
    private Vec3 point(Vec3 crest, double across, int row, float time, double scale) {
        Vec3 base = crest.add(side.scale(across * wide * (0.6 + 0.4 * scale)));
        double ground = groundBelow(level, base.add(0, 2, 0));
        double shape = Math.sqrt(Math.max(0, 1 - across * across)) * (0.85 + 0.15 * Math.sin(across * 5 + time * 3));
        double height = height(time) * shape * scale;
        double crash = crash(time);
        // En s'écrasant, elle bascule vers l'avant
        double x = (PROFILE[row][0] * (PROFILE[row][0] < 0 ? back : 1) * length + crash * 0.9 * PROFILE[row][1] * length) * scale;
        // L'eau ne peut pas s'estomper : la vague sort du sol, et y retourne après s'être écrasée
        double sink = Math.max(1 - ease((time - charge + RISE) / RISE * 1.5), crash) * 0.55 * tall * scale;
        double y = PROFILE[row][1] * height * (1 - 0.6 * crash) - sink;
        return new Vec3(base.x, ground, base.z).add(forward.scale(x)).add(0, y, 0);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (mudway != null) {
            mudway.draw(brush, time);
        }
        if (mudpool != null) {
            mudpool.draw(brush, time);
        }
        if (!lead || time < charge - RISE || time > end()) {
            return;
        }
        if (grand) {
            finale.draw(brush, time);
        }
        wave(brush, crest(time), time, 1);
    }

    private void wave(Brush brush, Vec3 crest, float time, double scale) {
        Vec3[][] rows = new Vec3[PROFILE.length][COLUMNS + 1];
        for (int c = 0; c <= COLUMNS; c++) {
            double across = 2.0 * c / COLUMNS - 1;
            for (int r = 0; r < PROFILE.length; r++) {
                rows[r][c] = point(crest, across, r, time, scale);
            }
        }
        double fade = ease((end() - time) / 0.3);
        brush.litAt(crest.add(0, tall * 0.5, 0)).color(0xFFFFFF, fade).sheet(style.water, rows, LIGHT, 1.0, -time * 1.2);
        // L'écume sur la crête et au pied de la vague
        double[] lip = new double[COLUMNS + 1];
        double[] foot = new double[COLUMNS + 1];
        for (int c = 0; c <= COLUMNS; c++) {
            double across = 2.0 * c / COLUMNS - 1;
            double shape = Math.sqrt(Math.max(0, 1 - across * across));
            lip[c] = 0.2 * height(time) * scale * shape + 0.02;
            foot[c] = 0.16 * height(time) * scale * shape + 0.02;
        }
        brush.color(style.foam, fade).tube(Ink.SPRAY, rows[LIP], lip, 6, 1.2, -time * 2);
        brush.tube(Ink.SPRAY, rows[PROFILE.length - 1], foot, 6, 1.2, time * 2);
        brush.bright().color(style.look == Look.WATER ? 0xE2F6FF : 0xF0E0C0, 0.6 * fade).tube(Ink.WIND, rows[CREST], lip, 6, 1.4, -time * 4);
    }
}
