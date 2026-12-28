package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Triplattaque : trois boules, de feu, de glace et d'éclair, forment un triangle qui tourne devant lui puis file jusqu'à la cible. */
final class TriAttack extends Attack {
    private static final int[] TINTS = {0xFF7030, 0x8CDCFF, 0xFFE040};
    private static final Look[] LOOKS = {Look.FIRE, Look.ICE, Look.ELECTRIC};
    private static final float SHOW = 0.6F;

    private boolean struck;

    TriAttack(Setup setup) {
        super(setup);
    }

    private float reach() {
        return charge + travel;
    }

    private float close() {
        return reach() + SHOW;
    }

    @Override
    protected float end() {
        // Les traces au sol restent un peu après
        return close() + (hit ? 0.7F : 0);
    }

    /** Le centre du triangle : devant lui pendant l'élan, puis il file jusqu'à la cible. */
    private Vec3 middle(float time) {
        Vec3 from = mouth().add(forward.scale(0.6 * breath)).add(0, 0.25 * breath, 0);
        Vec3 to = hit ? body(target, 0.55) : aim();
        return from.lerp(to, ease((time - charge) / travel));
    }

    /** Un coin du triangle, qui tourne face à la cible. */
    private Vec3 corner(float time, int k) {
        double grown = ease((time - 0.2) / (charge - 0.2));
        double radius = (0.5 * breath * (1 - 0.3 * ease((time - charge) / travel)) + 0.1) * grown;
        double angle = time * 7 + k * Math.PI * 2 / 3;
        return middle(time).add(side.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
    }

    /** Autour de la cible, le sol garde les trois marques : du feu, du givre, et une brûlure d'éclair. */
    private void scar(float time) {
        Vec3 feet = body(target, 0);
        double around = girth(target) * 0.5 + 0.45 * Math.min(1.4, power);
        int life = (int) (20 * (end() - 0.1F - time));
        for (int k = 0; k < 3; k++) {
            Vec3 at = feet.add(forward.yRot((float) (Math.PI * 2 / 3 * k + Math.PI)).scale(around));
            Vec3 floor = new Vec3(at.x, groundBelow(level, at.add(0, 1, 0)), at.z);
            switch (k) {
                case 0 -> fires(Ink.FLAME, floor, 0.5 * Math.min(1.4, power), 4);
                case 1 -> add(new Mark(level, Ink.FROST, null, floor, 0.55 * Math.min(1.4, power) + 0.2, 4, life));
                default -> add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, floor, 0.5 * Math.min(1.4, power) + 0.2, 4, life));
            }
        }
    }

    @Override
    protected void tick(float time) {
        if (lead && time > 0.2F && time < charge) {
            // Chaque coin attire sa couleur
            for (int k = 0; k < 3; k++) {
                Vec3 away = anywhere(-1).scale(0.8 * breath);
                Vec3 at = corner(time, k);
                add(Bit.sprite(Ink.SPARK, at.add(away), 8, random).speed(away.scale(-1 / 8.5)).color(TINTS[k], 1).size(0.28 * breath, 0.08));
            }
        }
        if (lead && time > charge && time < reach() && random.nextInt(2) == 0) {
            int k = random.nextInt(3);
            add(Bit.sprite(Ink.SPARK, corner(time, k), 10, random).color(TINTS[k], 1).size(0.3 * power, 0.06));
        }
        if (!struck && time >= reach()) {
            struck = true;
            Vec3 at = middle(time);
            if (hit) {
                for (int k = 0; k < 3; k++) {
                    impact(LOOKS[k], at.add(side.scale(0.3 * power * (k - 1))), 1.1);
                    burst(at, TINTS[k], (0.8 + 0.25 * k) * power);
                }
                knock(0.2);
                Shake.at(at, 0.7);
                if (lead) {
                    scar(time);
                }
            } else {
                burst(at, 0xFFFFFF, 0.6 * power);
            }
        }
        if (struck && hit && time < close() - 0.15F) {
            shiver(0.04);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead) {
            return;
        }
        double shown = pulse(time, 0.2, 0.2, reach() + 0.02, 0.05);
        if (shown > 0) {
            Vec3[] at = new Vec3[3];
            for (int k = 0; k < 3; k++) {
                at[k] = brush.closer(corner(time, k), 0.1);
            }
            for (int k = 0; k < 3; k++) {
                // Les côtés du triangle, puis une boule à chaque coin
                Vec3 next = at[(k + 1) % 3];
                brush.bright().color(0xFFFFFF, 0.7 * shown).streak(Ink.BEAM, at[k], next, 0.08 * breath);
                brush.color(0xFFFFFF, 0.9 * shown).streak(Ink.BEAM_CORE, at[k], next, 0.025 * breath);
                double size = (0.32 + 0.04 * Math.sin(time * 20 + k)) * breath * shown;
                brush.color(TINTS[k], 0.8).sprite(Ink.GLOW, 0, at[k], size * 3.2, 0);
                brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, at[k], size * 1.4, time * 5 + k);
            }
            Zap.crackle(brush, at[2], 0.25 * breath, 2, 0.03 * breath, shown, Zap.YELLOW, Zap.flicker(time, 3));
        }
        double blast = hit ? pulse(time, reach(), 0.05, reach() + 0.4, 0.3) : 0;
        if (blast > 0) {
            // Trois anneaux de couleur qui s'ouvrent sur la cible
            Vec3 middle = brush.closer(shown(target, 0.55, brush), girth(target) * 0.7);
            double open = ease((time - reach()) / 0.4);
            for (int k = 0; k < 3; k++) {
                brush.bright().color(TINTS[k], blast).sprite(Ink.RING, 0, middle, girth(target) * (1.2 + 2.4 * open) * (1 + 0.2 * k), k * 2.1F);
            }
            brush.color(0xFFFFFF, 0.8 * blast).sprite(Ink.FLASH, 0, middle, girth(target) * 2.2 * (1 - 0.5 * open), time * 3);
        }
    }
}
