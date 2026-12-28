package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Reflet : des doubles de l'attaquant apparaissent en cercle autour de lui, et il change de place avec eux sans arrêt. */
final class CloneAttack extends Attack {
    /** 0 est sa place, les autres font un cercle autour : on les voit de côté comme de dos. */
    private static final int SLOTS = 6;
    /** Combien de temps il garde une place. */
    private static final float SWAP = 0.14F;
    private static final float SHOW = 1.1F;

    /** La place où il est vraiment. */
    private int slot;
    private int swaps;

    CloneAttack(Setup setup) {
        super(setup);
    }

    private float close() {
        return charge + travel + SHOW;
    }

    @Override
    protected float end() {
        // Les traces de ses pas restent un peu après
        return close() + 0.4F;
    }

    /** De combien les doubles s'écartent, de 0 à 1. */
    private double spread(float time) {
        return pulse(time, 0.2, 0.35, close() - 0.05, 0.3);
    }

    private Vec3 place(int slot, float time) {
        if (slot == 0) {
            return Vec3.ZERO;
        }
        double angle = Math.PI / 10 + (slot - 1) * Math.PI * 2 / (SLOTS - 1);
        double far = (attacker.getBbWidth() * 1.2 + 0.8 * breath) * spread(time);
        return forward.scale(Math.cos(angle) * far).add(side.scale(Math.sin(angle) * far));
    }

    @Override
    protected void tick(float time) {
        if (time < 0.2F || time > close()) {
            return;
        }
        int now = (int) ((time - 0.2F) / SWAP);
        if (now > swaps) {
            swaps = now;
            slot = spread(time) < 0.3 ? 0 : Math.floorMod(slot + 1 + random.nextInt(SLOTS - 1), SLOTS);
            Vec3 feet = body(attacker, 0).add(place(slot, time));
            if (lead && slot != 0) {
                // Chaque saut d'une place à l'autre racle le sol
                add(new Mark(level, Ink.CRACK, null, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), girth(attacker) * 0.35 + 0.25 * breath, 3, (int) (20 * (end() - 0.1F - time))));
            }
            for (int i = 0; i < 3; i++) {
                add(smoke(Look.WIND, feet.add(side.scale(between(-0.4, 0.4) * attacker.getBbWidth())).add(0, between(0.1, 0.8) * attacker.getBbHeight(), 0), 10)
                        .speed(anywhere(0).scale(0.03)).size(0.25 * breath, 0.7 * breath));
            }
        }
        Nudge.move(attacker, place(slot, time));
    }

    @Override
    protected void draw(Brush brush, float time) {
        double spread = spread(time);
        if (spread < 0.15) {
            return;
        }
        Vec3 home = body(attacker, 0);
        int frame = (int) (time * 20);
        for (int k = 0; k < SLOTS; k++) {
            // Les doubles clignotent, chacun à son tour
            if (k != slot && (frame + k) % 3 != 0) {
                brush.copy(attacker, home.add(place(k, time)));
            }
        }
        // Un anneau de vent relie les places
        double far = (attacker.getBbWidth() * 1.2 + 0.8 * breath) * spread;
        brush.bright().color(0xE8F8FF, 0.55 * spread).band(Ink.WIND, home.add(0, 0.1, 0), far, far, 0.2 * breath, 8, time * 2);
    }
}
