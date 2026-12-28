package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Jet de Sable, Coud'Boue et Tir de Boue : du sable ou de la boue projetés sur la cible, qui en reste couverte. */
final class MudAttack extends VolleyAttack {
    /** Combien de temps la boue reste collée. */
    private static final float STUCK = 1.1F;

    enum Style {
        /** Il gratte le sol et envoie le sable dans les yeux. */
        SAND_ATTACK(Look.SAND, 18, 0.022F, 0.14, 0.12),
        /** Une gerbe de boue, envoyée d'un coup de patte. */
        MUD_SLAP(Look.MUD, 10, 0.03F, 0.22, 0.14),
        /** Des boulettes de boue crachées en rafale. */
        MUD_SHOT(Look.MUD, 7, 0.08F, 0.3, 0.03);

        private final Look look;
        private final int shots;
        private final float gap;
        private final double size;
        private final double arch;

        Style(Look look, int shots, float gap, double size, double arch) {
            this.look = look;
            this.shots = shots;
            this.gap = gap;
            this.size = size;
            this.arch = arch;
        }
    }

    /** Une tache de boue sur la cible : sa place, et quand elle a collé. */
    private record Splat(double across, double high, float time, double size) { }

    private final Style style;
    private final boolean sand;
    private final List<Splat> splats = new ArrayList<>();
    private float blinded = -1;
    /** Le sol qu'il gratte : il devient de la boue, ou du sable. */
    private Spread dug;
    /** Le sol détrempé de boue sous la cible. */
    private Spread soaked;

    private static net.minecraft.world.level.block.state.BlockState[] of(net.minecraft.world.level.block.Block block) {
        return new net.minecraft.world.level.block.state.BlockState[]{block.defaultBlockState()};
    }

    MudAttack(Setup setup, Style style) {
        super(setup, style.shots, style.gap);
        this.style = style;
        this.sand = style == Style.SAND_ATTACK;
    }

    @Override
    protected float end() {
        return super.end() + (hit ? STUCK : 0.2F);
    }

    private boolean kicked() {
        return style != Style.MUD_SHOT;
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        if (kicked() && lead && dug == null && time > 0.2F) {
            // Le sol qu'il gratte se change en boue (ou en sable)
            Vec3 front = feet.add(forward.scale(girth(attacker) * 0.7));
            dug = new Spread(level, random, new Vec3(front.x, groundBelow(level, front.add(0, 0.5, 0)), front.z), 0.9 + 0.5 * Math.min(1.4, breath),
                    of(sand ? net.minecraft.world.level.block.Blocks.SAND : net.minecraft.world.level.block.Blocks.MUD), 0.2F, charge + style.shots * style.gap + 0.4F, 0.06);
        }
        if (kicked() && lead && time > 0.2F && time < charge + style.shots * style.gap) {
            // Il gratte le sol avant de tout envoyer
            Nudge.tilt(attacker, side.reverse(), 14 * pulse(time, 0.2, 0.2, charge + style.shots * style.gap, 0.15));
            if (time < charge) {
                add(smoke(style.look, feet.add(forward.scale(attacker.getBbWidth() * 0.4)).add(0, 0.1, 0), 12).color(style.look.cloudTint, 0.8).speed(forward.scale(0.04).add(0, 0.03, 0)).size(0.2 * breath, 0.5 * breath));
            }
        } else if (!kicked() && time > 0.25F && time < charge) {
            gather(Look.MUD, mouth(), breath);
        }
        super.tick(time);
        if (sand && hit && blinded > 0 && time < blinded + STUCK - 0.2F) {
            // Il ne voit plus rien : le sable tourne autour de sa tête
            Vec3 head = body(target, 0.9);
            double far = girth(target) * 0.7;
            double angle = between(0, Math.PI * 2);
            add(smoke(Look.SAND, head.add(Math.cos(angle) * far, between(-0.2, 0.2), Math.sin(angle) * far), 16).color(style.look.cloudTint, 0.75).whirl(head, 0.2).size(0.3 * power, 0.7 * power));
            shiver(0.02);
        }
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = kicked() ? body(attacker, 0.15).add(forward.scale(attacker.getBbWidth() * 0.5)).add(side.scale(between(-0.3, 0.3) * attacker.getBbWidth())) : mouth();
        if (kicked()) {
            add(smoke(style.look, from, 10).color(style.look.cloudTint, 0.8).speed(forward.scale(0.08).add(0, 0.05, 0)).size(0.25 * power, 0.6 * power));
        }
        if (sand && hit) {
            // Le sable vise les yeux
            Vec3 face = body(target, 0.8).subtract(forward.scale(target.getBbWidth() * 0.4)).add(side.scale(between(-0.3, 0.3) * target.getBbWidth()));
            return shot(index, from, face, between(0, 0.06), style.arch);
        }
        return shot(index, from, between(0, 0.05), style.arch);
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (sand) {
            if (shot.index % 3 == 0) {
                add(smoke(Look.SAND, at, 10).color(style.look.cloudTint, 0.7).size(0.15 * power, 0.4 * power));
            }
        } else {
            add(shard(Look.MUD, at, 14).speed(anywhere(-1).scale(0.02)).fall(0.03, 0.97).floor(ground(at).y + 0.05).size(0.08 * power, 0.04));
        }
    }

    @Override
    protected void land(Shot shot) {
        boolean last = last(shot);
        if (sand) {
            if (shot.index % 4 == 0 || last) {
                add(smoke(Look.SAND, shot.to, 14).color(style.look.cloudTint, 0.8).speed(anywhere(-0.2).scale(0.05)).size(0.4 * power, 0.9 * power));
            }
            if (blinded < 0) {
                blinded = charge + shot.index * gap + travel;
                knock(0.08);
            }
            return;
        }
        if (style == Style.MUD_SHOT && last) {
            impact(Look.MUD, shot.to, 1.3);
        } else {
            burst(shot.to, Look.MUD.glow, 0.5 * power);
            knock(0.06);
            Shake.at(shot.to, 0.3);
        }
        scatter(Look.MUD, shot.to, 3, 0.12 * power, 0.12 * power);
        if (hit && lead && soaked == null) {
            // La boue éclabousse le sol autour de la cible
            float at = charge + shot.index * gap + travel;
            soaked = new Spread(level, random, ground(shot.to), girth(target) * 0.6 + 1.1 * Math.min(1.4, power), of(net.minecraft.world.level.block.Blocks.MUD), at, end() - 0.4F, 0.06);
        }
        if (hit && splats.size() < 6) {
            float when = charge + shot.index * gap + travel;
            splats.add(new Splat(between(-0.35, 0.35), between(0.3, 0.8), when, between(0.45, 0.7) * power));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (dug != null) {
            dug.draw(brush, time);
        }
        if (soaked != null) {
            soaked.draw(brush, time);
        }
        super.draw(brush, time);
        for (Splat splat : splats) {
            double since = time - splat.time;
            double shown = Math.min(1, (STUCK - since) * 3);
            if (since < 0 || shown <= 0) {
                continue;
            }
            // Elle coule doucement
            Vec3 spot = body(target, splat.high - 0.1 * since).add(side.scale(splat.across * target.getBbWidth()));
            double size = splat.size * Math.min(1, since * 12);
            brush.litAt(spot).color(0xFFFFFF, shown).sprite(Ink.MUD, 0, brush.closer(spot, girth(target) * 0.9), size, (float) (splat.across * 9));
        }
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double size = style.size * power;
        Quaternionf turn = new Quaternionf().rotationXYZ(time * 11 + shot.index, time * 8, shot.index);
        if (sand) {
            brush.litAt(at).color(0xFFE9B0, 1).cube(Ink.DUST_CUBE, at, size, turn);
            for (int i = 0; i < 2; i++) {
                Vec3 grain = at.add(way.scale(-0.2 * (i + 1) * power)).add(Brush.across(way).scale((i == 0 ? 0.12 : -0.1) * power));
                brush.cube(Ink.DUST_CUBE, grain, size * 0.55, turn);
            }
            return;
        }
        brush.litAt(at).color(0xFFFFFF, 1).cube(Ink.MUD_CUBE, at, size, turn);
        brush.cube(Ink.MUD_CUBE, at, size * 0.85, new Quaternionf(turn).rotateXYZ(0.78F, 0.78F, 0));
        brush.color(0xFFFFFF, 0.9).streak(Ink.MUD_STREAM, at, at.subtract(way.scale(1.2 * power)), size * 1.2);
    }
}
