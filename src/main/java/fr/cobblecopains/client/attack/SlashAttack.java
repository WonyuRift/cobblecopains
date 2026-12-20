package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les griffes, les ailes et la queue : l'attaquant bondit et de grandes entailles traversent la cible. */
final class SlashAttack extends RushAttack {
    /** Le temps entre deux coups. */
    private static final float GAP = 0.18F;

    enum Style {
        SCRATCH(Look.NORMAL, Ink.BEAM, 1, 3, 0.16, 1.2, 1),
        SLASH(Look.NORMAL, Ink.BEAM, 1, 1, 0.5, 2, 1.3),
        DRAGON_CLAW(Look.DRAGON, Ink.DRAGON_STREAM, 2, 3, 0.26, 1.7, 1.2),
        WING_ATTACK(Look.WIND, Ink.BEAM, 2, 1, 0.5, 2, 1),
        AQUA_TAIL(Look.WATER, Ink.STREAM, 1, 1, 0.85, 2.3, 1.6);

        private final Look look;
        private final Ink ink;
        private final int strokes;
        /** Les entailles côte à côte d'un même coup. */
        private final int blades;
        private final double width;
        private final double size;
        private final double force;

        Style(Look look, Ink ink, int strokes, int blades, double width, double size, double force) {
            this.look = look;
            this.ink = ink;
            this.strokes = strokes;
            this.blades = blades;
            this.width = width;
            this.size = size;
            this.force = force;
        }
    }

    private final Style style;
    private int struck;

    SlashAttack(Setup setup, Style style) {
        super(setup, 0.1F + (style.strokes - 1) * GAP);
        this.style = style;
    }

    @Override
    protected float end() {
        return Math.max(super.end(), strike() + style.strokes * GAP + 0.3F);
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (style.look != Look.NORMAL && time > 0.3F) {
            Vec3 hand = style == Style.AQUA_TAIL ? locator("tail_tip", "tail") : locator("hand_primary", "physical");
            gather(style.look, hand != null ? hand : body(attacker, 0.5), 0.8 * breath);
        }
    }

    @Override
    protected void land(Vec3 at) { }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (struck < style.strokes && time >= strike() + struck * GAP) {
            struck++;
            if (hit) {
                impact(style.look, aim().add(0, struck == 2 ? 0.2 * target.getBbHeight() : 0, 0), style.force * (style.strokes > 1 ? 0.8 : 1));
            } else if (style.look != Look.NORMAL) {
                scatter(style.look, attacker.position().add(0, attacker.getBbHeight() * 0.5, 0).add(forward.scale(bulk)), 8, 0.16 * power, 0.12 * power);
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        Vec3 middle = hit ? body(target, 0.55) : body(target, 0.5).add(side.scale(target.getBbWidth() * 0.5 + 0.8));
        double size = style.size * power * 0.75 + target.getBbWidth() * 0.5;
        Vec3 at = brush.closer(middle, girth(target) * 0.9);
        for (int stroke = 0; stroke < style.strokes; stroke++) {
            double since = time - strike() - stroke * GAP + 0.07;
            double to = ease(since / 0.13);
            double from = ease((since - 0.14) / 0.22);
            if (since < 0 || to - from < 0.02) {
                continue;
            }
            double roll = style == Style.AQUA_TAIL ? 0.25 : stroke == 0 ? 0.8 : Math.PI - 0.8;
            for (int blade = 0; blade < style.blades; blade++) {
                // Les griffes sont côte à côte, en travers de l'entaille
                double beside = (blade - (style.blades - 1) / 2.0) * 0.3 * size;
                Vec3 place = brush.slide(at, -Math.sin(roll) * beside, Math.cos(roll) * beside);
                double width = style.width * power * 0.75;
                brush.bright().color(style.look.glow, 0.7).cut(Ink.HALO, place, size * 1.08, roll, from, to, width * 1.9, time * 2);
                brush.color(0xFFFFFF, 1).cut(style.ink, place, size, roll, from, to, width, -time * 5);
                brush.color(0xFFFFFF, 1).cut(Ink.BEAM, place, size, roll, from, to, width * 0.35, 0);
            }
        }
        if (style == Style.AQUA_TAIL && time > 0.3F && time < strike()) {
            Vec3 tail = locator("tail_tip", "tail");
            if (tail != null) {
                double grown = ease((time - 0.3) / (charge - 0.3));
                brush.bright().color(style.look.glow, 0.5 * grown).sprite(Ink.GLOW, 0, tail, 1.5 * grown * breath, 0);
                brush.color(0xFFFFFF, 0.9).bubble(Ink.STREAM, tail, 0.35 * grown * breath, 0.35 * grown * breath, 1, 2, time * 2);
            }
        }
    }
}
