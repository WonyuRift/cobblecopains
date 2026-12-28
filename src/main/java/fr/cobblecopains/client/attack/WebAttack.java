package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les toiles : une pelote de fil part de sa bouche et s'ouvre en toile d'araignée. */
final class WebAttack extends Attack {
    enum Style {
        /** Toile Gluante : la toile se pose à plat sur le sol, devant l'adversaire. */
        STICKY_WEB,
        /** Toile : une grande toile se dresse devant la cible et la retient. */
        SPIDER_WEB,
        /** Toile Élek : une toile électrique jaune, parcourue d'éclairs. */
        ELECTROWEB
    }

    private static final int SILK = 0xFAFAF4;
    private static final int SPOKES = 8;
    private static final int RINGS = 4;
    private static final float SHOW = 1.1F;

    private final Style style;
    private boolean opened;

    WebAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    /** Toile Gluante : des toiles d'araignée restent collées au sol. */
    private Spread webs;

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + SHOW;
    }

    private boolean electric() {
        return style == Style.ELECTROWEB;
    }

    private int silk() {
        return electric() ? 0xFFF080 : SILK;
    }

    private boolean flat() {
        return style == Style.STICKY_WEB;
    }

    /** Le centre de la toile. */
    private Vec3 center() {
        if (flat()) {
            Vec3 feet = body(target, 0).subtract(forward.scale(target.getBbWidth() * 0.4));
            return new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)) + 0.04, feet.z);
        }
        return body(target, 0.5).subtract(forward.scale(target.getBbWidth() * 0.5 + 0.1));
    }

    private double radius() {
        return flat() ? girth(target) * 1.6 : Math.max(girth(target) * 0.9, target.getBbHeight() * 0.6 + 0.3);
    }

    /** Un point de la toile : {@code part} de 0 au centre à 1 au bord. */
    private Vec3 point(Vec3 center, double part, int spoke) {
        return point(center, part, spoke, side);
    }

    /** Pareil, la toile debout dressée selon {@code across}, face à la caméra. */
    private Vec3 point(Vec3 center, double part, int spoke, Vec3 across) {
        double angle = spoke * Math.PI * 2 / SPOKES + 0.2;
        Vec3 u = flat() ? forward : across;
        Vec3 v = flat() ? side : new Vec3(0, 1, 0);
        double far = radius() * part;
        return center.add(u.scale(Math.cos(angle) * far)).add(v.scale(Math.sin(angle) * far));
    }

    /** Où est la pelote pendant le trajet. */
    private Vec3 ball(float time) {
        double done = ease((time - charge) / travel);
        Vec3 from = mouth();
        return from.lerp(center(), done).add(0, (flat() ? 0.8 : 0.3) * Math.sin(Math.PI * done) * breath, 0);
    }

    @Override
    protected void tick(float time) {
        if (!lead) {
            return;
        }
        if (time > 0.2F && time < charge) {
            // Le fil s'enroule devant sa bouche
            Vec3 mouth = mouth();
            Vec3 away = anywhere(-1).scale(between(0.5, 0.9) * breath);
            add(Bit.sprite(Ink.SPARK, mouth.add(away), 8, random).speed(away.scale(-1 / 8.5)).color(silk(), 1).size(0.2 * breath, 0.06));
        }
        if (flat() && webs == null && time >= arrive()) {
            Vec3 floor = center().subtract(0, 0.04, 0);
            webs = new Spread(level, random, floor, radius() + 0.6, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()}, arrive(), end() - 0.4F, 0.06).thin(random, 0.3).above();
        }
        if (!opened && time >= arrive()) {
            opened = true;
            Vec3 center = center();
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.PUFF, center, random.nextInt(10, 16), random).speed(anywhere(flat() ? 0 : -1).scale(0.06)).color(silk(), 0.7).size(0.3 * power, 0.5 * power));
            }
            if (hit && !flat()) {
                knock(0.08);
            }
            if (hit && electric()) {
                impact(Look.ELECTRIC, body(target, 0.5), 1.2);
            }
        }
        if (opened && time < end() - 0.3F) {
            if (hit && !flat()) {
                shiver(0.02);
            }
            if (random.nextInt(2) == 0) {
                // La toile brille : elle colle
                Vec3 at = point(center(), between(0.2, 1), random.nextInt(SPOKES));
                add(Bit.sprite(Ink.SPARK, at, 8, random).color(0xFFFFFF, 1).size(0.2 * power, 0.04));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (webs != null) {
            webs.draw(brush, time);
        }
        if (!lead) {
            return;
        }
        if (time > charge && time < arrive()) {
            // La pelote vole, reliée à sa bouche par un fil
            Vec3 at = ball(time);
            brush.litAt(at).color(silk(), 1).sprite(Ink.PUFF, 2, at, 0.4 * breath, time * 4);
            thread(brush, mouth(), at, 0.012 * breath);
        }
        if (time < arrive()) {
            return;
        }
        double grown = ease((time - arrive()) / 0.3);
        double fade = 1 - ease((time - end() + 0.3) / 0.3);
        if (fade <= 0) {
            return;
        }
        Vec3 center = center();
        Vec3 across = brush.facing();
        double width = 0.022 * power * fade;
        for (int k = 0; k < SPOKES; k++) {
            thread(brush, center, point(center, grown, k, across), width);
        }
        if (electric()) {
            // Des éclairs courent sur la toile
            for (int k = 0; k < 3; k++) {
                Zap.crackle(brush, point(center, 0.5 + 0.2 * k, (int) (time * 7) + k * 3, across), 0.5 * power, 2, 0.035, fade, Zap.YELLOW, Zap.flicker(time, 40 + k));
            }
        }
        for (int ring = 1; ring <= RINGS; ring++) {
            double part = (double) ring / RINGS;
            double shown = ease((grown - part + 0.25) / 0.25);
            if (shown <= 0) {
                continue;
            }
            for (int k = 0; k < SPOKES; k++) {
                Vec3 a = point(center, part, k, across);
                Vec3 b = point(center, part, k + 1, across);
                // Le fil pend un peu vers le centre
                Vec3 middle = a.lerp(b, 0.5).lerp(center, 0.1);
                Vec3 first = a.lerp(middle, Math.min(1, shown * 2));
                Vec3 last = shown > 0.5 ? middle.lerp(b, shown * 2 - 1) : first;
                brush.litAt(middle).color(silk(), 1).tube(Ink.BEAM_CORE, new Vec3[]{a, first, last}, new double[]{width, width, width}, 4, 0.7, 0);
            }
        }
    }

    private void thread(Brush brush, Vec3 from, Vec3 to, double width) {
        brush.litAt(from.lerp(to, 0.5)).color(silk(), 1).tube(Ink.BEAM_CORE, new Vec3[]{from, to}, new double[]{width, width}, 4, 0.7, 0);
    }
}
