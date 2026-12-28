package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Telluriforce, Lame Pangéenne, Abîme et Lame de Roc : c'est le sol lui-même qui frappe la cible. */
final class GroundAttack extends Attack {
    private static final float SHOW = 1.1F;
    /** Le nombre de lames sur le chemin, puis autour de la cible. */
    private static final int ROW = 5;
    private static final int CROWN = 6;
    /** La demi-largeur de la faille, en blocs. */
    private static final double RIFT = 1.6;

    enum Style {
        /** Telluriforce : le sol rougeoie, puis explose sous la cible. */
        EARTH_POWER,
        /** Lame Pangéenne : des lames de pierre sortent du sol jusqu'à la cible. */
        PRECIPICE_BLADES,
        /** Abîme : la terre s'ouvre, et la cible tombe dedans. */
        FISSURE,
        /** Lame de Roc : des pierres pointues jaillissent du sol tout autour de la cible et se referment sur elle. */
        STONE_EDGE
    }

    /** Un bloc au bord de la faille. {@code along} : sa distance le long de la faille, {@code out} : de quel côté il est. */
    private record Cell(BlockPos pos, Vec3 center, double along, double out) { }

    /** Une lame de pierre. */
    private record Blade(Vec3 foot, Vec3 way, double wide, float when) { }

    private final Style style;
    private final Vec3 from;
    private final Vec3 to;
    private final Vec3 way;
    private final double length;
    private final List<Cell> cells = new ArrayList<>();
    private final List<Blade> blades = new ArrayList<>();
    private boolean stomped;
    private boolean reached;
    private int cracks;
    /** Abîme : les fissures qui partent de la faille. */
    private List<Vec3[]> branches = List.of();
    /** Lame Pangéenne, grand spectacle : les fissures de lave autour de la cible. */
    private List<Vec3[]> lava = List.of();

    GroundAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.from = body(attacker, 0).add(forward.scale(girth(attacker) * 0.7));
        this.to = ground(aim());
        Vec3 flat = to.subtract(from).multiply(1, 0, 1);
        this.length = Math.max(0.5, flat.length());
        this.way = flat.lengthSqr() < 1.0E-4 ? forward : flat.normalize();
        if (style == Style.FISSURE && lead) {
            findCells();
        } else if (style == Style.PRECIPICE_BLADES || style == Style.STONE_EDGE) {
            findBlades();
        }
    }

    private float arrive() {
        return charge + travel;
    }

    /** Telluriforce : un bloc du sol qui rougeoit, puis un bloc projeté dans la colonne. */
    private record Magma(BlockPos pos, float born) { }

    private record Thrown(BlockPos pos, Vec3 home, Vec3 speed, Vec3 axis, double spin) { }

    private final List<Magma> magma = new ArrayList<>();
    private final List<Thrown> thrown = new ArrayList<>();
    private Crater crater;

    /** Telluriforce : le sol chauffe sous la cible, puis éclate. */
    private void erupt() {
        double inner = (hit ? girth(target) * 0.5 : 0.3) + 0.3;
        crater = new Crater(level, random, to, inner, inner + 2.0 * Math.min(1.4, power), 1.1, arrive(), 0.6F);
        int range = (int) Math.ceil(inner + 0.6);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(to.x) + x + 0.5;
                double cz = Math.floor(to.z) + z + 0.5;
                double far = Math.hypot(cx - to.x, cz - to.z);
                double top = groundBelow(level, new Vec3(cx, to.y + 2, cz));
                if (far > inner + 0.6 || Math.abs(top - to.y) >= 2) {
                    continue;
                }
                BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                magma.add(new Magma(pos, arrive() - 0.3F + (float) (far * 0.05)));
                if (far < inner && thrown.size() < 6 && random.nextInt(3) > 0) {
                    // Il part dans la colonne en tournant, et un peu vers l'extérieur
                    Vec3 out = new Vec3(cx - to.x, 0, cz - to.z).add(anywhere(-1).multiply(1, 0, 1).scale(0.3));
                    thrown.add(new Thrown(pos, Vec3.atCenterOf(pos), out.scale(between(0.8, 1.6)).add(0, between(7, 9.5) * Math.min(1.2, power), 0), anywhere(-1).normalize(), between(5, 10)));
                }
            }
        }
    }

    /** Le magma sous la cible, le cratère et les blocs projetés. */
    private void eruption(Brush brush, float time) {
        crater.draw(brush, time);
        for (Magma cell : magma) {
            double grow = ease((time - cell.born) / 0.12) * (1 - ease((time - arrive() - 0.7) / 0.35));
            if (grow > 0.01) {
                // Une couche de magma qui s'épaissit dans le sol
                Vec3 middle = Vec3.atCenterOf(cell.pos);
                double h = 0.503 * grow;
                brush.state(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(), new Vec3(middle.x, cell.pos.getY() + 1.003 - h, middle.z), new Vec3(0.503, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.503));
            }
        }
        double since = time - arrive();
        if (since > 0) {
            for (Thrown block : thrown) {
                Vec3 at = block.home.add(block.speed.scale(since)).add(0, -8 * since * since, 0);
                if (at.y < block.home.y) {
                    continue;
                }
                brush.block(block.pos, at, new Quaternionf().rotationAxis((float) (since * block.spin), (float) block.axis.x, (float) block.axis.y, (float) block.axis.z));
            }
        }
    }

    @Override
    protected float end() {
        return arrive() + SHOW;
    }

    /** Un point du sol sur le chemin, à {@code far} blocs du départ. */
    private Vec3 path(double far) {
        Vec3 at = from.add(way.scale(far));
        return new Vec3(at.x, groundBelow(level, new Vec3(at.x, from.y + 2, at.z)), at.z);
    }

    private void findCells() {
        Vec3 across = new Vec3(-way.z, 0, way.x);
        double reach = length + 1.2;
        int around = (int) Math.ceil(reach + 2);
        for (int x = -around; x <= around; x++) {
            for (int z = -around; z <= around; z++) {
                double cx = Math.floor(from.x) + x + 0.5;
                double cz = Math.floor(from.z) + z + 0.5;
                Vec3 here = new Vec3(cx - from.x, 0, cz - from.z);
                double along = here.dot(way);
                double out = here.dot(across);
                if (along < 0 || along > reach || Math.abs(out) > RIFT) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, from.y + 2.5, cz));
                if (Math.abs(top - from.y) < 2.5) {
                    BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                    cells.add(new Cell(pos, new Vec3(cx, pos.getY() + 0.5, cz), along, out));
                }
            }
        }
    }

    private void findBlades() {
        for (int i = 0; lead && style == Style.PRECIPICE_BLADES && i < ROW; i++) {
            double part = (i + 0.5) / (ROW + 0.5);
            Vec3 foot = path(length * part).add(side.scale((i % 2 == 0 ? 0.35 : -0.35) * power));
            Vec3 lean = way.scale(0.45).add(side.scale(i % 2 == 0 ? 0.2 : -0.2)).add(0, 1, 0);
            blades.add(new Blade(new Vec3(foot.x, groundBelow(level, foot.add(0, 2, 0)), foot.z), lean.normalize().scale((0.9 + 0.5 * part) * power), 0.2 * power, (float) (charge + travel * part)));
        }
        double far = (hit ? girth(target) : 0.4) * 0.75 + 0.15 * power;
        boolean edge = style == Style.STONE_EDGE;
        int count = edge ? 10 : CROWN;
        for (int i = 0; i < count; i++) {
            // Une couronne de lames autour de la cible, penchées vers elle. Lame de Roc : deux rangs, celui de dehors plus bas
            double angle = Math.PI * 2 * i / count + 0.3;
            boolean outer = edge && i % 2 == 1;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 foot = to.add(out.scale(far * (outer ? 1.6 : 1)));
            double tall = (0.8 + 0.35 * (i % 3)) * power * (outer ? 0.7 : 1) + target.getBbHeight() * 0.55;
            Vec3 lean = out.scale(edge ? (outer ? -0.35 : -0.45) : -0.25).add(0, 1, 0).normalize();
            blades.add(new Blade(new Vec3(foot.x, groundBelow(level, foot.add(0, 2, 0)), foot.z), lean.scale(tall), (edge ? 0.3 : 0.26) * power, arrive() + (edge ? 0.025F * i + (outer ? 0.08F : 0) : 0.03F * i)));
        }
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        if (style == Style.EARTH_POWER && lead && crater == null && time > arrive() - 0.35F) {
            erupt();
        }
        if (lead && time > charge - 0.4F && time < charge) {
            // Il se dresse, puis frappe le sol
            Nudge.move(attacker, new Vec3(0, 0.5 * breath * Math.sin(Math.PI * (time - charge + 0.4) / 0.4), 0));
        }
        if (lead && !stomped && time >= charge) {
            stomped = true;
            Shake.at(feet, 1.2);
            dust(feet, girth(attacker), 14);
            add(new Mark(level, Ink.CRACK, style == Style.FISSURE || style == Style.STONE_EDGE ? null : Ink.SCORCH_GLOW, feet, girth(attacker) + 0.8 * power, 5, 90));
        }
        if (lead && time > charge && time < arrive()) {
            Vec3 front = path(length * (time - charge) / travel);
            Shake.at(front, 0.45);
            add(smoke(Look.MUD, front.add(anywhere(-1).multiply(1, 0, 1).scale(0.5)).add(0, 0.2, 0), 18).speed(new Vec3(0, 0.04, 0)).size(0.4 * power, power));
            clod(front, 1, 0.16);
            if (style == Style.EARTH_POWER && (time - charge) / travel > cracks / 4.0) {
                // Le sol se fendille et rougeoie jusqu'à la cible
                cracks++;
                add(new Mark(level, Ink.CRACK, Ink.SCORCH_GLOW, front, 0.8 * power, 4, 60));
            }
        }
        if (!reached && time >= arrive()) {
            reached = true;
            land();
            if (style == Style.PRECIPICE_BLADES) {
                lava = cracks(to, 10, 2.6 * power);
                Shake.at(to, 1.6);
                debris(to, 16, 0.35 * power);
            }
        }
        double since = time - arrive();
        if (since <= 0 || time >= end()) {
            return;
        }
        if (style == Style.FISSURE) {
            Shake.at(to, 0.5 * pulse(time, arrive(), 0.1, end() - 0.2, 0.3));
            if (hit) {
                // Elle tombe dans la faille, puis la terre la recrache
                double fallen = pulse(time, arrive(), 0.3, end() - 0.12, 0.25);
                Nudge.move(target, new Vec3(0, -(target.getBbHeight() * 0.85 + 0.1) * fallen, 0));
                Nudge.tilt(target, forward, 14 * Math.sin(time * 14) * fallen);
            }
            if (lead) {
                // Des pierres et de la poussière jaillissent de la faille
                clod(path(between(0.1, 1) * length), 2, 0.16);
                if (random.nextInt(2) == 0) {
                    add(smoke(Look.MUD, path(between(0, 1) * length).add(0, 0.2, 0), 18).speed(new Vec3(0, 0.07, 0)).size(0.5 * power, 1.1 * power));
                }
            }
            return;
        }
        if (since < 0.55) {
            if (hit) {
                Nudge.move(target, new Vec3(0, (0.5 + 0.35 * power) * Math.sin(Math.PI * since / 0.55), 0));
                shiver(0.05);
            }
            if (style == Style.EARTH_POWER) {
                Shake.at(to, 0.6);
                clod(to, 3, 0.3);
                for (int i = 0; i < 3; i++) {
                    add(puff(Look.FIRE, to.add(anywhere(-1).multiply(1, 0, 1).scale(0.5 * power)), random.nextInt(8, 14)).speed(new Vec3(0, between(0.15, 0.3), 0)).size(0.7 * power, 0.2 * power));
                }
            }
        }
    }

    /** Le sol frappe. */
    private void land() {
        Shake.at(to, 1.5);
        dust(to, 1.1 * power, 16);
        if (style == Style.FISSURE) {
            if (hit) {
                burst(body(target, 0.2), Look.ROCK.glow, power);
            }
            if (lead) {
                debris(to, 18, 0.38 * power);
                branches = new ArrayList<>(cracks(to, 7, 2.4 * power));
                for (int i = 1; i <= 3; i++) {
                    branches.addAll(cracks(path(length * i / 4), 2, 1.4 * power));
                }
            }
            return;
        }
        add(new Mark(level, Ink.CRACK, style == Style.STONE_EDGE ? null : Ink.SCORCH_GLOW, to, (hit ? target.getBbWidth() * 0.6 : 0.3) + 1.1 * power, 4, 90));
        if (style == Style.STONE_EDGE && lead) {
            debris(to, 14, 0.3 * power);
        }
        if (hit) {
            impact(style == Style.EARTH_POWER ? Look.FIRE : Look.ROCK, body(target, 0.35), 1.9);
        }
    }

    /** Des mottes et des cailloux qui sautent. */
    private void clod(Vec3 at, int count, double speed) {
        double floor = at.y + 0.05;
        for (int i = 0; i < count; i++) {
            add(Bit.cube(i % 2 == 0 ? Ink.MUD_CUBE : Ink.ROCK_CUBE, at.add(anywhere(-1).multiply(1, 0, 1).scale(0.4)).add(0, 0.1, 0), random.nextInt(18, 30), random).speed(anywhere(0.4).scale(between(0.6, 1.2) * speed).add(0, speed, 0))
                    .fall(0.035, 0.97).floor(floor).lit().size(between(0.14, 0.3) * power, 0.06));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (style == Style.PRECIPICE_BLADES) {
            // Grand spectacle : le monde rougeoie, et la lave fend le sol autour de la cible
            float since = time - arrive();
            double boom = pulse(since, -0.02, 0.03, 0.3, 0.2);
            dim(brush, 0x200800, 0.45 * pulse(time, 0.1, 0.5, end(), 0.5) * (1 - 0.4 * boom));
            flash(brush, 0xFFE0B0, 0.25 * boom);
            shockwave(brush, to, since / 0.5, 4.4 * power, 0xFFE0B0);
            shockwave(brush, to, (since - 0.12) / 0.6, 5.2 * power, 0xFF6A20);
            glowCracks(brush, lava, since / 0.25, pulse(since, 0, 0.05, SHOW - 0.1F, 0.4), 0xFF6A20, 0.22 * power);
        }
        switch (style) {
            case EARTH_POWER -> {
                if (crater != null) {
                    eruption(brush, time);
                }
                geyser(brush, time);
            }
            case PRECIPICE_BLADES, STONE_EDGE -> blades.forEach(blade -> blade(brush, blade, time));
            case FISSURE -> rift(brush, time);
        }
    }

    /** Telluriforce : une colonne de terre et de lumière. */
    private void geyser(Brush brush, float time) {
        double shown = pulse(time, arrive() - 0.04, 0.12, arrive() + 0.75, 0.3);
        if (shown <= 0) {
            return;
        }
        int steps = 10;
        Vec3[] path = new Vec3[steps + 1];
        double[] inside = new double[steps + 1];
        double[] outside = new double[steps + 1];
        double tall = (target.getBbHeight() * 1.1 + 1.5 * power) * shown;
        double wide = (hit ? girth(target) : 0.5) * 0.7 + 0.2 * power;
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            path[i] = to.add(0.1 * Mth.sin((float) (time * 9 + part * 5)) * part, part * tall, 0.1 * Mth.cos((float) (time * 8 + part * 5)) * part);
            double radius = wide * shown * (0.75 + 0.45 * part) * (1 + 0.1 * Math.sin(part * 12 - time * 30)) * Math.min(1, (steps - i + 0.8) / 2.5);
            outside[i] = radius;
            inside[i] = radius * 0.7;
        }
        brush.bright().color(0xFFA040, 0.5 * shown).sprite(Ink.GLOW, 0, to.add(0, tall * 0.35, 0), wide * 5, 0);
        brush.color(0xFFE0A0, 1).tube(Ink.FIRE_CORE, path, inside, 10, 2, -time * 6);
        brush.litAt(to.add(0, 1, 0)).color(0xFFFFFF, 0.8).tube(Ink.MUD_STREAM, path, outside, 12, 2, -time * 5, 2, time);
    }

    /** Une lame de pierre qui sort du sol, reste plantée, puis s'enfonce. */
    private void blade(Brush brush, Blade blade, float time) {
        double up = ease((time - blade.when) / 0.09) * ease((end() - time) / 0.25);
        if (up <= 0) {
            return;
        }
        Vec3 tip = blade.foot.add(blade.way.scale(up));
        Vec3 low = blade.foot.subtract(blade.way.scale(0.1));
        Vec3 bend = blade.foot.lerp(tip, 0.55);
        double wide = blade.wide * (0.6 + 0.4 * up);
        boolean edge = style == Style.STONE_EDGE;
        brush.litAt(blade.foot.add(0, 0.8, 0)).color(edge ? 0xB4AEA4 : 0xB88458, 1).tube(Ink.KNUCKLE, new Vec3[]{low, bend, tip}, new double[]{wide, wide * 0.7, 0}, edge ? 4 : 5, 0.5, 0);
        if (edge) {
            // Une arête pâle brille sur la pointe quand elle sort
            double shine = pulse(time, blade.when, 0.05, blade.when + 0.12, 0.2);
            if (shine > 0) {
                brush.bright().color(0xFFF4DC, 0.7 * shine).sprite(Ink.FLASH, 0, tip, wide * 3, time * 4);
            }
            return;
        }
        // Une veine rouge brille au pied
        brush.bright().color(0xFF5A28, 0.55 * up).sprite(Ink.GLOW, 0, blade.foot.add(0, 0.15, 0), wide * 5, 0);
    }

    /** Abîme : le fond noir de la faille, puis les bords du terrain qui se soulèvent et s'écartent. */
    private void rift(Brush brush, float time) {
        if (!lead || time < charge) {
            return;
        }
        double front = (length + 1.6) * (time - charge) / travel;
        double shut = ease((end() - time) / 0.3);
        // Le ciel s'assombrit, la terre gronde
        dim(brush, 0x1A0C04, 0.32 * pulse(time, charge - 0.2, 0.3, end(), 0.4));
        double since = time - arrive();
        if (since > 0) {
            shockwave(brush, to, since / 0.55, 4 * power, 0xC89058);
            glowCracks(brush, branches, since / 0.3, shut, 0xFF7A28, 0.16 * power);
        }
        int pieces = (int) Math.ceil((length + 1) * 2);
        for (int i = 0; i <= pieces; i++) {
            double far = i * 0.5;
            double open = ease((front - far) / 1.2) * shut * Math.min(1, (length + 1.4 - far) / 1.2);
            if (open > 0.03) {
                Vec3 at = path(far).add(side.scale(0.18 * (i % 2 == 0 ? 1 : -1)));
                double wide = (0.6 + 0.5 * Math.min(1, far / length)) * open * Math.max(1, girth(target));
                brush.bright().color(0x0C0608, 1).plate(Ink.KNUCKLE, at.add(0, 0.03 + 0.002 * (i % 3), 0), new Vec3(0, 1, 0), wide);
                // Tout au fond, la lave rougeoie
                brush.color(0xFF6A20, 0.55 * open).sprite(Ink.GLOW, 0, path(far).add(0, 0.12, 0), 0.9 * wide, 0);
            }
        }
        for (Cell cell : cells) {
            double open = ease((front - cell.along) / 1.2) * shut;
            if (open < 0.03 || Math.abs(cell.out) < 0.35) {
                continue;
            }
            // Les bords se dressent vers l'extérieur
            double turn = Math.signum(cell.out) * Math.toRadians(26 * open);
            Quaternionf rotation = new Quaternionf().rotationAxis((float) turn, (float) way.x, 0, (float) way.z);
            Vec3 out = new Vec3(-way.z, 0, way.x).scale(Math.signum(cell.out) * 0.35 * open);
            brush.block(cell.pos, cell.center.add(out).add(0, 0.28 * open, 0), rotation);
        }
    }
}
