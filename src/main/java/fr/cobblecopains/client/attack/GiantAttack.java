package fr.cobblecopains.client.attack;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Les attaques géantes (Max et G-Max) : une boîte de pièces faites de vrais objets, qu'on pose dans le temps.
 * Geysers, rochers et blocs qui tombent, couronnes de pics, éclairs, tornades, explosions, membres géants, comètes, bulles…
 * Chaque pièce naît, vit et se dessine toute seule ; la sous-classe n'a qu'à les poser.
 */
abstract class GiantAttack extends Attack {
    private final List<Piece> pieces = new ArrayList<>();
    private final List<Crater> craters = new ArrayList<>();
    private final List<Garden> gardens = new ArrayList<>();
    private final List<Spread> spreads = new ArrayList<>();

    GiantAttack(Setup setup) {
        super(setup);
    }

    /** Une pièce du spectacle, qui commence à {@code at}. */
    abstract class Piece {
        final float at;

        Piece(float at) {
            this.at = at;
        }

        void tick(float time) { }

        abstract void draw(Brush brush, float time);

        abstract float end();
    }

    protected final <T extends Piece> T piece(T piece) {
        pieces.add(piece);
        return piece;
    }

    protected final void tickPieces(float time) {
        for (Piece piece : List.copyOf(pieces)) {
            piece.tick(time);
        }
    }

    protected final void drawPieces(Brush brush, float time) {
        spreads.forEach(spread -> spread.draw(brush, time));
        gardens.forEach(garden -> garden.draw(brush, time));
        craters.forEach(crater -> crater.draw(brush, time));
        for (Piece piece : pieces) {
            piece.draw(brush, time);
        }
        brush.bright();
    }

    /** Quand la dernière pièce a fini. */
    protected final float piecesEnd() {
        float last = 0;
        for (Piece piece : pieces) {
            last = Math.max(last, piece.end());
        }
        return last;
    }

    // ---- Le sol : de vrais blocs ----

    /** Un cratère de vrais blocs soulevés en anneau. */
    protected final void crater(Vec3 ground, double inner, double outer, double strength, float at, float hold) {
        craters.add(new Crater(level, random, ground, inner, outer, strength, at, hold));
    }

    /** Une vague dans le sol qui part de {@code ground}. */
    protected final void quake(Vec3 ground, double inner, double radius, double lift, float at, double pace) {
        craters.add(Crater.wave(level, random, ground, forward, inner, radius, lift, at, pace));
    }

    /** Des blocs du sol arrachés qui flottent en tournant, puis retombent. */
    protected final void lift(Vec3 ground, double inner, double radius, int count, double height, float at, float settle) {
        Crater floating = new Crater();
        for (int k = 0; k < count; k++) {
            double angle = between(0, Math.PI * 2);
            double far = inner + (radius - inner) * Math.sqrt(between(0, 1));
            floating.levitate(level, random, ground.add(Math.cos(angle) * far, 0, Math.sin(angle) * far), height * between(0.6, 1.2), at + 0.03F * k, settle + 0.02F * k);
        }
        craters.add(floating);
    }

    /** Des plantes qui jaillissent du sol. */
    protected final void grow(Vec3 center, double inner, double outer, int count, BlockState[] states, double size, float at, float spread, float gone) {
        Garden garden = new Garden();
        garden.sprout(level, random, center, inner, outer, count, states, size, at, spread, gone);
        gardens.add(garden);
    }

    /** Le sol change de matière autour d'un point, puis redevient comme avant. */
    protected final void cover(Vec3 ground, double radius, BlockState[] states, float at, float gone, double pace, double keep, boolean above) {
        Spread spread = new Spread(level, random, ground, radius, states, at, gone, pace);
        if (keep < 1) {
            spread = spread.thin(random, keep);
        }
        if (above) {
            spread = spread.above();
        }
        spreads.add(spread);
    }

    /** Un point du sol à {@code far} blocs de {@code center}, dans la direction {@code angle}. */
    protected final Vec3 around(Vec3 center, double angle, double far) {
        Vec3 spot = center.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)), spot.z);
    }

    /** Le sol juste sous un point, n'importe où : {@link #ground} ne donne que le sol sous la cible. */
    protected final Vec3 floor(Vec3 at) {
        return new Vec3(at.x, groundBelow(level, at.add(0, 0.5, 0)), at.z);
    }

    /** Un angle au hasard derrière la cible, vu de l'attaquant : ce qui est haut n'y cache rien. */
    protected final double behind() {
        return Math.atan2(forward.z, forward.x) + Math.toRadians(between(-70, 70));
    }

    /** Un angle au hasard, mais jamais entre la cible et l'attaquant : on ne la verrait plus. */
    protected final double aside() {
        double back = Math.atan2(-forward.z, -forward.x);
        return back + Math.toRadians(between(55, 305));
    }

    // ---- Les pièces ----

    /** Une colonne qui jaillit du sol : eau, feu, poison… Elle monte d'un coup, crache des gouttes, puis retombe. */
    final class Geyser extends Piece {
        private final Vec3 ground;
        private final double radius;
        private final double height;
        private final float hold;
        private final Ink core;
        private final Ink jacket;
        private final int tint;
        private final Look spray;

        Geyser(Vec3 ground, float at, float hold, double radius, double height, Ink core, Ink jacket, int tint, Look spray) {
            super(at);
            this.ground = ground;
            this.radius = radius;
            this.height = height;
            this.hold = hold;
            this.core = core;
            this.jacket = jacket;
            this.tint = tint;
            this.spray = spray;
        }

        @Override
        float end() {
            return at + hold + 0.4F;
        }

        private double rise(float time) {
            return ease((time - at) / 0.18) * (1 - ease((time - at - hold) / 0.35));
        }

        @Override
        void tick(float time) {
            if (passed(at)) {
                // Le sol éclate quand la colonne en sort
                Shake.at(ground, 1.1);
                crater(ground, radius * 0.5, radius + 1.6, 0.8, at, hold);
                for (int i = 0; i < 14; i++) {
                    add(shard(spray, ground.add(0, 0.2, 0), 30).speed(new Vec3(between(-0.16, 0.16), between(0.35, 0.6), between(-0.16, 0.16))).fall(0.035, 0.98).floor(ground.y + 0.05).size(0.16 * power, 0.08));
                }
                Voice.common("boom", ground, 0.6F, 1.1F);
            }
            double rise = rise(time);
            if (rise > 0.3 && time < at + hold) {
                Vec3 top = ground.add(0, height * rise, 0);
                for (int i = 0; i < 3; i++) {
                    add(shard(spray, top.add(anywhere(-1).scale(radius * 0.5)), 26).speed(anywhere(0).multiply(1, 0, 1).scale(0.14).add(0, between(0.05, 0.2), 0)).fall(0.03, 0.98).floor(ground.y + 0.05).size(0.14 * power, 0.06));
                }
                add(puff(spray, ground.add(anywhere(-1).multiply(1, 0, 1).scale(radius)).add(0, 0.2, 0), 14).speed(new Vec3(0, 0.06, 0)).size(0.6 * power, 1.4 * power));
                Shake.at(ground, 0.4);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            double rise = rise(time);
            if (rise <= 0.01) {
                return;
            }
            int steps = 8;
            Vec3[] path = new Vec3[steps + 1];
            double[] inside = new double[steps + 1];
            double[] outside = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = (double) i / steps;
                path[i] = ground.add(0, height * rise * part, 0);
                outside[i] = radius * (1 - 0.3 * part) * (1 + 0.08 * Math.sin(part * 12 - time * 25)) * (0.4 + 0.6 * rise);
                inside[i] = outside[i] * 0.55;
            }
            brush.bright().color(0xFFFFFF, 1).tube(core, path, inside, 8, 2, -time * 6);
            brush.color(tint, 0.85).tube(jacket, path, outside, 10, 2, -time * 7, 2, time);
            brush.color(tint, 0.5 * rise).sprite(Ink.GLOW, 0, ground.add(0, 0.4, 0), radius * 3, 0);
        }
    }

    /** Un vrai rocher (ou un bloc) qui tombe du ciel, s'écrase, reste un peu, puis s'effrite. */
    final class Fall extends Piece {
        private static final float FALL = 0.45F;
        private final BlockState state;
        private final Vec3 top;
        private final Vec3 land;
        private final double size;
        private final float hold;
        private final boolean flat;
        /** Une lueur autour de lui (de la lave, de l'or), ou 0. */
        private final int glow;
        private final long seed = random.nextLong();
        private final Vec3 axis = anywhere(-1);
        private final double spin = between(4, 8);

        Fall(BlockState state, Vec3 top, Vec3 land, double size, float lands, float hold, boolean flat, int glow) {
            super(lands);
            this.state = state;
            this.top = top;
            this.land = land;
            this.size = size;
            this.hold = hold;
            this.flat = flat;
            this.glow = glow;
        }

        private float born() {
            return at - FALL;
        }

        @Override
        float end() {
            return at + hold + 0.4F;
        }

        private double size(float time) {
            return size * (1 - ease((time - at - hold) / 0.4));
        }

        private Vec3 pos(float time) {
            float u = Mth.clamp((time - born()) / FALL, 0, 1);
            return top.lerp(land, u * u);
        }

        @Override
        void tick(float time) {
            if (time > born() && time < at) {
                add(smoke(Look.ROCK, pos(time).add(anywhere(-1).scale(size * 0.3)), random.nextInt(8, 14)).color(glow != 0 ? 0x3A3230 : 0xB8A888, 0.8).size(0.5 * size, 1 * size));
            }
            Vec3 ground = new Vec3(land.x, groundBelow(level, land.add(0, 1, 0)), land.z);
            if (passed(at)) {
                Shake.at(ground, 0.7);
                debris(ground, flat ? 2 : 6, 0.2 * power);
                dust(ground, size * 0.8, flat ? 2 : 6);
                if (!flat) {
                    add(new Mark(level, glow != 0 ? Ink.SCORCH : Ink.CRACK, glow != 0 ? Ink.SCORCH_GLOW : null, ground, 0.4 + size * 0.7, 3, (int) (20 * (hold + 0.4F))));
                    if (random.nextInt(2) == 0) {
                        Voice.common("boom", ground, 0.35F, (float) between(1.1, 1.5));
                    }
                }
            }
            if (passed(at + hold)) {
                debris(ground, flat ? 1 : 4, 0.15 * power);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            if (time < born()) {
                return;
            }
            double shown = size(time);
            if (shown <= 0.02) {
                return;
            }
            float spun = Math.min(time, at) - born();
            Quaternionf turn = new Quaternionf().rotationAxis((float) (spun * spin + seed % 7), (float) axis.x, (float) axis.y, (float) axis.z);
            Vec3 pos = pos(time);
            if (flat) {
                Rocks.slab(brush, state, pos, turn, shown * 0.5, shown * 0.1, shown * 0.5);
            } else {
                Rocks.boulder(brush, state, pos, shown, turn, seed);
            }
            if (glow != 0) {
                brush.bright().color(glow, 0.45).sprite(Ink.GLOW, 0, pos, shown * 2.4, 0);
            }
        }
    }

    /** Fait tomber {@code count} blocs autour de {@code center}, entre {@code from} et {@code to}, jamais entre la cible et l'attaquant. */
    protected final void rain(BlockState[] states, Vec3 center, double inner, double outer, int count, double size, float from, float to, float hold, double height, boolean flat, int glow) {
        for (int i = 0; i < count; i++) {
            double angle = aside();
            double far = inner + (outer - inner) * Math.sqrt(between(0, 1));
            double big = size * between(0.7, 1.15);
            Vec3 foot = around(center, angle, far);
            Vec3 land = foot.add(0, flat ? 0.06 : big * 0.32, 0);
            Vec3 top = land.add(between(-1, 1), height + between(0, 1.5), between(-1, 1)).add(forward.scale(-0.5));
            float lands = from + (float) ((to - from) * (i + between(0.1, 0.9)) / count);
            piece(new Fall(states[random.nextInt(states.length)], top, land, big, lands, hold, flat, glow));
        }
    }

    /** Une couronne de pics qui sortent du sol autour d'un point (ou le long d'une ligne), penchés vers l'extérieur, puis y rentrent. */
    final class Crown extends Piece {
        private record Spike(Vec3 base, Vec3 tip, double width, double spin, float born) { }

        private final List<Spike> spikes = new ArrayList<>();
        private final Ink ink;
        private final int tint;
        private final int sides;
        private final float hold;
        private final int glow;

        Crown(Ink ink, int tint, int sides, float at, float hold, int glow) {
            super(at);
            this.ink = ink;
            this.tint = tint;
            this.sides = sides;
            this.hold = hold;
            this.glow = glow;
        }

        /** Un rond de pics. */
        Crown ring(Vec3 center, double radius, int count, double height, double width, double pace) {
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2 * i / count + between(-0.2, 0.2);
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 base = around(center, angle, radius * between(0.85, 1.15)).subtract(0, 0.1, 0);
                Vec3 tip = base.add(out.scale(between(0.25, 0.55)).add(0, 1, 0).normalize().scale(height * between(0.7, 1.2)));
                spikes.add(new Spike(base, tip, width * between(0.8, 1.2), between(0, 6), at + (float) (pace * i)));
            }
            return this;
        }

        /** Une ligne de pics, de {@code from} à {@code to}, qui sortent l'un après l'autre. */
        Crown line(Vec3 from, Vec3 to, int count, double height, double width, double pace) {
            Vec3 way = to.subtract(from).multiply(1, 0, 1).normalize();
            Vec3 across = new Vec3(-way.z, 0, way.x);
            for (int i = 0; i < count; i++) {
                double part = (i + 0.5) / count;
                double offset = (i % 2 == 0 ? 1 : -1) * between(0.3, 0.7);
                Vec3 spot = from.lerp(to, part).add(across.scale(offset));
                Vec3 base = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) - 0.1, spot.z);
                Vec3 tip = base.add(across.scale(offset * 0.5).add(way.scale(0.3)).add(0, 1, 0).normalize().scale(height * between(0.7, 1.2) * (0.6 + 0.4 * part)));
                spikes.add(new Spike(base, tip, width * between(0.8, 1.2), between(0, 6), at + (float) (pace * i)));
            }
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Spike spike : spikes) {
                last = Math.max(last, spike.born);
            }
            return last + hold + 0.4F;
        }

        private double grow(Spike spike, float time) {
            return ease((time - spike.born) / 0.14) * (1 - ease((time - spike.born - hold) / 0.35));
        }

        @Override
        void tick(float time) {
            for (Spike spike : spikes) {
                if (passed(spike.born)) {
                    debris(spike.base, 3, 0.15 * power);
                    Shake.at(spike.base, 0.4);
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            for (Spike spike : spikes) {
                double grow = grow(spike, time);
                if (grow <= 0.01) {
                    continue;
                }
                Vec3 tip = spike.base.lerp(spike.tip, grow);
                Rocks.shard(brush, ink, tint, spike.base, tip, spike.width * (0.5 + 0.5 * grow), spike.spin, sides);
                if (glow != 0) {
                    brush.bright().color(glow, 0.35 * grow).sprite(Ink.GLOW, 0, spike.base.lerp(tip, 0.45), spike.width * 3.2, 0);
                }
            }
        }
    }

    /** Des éclairs qui tombent du ciel, l'un après l'autre. */
    final class Bolts extends Piece {
        private record Strike(Vec3 top, Vec3 foot, float at, long seed, double width) { }

        private final List<Strike> strikes = new ArrayList<>();
        private final int tint;

        Bolts(int tint, float at) {
            super(at);
            this.tint = tint;
        }

        Bolts strike(Vec3 top, Vec3 foot, float when, double width) {
            strikes.add(new Strike(top, foot, when, random.nextLong(), width));
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Strike strike : strikes) {
                last = Math.max(last, strike.at);
            }
            return last + 0.4F;
        }

        @Override
        void tick(float time) {
            for (Strike strike : strikes) {
                if (passed(strike.at)) {
                    Shake.at(strike.foot, 0.9);
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, strike.foot, between(0.8, 1.4), 3, 70));
                    debris(strike.foot, 5, 0.2 * power);
                    burst(strike.foot.add(0, 0.3, 0), tint, power);
                    level.playLocalSound(strike.foot.x, strike.foot.y, strike.foot.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, 0.5F, (float) between(0.8, 1.2), false);
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            for (Strike strike : strikes) {
                float since = time - strike.at;
                if (since < -0.04F || since > 0.32F) {
                    continue;
                }
                double shown = since < 0.05 ? 1 : 1 - (since - 0.05) / 0.27;
                // L'éclair change de forme en crépitant
                Zap.bolt(brush, strike.top, strike.foot, strike.width, shown, tint, strike.seed + (long) (time * 24));
                brush.bright().color(tint, 0.6 * shown).sprite(Ink.GLOW, 0, strike.foot.add(0, 0.3, 0), 2.6 * power, 0);
            }
        }
    }

    /** Une tornade : des anneaux qui tournent, plus larges en haut, qui ramassent des débris. */
    final class Twister extends Piece {
        private final Vec3 ground;
        private final double radius;
        private final double height;
        private final int tint;
        private final Ink ink;
        private final float hold;
        private final Look look;
        private final boolean glowing;

        Twister(Vec3 ground, double radius, double height, int tint, Ink ink, Look look, boolean glowing, float at, float hold) {
            super(at);
            this.ground = ground;
            this.radius = radius;
            this.height = height;
            this.tint = tint;
            this.ink = ink;
            this.look = look;
            this.glowing = glowing;
            this.hold = hold;
        }

        @Override
        float end() {
            return at + hold + 0.45F;
        }

        private double shown(float time) {
            return ease((time - at) / 0.3) * (1 - ease((time - at - hold) / 0.45));
        }

        @Override
        void tick(float time) {
            double shown = shown(time);
            if (shown > 0.1 && time < at + hold) {
                for (int i = 0; i < 3; i++) {
                    double high = between(0, height * shown);
                    double wide = radius * (0.5 + 0.6 * high / height);
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = ground.add(Math.cos(angle) * wide, high, Math.sin(angle) * wide);
                    add(shard(look, spot, 14).speed(new Vec3(0, 0.12, 0)).whirl(ground, 0.45).size(0.14 * power, 0.08));
                    if (i == 0) {
                        add(puff(look, spot, 16).speed(new Vec3(0, 0.08, 0)).whirl(ground, 0.35).size(0.6 * power, 1.4 * power));
                    }
                }
                Shake.at(ground, 0.3);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            double shown = shown(time);
            if (shown <= 0.01) {
                return;
            }
            int rings = 6;
            for (int k = 0; k < rings; k++) {
                double part = (k + 0.5) / rings;
                double high = height * part * shown;
                double wide = radius * (0.45 + 0.75 * part);
                if (glowing) {
                    brush.bright();
                } else {
                    brush.litAt(ground.add(0, 1, 0));
                }
                brush.color(tint, 0.6 * shown).band(ink, ground.add(0, high - height / rings * 0.5 * shown, 0), wide, wide * 1.12, height / rings * 1.15 * shown, 6, time * (5 - k * 0.4));
            }
        }
    }

    /** Une explosion : un dôme de lumière qui gonfle d'un coup puis s'efface, avec une onde de choc. */
    final class Blast extends Piece {
        private final Vec3 ground;
        private final double radius;
        private final int tint;

        Blast(Vec3 ground, double radius, int tint, float at) {
            super(at);
            this.ground = ground;
            this.radius = radius;
            this.tint = tint;
        }

        @Override
        float end() {
            return at + 0.8F;
        }

        @Override
        void tick(float time) {
            if (passed(at)) {
                Shake.at(ground, 1.4);
                Voice.close("boom", ground, 1, 0.85F);
                dust(ground, radius * 0.6, 14);
                debris(ground, 12, 0.3 * power);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            float since = time - at;
            if (since < 0 || since > 0.8F) {
                return;
            }
            double grow = ease(since / 0.25);
            double fade = 1 - ease((since - 0.15) / 0.65);
            brush.bright().color(tint, 0.5 * fade).dome(Ink.HALO, ground, radius * grow, radius * 0.8 * grow, 8, since);
            brush.color(0xFFFFFF, 0.6 * fade).sprite(Ink.GLOW, 0, ground.add(0, radius * 0.3, 0), radius * 2.2 * grow, 0);
            flash(brush, tint, 0.3 * Math.max(0, 1 - since / 0.3));
            shockwave(brush, ground, since / 0.6, radius * 1.7, tint);
        }
    }

    /** Un membre géant (un poing, un pied) qui fond sur la cible et s'écrase. */
    final class Hand extends Piece {
        private static final float FLY = 0.3F;
        private final Limb limb;
        private final int rgb;
        private final Vec3 from;
        private final Vec3 to;
        private final double size;
        private final float hold;

        Hand(Limb limb, int rgb, Vec3 from, Vec3 to, double size, float hits, float hold) {
            super(hits);
            this.limb = limb;
            this.rgb = rgb;
            this.from = from;
            this.to = to;
            this.size = size;
            this.hold = hold;
        }

        @Override
        float end() {
            return at + hold + 0.3F;
        }

        private Vec3 pos(float time) {
            if (time >= at) {
                // Après le coup, il recule un peu en s'effaçant
                return to.lerp(from, 0.35 * ease((time - at) / Math.max(hold, 0.1F)));
            }
            double u = Mth.clamp((time - at + FLY) / FLY, 0, 1);
            return from.lerp(to, u * u);
        }

        @Override
        void tick(float time) {
            if (time > at - FLY && time < at) {
                add(Bit.sprite(Ink.AURA, pos(time).add(anywhere(-1).scale(size * 0.4)), 10, random).color(rgb, 0.5).size(size * 0.8, size * 0.3));
            }
            if (passed(at)) {
                Vec3 ground = floor(to);
                Shake.at(to, 1.3);
                Voice.close("boom", to, 0.8F, 0.95F);
                crater(ground, 0.4, 2.2 + size, 1.1, at, 0.8F);
                burst(to, rgb, size * 1.4);
                debris(ground, 10, 0.28 * power);
                dust(ground, size, 10);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            if (time < at - FLY) {
                return;
            }
            double shown = size * (1 - ease((time - at - hold) / 0.3));
            if (shown <= 0.02) {
                return;
            }
            Vec3 pos = pos(time);
            Vec3 front = to.subtract(from).normalize();
            Vec3 up = Math.abs(front.y) > 0.9 ? forward : new Vec3(0, 1, 0);
            brush.bright().color(rgb, 0.45).sprite(Ink.GLOW, 0, pos, shown * 2.4, 0);
            limb.draw(brush.bright(), rgb, pos, front, up, shown);
        }
    }

    /** Des comètes : des boules de lumière qui tombent du ciel en traînant une queue, et éclatent au sol. */
    final class Comets extends Piece {
        private record Comet(Vec3 top, Vec3 foot, float lands) { }

        private static final float FALL = 0.4F;
        private final List<Comet> comets = new ArrayList<>();
        private final int tint;
        private final double size;

        Comets(int tint, double size, float at) {
            super(at);
            this.tint = tint;
            this.size = size;
        }

        Comets comet(Vec3 top, Vec3 foot, float lands) {
            comets.add(new Comet(top, foot, lands));
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Comet comet : comets) {
                last = Math.max(last, comet.lands);
            }
            return last + 0.3F;
        }

        @Override
        void tick(float time) {
            for (Comet comet : comets) {
                if (passed(comet.lands)) {
                    burst(comet.foot.add(0, 0.3, 0), tint, size * 1.6);
                    Shake.at(comet.foot, 0.6);
                    add(new Mark(level, Ink.SCORCH, null, comet.foot, size * 1.4, 3, 50));
                    for (int i = 0; i < 6; i++) {
                        add(Bit.sprite(Ink.GLOW, comet.foot.add(0, 0.2, 0), 16, random).speed(anywhere(0.2).scale(0.18)).fall(0.02, 0.95).color(tint, 1).size(0.3 * size, 0.05));
                    }
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            for (Comet comet : comets) {
                float since = time - comet.lands + FALL;
                if (since < 0 || time > comet.lands) {
                    continue;
                }
                double u = since / FALL;
                Vec3 head = comet.top.lerp(comet.foot, u);
                Vec3 tail = comet.top.lerp(comet.foot, Math.max(0, u - 0.35));
                brush.bright().color(tint, 0.7).tube(Ink.HALO, new Vec3[]{tail, head}, new double[]{0, size * 0.35}, 6, 1, 0);
                brush.color(tint, 0.9).sprite(Ink.GLOW, 0, head, size * 1.6, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.GLOW, 0, head, size * 0.7, 0);
            }
        }
    }

    /** De grosses bulles qui gonflent autour d'un point, puis éclatent. */
    final class Bubbles extends Piece {
        private record Bubble(Vec3 center, double radius, float born, float pops, double spin) { }

        private final List<Bubble> bubbles = new ArrayList<>();
        private final int tint;

        Bubbles(int tint, float at) {
            super(at);
            this.tint = tint;
        }

        Bubbles bubble(Vec3 center, double radius, float born, float pops) {
            bubbles.add(new Bubble(center, radius, born, pops, between(0, 6)));
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Bubble bubble : bubbles) {
                last = Math.max(last, bubble.pops);
            }
            return last + 0.2F;
        }

        @Override
        void tick(float time) {
            for (Bubble bubble : bubbles) {
                if (passed(bubble.pops)) {
                    burst(bubble.center, tint, bubble.radius);
                    for (int i = 0; i < 8; i++) {
                        add(shard(Look.WATER, bubble.center.add(anywhere(-1).scale(bubble.radius)), 20).speed(anywhere(-0.3).scale(0.15)).fall(0.03, 0.97).floor(floor(bubble.center).y + 0.05).size(0.12 * power, 0.05));
                    }
                    level.playLocalSound(bubble.center.x, bubble.center.y, bubble.center.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.NEUTRAL, 1, (float) between(0.6, 0.9), false);
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            for (Bubble bubble : bubbles) {
                if (time < bubble.born || time > bubble.pops) {
                    continue;
                }
                double grow = ease((time - bubble.born) / 0.3) * (1 + 0.05 * Math.sin(time * 18 + bubble.spin));
                double radius = bubble.radius * grow;
                brush.bright().color(tint, 0.75).bubble(Ink.BUBBLE, bubble.center, radius, radius, 1, 4, bubble.spin + time);
            }
        }
    }

    /** Une pluie de petites choses (baies, cœurs, plumes, notes) sur un rond, de {@code from} à {@code to}. */
    final class Shower extends Piece {
        private final Ink ink;
        private final int tint;
        private final Vec3 center;
        private final double radius;
        private final double perTick;
        private final double size;
        private final float to;
        private final boolean flat;
        private final double height;

        Shower(Ink ink, int tint, Vec3 center, double radius, int count, double size, float from, float to, double height, boolean flat) {
            super(from);
            this.ink = ink;
            this.tint = tint;
            this.center = center;
            this.radius = radius;
            this.perTick = count / Math.max(1, 20 * (to - from));
            this.size = size;
            this.to = to;
            this.flat = flat;
            this.height = height;
        }

        @Override
        float end() {
            return to + 1.2F;
        }

        @Override
        void tick(float time) {
            if (time < at || time > to) {
                return;
            }
            for (double n = perTick + random.nextDouble(); n >= 1; n--) {
                Vec3 foot = around(center, between(0, Math.PI * 2), radius * Math.sqrt(between(0, 1)));
                Vec3 top = foot.add(0, height + between(0, 1.5), 0);
                Bit bit = flat ? Bit.flat(ink, top, 34, random) : Bit.sprite(ink, top, 34, random);
                add(bit.speed(new Vec3(between(-0.02, 0.02), -0.2, between(-0.02, 0.02))).fall(0.015, 0.98).floor(foot.y + 0.08).color(tint, 1).lit().size(size, size));
            }
        }

        @Override
        void draw(Brush brush, float time) { }
    }

    /** Une pièce faite à la main : {@code drawing} dessine, {@code ticking} lance des éclats à chaque tick. L'un ou l'autre peut être null. */
    final class Custom extends Piece {
        interface Drawing {
            void draw(Brush brush, float time);
        }

        interface Ticking {
            void tick(float time);
        }

        private final float until;
        private final Drawing drawing;
        private final Ticking ticking;

        Custom(float at, float until, Drawing drawing) {
            this(at, until, drawing, null);
        }

        Custom(float at, float until, Drawing drawing, Ticking ticking) {
            super(at);
            this.until = until;
            this.drawing = drawing;
            this.ticking = ticking;
        }

        @Override
        float end() {
            return until;
        }

        @Override
        void tick(float time) {
            if (ticking != null && time >= at && time <= until) {
                ticking.tick(time);
            }
        }

        @Override
        void draw(Brush brush, float time) {
            if (drawing != null && time >= at && time <= until) {
                drawing.draw(brush, time);
            }
        }
    }

    /** À chaque tick de {@code from} à {@code to}. */
    protected final void every(float from, float to, Custom.Ticking ticking) {
        piece(new Custom(from, to, null, ticking));
    }

    /** Fait {@code run} une seule fois, à l'instant {@code when} : une trace au sol qui ne doit pas venir avant le coup, par exemple. */
    protected final void when(float when, Runnable run) {
        piece(new Custom(when, when + 0.2F, null, time -> {
            if (passed(when)) {
                run.run();
            }
        }));
    }

    /** Dessine de {@code from} à {@code to}. */
    protected final void drawing(float from, float to, Custom.Drawing drawing) {
        piece(new Custom(from, to, drawing, null));
    }

    /** De hauts piliers de vrais blocs qui sortent du sol (des tours, des troncs), puis y rentrent. */
    final class Pillars extends Piece {
        private record Pillar(BlockState state, Vec3 base, double width, double height, float born, double turn) { }

        private final List<Pillar> pillars = new ArrayList<>();
        private final float hold;

        Pillars(float at, float hold) {
            super(at);
            this.hold = hold;
        }

        Pillars pillar(BlockState state, Vec3 base, double width, double height, float born) {
            pillars.add(new Pillar(state, base, width, height, born, between(0, Math.PI)));
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Pillar pillar : pillars) {
                last = Math.max(last, pillar.born);
            }
            return last + hold + 0.4F;
        }

        @Override
        void tick(float time) {
            for (Pillar pillar : pillars) {
                if (passed(pillar.born)) {
                    debris(pillar.base, 4, 0.18 * power);
                    dust(pillar.base, pillar.width * 1.5, 6);
                    Shake.at(pillar.base, 0.5);
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            for (Pillar pillar : pillars) {
                double grow = ease((time - pillar.born) / 0.22) * (1 - ease((time - pillar.born - hold) / 0.4));
                if (grow <= 0.01) {
                    continue;
                }
                double high = pillar.height * grow;
                Quaternionf turn = new Quaternionf().rotationY((float) pillar.turn);
                Rocks.slab(brush, pillar.state, pillar.base.add(0, high / 2 - 0.2, 0), turn, pillar.width / 2, high / 2 + 0.2, pillar.width / 2);
            }
        }
    }

    /** Des lianes géantes qui sortent du sol, se dressent, puis fouettent la cible. */
    final class Vines extends Piece {
        private record Vine(Vec3 root, Vec3 out, double length, float born, double seed) { }

        private final List<Vine> vines = new ArrayList<>();
        private final Vec3 strike;
        private final float hold;
        private final Ink ink;
        private final int tint;

        Vines(Ink ink, int tint, Vec3 strike, float at, float hold) {
            super(at);
            this.ink = ink;
            this.tint = tint;
            this.strike = strike;
            this.hold = hold;
        }

        Vines vine(Vec3 root, double length, float born) {
            Vec3 out = root.subtract(strike).multiply(1, 0, 1);
            vines.add(new Vine(root, out.lengthSqr() < 1.0E-4 ? forward : out.normalize(), length, born, between(0, 6)));
            return this;
        }

        @Override
        float end() {
            float last = at;
            for (Vine vine : vines) {
                last = Math.max(last, vine.born);
            }
            return last + hold + 0.4F;
        }

        /** Le coup de fouet : 0 dressée, 1 abattue sur la cible. Deux coups de fouet. */
        private double lash(Vine vine, float time) {
            double since = time - vine.born - 0.3;
            if (since < 0) {
                return 0;
            }
            double beat = since % 0.7;
            return beat < 0.15 ? ease(beat / 0.15) : 1 - ease((beat - 0.15) / 0.55);
        }

        @Override
        void tick(float time) {
            for (Vine vine : vines) {
                if (passed(vine.born)) {
                    debris(vine.root, 5, 0.2 * power);
                    Shake.at(vine.root, 0.5);
                }
                for (int k = 0; k < 2; k++) {
                    float hit = vine.born + 0.3F + 0.15F + 0.7F * k;
                    if (hit < vine.born + hold && passed(hit)) {
                        Shake.at(strike, 0.8);
                        Voice.common("boom", strike, 0.4F, 1.3F);
                        for (int i = 0; i < 4; i++) {
                            add(Bit.flat(Ink.LEAF, strike.add(anywhere(-1).scale(0.6)), 20, random).speed(anywhere(0).scale(0.2)).fall(0.01, 0.94).lit().size(0.3 * power, 0.25 * power));
                        }
                        if (k == 0) {
                            knock(0.15);
                        }
                    }
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            int steps = 10;
            for (Vine vine : vines) {
                double grow = ease((time - vine.born) / 0.3) * (1 - ease((time - vine.born - hold) / 0.4));
                if (grow <= 0.01) {
                    continue;
                }
                double lash = lash(vine, time);
                double length = vine.length * grow;
                Vec3[] path = new Vec3[steps + 1];
                double[] radius = new double[steps + 1];
                Vec3 up = new Vec3(0, 1, 0);
                // Dressée : elle monte en penchant vers l'extérieur ; abattue : elle se courbe jusqu'à la cible
                Vec3 standTip = vine.root.add(vine.out.scale(length * 0.25)).add(0, length, 0);
                Vec3 hitTip = strike.add(0, 0.3, 0);
                Vec3 tip = standTip.lerp(hitTip, lash);
                Vec3 bend = vine.root.add(0, length * (0.7 - 0.2 * lash), 0).add(vine.out.scale(length * 0.15 * (1 - lash)));
                for (int i = 0; i <= steps; i++) {
                    double u = (double) i / steps;
                    // Une courbe de Bézier : du pied à la pointe en passant près de la bosse
                    Vec3 a = vine.root.lerp(bend, u);
                    Vec3 b = bend.lerp(tip, u);
                    Vec3 wave = Brush.across(vine.out).scale(0.15 * Math.sin(u * 8 + time * 9 + vine.seed) * u * (1 - lash));
                    path[i] = a.lerp(b, u).add(wave).add(up.scale(0));
                    radius[i] = 0.32 * power * (1 - 0.75 * u) * Math.min(1, grow * 1.5);
                }
                brush.litAt(vine.root.add(0, 1, 0)).color(tint, 1).tube(ink, path, radius, 8, 1, 0);
            }
        }
    }

    /** Une spirale qui monte autour d'un point en tournant : du feu, de la crème… */
    final class Helix extends Piece {
        private final Vec3 ground;
        private final double radius;
        private final double height;
        private final double width;
        private final Ink core;
        private final Ink jacket;
        private final int tint;
        private final float hold;
        private final double turns;

        Helix(Vec3 ground, double radius, double height, double width, double turns, Ink core, Ink jacket, int tint, float at, float hold) {
            super(at);
            this.ground = ground;
            this.radius = radius;
            this.height = height;
            this.width = width;
            this.turns = turns;
            this.core = core;
            this.jacket = jacket;
            this.tint = tint;
            this.hold = hold;
        }

        @Override
        float end() {
            return at + hold + 0.4F;
        }

        private double shown(float time) {
            return ease((time - at) / 0.4) * (1 - ease((time - at - hold) / 0.4));
        }

        /** Le point de la spirale en {@code u}, de 0 (le bas) à 1 (le haut). */
        Vec3 at(double u, float time) {
            double angle = u * turns * Math.PI * 2 + time * 5;
            double wide = radius * (1.1 - 0.35 * u) * (1 - 0.25 * ease((time - at) / hold));
            return ground.add(Math.cos(angle) * wide, height * u, Math.sin(angle) * wide);
        }

        @Override
        void tick(float time) {
            double shown = shown(time);
            if (shown > 0.2 && time < at + hold) {
                Vec3 spot = at(between(0, shown), time);
                if (jacket == Ink.FIRE_STREAM) {
                    add(Bit.fire(Ink.FLAME, spot, 10, random).size(0.5 * power, 0.2 * power));
                } else {
                    add(Bit.sprite(Ink.PUFF, spot, 14, random).color(tint, 0.7).speed(new Vec3(0, 0.03, 0)).size(0.4 * power, 0.8 * power));
                }
            }
        }

        @Override
        void draw(Brush brush, float time) {
            double shown = shown(time);
            if (shown <= 0.01) {
                return;
            }
            int steps = (int) (turns * 18);
            int count = Math.max(2, (int) (steps * shown));
            Vec3[] path = new Vec3[count + 1];
            double[] inside = new double[count + 1];
            double[] outside = new double[count + 1];
            for (int i = 0; i <= count; i++) {
                double u = (double) i / steps;
                path[i] = at(u, time);
                outside[i] = width * (1 - 0.4 * u) * (0.6 + 0.4 * shown);
                inside[i] = outside[i] * 0.5;
            }
            brush.bright().color(0xFFFFFF, 1).tube(core, path, inside, 6, 2, -time * 6);
            brush.color(tint, 0.85).tube(jacket, path, outside, 8, 2, -time * 7);
        }
    }
}
