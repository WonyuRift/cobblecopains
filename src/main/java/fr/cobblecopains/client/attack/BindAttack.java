package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Ligotage, Essorage, Étreinte et Sécrétion : une liane, un lien pâle ou un fil de soie file jusqu'à la cible, s'enroule autour d'elle et serre trois fois. */
final class BindAttack extends Attack {
    /** Le temps qu'elle met à finir de s'enrouler, après le contact. */
    private static final float WRAP = 0.25F;
    private static final float SQUEEZE = 1.1F;
    private static final float RELEASE = 0.35F;
    private static final int BEATS = 3;
    private static final int STEPS = 44;
    /** La part de la liane qui va jusqu'à la cible, le reste l'entoure. */
    private static final double REACH = 0.3;
    private static final double TURNS = 2.4;

    enum Style {
        /** Ligotage : elle serre. */
        WRAP,
        /** Essorage : elle serre et tord, l'eau gicle. */
        WRING_OUT,
        /** Étreinte : un lien pâle, sans feuilles. */
        BIND,
        /** Sécrétion : un fil de soie blanc sort de sa bouche et s'enroule autour des jambes de la cible. */
        STRING_SHOT,
        /** Constriction : un tentacule pâle s'enroule autour de la cible et serre. */
        CONSTRICT,
        /** Toxifilet : un fil violet, plein de poison. */
        TOXIC_THREAD,
        /** Prison Éclair : un lien d'électricité jaune. */
        THUNDER_CAGE
    }

    /** Un lien sans feuilles. */
    private boolean bare() {
        return style == Style.BIND || style == Style.STRING_SHOT || style == Style.CONSTRICT || style == Style.TOXIC_THREAD || style == Style.THUNDER_CAGE;
    }

    private final Style style;
    private int beats;
    /** Le sol autour de la cible : herbe qui pousse, toile, poison, brûlures, fissures. */
    private final Garden garden = new Garden();
    private Spread spread;
    private boolean grounded;

    BindAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float squeezeStart() {
        return charge + travel + WRAP;
    }

    @Override
    protected float end() {
        return squeezeStart() + SQUEEZE + RELEASE + (hit ? 0.5F : 0);
    }

    /** Combien elle serre en ce moment, de 0 à 1 : trois coups. */
    private double squeeze(float time) {
        double since = (time - squeezeStart()) / SQUEEZE;
        if (since <= 0 || since >= 1) {
            return 0;
        }
        return 0.5 - 0.5 * Math.cos(Math.PI * 2 * BEATS * since);
    }

    /** Essorage : de combien de degrés la cible est tordue. */
    private double twist(float time) {
        return style == Style.WRING_OUT ? 28 * Math.sin((time - squeezeStart()) * Math.PI * 2 * BEATS / SQUEEZE) * pulse(time, squeezeStart(), 0.1, squeezeStart() + SQUEEZE, 0.15) : 0;
    }

    /** La part de la liane qu'on voit : elle pousse, puis se déroule par le bout. */
    private double extent(float time) {
        double grow = ease((time - charge) / (travel + WRAP));
        double back = ease((time - squeezeStart() - SQUEEZE) / RELEASE);
        return grow * (1 - back);
    }

    private Vec3 root() {
        if (style == Style.STRING_SHOT) {
            return mouth();
        }
        return body(attacker, 0.55).add(forward.scale(attacker.getBbWidth() * 0.35));
    }

    /** Le pied de ce qu'elle entoure : la cible, ou le vide à côté. */
    private Vec3 center() {
        return hit ? body(target, 0) : ground(aim());
    }

    private double tall() {
        return hit ? target.getBbHeight() : 0.45 * power;
    }

    private double radius(float time) {
        return (hit ? girth(target) * 0.72 : 0.3 * power) * (1 - 0.14 * squeeze(time));
    }

    /** Un point de la liane, de 0 (sa racine) à 1 (son bout). */
    private Vec3 point(double s, float time) {
        Vec3 root = root();
        Vec3 center = center();
        Vec3 toRoot = root.subtract(center).multiply(1, 0, 1);
        double start = Math.atan2(toRoot.z, toRoot.x);
        double radius = radius(time);
        double tall = tall();
        Vec3 entry = center.add(Math.cos(start) * radius, 0.15 * tall, Math.sin(start) * radius);
        if (s < REACH) {
            double u = s / REACH;
            Vec3 over = root.lerp(entry, 0.5).add(0, 0.35 * root.distanceTo(entry), 0);
            return root.lerp(over, u).lerp(over.lerp(entry, u), u);
        }
        double u = (s - REACH) / (1 - REACH);
        double angle = start + u * TURNS * Math.PI * 2 + Math.toRadians(twist(time)) * u;
        double far = radius * (1 - 0.18 * u);
        return center.add(Math.cos(angle) * far, (style == Style.STRING_SHOT ? 0.05 + 0.45 * u : 0.15 + 0.7 * u) * tall, Math.sin(angle) * far);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.1F && time < charge && style == Style.STRING_SHOT) {
            // Il prépare son fil : de petits brins blancs devant sa bouche
            add(Bit.sprite(Ink.SPARK, mouth().add(anywhere(-1).scale(0.15 * breath)), 8, random).color(0xFFFFFF, 0.9).size(0.16 * breath, 0.04));
        } else if (time > 0.1F && time < charge && bare()) {
            // Des étincelles de la couleur du lien tournent autour de lui
            double angle = time * 9;
            double far = attacker.getBbWidth() * 0.5 + 0.5 * breath;
            int spark = style == Style.THUNDER_CAGE ? 0xFFE860 : style == Style.TOXIC_THREAD ? 0xC890F0 : style == Style.CONSTRICT ? 0xFFE8D8 : 0xFFE8B0;
            add(Bit.sprite(Ink.SPARK, body(attacker, 0).add(Math.cos(angle) * far, between(0.1, 0.5), Math.sin(angle) * far), 12, random).speed(new Vec3(0, 0.05, 0)).color(spark, 1).size(0.28 * breath, 0.06));
        } else if (time > 0.1F && time < charge) {
            // Des feuilles tournent autour de l'attaquant
            double angle = time * 9;
            double far = attacker.getBbWidth() * 0.5 + 0.5 * breath;
            Vec3 spot = body(attacker, 0).add(Math.cos(angle) * far, between(0.1, 0.5), Math.sin(angle) * far);
            add(Bit.flat(Ink.LEAF, spot, 14, random).speed(new Vec3(-Math.sin(angle) * 0.1, 0.07, Math.cos(angle) * 0.1)).fall(0, 0.95).lit().size(0.24 * breath, 0.18 * breath));
        }
        double squeeze = squeeze(time);
        if (hit && squeeze > 0) {
            Nudge.swell(target, -0.12 * squeeze, 0.05 * squeeze);
            Nudge.turn(target, twist(time));
            shiver(0.02 * squeeze);
        }
        if (hit && lead && !grounded && time > squeezeStart()) {
            grounded = true;
            bound(time);
        }
        int beat = (int) ((time - squeezeStart()) / (SQUEEZE / BEATS) + 0.5);
        if (time > squeezeStart() && beat > beats && beat <= BEATS) {
            beats = beat;
            squeezed(time);
        }
    }

    /** Le lien serre : le sol autour de la cible réagit. */
    private void bound(float time) {
        Vec3 floor = ground(aim());
        double wide = girth(target) * 0.6 + 1.2 * Math.min(1.4, power);
        float gone = end() - 0.3F;
        switch (style) {
            // Ligotage et Nœud Herbe : l'herbe pousse et s'agrippe
            case WRAP -> garden.sprout(level, random, floor, girth(target) * 0.4, wide, 9, Garden.GRASS, 0.9 * Math.min(1.4, power), time, 0.3F, gone);
            case STRING_SHOT -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()}, time, gone, 0.06).thin(random, 0.35).above();
            case TOXIC_THREAD -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, time, gone, 0.07).thin(random, 0.7);
            case WRING_OUT -> add(new Mark(level, Ink.PUDDLE, null, floor, wide, 4, (int) (20 * (gone - time))));
            case THUNDER_CAGE -> {
                // La cage d'éclairs brûle le sol tout autour
                for (int k = 0; k < 6; k++) {
                    double angle = k * Math.PI / 3 + between(-0.3, 0.3);
                    Vec3 spot = floor.add(Math.cos(angle) * (girth(target) * 0.6 + between(0.6, 1.4)), 0, Math.sin(angle) * (girth(target) * 0.6 + between(0.6, 1.4)));
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z), between(0.7, 1.1) * Math.min(1.3, power), 4, (int) (20 * (gone - time))));
                }
            }
            default -> add(new Mark(level, Ink.CRACK, null, floor, girth(target) * 0.6 + 0.6 * power, 4, (int) (20 * (gone - time))));
        }
    }

    /** Le plus fort d'un des trois coups. */
    private void squeezed(float time) {
        Vec3 middle = center().add(0, tall() * 0.5, 0);
        Shake.at(middle, hit ? 0.45 : 0.2);
        if (!hit) {
            dust(center(), 0.4 * power, 6);
            return;
        }
        burst(middle, style == Style.WRAP ? 0xD8FFB0 : 0xFFFFFF, 0.7 * power);
        for (int i = 0; i < 8; i++) {
            Vec3 at = point(between(REACH, 1), time);
            Vec3 out = at.subtract(middle).multiply(1, 0, 1).normalize();
            if (style == Style.WRING_OUT) {
                // L'eau gicle de la cible tordue
                add(shard(Look.WATER, at, random.nextInt(14, 24)).speed(out.scale(between(0.1, 0.2) * power).add(0, between(0.05, 0.15), 0)).fall(0.035, 0.97).floor(center().y + 0.05).size(0.12 * power, 0.06));
            } else {
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 14), random).speed(out.scale(between(0.06, 0.14) * power)).fall(0.005, 0.9).color(i % 2 == 0 || style == Style.STRING_SHOT ? 0xFFFFFF : style == Style.BIND ? 0xFFE8B0 : 0xC8F58A, 1).size(0.3 * power, 0.08));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        double extent = extent(time);
        if (extent <= 0.01) {
            return;
        }
        int count = Math.max(2, (int) Math.ceil(extent * STEPS) + 1);
        Vec3[] path = new Vec3[count];
        double[] radius = new double[count];
        for (int i = 0; i < count; i++) {
            double s = Math.min(extent, (double) i / STEPS);
            path[i] = point(s, time);
            radius[i] = Mth.lerp(s, 0.075 * breath, 0.06 * power) * (i == count - 1 ? 0.3 : 1) * (style == Style.STRING_SHOT ? 0.4 : 1);
        }
        if (bare()) {
            brush.litAt(path[count / 2]).color(style == Style.STRING_SHOT ? 0xFAFAF4 : style == Style.CONSTRICT ? 0xE8C0F0 : style == Style.TOXIC_THREAD ? 0xC890F0 : style == Style.THUNDER_CAGE ? 0xFFE860 : 0xF0DCB8, 1).tube(Ink.BEAM_CORE, path, radius, 5, 0.7, 0);
        } else {
            brush.litAt(path[count / 2]).color(0xFFFFFF, 1).tube(Ink.VINE, path, radius, 5, 0.7, 0);
        }
        // Des feuilles poussent le long de la liane
        double leaf = 0.26 * breath;
        for (int i = 3; i < count - 1 && !bare(); i += 4) {
            Vec3 along = path[i + 1].subtract(path[i - 1]).normalize();
            Vec3 out = Brush.across(along).scale(i % 8 == 3 ? 1 : -1).add(along.scale(0.5)).add(0, 0.3, 0).normalize();
            brush.crossed(Ink.LEAF, 0, path[i], path[i].add(out.scale(leaf)), leaf * 0.8, i);
        }
        double squeeze = squeeze(time);
        if (hit && squeeze > 0) {
            Vec3 middle = brush.closer(center().add(0, tall() * 0.5, 0), girth(target) * 0.5);
            brush.bright().color(style == Style.WRAP ? 0xC8F58A : style == Style.BIND ? 0xFFF0D0 : 0xE4F6FF, 0.35 * squeeze).sprite(Ink.GLOW, 0, middle, girth(target) * 2.6, 0);
            if (style == Style.WRING_OUT) {
                brush.color(0xFFFFFF, 0.8 * squeeze).band(Ink.WIND, center().add(0, tall() * 0.3, 0), radius(time) * 1.2, radius(time) * 1.4, tall() * 0.5, 3, time * 6);
            }
        }
    }
}
