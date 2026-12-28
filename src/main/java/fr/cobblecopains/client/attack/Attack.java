package fr.cobblecopains.client.attack;

import com.cobblemon.mod.common.client.render.MatrixWrapper;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Une attaque en train de se jouer, d'un Pokémon vers un autre. Les temps sont en secondes depuis le début de l'élan. */
abstract class Attack {
    /** Combien de ticks dure le recul de la cible. */
    private static final int KNOCK_TIME = 9;

    protected final RandomSource random = RandomSource.create();
    protected final Level level;
    protected final Entity attacker;
    protected final Entity target;
    protected final boolean hit;
    /** Vrai pour une seule cible : c'est elle qui montre ce qui entoure l'attaquant. */
    protected final boolean lead;
    /** Quand l'attaque part. */
    protected final float charge;
    /** Le temps qu'elle met à arriver. */
    protected final float travel;
    /** De l'attaquant vers la cible, à plat. */
    protected final Vec3 forward;
    /** À droite de l'attaquant. */
    protected final Vec3 side;
    /** Un gros Pokémon fait de gros effets. */
    protected final double power;
    /** Pareil, pour ce qui se passe devant la bouche : un petit Pokémon ne doit pas disparaître derrière. */
    protected final double breath;
    private final List<Bit> bits = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private int age;
    private int knockAge = -KNOCK_TIME;
    private double knock;
    /** Nos sons, rangés par le type de l'attaque. */
    protected final Voice voice;
    private float before;
    private float now;

    record Setup(Level level, Entity attacker, Entity target, boolean hit, boolean lead, float charge, float travel, Voice voice) { }

    protected Attack(Setup setup) {
        this.level = setup.level;
        this.attacker = setup.attacker;
        this.target = setup.target;
        this.hit = setup.hit;
        this.lead = setup.lead;
        this.charge = setup.charge;
        this.travel = setup.travel;
        this.voice = setup.voice;
        Vec3 way = body(target, 0).subtract(body(attacker, 0)).multiply(1, 0, 1);
        this.forward = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, attacker.getYRot()) : way.normalize();
        this.side = Brush.across(forward);
        this.power = Mth.clamp(1.1 + attacker.getBbHeight() * 0.3, 1.2, 2.3);
        this.breath = Mth.clamp(0.7 + attacker.getBbHeight() * 0.35, 0.85, 2);
    }

    /** Vingt fois par seconde : fait naître les morceaux. */
    protected abstract void tick(float time);

    protected abstract void draw(Brush brush, float time);

    /** Quand {@link #draw} n'a plus rien à montrer. */
    protected abstract float end();

    /** Renvoie faux quand tout a disparu. */
    final boolean tickAll() {
        age++;
        bits.removeIf(bit -> !bit.tick());
        marks.removeIf(mark -> !mark.tick());
        before = (age - 1) / 20F;
        now = age / 20F;
        sounds();
        tick(now);
        int since = age - knockAge;
        if (since < KNOCK_TIME) {
            double done = (double) since / KNOCK_TIME;
            Nudge.move(target, forward.scale(knock * Math.min(1, done * 4) * (1 - ease(done * 1.3 - 0.3))));
        }
        return age / 20F < end() || since < KNOCK_TIME || !bits.isEmpty() || !marks.isEmpty();
    }

    final void drawAll(Brush brush) {
        marks.forEach(mark -> mark.draw(brush));
        bits.forEach(bit -> bit.draw(brush));
        float time = (age + brush.partialTick) / 20F;
        if (time < end()) {
            draw(brush, time);
        }
    }

    /** Combien dure le son d'élan : il finit quand l'attaque part. */
    private static final float CHARGE_SOUND = 1;

    /**
     * Nos sons, en plus de celui de Cobblemon : l'élan, le trajet qui suit l'attaque, puis le choc, ou un souffle quand elle rate.
     * Une famille peut faire autrement, avec {@link #passed} et les morceaux ci-dessous.
     */
    protected void sounds() {
        chargeSound();
        travelSound();
        if (passed(charge + travel)) {
            landSound(body(target, 0.5));
        }
    }

    /** Le trajet : un souffle qui va de l'attaquant à la cible. Rien pour une attaque qui arrive tout de suite. */
    protected final void travelSound() {
        if (passed(charge) && travel >= 0.2F) {
            voice.follow("travel", () -> body(attacker, 0.5).lerp(body(target, 0.5), Mth.clamp((now - charge) / travel, 0, 1)), travel + 0.3F, false, 0.8F);
        }
    }

    /** Le temps de l'attaque, pour un son qui la suit. */
    protected final float now() {
        return now;
    }

    /** Vrai au tick où le temps {@code time} passe. */
    protected final boolean passed(float time) {
        return time <= now && (time > before || before == 0);
    }

    /** Le son d'élan, calé pour finir au départ ; plus rapide si l'élan est court. */
    protected final void chargeSound() {
        float rush = Math.min(charge, CHARGE_SOUND);
        if (lead && charge >= 0.4F && passed(charge - rush)) {
            voice.play("charge", body(attacker, 0.5), 0.8F, Mth.clamp(CHARGE_SOUND / rush, 1, 1.5F));
        }
    }

    /** Le choc sur la cible, ou un souffle à côté d'elle si l'attaque rate. */
    protected final void landSound(Vec3 at) {
        if (hit) {
            voice.play("impact", at, 1);
            hitSound(at);
        } else if (!voice.status) {
            Voice.common("miss", at, 0.7F, 1);
        }
    }

    /** Le coup sourd sous chaque attaque qui touche, quel que soit son type : plus fort et plus grave pour une attaque puissante. */
    protected final void hitSound(Vec3 at) {
        if (voice.strikes()) {
            Voice.close("hit", at, Mth.clamp(0.6F + 0.35F * voice.loud, 0, 1), Mth.clamp(1.15F - 0.2F * voice.loud, 0.8F, 1.1F));
        }
    }

    /** Les sons d'un jet : l'élan, puis le jet qui gronde en boucle pendant le trajet et {@code flowing} secondes de plus, puis le choc. */
    protected final void streamSounds(float flowing) {
        chargeSound();
        if (voice.has("stream")) {
            if (passed(charge)) {
                Vec3 from = mouth();
                voice.follow("stream", () -> from.lerp(body(target, 0.5), Mth.clamp((now - charge) / Math.max(travel, 0.05F), 0, 1)), travel + flowing, true, 0.9F);
            }
        } else {
            travelSound();
        }
        if (passed(charge + travel)) {
            landSound(body(target, 0.5));
        }
    }

    protected final void add(Bit bit) {
        bits.add(bit);
    }

    protected final void add(Mark mark) {
        marks.add(mark);
    }

    /** Un endroit du corps de l'attaquant, d'après son modèle. Renvoie le premier de ces repères qu'il a, ou null. */
    @Nullable
    protected final Vec3 locator(String... names) {
        if (attacker instanceof PokemonEntity pokemon && pokemon.getDelegate() instanceof PosableState state) {
            for (String name : names) {
                MatrixWrapper locator = state.getLocatorStates().get(name);
                // Le modèle d'un Pokémon qui n'est pas à l'écran n'est pas à jour
                if (locator != null && attacker.getBoundingBox().inflate(attacker.getBbWidth() + 0.5).contains(locator.getOrigin())) {
                    return locator.getOrigin();
                }
            }
        }
        return null;
    }

    protected final Vec3 mouth() {
        Vec3 mouth = locator("mouth", "face", "head");
        return mouth != null ? mouth.add(forward.scale(0.08 * breath))
                : body(attacker, 0.7).add(forward.scale(attacker.getBbWidth() * 0.6));
    }

    /** Le haut du corps : le bulbe ou la fleur de la famille de Bulbizarre. */
    protected final Vec3 top() {
        Vec3 top = locator("top");
        return top != null ? top : body(attacker, 1);
    }

    /** La vraie place d'un Pokémon, même s'il est en plein élan. {@code part} : 0 aux pieds, 1 en haut de la tête. */
    protected static Vec3 body(Entity entity, double part) {
        return Nudge.home(entity, 1).add(0, entity.getBbHeight() * part, 0);
    }

    /** Pareil, mais là où il est dessiné en ce moment. */
    protected static Vec3 shown(Entity entity, double part, Brush brush) {
        return entity.getPosition(brush.partialTick).add(0, entity.getBbHeight() * part, 0);
    }

    /** Le rayon qui entoure un Pokémon en entier. Les modèles dépassent souvent de leur hitbox. */
    protected static double girth(Entity entity) {
        return Math.max(entity.getBbWidth() * 0.75, entity.getBbHeight() * 0.6) + 0.2;
    }

    /** Le point visé : la face avant de la cible, ou le sol derrière elle si l'attaque rate. */
    protected final Vec3 aim() {
        if (hit) {
            return body(target, 0.55).subtract(forward.scale(target.getBbWidth() * 0.4));
        }
        Vec3 beside = body(target, 0).add(side.scale(target.getBbWidth() * 0.5 + 0.9)).add(forward.scale(target.getBbWidth() * 0.5 + 0.8));
        return new Vec3(beside.x, groundBelow(level, beside.add(0, 1, 0)), beside.z);
    }

    /** Le sol sous la cible, ou sous le point touché si l'attaque rate. */
    protected final Vec3 ground(Vec3 aim) {
        Vec3 feet = hit ? body(target, 0) : aim;
        return new Vec3(feet.x, groundBelow(level, feet.add(0, 0.5, 0)), feet.z);
    }

    static double groundBelow(Level level, Vec3 from) {
        BlockHitResult found = level.clip(new ClipContext(from, from.subtract(0, 6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return found.getType() == HitResult.Type.MISS ? from.y - 6 : found.getLocation().y;
    }

    /** Une direction au hasard, dont la hauteur va de {@code lowest} à 1 (tout en haut). */
    protected final Vec3 anywhere(double lowest) {
        double y = between(lowest, 1);
        double angle = random.nextDouble() * Math.PI * 2;
        double flat = Math.sqrt(1 - y * y);
        return new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat);
    }

    protected final double between(double min, double max) {
        return Mth.lerp(random.nextDouble(), min, max);
    }

    /** De 0 à 1, en douceur aux deux bouts. */
    static double ease(double x) {
        double clamped = Mth.clamp(x, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    /** Un nombre de 0 à 1 qui monte de {@code start} à {@code start + rise}, puis redescend avant {@code stop}. */
    static double pulse(float time, double start, double rise, double stop, double fall) {
        return ease((time - start) / rise) * ease((stop - time) / fall);
    }

    /** La cible recule sous le choc, puis revient. */
    protected final void knock(double distance) {
        if (hit && target != attacker) {
            knock = distance;
            knockAge = age;
        }
    }

    /** La cible tremble. À appeler à chaque tick. */
    protected final void shiver(double distance) {
        if (hit && target != attacker) {
            Nudge.move(target, side.scale((age % 2 == 0 ? 1 : -1) * distance));
        }
    }

    protected final Bit shard(Look look, Vec3 at, int life) {
        Bit bit = look.light() ? Bit.flat(look.shard, at, life, random) : Bit.cube(look.shard, at, life, random);
        bit.color(look.shardTint, 1);
        return look.shines() || look.magic() ? bit : bit.lit();
    }

    /** Un morceau de nuage : de la vapeur, ou une flamme pour le feu. */
    protected final Bit puff(Look look, Vec3 at, int life) {
        Bit bit = Bit.sprite(look.cloud, at, life, random).color(look.cloudTint, 0.85);
        return look.shines() ? bit : bit.lit();
    }

    protected final Bit smoke(Look look, Vec3 at, int life) {
        return Bit.sprite(Ink.PUFF, at, life, random).color(look.smoke, 0.75).lit();
    }

    /** Des éclats qui se rassemblent en un point. */
    protected final void gather(Look look, Vec3 at, double size) {
        for (int i = 0; i < 2; i++) {
            Vec3 away = anywhere(-0.6).scale(between(0.6, 1.1) * size);
            Bit bit = look.shines() ? puff(look, at.add(away), 7).size(0.34 * size, 0.1 * size) : shard(look, at.add(away), 7).size(0.16 * size, 0.08 * size);
            add(bit.speed(away.scale(-1 / 7.5)));
        }
    }

    /** Des éclats qui volent, puis retombent au sol. */
    protected final void scatter(Look look, Vec3 at, int count, double speed, double size) {
        double floor = ground(at).y + 0.05;
        for (int i = 0; i < count; i++) {
            add(shard(look, at, random.nextInt(14, 28)).speed(anywhere(0).scale(between(0.4, 1) * speed))
                    .fall(look.light() ? 0.012 : 0.035, look.light() ? 0.92 : 0.97).floor(floor).size(size, size * 0.4));
        }
    }

    /** Un choc complet : éclair, éclats, nuage, trace au sol et recul de la cible. {@code force} vaut 1 pour une attaque ordinaire. */
    protected final void impact(Look look, Vec3 at, double force) {
        double size = power * force;
        Vec3 ground = ground(at);
        burst(at, look.glow, size);
        Shake.at(at, 0.6 * force);
        knock(Math.min(0.2 * force, 0.4) * Math.min(1, target.getBbWidth() + 0.3));
        scatter(look, at, (int) (7 + 5 * force), 0.2 * size, (look.light() ? 0.32 : 0.13) * power);
        for (int i = 0; i < 4 + 4 * force; i++) {
            add(puff(look, at.add(anywhere(-1).scale(0.2 * size)), random.nextInt(9, 17)).speed(anywhere(-0.2).scale(between(0.06, 0.14) * size)).fall(-0.002, 0.87).size(0.5 * size, look.shines() ? 0.15 : 0.95 * size));
        }
        for (int i = 0; i < 2 + 2 * force; i++) {
            add(smoke(look, at.add(anywhere(-0.5).scale(0.3 * size)), random.nextInt(16, 28)).speed(new Vec3(0, between(0.02, 0.05), 0)).fall(-0.001, 0.95).size(0.45 * size, 1.1 * size));
        }
        // Il faut un gros choc pour fendre le sol
        if (look.mark != null && force >= (look.mark == Ink.CRACK ? 1.5 : 1.2)) {
            add(new Mark(level, look.mark, look.embers, ground, (hit ? target.getBbWidth() * 0.6 : 0.3) + 0.7 * size, 4, 90));
        }
    }

    /** Un rond de flammes posées au sol. */
    protected final void fires(Ink ink, Vec3 ground, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + between(-0.25, 0.25);
            Vec3 spot = ground.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            add(Bit.fire(ink, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z), random.nextInt(24, 44), random).size(between(0.5, 0.95) * power, 0.3 * power));
        }
    }

    /** Un rond de pics de glace qui sortent du sol, penchés vers l'extérieur. */
    protected final void spikes(Vec3 ground, double radius, int count, double height) {
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + between(-0.25, 0.25);
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 spot = ground.add(out.scale(radius));
            Vec3 way = out.scale(between(0.2, 0.6)).add(0, 1, 0).scale(height * between(0.6, 1.2));
            add(Bit.spike(Ink.CRYSTAL, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) - 0.05, spot.z), way, random.nextInt(22, 34), random).lit());
        }
    }

    /** Une aura de flammes de couleur autour de l'attaquant. Elle le suit partout. */
    protected final void aura(Brush brush, int rgb, double shown, float time) {
        Vec3 feet = shown(attacker, 0, brush);
        for (int i = 0; i < 10 && shown > 0; i++) {
            double angle = Math.PI * 2 * i / 10 + i % 2 * 0.3;
            double rise = (time * 1.3 + i * 0.37) % 1;
            double far = Math.max(attacker.getBbWidth(), 0.5) * (0.65 - 0.25 * rise);
            double size = girth(attacker) * (0.8 + 0.25 * (i % 3)) * Math.sin(Math.PI * (0.1 + 0.9 * rise)) * shown;
            Vec3 base = feet.add(Math.cos(angle) * far, 0.75 * rise * attacker.getBbHeight(), Math.sin(angle) * far);
            brush.bright().color(rgb, 0.8 * shown).crossed(Ink.AURA, (int) (time * 14) + i, base, base.add(0, size, 0), size * 0.8, angle);
        }
    }

    /** De la poussière soulevée tout autour d'un point du sol. */
    protected final void dust(Vec3 ground, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + between(-0.2, 0.2);
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            add(smoke(Look.NORMAL, ground.add(out.scale(radius * 0.6)).add(0, 0.12, 0), random.nextInt(10, 18)).speed(out.scale(0.09 * radius)).fall(-0.001, 0.85).size(0.3 * power, 0.7 * power));
        }
    }

    // Pour les attaques très puissantes et les attaques signature

    /** Le monde prend une teinte, ou s'assombrit. Seule la cible principale le fait. */
    protected final void dim(Brush brush, int rgb, double alpha) {
        if (lead) {
            brush.veil(rgb, alpha);
        }
    }

    /** Un éclair sur tout l'écran. Rien si le joueur a demandé à Minecraft de cacher les éclairs. */
    protected final void flash(Brush brush, int rgb, double alpha) {
        if (lead && !Minecraft.getInstance().options.hideLightningFlash().get()) {
            brush.veil(rgb, alpha);
        }
    }

    /** Une onde de choc qui balaie le sol. {@code done} va de 0 à 1. */
    protected final void shockwave(Brush brush, Vec3 ground, double done, double reach, int rgb) {
        if (done > 0 && done < 1) {
            double far = reach * ease(0.25 + 0.75 * done);
            brush.bright().color(rgb, 0.9 * (1 - done)).band(Ink.HALO, ground.add(0, 0.05, 0), far, far * 1.06, 0.5 * power * (1 - 0.5 * done), 10, 0);
        }
    }

    /** Des fissures qui partent d'un point du sol en suivant le terrain. Elles se dessinent avec {@link #glowCracks}. */
    protected final List<Vec3[]> cracks(Vec3 ground, int count, double length) {
        List<Vec3[]> all = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            double angle = Math.PI * 2 * k / count + between(-0.3, 0.3);
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 across = new Vec3(-way.z, 0, way.x);
            double far = length * between(0.6, 1.1);
            Vec3[] path = new Vec3[7];
            for (int i = 0; i < path.length; i++) {
                Vec3 at = ground.add(way.scale(far * i / (path.length - 1))).add(across.scale(i == 0 ? 0 : between(-0.12, 0.12) * length));
                path[i] = new Vec3(at.x, groundBelow(level, at.add(0, 1, 0)) + 0.04, at.z);
            }
            all.add(path);
        }
        return all;
    }

    /** Les fissures brillent. {@code grown} : jusqu'où elles sont allées, de 0 à 1. */
    protected static void glowCracks(Brush brush, List<Vec3[]> cracks, double grown, double shown, int rgb, double width) {
        if (shown <= 0.01) {
            return;
        }
        for (Vec3[] crack : cracks) {
            Vec3[] path = java.util.Arrays.copyOf(crack, Math.max(2, (int) Math.ceil(crack.length * Math.min(1, grown))));
            double[] wide = new double[path.length];
            double[] thin = new double[path.length];
            for (int i = 0; i < path.length; i++) {
                wide[i] = width * (1 - 0.6 * i / path.length);
                thin[i] = wide[i] * 0.35;
            }
            brush.bright().color(rgb, 0.55 * shown).tube(Ink.HALO, path, wide, 6, 1, 0);
            brush.color(0xFFFFFF, 0.9 * shown).tube(Ink.HALO, path, thin, 5, 1, 0);
        }
    }

    /** Le sol éclate : des pierres volent puis retombent. */
    protected final void debris(Vec3 ground, int count, double speed) {
        for (int i = 0; i < count; i++) {
            add(Bit.cube(Ink.ROCK_CUBE, ground.add(anywhere(0).scale(0.4)), random.nextInt(22, 38), random).speed(anywhere(0.35).scale(between(0.4, 1) * speed))
                    .fall(0.035, 0.97).floor(ground.y + 0.05).lit().size(between(0.12, 0.26) * power, 0.08));
        }
    }

    /** L'éclair et l'anneau d'un choc. */
    protected final void burst(Vec3 at, int rgb, double size) {
        add(Bit.sprite(Ink.FLASH, at, 5, random).color(rgb, 1).size(size * 1.3, size * 0.5));
        add(Bit.sprite(Ink.GLOW, at, 7, random).color(rgb, 0.9).size(size * 1.6, size * 2));
        add(Bit.sprite(Ink.RING, at, 8, random).color(rgb, 0.9).size(size * 0.4, size * 2));
    }

    /** La puissance Z : pendant l'élan, une aura dorée monte de l'attaquant, avec un anneau de lumière à ses pieds. */
    protected final void zPower(Brush brush, float time) {
        double lit = pulse(time, 0.1, 0.3, charge + 0.15, 0.25);
        if (lit <= 0) {
            return;
        }
        aura(brush, 0xFFC830, lit, time);
        double wide = girth(attacker) * (1.2 + 0.15 * Math.sin(time * 8));
        brush.bright().color(0xFFE070, 0.7 * lit).band(Ink.HALO, shown(attacker, 0, brush).add(0, 0.05, 0), wide, wide * 1.15, 0.6 * breath, 8, time * 2);
        brush.color(0xFFF4C0, 0.45 * lit).sprite(Ink.GLOW, 0, shown(attacker, 0.5, brush), 2.4 * girth(attacker) * lit, 0);
    }

    /**
     * Le final d'une attaque puissante : le monde prend une teinte, puis au choc un flash, deux ondes
     * et des fissures qui brillent. Créer avec les couleurs, appeler {@link #strike} au choc et {@link #draw} dans draw.
     */
    protected final class Finale {
        private final int sky;
        private final int glow;
        private final int pale;
        private List<Vec3[]> lines = List.of();
        private Vec3 ground;
        private float at = -1;

        /** {@code sky} : la teinte du monde ; {@code glow} : la lueur des fissures ; {@code pale} : le flash. */
        protected Finale(int sky, int glow, int pale) {
            this.sky = sky;
            this.glow = glow;
            this.pale = pale;
        }

        /** Le choc : le sol se fend, tremble, et des pierres volent si {@code stones} est plus grand que 0. */
        protected void strike(Vec3 spot, float time, int stones) {
            if (at >= 0) {
                return;
            }
            at = time;
            ground = ground(spot);
            lines = cracks(ground, 9, 2.4 * power);
            Shake.at(spot, 1.5);
            Voice.close("boom", spot, 1, (float) Mth.clamp(1.15 - 0.15 * power, 0.75, 1));
            if (stones > 0) {
                debris(ground, stones, 0.32 * power);
            }
        }

        protected void draw(Brush brush, float time) {
            float since = at < 0 ? -1 : time - at;
            double boom = since < 0 ? 0 : pulse(since, -0.02, 0.03, 0.3, 0.2);
            dim(brush, sky, 0.45 * pulse(time, 0.1, 0.5, end(), 0.5) * (1 - 0.4 * boom));
            flash(brush, pale, 0.25 * boom);
            if (since >= 0) {
                shockwave(brush, ground, since / 0.5, 4.2 * power, pale);
                shockwave(brush, ground, (since - 0.12) / 0.6, 5 * power, glow);
                glowCracks(brush, lines, since / 0.22, pulse(since, 0, 0.05, end() - at - 0.1F, 0.5), glow, 0.2 * power);
            }
        }
    }
}
