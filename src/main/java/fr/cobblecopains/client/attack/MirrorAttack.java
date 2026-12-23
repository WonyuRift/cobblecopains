package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Mimique : un grand miroir apparaît devant l'attaquant et renvoie la lumière vers la cible. L'attaque copiée suit. */
final class MirrorAttack extends Attack {
    private static final float SHOW = 0.45F;
    private static final int GLASS = 0xBFE8FF;
    private static final int FRAME = 0xFFD24A;

    private final double tall;
    private final double wide;
    private boolean shone;
    private boolean reached;

    MirrorAttack(Setup setup) {
        super(setup);
        this.tall = 0.9 * breath + 0.5;
        this.wide = 0.62 * tall;
    }

    @Override
    protected float end() {
        return charge + travel + SHOW;
    }

    private Vec3 middle() {
        return body(attacker, 0).add(forward.scale(girth(attacker) + 0.35)).add(0, tall / 2 + 0.1, 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge) {
            Vec3 away = anywhere(-0.4).scale(between(0.6, 1.2) * breath);
            add(Bit.sprite(Ink.SPARK, middle().add(away), 9, random).speed(away.scale(-1 / 9.5)).color(GLASS, 1).size(0.3 * breath, 0.1));
        }
        if (!shone && time >= charge) {
            shone = true;
            burst(middle(), 0xFFFFFF, 1.3 * breath);
        }
        if (!reached && time >= charge + travel) {
            reached = true;
            burst(body(target, 0.5), 0xE4F6FF, 0.8 * power);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double grown = pulse(time, 0.2, 0.3, end(), 0.2);
        if (grown <= 0) {
            return;
        }
        // Il tourne deux fois sur lui-même en apparaissant, puis fait face à la cible
        double spin = (1 - ease((time - 0.2) / 0.45)) * Math.PI * 4;
        Vec3 normal = forward.yRot((float) spin).scale(-1);
        Vec3 across = Brush.across(normal);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 middle = middle();
        double halfWide = wide / 2 * grown;
        double halfTall = tall / 2 * grown;
        brush.bright().color(GLASS, 0.6).box(Ink.PANE, middle, across.scale(halfWide), up.scale(halfTall), normal.scale(0.02));
        brush.color(GLASS, 0.25).box(Ink.HALO, middle, across.scale(halfWide), up.scale(halfTall), normal.scale(0.025));
        double bar = 0.06 * breath;
        brush.litAt(middle).color(FRAME, 1);
        for (int way = -1; way <= 1; way += 2) {
            brush.box(Ink.KNUCKLE, middle.add(up.scale(way * (halfTall + bar))), across.scale(halfWide + 2 * bar), up.scale(bar), normal.scale(bar));
            brush.box(Ink.KNUCKLE, middle.add(across.scale(way * (halfWide + bar))), across.scale(bar), up.scale(halfTall), normal.scale(bar));
        }
        // Un reflet glisse sur la glace
        double sweep = (time - charge + 0.2) / 0.35;
        if (sweep > 0 && sweep < 1) {
            Vec3 shine = middle.add(across.scale((-0.8 + 1.6 * sweep) * halfWide)).add(normal.scale(0.04));
            brush.bright().color(0xFFFFFF, Math.sin(Math.PI * sweep)).box(Ink.HALO, shine, across.scale(0.12 * halfWide), up.scale(halfTall * 0.95), normal.scale(0.005));
        }
        // La lumière renvoyée file vers la cible
        double head = ease((time - charge) / travel);
        double tail = ease((time - charge - 0.15) / travel);
        if (head - tail > 0.02) {
            Vec3 to = body(target, 0.55);
            brush.bright().color(GLASS, 0.9).streak(Ink.HALO, middle.lerp(to, head), middle.lerp(to, tail), 0.5 * breath);
            brush.color(0xFFFFFF, 1).streak(Ink.BEAM, middle.lerp(to, head), middle.lerp(to, tail), 0.15 * breath);
        }
    }
}
