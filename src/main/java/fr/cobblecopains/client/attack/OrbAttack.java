package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Une grosse boule qui gonfle devant la bouche et part d'un coup : Rebondifeu, Draco-Rage, Vibraqua, Brouillard. */
final class OrbAttack extends VolleyAttack {
    /** Combien de temps la fumée ou les ondes restent autour de la cible. */
    private static final float AFTER = 1.1F;

    enum Style {
        FLAME_BURST(Look.FIRE, 0.42),
        DRAGON_RAGE(Look.DRAGON, 0.5),
        WATER_PULSE(Look.WATER, 0.45),
        SMOKESCREEN(Look.DARK, 0.34);

        private final Look look;
        private final double radius;

        Style(Look look, double radius) {
            this.look = look;
            this.radius = radius;
        }
    }

    private static final int SMOKE = 0x2C2A34;

    private final Style style;
    /** Où et quand la boule a éclaté. */
    private Vec3 burst;
    private float burstTime;

    OrbAttack(Setup setup, Style style) {
        super(setup, 1, 0);
        this.style = style;
    }

    @Override
    protected float end() {
        return super.end() + (style == Style.WATER_PULSE || style == Style.SMOKESCREEN ? AFTER : 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            if (style == Style.SMOKESCREEN) {
                add(smoke(Look.DARK, mouth(), 10).speed(anywhere(-0.2).scale(0.05)).color(SMOKE, 0.9).size(0.25 * breath, 0.5 * breath));
            } else {
                gather(style.look, mouth(), 1.2 * breath);
            }
        }
        super.tick(time);
        if (burst != null && style == Style.SMOKESCREEN && time < burstTime + AFTER) {
            // La fumée enveloppe la cible et tourne lentement
            Vec3 feet = ground(burst);
            double far = girth(target);
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * far * between(0.3, 1), between(0.1, 1.1) * Math.max(1, target.getBbHeight()), Math.sin(angle) * far * between(0.3, 1));
                add(smoke(Look.DARK, spot, random.nextInt(24, 40)).speed(new Vec3(0, 0.008, 0)).whirl(feet, 0.05).color(i == 0 ? 0x4A4658 : SMOKE, 0.95).size(0.6 * power, 1.4 * power));
            }
        }
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = mouth();
        for (int i = 0; i < 6; i++) {
            add(puff(style.look, from, 9).speed(forward.scale(between(0.05, 0.2)).add(anywhere(-0.5).scale(0.1))).size(0.35 * power, 0.5 * power));
        }
        return shot(index, from, aim(), 0, style == Style.SMOKESCREEN ? 0.22 : 0.06);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (style == Style.SMOKESCREEN) {
            add(smoke(Look.DARK, at, 18).color(SMOKE, 0.9).size(0.4 * power, 0.9 * power));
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
        burstTime = charge + travel;
        Vec3 ground = ground(burst);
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
            case DRAGON_RAGE -> {
                impact(Look.DRAGON, burst, 1.8);
                fires(Ink.DRAGON_FLAME, ground, target.getBbWidth() * 0.6 + 0.5 * power, 11);
            }
            case WATER_PULSE -> impact(Look.WATER, burst, 1.4);
            case SMOKESCREEN -> {
                for (int i = 0; i < 16; i++) {
                    add(smoke(Look.DARK, burst, random.nextInt(20, 34)).speed(anywhere(-0.3).scale(between(0.08, 0.16) * power)).fall(0, 0.85).color(SMOKE, 0.95).size(0.5 * power, 1.5 * power));
                }
            }
        }
    }

    private void ball(Brush brush, Vec3 at, double size, float time) {
        double radius = style.radius * size;
        boolean shines = style.look.shines();
        if (style == Style.SMOKESCREEN) {
            brush.litAt(at).color(0xFFFFFF, 1).cube(Ink.DARK_CUBE, at, radius, new Quaternionf().rotationXYZ(time * 9, time * 7, 0));
            return;
        }
        brush.bright().color(style.look.glow, 0.75).sprite(Ink.GLOW, 0, at, radius * (4.2 + 0.4 * Mth.sin(time * 30)), 0);
        if (!shines) {
            brush.litAt(at);
        }
        brush.color(0xFFFFFF, 1).cube(style.look.shard, at, radius * 1.05, new Quaternionf().rotationXYZ(time * 8, time * 10, 0));
        brush.cube(style.look.shard, at, radius * 0.9, new Quaternionf().rotationXYZ(-time * 9, time * 6, 1));
        brush.color(0xFFFFFF, 0.85).bubble(shines ? style == Style.DRAGON_RAGE ? Ink.DRAGON_STREAM : Ink.FIRE_STREAM : Ink.STREAM, at, radius, radius, 1, 2, time * 1.5);
    }

    @Override
    protected void draw(Brush brush, float time) {
        double grown = ease((time - 0.25) / (charge - 0.25));
        if (grown > 0 && time < charge) {
            ball(brush, mouth(), grown * breath, time);
        }
        super.draw(brush, time);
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

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        ball(brush, at, power, time);
        if (style.look.shines()) {
            Ink flame = style.look.cloud;
            brush.bright().color(0xFFFFFF, 1).crossed(flame, (int) (time * 20), at.add(way.scale(0.45 * power)), at.subtract(way.scale(2 * power)), 1.15 * power, time * 6);
        } else if (style == Style.WATER_PULSE) {
            for (int i = 0; i < 2; i++) {
                Vec3 half = way.scale(0.06 * power);
                Vec3 center = at.subtract(way.scale(0.25 * i * power));
                double radius = style.radius * power * (1.5 + 0.4 * i + 0.15 * Math.sin(time * 25 + i));
                brush.bright().color(0xFFFFFF, 0.85).tube(Ink.STREAM, new Vec3[]{center.subtract(half), center.add(half)}, new double[]{radius, radius * 0.92}, 12, 0.5, time * 2, 3, time * 2);
            }
        }
    }
}
