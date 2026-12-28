package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Psyko : les yeux de l'attaquant s'allument et des ondes roses partent de sa tête. Autour de la cible, de vrais blocs
 * s'arrachent du sol et tournent en l'air avec elle ; la force la serre, puis tout retombe d'un coup.
 * Grand spectacle : le monde se teinte de violet.
 */
final class PsychicLiftAttack extends Attack {
    /** Combien de temps tout flotte après le coup, puis le temps de la chute. */
    private static final float HOLD = 0.7F;
    private static final float DROP = 0.16F;
    private static final int PINK = 0xFF70D0;

    /** Un bloc arraché au sol. */
    private final class Rock {
        final BlockPos pos;
        final Vec3 home;
        final double height = between(0.8, 2.6) + raise;
        final double turn = between(0.5, 1.1) * (random.nextBoolean() ? 1 : -1);
        final Vec3 axis = anywhere(-1);
        final double spin = between(1.2, 2.6);
        final float leaves;

        Rock(BlockPos pos, float leaves) {
            this.pos = pos;
            this.home = Vec3.atCenterOf(pos);
            this.leaves = leaves;
        }

        /** De 0 (au sol) à 1 (en l'air), puis il retombe. */
        double up(float time) {
            double rise = ease((time - leaves) / 0.6);
            double fall = (time - drop()) / DROP;
            return fall <= 0 ? rise : Math.max(0, 1 - fall * fall);
        }

        Vec3 at(float time) {
            double up = up(time);
            double flown = Math.min(time, drop()) - leaves;
            // Il tourne lentement autour de la cible en montant
            Vec3 around = home.subtract(there).multiply(1, 0, 1).yRot((float) (Math.max(0, flown) * turn * 0.6)).scale(1 + 0.15 * up);
            double wobble = Math.sin(time * 3 + home.x) * 0.08 * up;
            return new Vec3(there.x + around.x, home.y + height * up + wobble, there.z + around.z);
        }

        Quaternionf rotation(float time) {
            double flown = Math.max(0, Math.min(time, drop()) - leaves);
            return new Quaternionf().rotationAxis((float) (flown * spin * up(time)), (float) axis.x, (float) axis.y, (float) axis.z);
        }
    }

    private final List<Rock> rocks = new ArrayList<>();
    private final Finale finale = new Finale(0x3A1E4A, PINK, 0xFFE0F6);
    private final Vec3 there;
    /** Pour une petite cible, les blocs flottent au-dessus de sa tête. */
    private final double raise;
    private Vec3 eyes;

    PsychicLiftAttack(Setup setup) {
        super(setup);
        there = ground(aim());
        raise = girth(target) < 1 ? target.getBbHeight() + 0.6 + 0.3 * girth(target) - 0.4 : 0;
        // Les blocs restent loin de la cible, pour ne pas cacher les petites
        double ring = girth(target) + 2.3;
        int range = (int) Math.ceil(ring);
        List<BlockPos> all = new ArrayList<>();
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                Vec3 column = new Vec3(Math.floor(there.x) + x + 0.5, there.y, Math.floor(there.z) + z + 0.5);
                double far = column.subtract(there).multiply(1, 0, 1).length();
                // Pas sous la cible, et pas entre elle et l'attaquant
                Vec3 away = column.subtract(there).multiply(1, 0, 1);
                boolean front = away.lengthSqr() > 1.0E-4 && away.normalize().dot(forward) < -0.75;
                if (far < girth(target) + 0.9 || far > ring || front) {
                    continue;
                }
                double y = groundBelow(level, new Vec3(column.x, column.y + 2, column.z));
                all.add(BlockPos.containing(column.x, y - 0.5, column.z));
            }
        }
        int count = Math.min(all.size(), lead ? 16 : 10);
        for (int i = 0; i < count; i++) {
            BlockPos pos = all.remove(random.nextInt(all.size()));
            rocks.add(new Rock(pos, charge + 0.03F * i));
        }
    }

    private float arrive() {
        return charge + travel;
    }

    /** Quand tout retombe. */
    private float drop() {
        return arrive() + HOLD;
    }

    @Override
    protected float end() {
        return drop() + DROP + 0.3F;
    }

    @Override
    protected void tick(float time) {
        eyes = locator("head", "face", "mouth");
        if (eyes == null) {
            eyes = body(attacker, 0.85);
        }
        if (lead && time < end()) {
            BattleCamera.showSky(target.getBbHeight() + 3);
        }
        if (lead && time < arrive()) {
            // Il se concentre : il recule la tête et tremble un peu
            Nudge.tilt(attacker, side.reverse(), -7 * ease(time / charge));
            if (time > 0.3F * charge && random.nextInt(2) == 0) {
                add(Bit.sprite(Ink.GLOW, eyes.add(anywhere(-1).scale(0.6 * breath)), random.nextInt(10, 16), random).color(PINK, 0.7).size(0.25 * breath, 0.02).speed(anywhere(-1).scale(0.02)));
            }
        }
        if (passed(charge)) {
            Shake.at(there, 0.6);
            for (Rock rock : rocks) {
                debris(rock.home.add(0, 0.5, 0), 2, 0.12 * power);
            }
            dust(there, girth(target) + 1.4, 12);
        }
        if (hit && time > charge && time < drop() + DROP) {
            // La cible flotte, puis la force la serre et la secoue
            double up = ease((time - charge) / 0.6) * (time < drop() ? 1 : Math.max(0, 1 - Math.pow((time - drop()) / DROP, 2)));
            Nudge.move(target, new Vec3(0, (0.6 + 0.3 * Math.min(2, girth(target))) * up, 0));
            double squeeze = pulse(time, arrive(), 0.08, drop(), 0.1);
            Nudge.swell(target, -0.12 * squeeze, 0.06 * squeeze);
            Nudge.tilt(target, side, 8 * Math.sin(time * 5) * up);
            if (squeeze > 0.5) {
                shiver(0.04);
            }
        }
        if (passed(arrive())) {
            finale.strike(there, time, 0);
            if (hit) {
                Vec3 heart = body(target, 0.5).add(0, 0.6 + 0.3 * Math.min(2, girth(target)), 0);
                burst(heart, PINK, 1.8 * power);
                scatter(Look.MAGIC, heart, 14, 0.25 * power, 0.25 * power);
            }
        }
        if (passed(drop() + DROP)) {
            // Tout retombe d'un coup
            Shake.at(there, 1.2);
            Voice.close("boom", there, 0.6F, 1.1F);
            dust(there, girth(target) + 1.6, 20);
            for (Rock rock : rocks) {
                debris(rock.home.add(0, 0.5, 0), 3, 0.2 * power);
            }
            add(new Mark(level, Ink.CRACK, null, there, girth(target) + 1, 3, 50));
            if (hit) {
                knock(0.15);
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
            waves(brush, time);
        }
        for (Rock rock : rocks) {
            if (time > rock.leaves && rock.up(time) > 0.001) {
                brush.block(rock.pos, rock.at(time), rock.rotation(time));
            }
        }
        // La force qui tient la cible : des anneaux roses tournent autour d'elle
        double held = pulse(time, charge, 0.2, drop() + DROP, 0.1);
        if (held > 0.01) {
            Vec3 heart = hit ? shown(target, 0.5, brush) : there.add(0, 0.8, 0);
            double wide = girth(target) * 1.05 + 0.3;
            for (int i = 0; i < 3; i++) {
                double angle = time * (1.4 + 0.5 * i) + i * 2.1;
                Vec3 a = new Vec3(Math.cos(angle), 0.35 * Math.sin(angle * 0.7 + i), Math.sin(angle)).normalize();
                Vec3 b = a.cross(new Vec3(0, 1, 0)).normalize().cross(a).normalize();
                brush.bright().color(PINK, 0.55 * held).hoop(Ink.BEAM, heart, a.cross(b).normalize(), b, wide * (1 + 0.06 * Math.sin(time * 9 + i)), 0.05 * power, 1, time * 3);
            }
            brush.color(PINK, 0.25 * held).sprite(Ink.GLOW, 0, heart, 2.6 * wide * held, 0);
        }
    }

    /** Les yeux brillent et des ondes partent de sa tête, vers la cible. */
    private void waves(Brush brush, float time) {
        double lit = pulse(time, 0.1, 0.25, drop(), 0.3);
        if (lit <= 0.01 || eyes == null) {
            return;
        }
        brush.bright().color(PINK, 0.8 * lit).sprite(Ink.GLOW, 0, brush.closer(eyes, 0.3), 1.4 * breath * (1 + 0.15 * Math.sin(time * 14)), 0);
        brush.color(0xFFFFFF, 0.7 * lit).sprite(Ink.FLASH, 0, brush.closer(eyes, 0.3), 0.6 * breath, time * 3);
        Vec3 to = hit ? body(target, 0.6) : there.add(0, 0.8, 0);
        for (int i = 0; i < 4; i++) {
            double done = (time * 1.6 + i / 4.0) % 1;
            if (time < charge && done > time / charge) {
                continue;
            }
            Vec3 at = eyes.lerp(to, done);
            double radius = (0.3 + 0.5 * done) * breath;
            brush.color(PINK, 0.6 * lit * (1 - done)).hoop(Ink.BEAM, at, side, new Vec3(0, 1, 0), radius, 0.04 * power, 1, time * 2);
        }
    }
}
