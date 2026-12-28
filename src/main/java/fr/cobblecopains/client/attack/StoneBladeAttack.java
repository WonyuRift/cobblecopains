package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Lame de Roc : des lames de pierre pointues crèvent le sol en file, de plus en plus grandes, jusqu'à la cible.
 * Sous elle, une couronne de lames géantes jaillit d'un coup et se croise sur elle, puis tout rentre sous terre.
 * Grand spectacle : le monde prend une teinte d'ardoise et le sol se fend.
 */
final class StoneBladeAttack extends Attack {
    private static final float HOLD = 0.85F;
    private static final float SINK = 0.4F;
    private static final int LINE = 6;
    private static final int CROWN = 7;

    /** Une lame : son pied, sa pointe quand elle est sortie, quand elle sort et quand elle rentre. */
    private final class Blade {
        final Vec3 base;
        final Vec3 tip;
        final double width;
        final float born;
        final float rise;
        final float sinks;
        final double spin = random.nextDouble();
        final List<BlockPos> lifted = new ArrayList<>();

        Blade(Vec3 base, Vec3 tip, double width, float born, float rise, float sinks) {
            this.base = base;
            this.tip = tip;
            this.width = width;
            this.born = born;
            this.rise = rise;
            this.sinks = sinks;
            for (int k = 0; k < 2; k++) {
                Vec3 spot = base.add(anywhere(0).multiply(1, 0, 1).normalize().scale(width + 0.3));
                lifted.add(BlockPos.containing(spot.x, base.y - 0.5, spot.z));
            }
        }

        double shown(float time) {
            return ease((time - born) / rise) * (1 - ease((time - sinks) / SINK));
        }

        void draw(Brush brush, float time) {
            double shown = shown(time);
            if (shown <= 0.01) {
                return;
            }
            // Elle sort du sol : sa pointe monte et son pied reste enfoncé
            Vec3 foot = base.subtract(tip.subtract(base).normalize().scale(0.4));
            Rocks.blade(brush, foot, foot.lerp(tip, shown), width * (0.5 + 0.5 * shown), spin);
            for (BlockPos pos : lifted) {
                Vec3 away = Vec3.atCenterOf(pos).subtract(base).multiply(1, 0, 1);
                Vec3 flat = away.lengthSqr() < 1.0E-4 ? forward : away.normalize();
                double lift = 0.25 * Math.min(1, shown * 2);
                Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.toRadians(25 * Math.min(1, shown * 2)), (float) -flat.z, 0, (float) flat.x);
                brush.block(pos, Vec3.atCenterOf(pos).add(flat.scale(0.15 * lift)).add(0, lift - 0.05, 0), tilt);
            }
        }
    }

    private final List<Blade> blades = new ArrayList<>();
    private final Finale finale = new Finale(0x34343E, 0xE8D2A0, 0xFFF6E0);
    private final Vec3 feet;
    private final Vec3 there;
    private List<Vec3[]> home = List.of();

    StoneBladeAttack(Setup setup) {
        super(setup);
        feet = floorAt(body(attacker, 0));
        there = ground(aim());
        float last = charge + travel;
        // La file : de petites lames près de l'attaquant, de grandes près de la cible
        Vec3 from = feet.add(forward.scale(girth(attacker) + 0.3));
        Vec3 to = there.subtract(forward.scale(girth(target) + 0.6));
        for (int i = 0; i < LINE; i++) {
            double part = (i + 0.5) / LINE;
            Vec3 spot = floorAt(from.lerp(to, part).add(side.scale((i % 2 == 0 ? 1 : -1) * between(0.25, 0.55))));
            double height = (0.7 + 1.3 * part) * (0.7 + 0.35 * power) * between(0.85, 1.15);
            Vec3 lean = forward.scale(0.45).add(side.scale((i % 2 == 0 ? 1 : -1) * 0.2)).add(0, 1, 0).normalize();
            float born = charge + travel * (float) part * 0.85F;
            blades.add(new Blade(spot, spot.add(lean.scale(height)), (0.18 + 0.16 * part) * power, born, 0.1F, born + 0.35F));
        }
        // La couronne : elle part du sol autour de la cible et se croise sur elle
        double ring = girth(target) * 0.9 + 0.4;
        Vec3 heart = hit ? body(target, 0.65) : there.add(0, 0.8, 0);
        for (int k = 0; k < CROWN; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(360.0 * k / CROWN + between(-12, 12) + 25));
            Vec3 base = floorAt(there.add(out.scale(ring * between(0.9, 1.15))));
            double reach = (target.getBbHeight() + 1.0) * between(1.0, 1.5);
            // Elle penche vers la cible, sans s'y rejoindre en pointe
            Vec3 way = heart.subtract(base).multiply(1, 0, 1).normalize().scale(0.45).add(out.yRot(1.57F).scale(between(-0.2, 0.2))).add(0, 1, 0).normalize();
            double width = (0.32 + 0.12 * power + 0.1 * Math.min(2, girth(target))) * between(0.85, 1.15);
            float born = last - 0.05F + 0.025F * k;
            blades.add(new Blade(base, base.add(way.scale(reach)), width, born, 0.09F, last + HOLD + 0.03F * k));
            // Une seconde couronne plus basse, plus loin, qui penche vers l'extérieur
            Vec3 wide = out.yRot((float) Math.toRadians(180.0 / CROWN));
            Vec3 foot = floorAt(there.add(wide.scale(ring * between(1.6, 1.9))));
            Vec3 lean = wide.scale(0.55).add(0, 1, 0).normalize();
            blades.add(new Blade(foot, foot.add(lean.scale(reach * between(0.45, 0.7))), width * 0.75, born + 0.06F, 0.09F, last + HOLD + 0.03F * k + 0.05F));
        }
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + HOLD + 0.03F * CROWN + SINK + 0.1F;
    }

    private Vec3 floorAt(Vec3 spot) {
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
    }

    @Override
    protected void tick(float time) {
        if (lead && time < end()) {
            BattleCamera.showSky(target.getBbHeight() + 2.5);
        }
        if (lead && time < charge) {
            // Il appelle la pierre : le sol se fend sous lui et des éclats montent autour
            double stomp = pulse(time, 0.35F * charge, 0.06, 0.5F * charge, 0.1);
            Nudge.swell(attacker, 0.08 * stomp, -0.08 * stomp);
            Shake.at(feet, 0.1 + 0.2 * time / charge);
            if (home.isEmpty() && time > 0.4F * charge) {
                home = cracks(feet, 7, girth(attacker) + 1.2 * power);
                dust(feet, girth(attacker) + 0.5, 10);
                debris(feet, 8, 0.2 * power);
            }
            if (random.nextInt(2) == 0) {
                double angle = random.nextDouble() * Math.PI * 2;
                Vec3 spot = feet.add(Math.cos(angle) * girth(attacker) * 1.2, 0.1, Math.sin(angle) * girth(attacker) * 1.2);
                add(Bit.cube(Ink.ROCK_CUBE, spot, random.nextInt(16, 26), random).whirl(feet, 0.15).speed(new Vec3(0, between(0.06, 0.1), 0)).fall(-0.001, 0.96).lit().size(between(0.1, 0.18) * power, 0.04));
            }
        }
        if (lead && time >= charge && time < charge + 0.3F) {
            Nudge.tilt(attacker, side.reverse(), 10 * pulse(time, charge, 0.06, charge + 0.3, 0.2));
        }
        for (Blade blade : blades) {
            if (passed(blade.born)) {
                debris(blade.base, 5, 0.2 * power);
                dust(blade.base, blade.width + 0.3, 4);
                Shake.at(blade.base, 0.5);
                add(new Mark(level, Ink.CRACK, null, blade.base, 0.4 + blade.width * 1.5, 3, (int) (20 * (blade.sinks + SINK - blade.born))));
            }
            if (passed(blade.sinks)) {
                debris(blade.base, 4, 0.15 * power);
            }
        }
        if (passed(arrive())) {
            finale.strike(there, time, 16);
            Voice.close("boom", there, 0.7F, 1.25F);
            if (hit) {
                impact(Look.ROCK, body(target, 0.6), 2.0);
                knock(0.2);
            }
        }
        if (hit && time > arrive() && time < arrive() + HOLD) {
            shiver(0.03);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
            glowCracks(brush, home, time / (0.5 * charge), 0.25 * pulse(time, 0.4F * charge, 0.2, arrive() + 0.4, 0.4), 0xE8D2A0, 0.06 * power);
        }
        for (Blade blade : blades) {
            blade.draw(brush, time);
        }
    }
}
