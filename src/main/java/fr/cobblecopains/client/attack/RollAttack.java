package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Roue de Feu, Roulade et Gyroballe : l'attaquant se met en boule et roule sur sa cible. */
final class RollAttack extends RushAttack {
    private static final float START = 0.3F;
    /** Les rochers de Roulade. */
    private static final int ROCKS = 14;

    enum Style {
        FLAME_WHEEL(Look.FIRE, 3, 1.6),
        ROLLOUT(Look.ROCK, 3, 1.6),
        /** Elle tourne à plat, comme une toupie. */
        GYRO_BALL(Look.STEEL, 5, 1.6),
        /** Ball'Glace : il roule, couvert de glace. */
        ICE_BALL(Look.ICE, 3, 1.4),
        /** Rouleau d'Acier : il roule, lourd comme l'acier. */
        STEEL_ROLLER(Look.STEEL, 3, 1.5);

        private final Look look;
        private final int turns;
        private final double force;

        Style(Look look, int turns, double force) {
            this.look = look;
            this.turns = turns;
            this.force = force;
        }
    }

    private final Style style;
    private final double radius;

    /** Rouleau d'Acier, grand spectacle : le monde se teinte d'acier, et le choc fend le sol. Null pour les autres. */
    private final Finale finale;
    /** Le sol se soulève de part et d'autre, là où il roule. Pas pour Rouleau d'Acier. */
    private Crater groove;

    RollAttack(Setup setup, Style style) {
        super(setup, 0.1F);
        this.style = style;
        this.finale = style == Style.STEEL_ROLLER ? new Finale(0x0C1014, 0xC8DCF0, 0xF4F8FF) : null;
        this.radius = Math.max(attacker.getBbHeight(), attacker.getBbWidth()) * 0.55 + 0.12;
    }

    @Override
    protected Vec3 path(Vec3 from, Vec3 to, double done) {
        Vec3 path = super.path(from, to, done);
        // Roulade rebondit
        return (style == Style.ROLLOUT || style == Style.ICE_BALL || style == Style.STEEL_ROLLER) ? path.add(0, Math.abs(Math.sin(done * Math.PI * 2.5)) * 0.6 * breath * (1 - done), 0) : path;
    }

    /** De combien de degrés il a tourné. Il repart d'un salto arrière. */
    private double spin(float time) {
        double all = 360.0 * style.turns;
        return time < strike() ? all * Math.pow(Mth.clamp((time - START) / (strike() - START), 0, 1), 1.6)
                : all - 360 * ease((time - strike()) / (end() - strike() - 0.1));
    }

    /** Il roule : de chaque côté, le sol se soulève à son passage. */
    private void groove() {
        groove = new Crater();
        Vec3 start = placed(charge, 0);
        Vec3 stop = placed(strike(), 0);
        int count = Math.max(2, (int) (start.distanceTo(stop) / 0.6));
        double y = groundBelow(level, start.add(0, 0.5, 0));
        for (int i = 0; i < count; i++) {
            float at = charge + travel * (float) Math.pow((i + 0.5) / count, 1 / 1.7);
            Vec3 spot = placed(at, 0);
            spot = new Vec3(spot.x, groundBelow(level, new Vec3(spot.x, y + 1, spot.z)), spot.z);
            if (Math.abs(spot.y - y) > 2) {
                continue;
            }
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s);
                groove.heave(level, random, spot.add(out.scale(radius * 0.7 + between(0.15, 0.35))), out, between(0.18, 0.32) * Math.min(1.3, power), between(18, 30), at, at + 0.55F);
            }
        }
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (lead && finale == null && groove == null && time >= charge) {
            groove();
        }
        if (lead && finale == null && time >= charge && time <= strike() && random.nextFloat() < 0.6F) {
            // Sa trace reste au sol : brûlée, gelée ou fendue
            Vec3 feet = placed(time, 0);
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 0.6, 0)), feet.z);
            add(new Mark(level, style == Style.FLAME_WHEEL ? Ink.SCORCH : style == Style.ICE_BALL ? Ink.FROST : Ink.CRACK, null, floor, radius * 0.9, 4, 50));
            if (style == Style.FLAME_WHEEL) {
                fires(Ink.FLAME, floor, radius * 0.5, 1);
            }
        }
        if (time < START || time > end() - 0.05F) {
            return;
        }
        if (style == Style.GYRO_BALL) {
            Nudge.turn(attacker, spin(time) + 0.01);
        } else {
            // Le haut du corps part vers l'avant
            Nudge.tilt(attacker, side.reverse(), spin(time));
        }
        Vec3 center = attacker.position().add(0, attacker.getBbHeight() * 0.5, 0);
        switch (style) {
            case FLAME_WHEEL -> {
                for (int i = 0; i < 4; i++) {
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = center.add(forward.scale(Math.sin(angle) * radius)).add(0, Math.cos(angle) * radius, 0);
                    Vec3 way = forward.scale(Math.cos(angle)).add(0, -Math.sin(angle), 0);
                    add(puff(style.look, spot, random.nextInt(6, 11)).speed(way.scale(0.12 * breath)).size(0.5 * breath, 0.12));
                }
            }
            case ROLLOUT, ICE_BALL, STEEL_ROLLER -> {
                if (time < charge) {
                    // Des cailloux sautent du sol et se collent à lui
                    double angle = between(0, Math.PI * 2);
                    Vec3 spot = body(attacker, 0).add(Math.cos(angle) * radius * 1.8, 0.1, Math.sin(angle) * radius * 1.8);
                    add(shard(style.look, spot, 8).speed(center.subtract(spot).scale(1 / 8.5)).size(0.2 * breath, 0.16 * breath));
                }
            }
            case GYRO_BALL -> {
                Vec3 away = anywhere(-0.5).scale(radius * 1.3);
                add(Bit.sprite(Ink.SPARK, center.add(away), 9, random).speed(away.yRot(1.5F).scale(0.12)).color(0xDCEBFF, 1).size(0.3 * breath, 0.1));
            }
        }
    }

    @Override
    protected void land(Vec3 at) {
        if (hit) {
            impact(style.look, at, style.force);
            if (finale != null) {
                finale.strike(at, strike(), 14);
            }
            if (style == Style.FLAME_WHEEL) {
                fires(Ink.FLAME, ground(at), target.getBbWidth() * 0.6 + 0.4 * power, 9);
            }
        }
        if ((style == Style.ROLLOUT || style == Style.ICE_BALL || style == Style.STEEL_ROLLER)) {
            // Sa carapace de pierre éclate
            scatter(style.look, attacker.position().add(0, attacker.getBbHeight() * 0.5, 0), ROCKS, 0.2 * breath, 0.26 * breath);
        }
        dust(new Vec3(at.x, attacker.getY(), at.z), bulk * 0.7, 10);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (groove != null) {
            groove.draw(brush, time);
        }
        if (finale != null) {
            finale.draw(brush, time);
        }
        double shown = pulse(time, START, 0.35, end() - 0.1, 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 center = shown(attacker, 0.5, brush);
        double turned = Math.toRadians(spin(time));
        switch (style) {
            case FLAME_WHEEL -> {
                Vec3 up = new Vec3(0, 1, 0);
                double wide = radius * (1.25 - 0.2 * shown);
                brush.bright().color(style.look.glow, 0.4 * shown).sprite(Ink.GLOW, 0, center, radius * 3, 0);
                for (int i = -1; i <= 1; i++) {
                    Vec3 middle = center.add(side.scale(i * attacker.getBbWidth() * 0.32));
                    double size = i == 0 ? wide * 1.06 : wide * 0.92;
                    brush.color(0xFFFFFF, 1).hoop(Ink.FIRE_CORE, middle, up, forward, size, 0.1 * breath * shown, 1.6, -time * 6);
                    brush.color(0xFFFFFF, 0.85).hoop(Ink.FIRE_STREAM, middle, up, forward, size, 0.19 * breath * shown, 1.9, -time * 7);
                }
            }
            case ROLLOUT, ICE_BALL, STEEL_ROLLER -> {
                if (time < strike()) {
                    brush.litAt(center).color(0xFFFFFF, 1);
                    for (int i = 0; i < ROCKS; i++) {
                        // Bien répartis sur une boule
                        double across = 1 - 2 * (i + 0.5) / ROCKS;
                        double flat = Math.sqrt(1 - across * across);
                        double angle = i * 2.4 + turned;
                        Vec3 out = side.scale(across * 0.8).add(forward.scale(Math.sin(angle) * flat)).add(0, Math.cos(angle) * flat, 0);
                        double size = (0.34 + 0.12 * (i % 3)) * radius * ease((time - START - i * 0.03) / 0.2);
                        brush.cube(Ink.ROCK_CUBE, center.add(out.scale(radius * (1.6 - 0.6 * shown))), size, new Quaternionf().rotationAxis((float) angle, side.reverse().toVector3f()));
                    }
                }
            }
            case GYRO_BALL -> {
                brush.bright().color(0xDCE8F6, 0.5 * shown).bubble(Ink.WIND, center, radius, radius, 1, 3, turned / 4);
                for (int i = 0; i < 3; i++) {
                    Quaternionf turn = new Quaternionf().rotationXYZ(time * 4 + i * 2.1F, time * 6, i * 1.05F);
                    Vec3 a = new Vec3(turn.transform(new Vector3f(1, 0, 0)));
                    Vec3 b = new Vec3(turn.transform(new Vector3f(0, 1, 0)));
                    double size = radius * (1.12 + 0.12 * i) * (1.4 - 0.4 * shown);
                    brush.color(0x9DB4D0, 1).hoop(Ink.BEAM_CORE, center, a, b, size, 0.06 * breath * shown, 1.5, time * 4);
                    brush.color(0xC8E0FF, 0.5 * shown).hoop(Ink.HALO, center, a, b, size, 0.14 * breath, 2, time * 4);
                }
            }
        }
    }
}
