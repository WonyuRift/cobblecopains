package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Fouet Lianes : deux lianes sortent des flancs, se dressent, puis claquent l'une après l'autre. Mégafouet : une seule, énorme, s'abat d'en haut. */
final class VineWhipAttack extends Attack {
    private static final int GREEN = 0xC8F58A;
    private static final int DUST = 0xB9A98A;
    /** Le temps entre les deux coups. */
    private static final float GAP = 0.28F;
    /** La liane recule avant de claquer, continue sur sa lancée, puis rentre. */
    private static final float COCK = 0.3F;
    private static final float FOLLOW = 0.16F;
    private static final float BACK = 0.5F;
    private static final int STEPS = 18;

    private final Vec3 aim;
    private final boolean giant;
    private final boolean[] landed;
    /** Mégafouet, grand spectacle : le monde verdit, et la liane fend le sol. Null pour Fouet Lianes. */
    private final Finale finale;
    /** Fouet Lianes : l'herbe pousse là où les lianes frappent. */
    private final Garden garden = new Garden();

    VineWhipAttack(Setup setup, boolean giant) {
        super(setup);
        this.giant = giant;
        this.finale = giant ? new Finale(0x061404, 0x9CFF50, 0xF0FFD8) : null;
        this.landed = new boolean[giant ? 1 : 2];
        this.aim = aim();
    }

    @Override
    protected float end() {
        return strike(landed.length - 1) + FOLLOW + BACK + (giant ? 0 : 0.8F);
    }

    /** L'instant où cette liane touche. */
    private float strike(int vine) {
        return charge + travel + vine * GAP;
    }

    /** 1 pour la liane de droite, -1 pour celle de gauche. */
    private static int hand(int vine) {
        return vine == 0 ? 1 : -1;
    }

    private Vec3 root(int vine) {
        if (giant) {
            return body(attacker, 0.75);
        }
        return body(attacker, 0.55).add(side.scale(hand(vine) * attacker.getBbWidth() * 0.38)).subtract(forward.scale(attacker.getBbWidth() * 0.1));
    }

    /** Le bout de la liane à cet instant. */
    private Vec3 tip(int vine, float time) {
        int hand = hand(vine);
        Vec3 root = root(vine);
        double sway = Math.sin(time * 6 + vine * 2);
        Vec3 raised = root.add(side.scale(hand * ((giant ? 0.3 : 0.75) + 0.12 * sway) * breath)).add(0, ((giant ? 2.6 : 1.4) + 0.1 * Math.cos(time * 5)) * breath, 0).add(forward.scale(0.15 * sway * breath));
        Vec3 cocked = raised.subtract(forward.scale(0.8 * breath)).add(0, 0.3 * breath, 0);
        float lash = strike(vine) - travel;
        if (time < lash - COCK) {
            return root.lerp(raised, ease((time - 0.15 - vine * 0.12) / 0.5));
        }
        if (time < lash) {
            return raised.lerp(cocked, ease((time - lash + COCK) / COCK));
        }
        if (time < strike(vine)) {
            // Le coup arrive par le côté et par le haut
            double reach = root.distanceTo(aim);
            Vec3 over = root.lerp(aim, 0.65).add(side.scale(hand * (giant ? 0.06 : 0.3) * reach)).add(0, (giant ? 0.85 : vine == 0 ? 0.22 : 0.5) * reach, 0);
            double done = Math.pow((time - lash) / travel, 1.6);
            return cocked.lerp(over, done).lerp(over.lerp(aim, done), done);
        }
        Vec3 past = giant ? ground(aim).add(forward.scale(0.3)).add(0, 0.1, 0)
                : aim.subtract(side.scale(hand * (0.9 + target.getBbWidth() * 0.5))).add(0, hit ? -0.25 * target.getBbHeight() : 0.1, 0);
        float since = time - strike(vine);
        if (since < FOLLOW) {
            return aim.lerp(past, 1 - Math.pow(1 - since / FOLLOW, 2));
        }
        return past.lerp(root, ease((since - FOLLOW) / BACK));
    }

    private Vec3[] path(int vine, float time) {
        Vec3 root = root(vine);
        Vec3[] path = new Vec3[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double along = (double) i / STEPS;
            // Le milieu suit le bout avec un peu de retard : c'est ce qui fait onduler le fouet
            Vec3 tip = tip(vine, (float) (time - (1 - along) * 0.11));
            double arch = 0.45 * Math.min(breath, root.distanceTo(tip));
            Vec3 elbow = root.lerp(tip, 0.3).add(side.scale(hand(vine) * arch)).add(0, arch, 0);
            path[i] = root.lerp(elbow, along).lerp(elbow.lerp(tip, along), along);
        }
        return path;
    }

    @Override
    protected void tick(float time) {
        if (time > 0.1F && time < charge) {
            // Des feuilles tournent autour de l'attaquant
            double angle = time * 9;
            double far = attacker.getBbWidth() * 0.5 + 0.5 * breath;
            Vec3 spot = body(attacker, 0).add(Math.cos(angle) * far, between(0.1, 0.5), Math.sin(angle) * far);
            add(Bit.flat(Ink.LEAF, spot, 14, random).speed(new Vec3(-Math.sin(angle) * 0.1, 0.07, Math.cos(angle) * 0.1)).fall(0, 0.95).lit().size(0.24 * breath, 0.18 * breath));
        }
        for (int vine = 0; vine < landed.length; vine++) {
            if (!landed[vine] && time >= strike(vine)) {
                landed[vine] = true;
                land(hand(vine));
            }
        }
    }

    private void land(int hand) {
        Vec3 ground = ground(aim);
        if (giant) {
            impact(Look.GRASS, aim, 1.8);
            dust(ground, 1.1 * power, 14);
            finale.strike(aim, strike(0), 12);
        }
        knock(giant ? 0.35 : 0.14);
        if (!giant && lead && hit) {
            garden.sprout(level, random, ground, girth(target) * 0.3, girth(target) * 0.5 + 1.2 * Math.min(1.4, power), 6, Garden.GRASS, Math.min(1.4, power), now(), 0.3F, end() - 0.3F);
            add(new Mark(level, Ink.CRACK, null, ground, girth(target) * 0.5 + 0.4 * power, 4, 60));
        }
        Shake.at(aim, 0.9);
        burst(aim, GREEN, 1.2 * power);
        add(Bit.sprite(Ink.SLASH, aim, 6, random).turn(hand * 0.7).color(0xF4FFE4, 1).size(1.5 * power, 2.6 * power));
        for (int i = 0; i < 12; i++) {
            Vec3 way = anywhere(-0.1).subtract(side.scale(hand * 0.7));
            add(Bit.flat(Ink.LEAF, aim, random.nextInt(18, 34), random).speed(way.scale(between(0.08, 0.2) * power)).fall(0.012, 0.92).floor(ground.y + 0.06).lit().size(0.32 * power, 0.22 * power));
        }
        for (int i = 0; i < 5; i++) {
            Vec3 at = hit ? aim.add(anywhere(-1).scale(0.3)) : aim.add(0, 0.15, 0);
            add(Bit.sprite(Ink.PUFF, at, random.nextInt(9, 16), random).speed(anywhere(0).scale(0.08)).fall(0, 0.85).color(hit ? 0xF2FFE0 : DUST, 0.85).lit().size(0.4 * power, 0.9 * power));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (finale != null) {
            finale.draw(brush, time);
        }
        for (int vine = 0; vine < landed.length; vine++) {
            if (time < 0.18F + vine * 0.12F) {
                continue;
            }
            Vec3[] path = path(vine, time);
            double[] radius = new double[path.length];
            for (int i = 0; i <= STEPS; i++) {
                radius[i] = Mth.lerp((double) i / STEPS, 0.075 * breath, 0.05 * power) * (giant ? 2.4 : 1) * (i == STEPS ? 0.2 : 1);
            }
            brush.litAt(path[STEPS / 2]).color(0xFFFFFF, 1).tube(Ink.VINE, path, radius, 5, 0.7, 0);
            // Les feuilles poussent avec la liane
            double leaf = 0.3 * breath * Math.min(1, path[0].distanceTo(path[STEPS]) / breath);
            for (int i = 3; i < STEPS; i += 3) {
                Vec3 along = path[i + 1].subtract(path[i - 1]).normalize();
                Vec3 out = Brush.across(along).scale(i % 2 == 0 ? 1 : -1).add(along.scale(0.5)).add(0, 0.3, 0).normalize();
                brush.crossed(Ink.LEAF, 0, path[i], path[i].add(out.scale(leaf)), leaf * 0.8, i);
            }
        }
    }
}
