package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Repos, Blabla Dodo et Ronflement : il dort, des Z s'envolent de sa tête. */
final class SleepAttack extends Attack {
    private static final int GREEN = 0x90F0A0;
    private static final int DREAM = 0x6C9CFF;
    private static final int SNORE = 0xC8B8FF;
    private static final int DEEP = 0x9A78F0;

    enum Style {
        /** Repos : il s'allonge et s'endort, il reprend toutes ses forces. */
        REST,
        /** Blabla Dodo : il marmonne en dormant, puis une de ses attaques part au hasard. */
        SLEEP_TALK,
        /** Ronflement : il gonfle, puis ronfle si fort que les ondes secouent la cible. */
        SNORE
    }

    private final Style style;
    private boolean reached;
    /** Repos : le creux où il s'affale. Ronflement : le sol qui ondule jusqu'à la cible. */
    private Crater crater;
    private boolean flopped;

    SleepAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + switch (style) {
            case REST -> 1.1F;
            case SLEEP_TALK -> 0.35F;
            case SNORE -> 0.7F;
        };
    }

    /** Repos : à quel point il est allongé, de 0 à 1. */
    private double lying(float time) {
        return ease(pulse(time, 0.15, 0.4, end() - 0.05, 0.3));
    }

    /** D'où partent les Z : au-dessus de lui, plus en arrière quand il est allongé. */
    private Vec3 head(float time) {
        double down = style == Style.REST ? lying(time) : 0;
        return body(attacker, 1 - 0.45 * down).subtract(forward.scale(attacker.getBbHeight() * 0.35 * down)).add(0, 0.15 * breath, 0);
    }

    @Override
    protected void tick(float time) {
        // Il respire lentement, en dormant
        double asleep = style == Style.REST ? lying(time) : pulse(time, 0, 0.2, end(), 0.2);
        if (lead && asleep > 0) {
            double breathe = Math.sin(time * 5);
            if (style == Style.SNORE) {
                // Il gonfle avant de ronfler
                double fill = pulse(time, 0.15, charge - 0.15, charge, 0.12);
                Nudge.swell(attacker, 0.16 * fill, 0.08 * fill);
            } else {
                Nudge.swell(attacker, 0.04 * breathe * asleep, 0.02 * breathe * asleep);
            }
        }
        if (style == Style.REST && lead && asleep > 0) {
            Nudge.tilt(attacker, side.reverse(), -72 * asleep);
        }
        if (style == Style.SLEEP_TALK && lead) {
            // Il se balance en marmonnant
            Nudge.tilt(attacker, forward, 7 * Math.sin(time * 7) * asleep);
            if (time > 0.15F && time < charge && random.nextInt(3) == 0) {
                add(Bit.sprite(Ink.NOTE, mouth().add(anywhere(-1).scale(0.15 * breath)), 16, random).speed(new Vec3(0, 0.035, 0).add(side.scale(between(-0.02, 0.02)))).color(random.nextBoolean() ? DREAM : 0xFFFFFF, 1).size(0.22 * breath, 0.3 * breath));
            }
        }
        if (style == Style.SNORE && lead && time >= charge && time < charge + 0.25F) {
            Shake.at(mouth(), 0.7);
            add(smoke(Look.NORMAL, mouth(), 8).speed(forward.scale(0.22).add(anywhere(-1).scale(0.06))).color(0xFFFFFF, 0.55).size(0.2 * breath, 0.6 * breath));
        }
        if (!reached && time >= arrive()) {
            reached = true;
            switch (style) {
                case REST -> burst(body(attacker, 0.5), GREEN, 1.3 * breath);
                case SLEEP_TALK -> burst(mouth(), 0xFFFFFF, 0.9 * breath);
                case SNORE -> {
                    knock(0.25);
                    if (hit) {
                        burst(body(target, 0.6), SNORE, 1.2 * power);
                        Shake.at(aim(), 0.8);
                    }
                }
            }
        }
        if (style == Style.SNORE && time >= arrive() && time < end() - 0.2F) {
            shiver(0.05);
        }
        if (lead && !flopped && style == Style.REST && time > 0.5F) {
            // Il s'affale : le sol se creuse un peu sous lui
            flopped = true;
            Vec3 feet = body(attacker, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            double inner = girth(attacker) * 0.5;
            crater = new Crater(level, random, floor, inner, inner + 0.9 * Math.min(1.3, breath), 0.35, time, 0.8F);
            add(new Mark(level, Ink.CRACK, null, floor, inner + 0.5 * breath, 4, (int) (20 * (end() - 0.1F - time))));
        }
        if (lead && !flopped && style == Style.SNORE && time >= charge) {
            // Le ronflement fait onduler le sol devant lui
            flopped = true;
            Vec3 feet = body(attacker, 0).add(forward.scale(girth(attacker) * 0.5));
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            crater = Crater.wave(level, random, floor, forward, 0.3, Math.max(2, aim().subtract(feet).horizontalDistance() + 0.8), 0.35 * Math.min(1.3, power), time, Math.max(0.03, travel / 6));
        }
        if (style == Style.REST && time > arrive() && time < end() - 0.2F && random.nextInt(2) == 0) {
            // Ses forces reviennent
            double angle = between(0, Math.PI * 2);
            Vec3 at = body(attacker, 0).add(Math.cos(angle) * girth(attacker) * 0.9, between(0, 0.5) * attacker.getBbHeight(), Math.sin(angle) * girth(attacker) * 0.9);
            add(Bit.sprite(Ink.SPARK, at, 16, random).speed(new Vec3(0, 0.06, 0)).color(GREEN, 1).size(0.3 * breath, 0.08));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (crater != null) {
            crater.draw(brush, time);
        }
        // Les Z montent en se balançant, de plus en plus grands
        double gap = style == Style.SLEEP_TALK ? 0.22 : 0.3;
        for (int k = 0; k < 8; k++) {
            double start = 0.15 + k * gap;
            double done = (time - start) / 1.1;
            if (start > end() - 0.4 || done <= 0 || done >= 1) {
                continue;
            }
            Vec3 at = head((float) start).add(0, done * 1.3 * breath, 0).add(side.scale((k % 2 == 0 ? 1 : -1) * (0.15 + 0.35 * Math.sin(done * Math.PI * 1.2)) * breath));
            zed(brush, brush.closer(at, 0.2 * breath), (0.26 + 0.26 * done) * breath, style == Style.SNORE ? DEEP : DREAM, Math.min(1, 4 * Math.sin(Math.PI * done)));
        }
        if (style == Style.REST) {
            aura(brush, GREEN, 0.8 * pulse(time, arrive() - 0.1, 0.25, end(), 0.3), time);
        }
        if (style == Style.SNORE) {
            snore(brush, time);
        }
    }

    /** Ronflement : des ondes mauves qui grandissent en filant vers la cible. */
    private void snore(Brush brush, float time) {
        Vec3 from = mouth();
        Vec3 to = body(target, 0.5);
        Vec3 half = to.subtract(from).normalize().scale(0.07 * power);
        for (int i = 0; lead && i < 6; i++) {
            double done = (time - charge - i * 0.07) / (travel + 0.2);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done);
                double radius = (0.25 + 1.1 * done) * power * (1 + 0.12 * Math.sin(time * 40 + i));
                double shown = Math.min(1, (1 - done) * 3);
                brush.bright().color(i % 2 == 0 ? SNORE : 0xFFFFFF, 0.9 * shown).tube(Ink.BEAM, new Vec3[]{at.subtract(half), at.add(half)}, new double[]{radius, radius * 1.15}, 16, 0.5, 0, 4, time);
            }
        }
    }

    /** Un Z de sommeil, plein pour se voir sur le ciel, tourné vers la caméra. {@code shown} le fait grandir, puis disparaître. */
    private static void zed(Brush brush, Vec3 at, double size, int rgb, double shown) {
        double half = size / 2 * shown;
        if (half < 0.01) {
            return;
        }
        Vec3[] corners = {brush.slide(at, -half, half), brush.slide(at, half, half), brush.slide(at, -half, -half), brush.slide(at, half, -half)};
        double thick = half * 0.22;
        brush.bright().color(rgb, 1);
        for (int i = 0; i < 3; i++) {
            brush.tube(Ink.BEAM_CORE, new Vec3[]{corners[i], corners[i + 1]}, new double[]{thick, thick}, 5, 0.5, 0);
        }
    }
}
