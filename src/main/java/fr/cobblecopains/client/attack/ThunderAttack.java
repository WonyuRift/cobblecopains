package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Fatal-Foudre : le jour s'assombrit, un orage couvre tout le terrain, puis une foudre géante tombe sur la cible. */
final class ThunderAttack extends Attack {
    /** Combien de temps la foudre reste, en deux décharges. */
    private static final float LAST = 0.85F;
    /** L'orage se dissipe après la foudre. */
    private static final float CLEAR = 1.7F;
    /** La hauteur des nuages au-dessus de la cible. */
    private static final double HEIGHT = 6.4;
    private static final double REACH = 6.5;
    private static final int CLOUDS = 60;
    private static final int[] GREYS = {0x1E1E2A, 0x2C2C3A, 0x3C3C4C};
    /** Les petits éclairs qui annoncent le grand : quand, avant la foudre. */
    private static final float[] WARNINGS = {0.8F, 0.4F};
    private static final float WARNING_TIME = 0.2F;

    /** Où la foudre tombe, et le nuage juste au-dessus. */
    private final Vec3 point;
    private final Vec3 sky;
    private final Vec3 middle;
    private final Vec3[] warned = new Vec3[WARNINGS.length];
    /** L'électricité qui court au sol après le choc. */
    private final List<Vec3[]> creeping = new ArrayList<>();
    private boolean risen;
    private boolean struck;

    ThunderAttack(Setup setup) {
        super(setup);
        this.point = hit ? body(target, 0.35) : aim();
        // Sous un plafond, l'orage est plus bas
        Vec3 head = hit ? body(target, 1) : point;
        BlockHitResult roof = level.clip(new ClipContext(head, head.add(0, HEIGHT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        double room = roof.getType() == HitResult.Type.MISS ? HEIGHT : Math.max(2, roof.getLocation().y - head.y - 0.7);
        this.sky = new Vec3(point.x, head.y + room, point.z);
        Vec3 half = body(attacker, 0).lerp(point, 0.5);
        this.middle = new Vec3(half.x, sky.y, half.z);
        for (int i = 0; i < warned.length; i++) {
            Vec3 spot = point.add(side.scale((i % 2 == 0 ? 1 : -1) * between(1.8, 2.6))).add(forward.scale(between(-0.6, 1.6)));
            warned[i] = new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
        }
    }

    /** Le sol qui saute sous la foudre. */
    private Crater crater;
    /** Les flammes que la foudre allume autour du point d'impact. */
    private Spread fires;

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected void sounds() {
        chargeSound();
        if (lead && passed(charge)) {
            // L'orage se forme au-dessus du terrain
            Voice.common("thunder.storm", middle, 1, 1);
        }
        for (int i = 0; i < warned.length; i++) {
            if (passed(arrive() - WARNINGS[i])) {
                voice.play("zap", warned[i], 0.7F);
            }
        }
        if (passed(arrive() - 0.6F)) {
            // L'air grésille de plus en plus, puis se coupe net quand la foudre tombe
            Voice.common("thunder.build", point, 1, 1);
        }
        if (passed(arrive())) {
            Voice.close("thunder.strike", point, 1, 1);
            if (hit) {
                voice.play("impact", body(target, 0.5), 1);
                hitSound(body(target, 0.5));
            }
        }
        if (passed(arrive() + 0.5F)) {
            voice.play("zap", point, 0.9F);
        }
    }

    @Override
    protected float end() {
        return arrive() + CLEAR;
    }

    /** La force de la foudre : une grande décharge, puis une plus petite. */
    private double bolt(float time) {
        float since = time - arrive();
        return Math.max(pulse(since, -0.03, 0.04, 0.42, 0.12), 0.7 * pulse(since, 0.5, 0.05, LAST, 0.18));
    }

    @Override
    protected void tick(float time) {
        if (lead && time > charge - 0.2F && time < arrive() + LAST + 0.1F) {
            BattleCamera.showSky(sky.y - ground(point).y);
        }
        if (lead && time > 0.15F && time < charge + 0.2F) {
            // L'électricité monte tout le long de son corps
            for (int i = 0; i < 2; i++) {
                Vec3 at = body(attacker, between(0, 1)).add(anywhere(-0.2).multiply(1, 0, 1).scale(girth(attacker) * 0.8));
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(6, 11), random).speed(new Vec3(0, between(0.05, 0.12), 0)).color(i == 0 ? Zap.YELLOW : 0xFFFFFF, 1).size(0.3 * breath, 0.05));
            }
        }
        if (!risen && time >= charge) {
            risen = true;
            if (lead) {
                burst(body(attacker, 0.6), Zap.YELLOW, 1.1 * breath);
                dust(body(attacker, 0), girth(attacker), 10);
                Shake.at(body(attacker, 0.5), 0.6);
            }
        }
        for (int i = 0; i < warned.length; i++) {
            if (Math.abs(time - (arrive() - WARNINGS[i])) < 0.025F) {
                add(new Mark(level, Ink.SCORCH, null, warned[i], 0.6 * power, 2, 80));
                sparks(warned[i], 8, 0.18);
                Shake.at(warned[i], 0.5);
            }
        }
        if (time > arrive() - 0.6F && time < arrive()) {
            // L'air se charge autour de la cible
            Vec3 at = ground(point).add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(0.4, 1.6) * power));
            add(Bit.sprite(Ink.SPARK, at, 12, random).speed(new Vec3(0, between(0.08, 0.2), 0)).color(Zap.PALE, 1).size(0.28 * power, 0.05));
        }
        if (!struck && time >= arrive()) {
            struck = true;
            strike();
        }
        if (time < arrive()) {
            return;
        }
        float since = time - arrive();
        if (since > 0.25F && since < 1 && random.nextInt(2) == 0) {
            // Le sol brûlé fume
            add(smoke(Look.ELECTRIC, ground(point).add(anywhere(0).multiply(1, 0, 1).scale(0.9 * power)), random.nextInt(18, 30)).speed(new Vec3(0, between(0.04, 0.09), 0)).fall(-0.001, 0.97).size(0.5 * power, 1.3 * power));
        }
        if (hit && since < CLEAR - 0.2F) {
            shiver(since < LAST ? 0.06 : 0.02);
            Vec3 spot = body(target, between(0.1, 1)).add(anywhere(-1).scale(girth(target) * 0.7));
            add(Bit.sprite(Ink.SPARK, spot, 8, random).speed(anywhere(-1).scale(0.06)).color(Zap.YELLOW, 1).size(0.3 * power, 0.05));
        }
    }

    private void sparks(Vec3 at, int count, double speed) {
        double floor = ground(point).y + 0.05;
        for (int i = 0; i < count; i++) {
            add(Bit.sprite(Ink.SPARK, at, random.nextInt(9, 20), random).speed(anywhere(0.05).scale(between(0.4, 1) * speed * power)).fall(0.02, 0.93).floor(floor).color(i % 3 == 0 ? 0xFFFFFF : Zap.YELLOW, 1).size(0.36 * power, 0.06));
        }
    }

    private void strike() {
        Vec3 ground = ground(point);
        if (lead) {
            // La foudre fait sauter le sol et l'enflamme
            double inner = (hit ? girth(target) * 0.5 : 0) + 0.3;
            crater = new Crater(level, random, ground, inner, inner + 2.2 * Math.min(1.4, power), 1.2, arrive(), CLEAR - 0.6F);
            fires = new Spread(level, random, ground, inner + 2.0 * Math.min(1.4, power), new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState()},
                    arrive() + 0.05F, end() - 0.4F, 0.05).thin(random, 0.22).above();
        }
        Shake.at(point, hit ? 3 : 2);
        knock(0.25);
        add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, 1.7 * power + (hit ? target.getBbWidth() * 0.5 : 0), 3, 110));
        add(Bit.sprite(Ink.FLASH, point, 7, random).color(0xFFFFFF, 1).size(2.4 * power, 0.6));
        sparks(point, 26, 0.32);
        dust(ground, 1.6 * power, 18);
        for (int i = 0; i < 18; i++) {
            // Le sol éclate
            add(Bit.cube(Ink.ROCK_CUBE, ground.add(anywhere(0).scale(0.4)), random.nextInt(22, 36), random).speed(anywhere(0.35).scale(between(0.2, 0.42) * power)).fall(0.035, 0.97).floor(ground.y + 0.05).lit().size(between(0.12, 0.24) * power, 0.08));
        }
        for (int k = 0; k < 9; k++) {
            double angle = Math.PI * 2 * k / 9 + between(-0.25, 0.25);
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 across = new Vec3(-way.z, 0, way.x);
            double length = between(1.8, 3.2) * power;
            Vec3[] path = new Vec3[7];
            for (int i = 0; i < path.length; i++) {
                Vec3 at = ground.add(way.scale(length * i / (path.length - 1))).add(across.scale(i == 0 ? 0 : between(-0.3, 0.3) * power));
                path[i] = new Vec3(at.x, groundBelow(level, at.add(0, 1, 0)) + 0.08, at.z);
            }
            creeping.add(path);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double bolt = bolt(time);
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (fires != null) {
            fires.draw(brush, time);
        }
        if (lead) {
            // Le jour s'assombrit pour tout le monde, et la foudre l'éclaire un instant
            brush.veil(0x080A1C, 0.52 * pulse(time, 0.25, 0.7, end(), 0.7) * (1 - 0.45 * bolt));
            if (!Minecraft.getInstance().options.hideLightningFlash().get()) {
                brush.veil(0xFFFCE0, 0.4 * pulse(time, arrive() - 0.03, 0.03, arrive() + 0.22, 0.17));
            }
            launch(brush, time);
        }
        storm(brush, time);
        for (int i = 0; i < warned.length; i++) {
            float at = arrive() - WARNINGS[i];
            double shown = pulse(time, at - 0.03, 0.03, at + WARNING_TIME, 0.08);
            if (shown > 0) {
                Vec3 from = new Vec3(warned[i].x, sky.y, warned[i].z).lerp(sky, 0.4);
                Zap.draw(brush, Zap.path(from, warned[i], 8, 0.35, Zap.flicker(time, 40 + i)), 0.2 * power, shown, Zap.YELLOW);
                brush.bright().color(Zap.PALE, 0.7 * shown).sprite(Ink.GLOW, 0, brush.closer(warned[i], 0.3), 1.6 * power, 0);
            }
        }
        fall(brush, time, bolt);
    }

    /** Il se charge tout entier, puis lance l'électricité vers le ciel. */
    private void launch(Brush brush, float time) {
        Vec3 body = shown(attacker, 0.5, brush);
        double charging = pulse(time, 0.15, 0.5, charge + 0.35, 0.2);
        if (charging > 0) {
            brush.bright().color(Zap.YELLOW, 0.55 * charging).sprite(Ink.GLOW, 0, body, girth(attacker) * 3.4, 0);
            Zap.crackle(brush, body, girth(attacker) * 0.9, 4, 0.06 * breath, charging, Zap.YELLOW, Zap.flicker(time, 1));
        }
        double rising = pulse(time, charge - 0.05, 0.06, charge + 0.4, 0.12);
        if (rising > 0) {
            Vec3 head = shown(attacker, 0.9, brush);
            Vec3 cloud = new Vec3(head.x, sky.y, head.z);
            for (int k = 0; k < 3; k++) {
                Zap.draw(brush, Zap.path(head, cloud, 9, 0.4, Zap.flicker(time, 10 + k)), (k == 0 ? 0.42 : 0.2) * breath, rising, Zap.YELLOW);
            }
            brush.bright().color(Zap.PALE, 0.7 * rising).sprite(Ink.GLOW, 0, cloud, 5, 0);
        }
    }

    /** Les nuages arrivent de partout, puis se serrent au-dessus de la cible. */
    private void storm(Brush brush, float time) {
        double shown = pulse(time, 0.35, 0.9, end(), 0.6);
        if (shown <= 0) {
            return;
        }
        double gathered = ease((time - charge) / travel);
        Vec3 center = middle.lerp(sky, 0.75 * gathered);
        double reach = REACH * (1 - 0.2 * gathered) * Math.min(1, (sky.y - point.y) / 5);
        RandomSource flash = RandomSource.create((long) (time * 7) * 31 + 5);
        double lightning = time > charge && flash.nextInt(3) < 2 ? 1 : 0;
        double at = flash.nextDouble() * Math.PI * 2;
        Vec3 lit = center.add(Math.cos(at) * reach * 0.6, -0.4, Math.sin(at) * reach * 0.6);
        double bolt = bolt(time);
        brush.bright();
        for (int i = 0; i < CLOUDS; i++) {
            double part = Math.sqrt((i + 0.5) / CLOUDS);
            double grown = ease(shown * 1.7 - 0.7 * part);
            double angle = i * 2.39996 + time * 0.35;
            double far = reach * part + (1 - grown) * 2;
            Vec3 cloud = center.add(Math.cos(angle) * far, 0.45 * Math.sin(i * 1.7) + 0.5 * part, Math.sin(angle) * far);
            // Les nuages près d'un éclair s'éclairent
            boolean near = lightning > 0 && cloud.distanceToSqr(lit) < 5 || bolt > 0.3 && part < 0.45;
            brush.color(near ? 0x9C9CC0 : GREYS[i % 3], 0.96 * grown).sprite(Ink.PUFF, i, cloud, (2.3 + 0.35 * (i * 7 % 5)) * grown, (float) (i + time * 0.25));
        }
        if (lightning > 0) {
            brush.color(Zap.PALE, 0.45 * shown).sprite(Ink.GLOW, 0, lit, 3.6, 0);
            Vec3 end = lit.lerp(sky, 0.8).add(0, -0.3, 0);
            Zap.draw(brush, Zap.path(lit, end, 6, 0.35, Zap.flicker(time, 60)), 0.12 * power, shown, Zap.YELLOW);
        }
    }

    /** La foudre géante, ses branches, et l'électricité qui court au sol. */
    private void fall(Brush brush, float time, double bolt) {
        float since = time - arrive();
        Vec3 ground = ground(point);
        if (bolt > 0) {
            long seed = (long) (time * 7) * 7919L;
            Vec3[] main = Zap.path(sky, new Vec3(point.x, ground.y, point.z), 9, 0.6, seed);
            brush.bright().color(0xFFFFFF, 1).tube(Ink.BEAM_CORE, main, even(main.length, 0.2 * power * bolt), 6, 1, 0);
            brush.color(Zap.YELLOW, 0.9 * bolt).tube(Ink.HALO, main, even(main.length, 0.42 * power), 8, 1, 0);
            brush.color(Zap.YELLOW, 0.35 * bolt).tube(Ink.HALO, main, even(main.length, 0.95 * power), 10, 1, 0);
            RandomSource fork = RandomSource.create(seed + 3);
            for (int k = 0; k < 7; k++) {
                Vec3 start = main[1 + k];
                Vec3 way = new Vec3(fork.nextDouble() * 2 - 1, -0.35 - 0.5 * fork.nextDouble(), fork.nextDouble() * 2 - 1).normalize();
                Zap.draw(brush, Zap.path(start, start.add(way.scale((1 + 1.5 * fork.nextDouble()) * power)), 5, 0.25, fork.nextLong()), 0.2 * power, bolt, Zap.YELLOW);
            }
            brush.bright().color(Zap.PALE, 0.8 * bolt).sprite(Ink.GLOW, 0, brush.closer(ground.add(0, 0.4, 0), 0.4), 4.5 * power, 0);
            brush.color(Zap.PALE, 0.8 * bolt).sprite(Ink.GLOW, 0, sky, 5.5, 0);
        }
        if (since > 0 && since < 0.45F) {
            // L'onde de choc balaie le sol
            double done = since / 0.45;
            double far = 4.2 * power * ease(0.3 + 0.7 * done);
            brush.bright().color(Zap.PALE, 0.9 * (1 - done)).band(Ink.HALO, ground.add(0, 0.05, 0), far, far * 1.06, 0.55 * power * (1 - 0.5 * done), 10, 0);
        }
        double creep = pulse(since, 0, 0.05, 1.05, 0.35);
        if (creep > 0) {
            int points = Math.max(2, (int) Math.ceil(7 * ease(since / 0.25)));
            for (int k = 0; k < creeping.size(); k++) {
                RandomSource shape = RandomSource.create(Zap.flicker(time, 80 + k));
                Vec3[] path = Arrays.copyOf(creeping.get(k), points);
                for (int i = 1; i < points; i++) {
                    path[i] = path[i].add(shape.nextDouble() * 0.4 - 0.2, shape.nextDouble() * 0.18, shape.nextDouble() * 0.4 - 0.2);
                }
                Zap.draw(brush, path, 0.15 * power, creep, Zap.YELLOW);
            }
        }
        if (hit && since > 0) {
            Zap.crackle(brush, shown(target, 0.5, brush), girth(target) * 0.9, 4, 0.07 * power, pulse(since, 0, 0.05, CLEAR, 0.6), Zap.YELLOW, Zap.flicker(time, 90));
        }
    }

    private static double[] even(int count, double radius) {
        double[] around = new double[count];
        Arrays.fill(around, radius);
        return around;
    }
}
