package fr.cobblecopains.client.attack;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import fr.cobblecopains.attack.BattleWeather;
import fr.cobblecopains.attack.SkyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La météo et le champ des combats, tant qu'ils durent. Le serveur les envoie chaque demi-seconde ({@link SkyPayload}) à ceux qui se battent
 * et aux spectateurs proches. La pluie, le soleil, le sable ou la neige couvrent {@link BattleWeather#SEEN} blocs autour du combat ;
 * un champ couvre le terrain entre les Pokémon. Quand on est dedans, le brouillard et la teinte du monde changent aussi,
 * sauf si plusieurs météos se mêlent autour de nous : on n'en montre alors aucune.
 */
public final class Weather {
    private static final double REACH = BattleWeather.SEEN;
    /** Ticks sans nouvelles du serveur avant que tout s'efface : le combat est fini, ou on s'en est éloigné. */
    private static final int SILENCE = 30;
    /** La hauteur des nuages au-dessus du combat. */
    private static final double CLOUDS = 9;
    private static final Map<UUID, Zone> ZONES = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private Weather() { }

    /** Les météos de Showdown, par famille. */
    enum Sky {
        NONE, SUN, RAIN, SAND, SNOW, WIND;

        static Sky of(String id) {
            if (id.contains("sun") || id.contains("desolate")) {
                return SUN;
            }
            if (id.contains("rain") || id.contains("primordial")) {
                return RAIN;
            }
            if (id.contains("sand")) {
                return SAND;
            }
            if (id.contains("snow") || id.contains("hail")) {
                return SNOW;
            }
            return id.contains("delta") || id.contains("wind") ? WIND : NONE;
        }
    }

    /** Les champs, avec leur couleur et leur couleur pâle. */
    enum Field {
        NONE(0, 0), ELECTRIC(0xFFE040, 0xFFF4A8), GRASSY(0x7CE050, 0xD8F8B8), MISTY(0xFF8CD8, 0xFFD4F2), PSYCHIC(0xB060F0, 0xF0C8FF);

        final int color;
        final int pale;

        Field(int color, int pale) {
            this.color = color;
            this.pale = pale;
        }

        static Field of(String id) {
            if (id.contains("electric")) {
                return ELECTRIC;
            }
            if (id.contains("grass")) {
                return GRASSY;
            }
            if (id.contains("mist")) {
                return MISTY;
            }
            return id.contains("psychic") ? PSYCHIC : NONE;
        }
    }

    public static void show(SkyPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            ZONES.computeIfAbsent(payload.battle(), id -> new Zone(level, payload.center())).hear(payload);
        }
    }

    static void clear() {
        ZONES.clear();
    }

    static boolean empty() {
        return ZONES.isEmpty();
    }

    static void tick() {
        ZONES.values().removeIf(zone -> !zone.tick());
    }

    static void draw(Brush brush) {
        Vec3 camera = camera();
        Zone air = air(camera);
        if (air != null) {
            // Le monde se teinte : plus sombre sous la pluie, orange brûlant au soleil, ocre dans le sable
            double shown = air.air(camera);
            switch (air.sky) {
                case SUN -> brush.veil(air.heavy() ? 0xFF8030 : 0xFFA040, (air.heavy() ? 0.24 : 0.17) * shown);
                case RAIN -> brush.veil(0x1A222E, (air.heavy() ? 0.28 : 0.2) * shown);
                case SAND -> brush.veil(0xC08848, 0.16 * shown);
                case SNOW -> brush.veil(0xE8F2FF, 0.12 * shown);
                case WIND -> brush.veil(0xD0F0E0, 0.06 * shown);
                default -> { }
            }
            double flash = air.flash(brush.partialTick);
            if (flash > 0) {
                // L'éclair illumine tout
                brush.veil(0xEEF4FF, 0.45 * flash * shown);
            }
        }
        ZONES.values().forEach(zone -> zone.draw(brush));
    }

    /** Le brouillard se rapproche dans le sable, la neige et la pluie, et la chaleur trouble le lointain. */
    static void fog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        Zone air = air(camera);
        if (air == null) {
            return;
        }
        float far = switch (air.sky) {
            case SAND -> 30;
            case SNOW -> 42;
            // La chaleur trouble le lointain
            case SUN -> air.heavy() ? 56 : 80;
            case RAIN -> air.heavy() ? 32 : 52;
            default -> -1;
        };
        double shown = air.air(camera);
        if (far < 0 || shown <= 0 || far >= event.getFarPlaneDistance()) {
            return;
        }
        float now = Mth.lerp((float) shown, event.getFarPlaneDistance(), far);
        event.setFarPlaneDistance(now);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), now * (air.sky == Sky.SAND ? 0.05F : 0.25F)));
        event.setCanceled(true);
    }

    /** Et il prend la couleur du temps qu'il fait. */
    static void fogColor(ViewportEvent.ComputeFogColor event) {
        Vec3 camera = event.getCamera().getPosition();
        Zone air = air(camera);
        if (air == null) {
            return;
        }
        int rgb;
        double strength;
        switch (air.sky) {
            case SUN -> { rgb = 0xFFC48A; strength = 0.5; }
            case RAIN -> { rgb = 0x5A6472; strength = 0.7; }
            case SAND -> { rgb = 0xC9A46A; strength = 0.85; }
            case SNOW -> { rgb = 0xDCE6F0; strength = 0.6; }
            case WIND -> { rgb = 0xC8E8E0; strength = 0.2; }
            default -> { return; }
        }
        float k = (float) (strength * air.air(camera));
        event.setRed(Mth.lerp(k, event.getRed(), (rgb >> 16 & 0xFF) / 255F));
        event.setGreen(Mth.lerp(k, event.getGreen(), (rgb >> 8 & 0xFF) / 255F));
        event.setBlue(Mth.lerp(k, event.getBlue(), (rgb & 0xFF) / 255F));
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /**
     * La zone qui donne son ciel : celle de notre combat si on se bat, sinon celle où l'on se tient.
     * Aucune si plusieurs météos différentes nous entourent.
     */
    private static Zone air(Vec3 camera) {
        ClientBattle battle = CobblemonClient.INSTANCE.getBattle();
        if (battle != null) {
            Zone mine = ZONES.get(battle.getBattleId());
            if (mine != null && mine.sky != Sky.NONE) {
                return mine;
            }
        }
        Zone found = null;
        for (Zone zone : ZONES.values()) {
            if (zone.sky == Sky.NONE || zone.inside(camera) <= 0) {
                continue;
            }
            if (found != null && !found.skyName.equals(zone.skyName)) {
                return null;
            }
            if (found == null || zone.inside(camera) > found.inside(camera)) {
                found = zone;
            }
        }
        return found;
    }

    /** Selon le réglage « Particules » de Minecraft. */
    private static double density() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.55;
            case MINIMAL -> 0.25;
        };
    }

    /** Un nombre de morceaux à faire naître : la partie après la virgule devient une chance. */
    private static int count(double n) {
        int whole = (int) n;
        return whole + (RANDOM.nextDouble() < n - whole ? 1 : 0);
    }

    private static double between(double min, double max) {
        return Mth.lerp(RANDOM.nextDouble(), min, max);
    }

    /** Le dessus d'une colonne du sol, et si le ciel la voit. */
    private record Column(int x, int z, double top, boolean open) { }

    /** Une goutte qui touche le sol : un petit rond s'y ouvre. */
    private record Ripple(Vec3 at, int born) { }

    private static final class Zone {
        private final ClientLevel level;
        private Vec3 goal;
        private Vec3 center;
        private double spread = 3;
        private int age;
        private int heard;
        /** D'où vient le vent : le même pour tout le combat. */
        private final double wind = RANDOM.nextDouble() * Math.PI * 2;

        private Sky sky = Sky.NONE;
        /** Le nom donné par Showdown : une Terre Finale ou une Mer Primaire tapent plus fort. */
        private String skyName = "";
        private String skyGoal = "";
        private double skyShown;
        private boolean skyLeaving;

        private Field field = Field.NONE;
        private Field fieldGoal = Field.NONE;
        private double fieldShown;
        private boolean fieldLeaving;

        private final List<Bit> bits = new ArrayList<>();
        private final List<Mark> marks = new ArrayList<>();
        private final List<Ripple> ripples = new ArrayList<>();
        /** Le sable ou la neige qui recouvre le sol. */
        private Spread cover;
        /** Les pétales ou l'améthyste du champ. */
        private Spread carpet;
        /** L'herbe du Champ Herbu. */
        private Garden garden;
        /** Les buissons morts du grand soleil. */
        private Garden withered;
        /** Les bouches de lave du grand soleil : elles rougeoient et fument. */
        private List<Vec3> vents = List.of();
        /** Le dernier éclair de l'orage : quand, où, et sa forme. */
        private int boltAge = -100;
        private Vec3 boltFoot;
        private long boltSeed;
        private int nextBolt = 30;
        /** Quand une météo légendaire s'ouvre d'un coup d'éclat. */
        private int opening = -1;
        /** Le tourbillon de poussière de la tempête de sable. */
        private Vec3 devil;
        private int devilBorn;
        /** Les grêlons qui vont toucher le sol. */
        private final List<Ripple> hits = new ArrayList<>();

        private final Map<Long, Column> columns = new HashMap<>();
        private final Map<Double, List<Column>> discs = new HashMap<>();
        private Vec3 columnsAt;

        Zone(ClientLevel level, Vec3 center) {
            this.level = level;
            this.goal = center;
            this.center = center;
        }

        void hear(SkyPayload payload) {
            heard = age;
            goal = payload.center();
            spread = payload.spread();
            skyGoal = Sky.of(payload.weather()) == Sky.NONE ? "" : payload.weather();
            fieldGoal = Field.of(payload.terrain());
        }

        /** Une Terre Finale, une Mer Primaire, un Courant-Noir, ou la météo de Kyogre, Groudon ou Rayquaza : plus large et bien plus violente. */
        boolean heavy() {
            return skyName.contains("desolate") || skyName.contains("primordial") || skyName.contains("legend") || skyName.contains("delta");
        }

        /** Jusqu'où va la météo. */
        private double reach() {
            return heavy() ? BattleWeather.LEGEND : REACH;
        }

        /** L'éclair : un flash qui retombe, puis un second coup juste après. */
        double flash(float partial) {
            float since = age + partial - boltAge;
            if (since < 0 || since > 8) {
                return 0;
            }
            return since < 2 ? 1 - since / 4 : since < 3 ? 0.15 : 0.8 * (1 - (since - 3) / 5);
        }

        /** Les rafales : le vent forcit d'un coup toutes les trois secondes et demie, puis retombe. */
        private double gust() {
            double phase = (age % 70) / 70.0;
            return phase < 0.25 ? Math.sin(phase / 0.25 * Math.PI) : 0;
        }

        private float time(float partial) {
            return (age + partial) / 20F;
        }

        /** De 1 dans la zone à 0 quatre blocs plus loin. */
        double inside(Vec3 camera) {
            double far = Math.hypot(camera.x - center.x, camera.z - center.z);
            return 1 - Attack.ease((far - reach()) / 4);
        }

        /** Combien le ciel de cette zone se voit de là. */
        double air(Vec3 camera) {
            return Attack.ease(skyShown) * inside(camera);
        }

        /** Le terrain entre les Pokémon, et bien au-delà. */
        private double fieldRadius() {
            return Math.round(Mth.clamp(spread + 5, 8.5, 10) * 2) / 2.0;
        }

        /** Plus le champ est grand, plus il y a de morceaux. */
        private double area() {
            double radius = fieldRadius();
            return radius * radius / 36;
        }

        boolean tick() {
            age++;
            if (age - heard > SILENCE) {
                skyGoal = "";
                fieldGoal = Field.NONE;
            }
            center = center.lerp(goal, 0.1);
            if (columnsAt == null || columnsAt.distanceTo(goal) > 2) {
                columns.clear();
                discs.clear();
                columnsAt = goal;
            }
            float now = time(0);
            // L'ancienne météo s'efface avant que la nouvelle arrive
            if (!skyName.equals(skyGoal)) {
                if (!skyLeaving) {
                    skyLeaving = true;
                    if (cover != null) {
                        cover.end(now);
                    }
                    if (withered != null) {
                        withered.end(now);
                    }
                }
                skyShown = Math.max(0, skyShown - 0.05);
                if (skyShown == 0) {
                    skyLeaving = false;
                    skyName = skyGoal;
                    sky = Sky.of(skyName);
                    cover = null;
                    withered = null;
                    beginSky(now);
                }
            } else if (sky != Sky.NONE) {
                skyShown = Math.min(1, skyShown + 1 / 30.0);
            }
            if (field != fieldGoal) {
                if (!fieldLeaving) {
                    fieldLeaving = true;
                    if (carpet != null) {
                        carpet.end(now);
                    }
                    if (garden != null) {
                        garden.end(now);
                    }
                }
                fieldShown = Math.max(0, fieldShown - 0.05);
                if (fieldShown == 0) {
                    fieldLeaving = false;
                    field = fieldGoal;
                    carpet = null;
                    garden = null;
                    beginField(now);
                }
            } else if (field != Field.NONE) {
                fieldShown = Math.min(1, fieldShown + 1 / 30.0);
            }
            bits.removeIf(bit -> !bit.tick());
            marks.removeIf(mark -> !mark.tick());
            splash();
            shatter();
            double density = density();
            if (sky != Sky.NONE && skyShown > 0) {
                // Une zone plus large reçoit plus de morceaux, pour rester aussi dense
                double wider = reach() / REACH;
                weather(density * skyShown * wider * wider);
            }
            if (field != Field.NONE && fieldShown > 0) {
                terrain(density * fieldShown);
            }
            boolean quiet = sky == Sky.NONE && skyGoal.isEmpty() && field == Field.NONE && fieldGoal == Field.NONE;
            return !quiet || !bits.isEmpty() || !marks.isEmpty() || !ripples.isEmpty() || age - heard < SILENCE + 30;
        }

        // ---- Le sol ----

        /** Le dessus du sol à cet endroit, gardé en mémoire : l'eau compte comme un sol. */
        private Column column(double x, double z) {
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            return columns.computeIfAbsent(BlockPos.asLong(bx, 0, bz), key -> {
                Vec3 from = new Vec3(bx + 0.5, goal.y + 5, bz + 0.5);
                BlockHitResult found = level.clip(new ClipContext(from, from.subtract(0, 10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
                double top = found.getType() == HitResult.Type.MISS ? goal.y : found.getLocation().y;
                return new Column(bx, bz, top, level.canSeeSky(BlockPos.containing(bx + 0.5, top + 0.5, bz + 0.5)));
            });
        }

        private Vec3 ground(double x, double z) {
            return new Vec3(x, column(x, z).top, z);
        }

        /** Le milieu du combat, posé au sol. */
        private Vec3 middle() {
            return ground(center.x, center.z);
        }

        /** Un point du sol au hasard dans le rayon, ou null s'il est trop haut ou trop bas (ou sous un toit, si {@code open}). */
        private Vec3 spot(double radius, boolean open) {
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double far = radius * Math.sqrt(RANDOM.nextDouble());
            double x = center.x + Math.cos(angle) * far;
            double z = center.z + Math.sin(angle) * far;
            Column found = column(x, z);
            if (Math.abs(found.top - goal.y) > 4 || open && !found.open) {
                return null;
            }
            return new Vec3(x, found.top, z);
        }

        /** Les colonnes du sol dans ce rayon, à peu près à la hauteur du combat. */
        private List<Column> disc(double radius) {
            return discs.computeIfAbsent(radius, r -> {
                List<Column> found = new ArrayList<>();
                for (int x = Mth.floor(goal.x - r); x <= Mth.floor(goal.x + r); x++) {
                    for (int z = Mth.floor(goal.z - r); z <= Mth.floor(goal.z + r); z++) {
                        double dx = x + 0.5 - goal.x;
                        double dz = z + 0.5 - goal.z;
                        Column column = column(x + 0.5, z + 0.5);
                        if (dx * dx + dz * dz <= r * r && Math.abs(column.top - goal.y) < 2.5) {
                            found.add(column);
                        }
                    }
                }
                return found;
            });
        }

        /** D'où souffle le vent, à plat. */
        private Vec3 way() {
            return new Vec3(Math.cos(wind), 0, Math.sin(wind));
        }

        // ---- Le début et la fin ----

        private void beginSky(float now) {
            Vec3 middle = middle();
            // Un éclair (ou une éruption) peu après le début
            opening = age + 15;
            nextBolt = age + 15;
            if (sky == Sky.SUN) {
                // Le sol cuit comme au pied d'un volcan : magma, pierre noire, terre sèche, et l'herbe meurt
                cover = new Spread(level, RANDOM, middle, reach() * 0.7, new BlockState[]{Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(),
                        Blocks.COARSE_DIRT.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState()}, now + 0.5F, 1.0E6F, 0.14).thin(RANDOM, heavy() ? 0.55 : 0.35);
                withered = new Garden();
                withered.sprout(level, RANDOM, middle, 1, reach() * 0.7, heavy() ? 10 : 6, new BlockState[]{Blocks.DEAD_BUSH.defaultBlockState()}, 0.8, now + 0.8F, 1.5F, 1.0E6F);
                List<Vec3> found = new ArrayList<>();
                for (int i = 0; i < (heavy() ? 7 : 3) * 4 && found.size() < (heavy() ? 7 : 3); i++) {
                    Vec3 spot = spot(reach() * 0.75, false);
                    if (spot != null && spot.distanceTo(middle) > 2.5) {
                        found.add(spot);
                    }
                }
                vents = found;
            } else if (sky == Sky.SAND) {
                // Le sable recouvre peu à peu le sol, en partant du milieu
                cover = new Spread(level, RANDOM, middle, reach() * 0.6, new BlockState[]{Blocks.SAND.defaultBlockState(), Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState()},
                        now + 0.4F, 1.0E6F, 0.12).thin(RANDOM, 0.4);
            } else if (sky == Sky.SNOW) {
                // La neige tient : une couche, parfois deux
                BlockState layer = Blocks.SNOW.defaultBlockState();
                cover = new Spread(level, RANDOM, middle, reach() * 0.6, new BlockState[]{layer, layer, layer.setValue(SnowLayerBlock.LAYERS, 2)}, now + 0.6F, 1.0E6F, 0.15)
                        .thin(RANDOM, 0.55).above();
            }
        }

        private void beginField(float now) {
            Vec3 middle = middle();
            double radius = fieldRadius();
            switch (field) {
                // Herbes et fleurs poussent sur tout le terrain
                case GRASSY -> {
                    garden = new Garden();
                    garden.sprout(level, RANDOM, middle, 0.4, radius, (int) (radius * radius * 0.9), Garden.MEADOW, 0.95, now, 1.6F, 1.0E6F);
                }
                // Des pétales roses se posent
                case MISTY -> carpet = new Spread(level, RANDOM, middle, radius, Spread.petals(), now, 1.0E6F, 0.1).thin(RANDOM, 0.3).above();
                // Le sol se change par endroits en améthyste
                case PSYCHIC -> carpet = new Spread(level, RANDOM, middle, radius, new BlockState[]{Blocks.AMETHYST_BLOCK.defaultBlockState()}, now, 1.0E6F, 0.1).thin(RANDOM, 0.15);
                default -> { }
            }
        }

        // ---- Ce qui naît à chaque tick ----

        private void weather(double n) {
            Vec3 way = way();
            boolean near = inside(camera()) > 0;
            switch (sky) {
                case RAIN -> {
                    double gust = gust();
                    Vec3 drift = way.scale((heavy() ? 0.3 : 0.2) * (1 + 0.6 * gust));
                    for (int i = count(n * (heavy() ? 70 : 48) * (1 + 0.5 * gust)); i > 0; i--) {
                        Vec3 ground = spot(reach(), true);
                        if (ground == null) {
                            continue;
                        }
                        // Une averse battante : chaque goutte tombe vite, penchée par le vent, juste là où elle touchera le sol
                        double height = between(7, 10);
                        int life = (int) (height / 1.3);
                        Vec3 top = ground.subtract(drift.scale(life)).add(0, height, 0);
                        bits.add(Bit.sprite(Ink.RAIN, top, life, RANDOM).speed(new Vec3(drift.x, -1.3, drift.z)).color(0xD0DCEA, 0.8).lit().size(0.6, 0.6));
                        ripples.add(new Ripple(ground.add(0, 0.02, 0), age + life));
                    }
                    Vec3 eye = camera();
                    for (int i = count(n * 2 * (1 + 2 * gust)); i > 0; i--) {
                        // Des rafales de bruine balaient le terrain, jamais sous le nez de la caméra
                        Vec3 ground = spot(reach(), false);
                        if (ground != null && ground.distanceToSqr(eye.x, ground.y, eye.z) > 20) {
                            bits.add(Bit.sprite(Ink.PUFF, ground.subtract(way.scale(2)).add(0, between(0.2, 1.6), 0), RANDOM.nextInt(22, 32), RANDOM).speed(way.scale(between(0.22, 0.34)))
                                    .color(0xB4C2D2, 0.2).lit().size(1, 2.8));
                        }
                    }
                    if (age % (heavy() ? 6 : 12) == 0 && marks.size() < (heavy() ? 26 : 14)) {
                        // Des flaques se forment, puis sèchent quand la pluie s'arrête ; sous Kyogre, le sol est inondé
                        Vec3 ground = spot(reach() * 0.8, true);
                        if (ground != null) {
                            marks.add(new Mark(level, Ink.PUDDLE, null, ground, heavy() ? between(1.2, 2.6) : between(0.8, 1.9), 30, 360));
                        }
                    }
                    if (heavy() && age % 8 == 0) {
                        // Des gerbes d'eau jaillissent du sol inondé
                        Vec3 ground = spot(reach() * 0.85, false);
                        if (ground != null && ground.distanceToSqr(eye.x, ground.y, eye.z) > 25) {
                            for (int k = 0; k < 10; k++) {
                                bits.add(Bit.cube(Ink.WATER_CUBE, ground.add(0, 0.1, 0), 26, RANDOM).speed(new Vec3(between(-0.06, 0.06), between(0.3, 0.5), between(-0.06, 0.06)))
                                        .fall(0.04, 0.98).floor(ground.y + 0.02).size(between(0.1, 0.16), 0.08));
                            }
                            bits.add(Bit.sprite(Ink.PUFF, ground.add(0, 0.5, 0), 24, RANDOM).speed(new Vec3(0, 0.12, 0)).color(0xE8F4FF, 0.55).lit().size(0.8, 2.6));
                            if (near) {
                                level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 0.4F * (float) skyShown, (float) between(0.7, 0.9), false);
                            }
                        }
                    }
                    if (age >= nextBolt && column(center.x, center.z).open) {
                        strike();
                    }
                    clouds(n * 1.4, heavy() ? 0x2E343C : 0x424A54, heavy() ? 0x3E4650 : 0x5A6470, 0.05);
                    if (near && age % 5 == 0) {
                        hum(SoundEvents.WEATHER_RAIN, (heavy() ? 0.34F : 0.26F) * (float) skyShown, 1);
                    }
                }
                case SUN -> {
                    double strong = heavy() ? 1.6 : 1;
                    for (int i = count(n * 2.5 * strong); i > 0; i--) {
                        // La chaleur ondule au-dessus du sol, comme des flammes sans feu
                        Vec3 ground = spot(reach(), false);
                        if (ground != null) {
                            bits.add(Bit.sprite(Ink.AURA, ground.add(0, between(-0.1, 0.3), 0), RANDOM.nextInt(24, 36), RANDOM).speed(new Vec3(0, between(0.01, 0.025), 0))
                                    .color(RANDOM.nextBoolean() ? 0xFF7020 : 0xFFA040, 0.22).size(between(1, 1.6), between(1.6, 2.2)));
                        }
                    }
                    for (int i = count(n * 3 * strong); i > 0; i--) {
                        // Des braises montent du sol brûlant
                        Vec3 ground = spot(reach() * 0.9, false);
                        if (ground != null) {
                            bits.add(Bit.cube(Ink.FIRE_CUBE, ground.add(0, 0.1, 0), RANDOM.nextInt(24, 40), RANDOM).speed(new Vec3(between(-0.015, 0.015), between(0.03, 0.07), between(-0.015, 0.015)))
                                    .size(between(0.05, 0.09), 0.02));
                        }
                    }
                    Vec3 eye = camera();
                    for (int i = count(n * 2); i > 0; i--) {
                        // De fines cendres tombent doucement, jamais sous le nez de la caméra
                        Vec3 ground = spot(reach(), false);
                        if (ground != null && ground.distanceToSqr(eye.x, ground.y, eye.z) > 16) {
                            bits.add(Bit.cube(Ink.DUST_CUBE, ground.add(0, between(2.5, 5), 0), RANDOM.nextInt(40, 60), RANDOM).speed(way.scale(0.02).add(between(-0.01, 0.01), -0.08, between(-0.01, 0.01)))
                                    .color(RANDOM.nextBoolean() ? 0x3E3834 : 0x5C544E, 1).lit().size(0.04, 0.03));
                        }
                    }
                    for (Vec3 vent : vents) {
                        // Chaque bouche de lave fume, crache des flammes et des gouttes de lave ; la fumée s'efface près de la caméra pour ne pas cacher le combat
                        double clear = Mth.clamp((Math.sqrt(vent.distanceToSqr(eye.x, vent.y, eye.z)) - 3) / 4, 0, 1);
                        if (clear > 0 && RANDOM.nextBoolean()) {
                            bits.add(Bit.sprite(Ink.PUFF, vent.add(between(-0.3, 0.3), 0.3, between(-0.3, 0.3)), RANDOM.nextInt(40, 54), RANDOM).speed(way.scale(0.015).add(0, between(0.05, 0.08), 0))
                                    .color(RANDOM.nextBoolean() ? 0x2E2A28 : 0x4E4642, 0.5 * clear).lit().size(0.6, 2.4));
                        }
                        if (RANDOM.nextInt(3) == 0) {
                            bits.add(Bit.fire(Ink.FLAME, vent.add(between(-0.5, 0.5), 0, between(-0.5, 0.5)), RANDOM.nextInt(14, 22), RANDOM).size(between(0.35, 0.6), 0.2));
                        }
                        if (RANDOM.nextInt(heavy() ? 10 : 16) == 0) {
                            for (int k = 0; k < 4; k++) {
                                bits.add(Bit.cube(Ink.MAGMA_CUBE, vent.add(0, 0.2, 0), 30, RANDOM).speed(new Vec3(between(-0.07, 0.07), between(0.22, 0.36), between(-0.07, 0.07)))
                                        .fall(0.035, 0.98).floor(vent.y + 0.05).size(between(0.1, 0.18), 0.08));
                            }
                            if (near) {
                                level.playLocalSound(vent.x, vent.y, vent.z, SoundEvents.LAVA_POP, SoundSource.WEATHER, 0.6F * (float) skyShown, (float) between(0.8, 1.1), false);
                            }
                        }
                    }
                    if (heavy()) {
                        // Sous Groudon, le sol brûle par endroits, et les bouches de lave entrent en éruption
                        for (int i = count(n * 0.6); i > 0; i--) {
                            Vec3 ground = spot(reach() * 0.8, false);
                            if (ground != null) {
                                bits.add(Bit.fire(Ink.FLAME, ground, RANDOM.nextInt(14, 22), RANDOM).size(between(0.4, 0.6), 0.15));
                            }
                        }
                        if (!vents.isEmpty() && (age == opening || age % 40 == 0)) {
                            if (age == opening) {
                                vents.forEach(this::erupt);
                            } else {
                                erupt(vents.get(RANDOM.nextInt(vents.size())));
                            }
                        }
                    }
                    if (age % 25 == 0 && marks.size() < (heavy() ? 10 : 8)) {
                        // La terre se fend, et la lave luit au fond des fissures
                        Vec3 ground = spot(reach() * 0.75, false);
                        if (ground != null) {
                            marks.add(RANDOM.nextBoolean() || heavy() ? new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, between(0.9, 1.6), 30, 400) : new Mark(level, Ink.CRACK, null, ground, between(0.9, 1.7), 30, 400));
                        }
                    }
                    if (near && age % 30 == 0) {
                        // Un crépitement sourd, et la lave qui gronde
                        Vec3 ear = camera().add(between(-3, 3), 0, between(-3, 3));
                        level.playLocalSound(ear.x, ear.y, ear.z, age % 90 == 0 ? SoundEvents.LAVA_AMBIENT : SoundEvents.FIRE_AMBIENT, SoundSource.WEATHER, 0.35F * (float) skyShown, (float) between(0.6, 0.8), false);
                    }
                }
                case SAND -> {
                    double gust = gust();
                    double push = 1 + 0.6 * gust;
                    Vec3 eye = camera();
                    for (int i = count(n * 26 * (1 + 1.5 * gust)); i > 0; i--) {
                        // Les grains filent en travers du combat, encore plus fort dans les rafales
                        Vec3 ground = spot(reach(), false);
                        if (ground == null) {
                            continue;
                        }
                        int life = RANDOM.nextInt(12, 20);
                        double speed = between(0.8, 1.25) * push;
                        Vec3 start = ground.subtract(way.scale(speed * life * 0.5)).add(0, between(0.1, 3.4), 0);
                        bits.add(Bit.cube(Ink.DUST_CUBE, start, life, RANDOM).speed(way.scale(speed).add(0, between(-0.03, 0.03), 0)).color(RANDOM.nextInt(3) == 0 ? 0xD4B070 : 0xE8CC88, 1).lit().size(0.07, 0.05));
                    }
                    for (int i = count(n * 4 * (1 + 1.5 * gust)); i > 0; i--) {
                        // Des nuages de poussière roulent au ras du sol ; ils s'effacent près de la caméra
                        Vec3 ground = spot(reach(), false);
                        if (ground == null) {
                            continue;
                        }
                        Vec3 at = ground.subtract(way.scale(3)).add(0, between(0.3, 2.8), 0);
                        double clear = Mth.clamp((Math.sqrt(at.distanceToSqr(eye.x, at.y, eye.z)) - 2.5) / 3, 0, 1);
                        if (clear > 0) {
                            bits.add(Bit.sprite(Ink.PUFF, at, RANDOM.nextInt(26, 38), RANDOM).speed(way.scale(between(0.3, 0.45) * push))
                                    .color(RANDOM.nextBoolean() ? 0xD8B878 : 0xC09858, 0.42 * clear).lit().size(1.2, 3.8));
                        }
                    }
                    for (int i = count(n * 1.2); i > 0; i--) {
                        // Des cailloux roulent et rebondissent, poussés par le vent
                        Vec3 ground = spot(reach(), false);
                        if (ground != null) {
                            bits.add(Bit.cube(Ink.DUST_CUBE, ground.subtract(way.scale(2)).add(0, 0.3, 0), 26, RANDOM).speed(way.scale(between(0.3, 0.5) * push).add(0, between(0.1, 0.2), 0))
                                    .fall(0.035, 0.99).floor(ground.y + 0.06).color(RANDOM.nextBoolean() ? 0x9A7A50 : 0xB89466, 1).lit().size(between(0.1, 0.16), 0.1));
                        }
                    }
                    devil();
                    if (near && gust > 0.5 && age % 3 == 0) {
                        // La rafale bouscule la caméra
                        Shake.at(eye, 0.35);
                    }
                    if (near && age % 5 == 0) {
                        // Un souffle sourd et continu
                        hum(SoundEvents.WEATHER_RAIN, 0.22F * (float) skyShown, 0.5F);
                    }
                    if (near && age % 70 == 0) {
                        Voice.common("flying.travel", eye.add(way.scale(-3)), 0.45F * (float) skyShown, 0.6F);
                    }
                }
                case SNOW -> {
                    boolean hail = skyName.contains("hail");
                    double gust = gust();
                    Vec3 eye = camera();
                    for (int i = count(n * 22 * (1 + gust)); i > 0; i--) {
                        // Le blizzard : des flocons qui filent en biais, poussés par le vent
                        Vec3 ground = spot(reach(), true);
                        if (ground == null) {
                            continue;
                        }
                        double height = between(4, 7);
                        double fall = between(0.12, 0.2);
                        int life = (int) (height / fall);
                        Vec3 drift = way.scale(0.14 * (1 + 0.8 * gust)).add(between(-0.02, 0.02), 0, between(-0.02, 0.02));
                        bits.add(Bit.cube(Ink.ICE_CUBE, ground.subtract(drift.scale(life)).add(0, height, 0), life, RANDOM).speed(new Vec3(drift.x, -fall, drift.z))
                                .color(0xFFFFFF, 1).lit().size(between(0.05, 0.08), 0.05));
                    }
                    for (int i = count(n * 3 * (1 + 2 * gust)); i > 0; i--) {
                        // De la poudreuse soulevée par les rafales, au ras du sol ; elle s'efface près de la caméra
                        Vec3 ground = spot(reach(), false);
                        if (ground == null) {
                            continue;
                        }
                        Vec3 at = ground.subtract(way.scale(2)).add(0, between(0.1, 1.4), 0);
                        double clear = Mth.clamp((Math.sqrt(at.distanceToSqr(eye.x, at.y, eye.z)) - 2.5) / 3, 0, 1);
                        if (clear > 0) {
                            bits.add(Bit.sprite(Ink.PUFF, at, RANDOM.nextInt(24, 34), RANDOM).speed(way.scale(between(0.25, 0.38))).color(0xF0F6FF, 0.35 * clear).lit().size(1, 3));
                        }
                    }
                    if (hail) {
                        for (int i = count(n * 9); i > 0; i--) {
                            // Grêle : des grêlons tombent dru et éclatent au sol
                            Vec3 ground = spot(reach(), true);
                            if (ground == null) {
                                continue;
                            }
                            double height = between(7, 9);
                            int life = (int) (height / 0.8);
                            Vec3 drift = way.scale(0.08);
                            bits.add(Bit.cube(Ink.ICE_CUBE, ground.subtract(drift.scale(life)).add(0, height, 0), life, RANDOM).speed(new Vec3(drift.x, -0.8, drift.z)).lit().size(between(0.1, 0.16), 0.1));
                            hits.add(new Ripple(ground.add(0, 0.05, 0), age + life));
                        }
                    }
                    if (age % 15 == 0 && marks.size() < 12) {
                        // Le givre prend au sol
                        Vec3 ground = spot(reach() * 0.8, false);
                        if (ground != null) {
                            marks.add(new Mark(level, Ink.FROST, null, ground, between(1, 2.2), 30, 400));
                        }
                    }
                    if (near && gust > 0.5 && age % 3 == 0) {
                        Shake.at(eye, 0.25);
                    }
                    if (near && age % 70 == 0) {
                        // Le vent hurle à chaque rafale
                        Voice.common("flying.travel", eye.add(way.scale(-3)), 0.4F * (float) skyShown, 0.55F);
                    }
                    clouds(n * 1.3, 0x9AA2AE, 0xC0C8D2, 0.05);
                }
                case WIND -> {
                    for (int i = count(n * 8); i > 0; i--) {
                        // Courant-Noir : des débris et des feuilles filent en tournant autour du combat
                        Vec3 ground = spot(reach(), false);
                        if (ground == null) {
                            continue;
                        }
                        Vec3 at = ground.add(0, between(0.3, 3.5), 0);
                        Bit bit = i % 3 == 0 ? Bit.flat(Ink.LEAF, at, 30, RANDOM).size(0.2, 0.15) : Bit.cube(Ink.DUST_CUBE, at, 26, RANDOM).color(0xC8D8D0, 1).lit().size(0.06, 0.04);
                        bits.add(bit.speed(way.scale(0.5)).whirl(center, 0.06));
                    }
                    if (near && age % 50 == 0) {
                        Voice.common("flying.travel", camera().add(way.scale(-3)), 0.4F * (float) skyShown, 0.9F);
                    }
                }
                default -> { }
            }
        }

        /** Un éclair tombe des nuages sur le terrain : flash, tonnerre, et le sol brûlé. */
        private void strike() {
            nextBolt = age + RANDOM.nextInt(heavy() ? 22 : 70, heavy() ? 60 : 160);
            Vec3 eye = camera();
            Vec3 ground = null;
            for (int k = 0; k < 6 && ground == null; k++) {
                Vec3 spot = spot(reach() * 0.85, true);
                if (spot != null && spot.distanceToSqr(eye.x, spot.y, eye.z) > 25) {
                    ground = spot;
                }
            }
            if (ground == null) {
                return;
            }
            boltAge = age;
            boltFoot = ground;
            boltSeed = RANDOM.nextLong();
            marks.add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, ground, between(1, 1.6), 4, 200));
            for (int k = 0; k < 10; k++) {
                // La terre saute
                bits.add(Bit.cube(Ink.DUST_CUBE, ground.add(0, 0.1, 0), 24, RANDOM).speed(new Vec3(between(-0.12, 0.12), between(0.2, 0.35), between(-0.12, 0.12)))
                        .fall(0.04, 0.97).floor(ground.y + 0.05).color(0x5A4A3A, 1).lit().size(0.1, 0.08));
            }
            for (int k = 0; k < 6; k++) {
                bits.add(Bit.sprite(Ink.GLOW, ground.add(between(-0.4, 0.4), 0.1, between(-0.4, 0.4)), 10, RANDOM).speed(new Vec3(between(-0.1, 0.1), between(0.1, 0.2), between(-0.1, 0.1)))
                        .fall(0.02, 0.95).color(0xE8F0FF, 1).size(0.3, 0.05));
            }
            bits.add(Bit.sprite(Ink.PUFF, ground.add(0, 0.4, 0), 30, RANDOM).speed(new Vec3(0, 0.05, 0)).color(0x5A5A60, 0.6).lit().size(0.8, 2.6));
            if (inside(eye) > 0) {
                level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 0.55F * (float) skyShown, (float) between(0.8, 1), false);
                level.playLocalSound(eye.x, eye.y, eye.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.35F * (float) skyShown, (float) between(0.8, 1), false);
                Shake.at(ground, 1.2);
            }
        }

        /** Une bouche de lave entre en éruption : une gerbe de lave, une colonne de feu, et le sol tremble. */
        private void erupt(Vec3 vent) {
            for (int k = 0; k < 18; k++) {
                bits.add(Bit.cube(Ink.MAGMA_CUBE, vent.add(0, 0.2, 0), 36, RANDOM).speed(new Vec3(between(-0.12, 0.12), between(0.4, 0.65), between(-0.12, 0.12)))
                        .fall(0.04, 0.98).floor(vent.y + 0.05).size(between(0.12, 0.22), 0.1));
            }
            for (int k = 0; k < 8; k++) {
                bits.add(Bit.fire(Ink.FLAME, vent.add(between(-0.4, 0.4), k * 0.35, between(-0.4, 0.4)), RANDOM.nextInt(12, 20), RANDOM).speed(new Vec3(0, 0.12, 0)).size(between(0.8, 1.2), 0.3));
            }
            for (int k = 0; k < 3; k++) {
                bits.add(Bit.sprite(Ink.PUFF, vent.add(0, 1 + k, 0), 50, RANDOM).speed(way().scale(0.02).add(0, 0.08, 0)).color(0x2E2A28, 0.6).lit().size(1.2, 4));
            }
            marks.add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, vent, between(1.5, 2.2), 6, 200));
            Vec3 eye = camera();
            if (inside(eye) > 0) {
                level.playLocalSound(vent.x, vent.y, vent.z, SoundEvents.FIRECHARGE_USE, SoundSource.WEATHER, 0.6F * (float) Math.max(skyShown, 0.5), 0.6F, false);
                level.playLocalSound(vent.x, vent.y, vent.z, SoundEvents.LAVA_POP, SoundSource.WEATHER, 0.8F * (float) Math.max(skyShown, 0.5), 0.7F, false);
                Shake.at(vent, 0.9);
            }
        }

        /** Un tourbillon de poussière traverse le terrain avec le vent, puis renaît de l'autre côté. */
        private void devil() {
            Vec3 way = way();
            if (devil == null || age - devilBorn > 200) {
                Vec3 side = new Vec3(-way.z, 0, way.x);
                devil = middle().subtract(way.scale(reach() * 0.8)).add(side.scale(between(-4, 4)));
                devilBorn = age;
            }
            devil = devil.add(way.scale(reach() * 1.6 / 200));
            double life = devilLife(0);
            Vec3 foot = ground(devil.x, devil.z);
            for (int i = 0; i < 6 * life; i++) {
                double height = between(0, 3.5);
                double radius = 0.25 + height * 0.28;
                double angle = between(0, Math.PI * 2);
                bits.add(Bit.cube(Ink.DUST_CUBE, foot.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius), 10, RANDOM).speed(new Vec3(0, 0.08, 0)).whirl(foot, 0.4)
                        .color(0xE0C488, 1).lit().size(0.07, 0.05));
            }
            if (RANDOM.nextBoolean()) {
                bits.add(Bit.sprite(Ink.PUFF, foot.add(0, between(0, 2.5), 0), 12, RANDOM).speed(new Vec3(0, 0.06, 0)).color(0xD8B878, 0.45 * life).lit().size(0.6, 1.8));
            }
        }

        /** Le tourbillon naît et meurt en douceur. */
        private double devilLife(float partial) {
            double since = age + partial - devilBorn;
            return Mth.clamp(Math.min(since, 200 - since) / 20, 0, 1);
        }

        /** Un plafond de nuages au-dessus du combat, s'il est à ciel ouvert. */
        private void clouds(double n, int dark, int light, double drift) {
            if (!column(center.x, center.z).open) {
                return;
            }
            for (int i = count(n * 1.2); i > 0; i--) {
                double angle = RANDOM.nextDouble() * Math.PI * 2;
                double far = reach() * 0.95 * Math.sqrt(RANDOM.nextDouble());
                Vec3 at = middle().add(Math.cos(angle) * far, CLOUDS + between(0, 1.5), Math.sin(angle) * far);
                bits.add(Bit.sprite(Ink.PUFF, at, RANDOM.nextInt(70, 90), RANDOM).speed(way().scale(drift)).color(RANDOM.nextBoolean() ? dark : light, 0.85).lit().size(1.5, 6.5));
            }
        }

        /** Un son de fond, joué près de nous. */
        private void hum(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
            Vec3 ear = camera();
            level.playLocalSound(ear.x, ear.y + 1, ear.z, sound, SoundSource.WEATHER, volume, pitch * (0.95F + 0.1F * RANDOM.nextFloat()), false);
        }

        /** Les gouttes qui touchent le sol éclaboussent un peu. */
        private void splash() {
            for (Ripple ripple : ripples) {
                if (ripple.born == age && RANDOM.nextInt(3) != 0) {
                    bits.add(Bit.sprite(Ink.PUFF, ripple.at.add(0, 0.05, 0), 6, RANDOM).speed(new Vec3(0, 0.03, 0)).color(0xE8F0FF, 0.5).lit().size(0.15, 0.4));
                    if (RANDOM.nextInt(3) == 0) {
                        // Des gouttelettes rebondissent
                        bits.add(Bit.cube(Ink.WATER_CUBE, ripple.at.add(0, 0.05, 0), 10, RANDOM).speed(new Vec3(between(-0.05, 0.05), between(0.1, 0.18), between(-0.05, 0.05)))
                                .fall(0.04, 0.96).floor(ripple.at.y).size(0.05, 0.03));
                    }
                }
            }
            ripples.removeIf(ripple -> age > ripple.born + 8);
        }

        /** Les grêlons éclatent en touchant le sol. */
        private void shatter() {
            boolean near = inside(camera()) > 0;
            for (Ripple hit : hits) {
                if (hit.born != age) {
                    continue;
                }
                for (int k = 0; k < 3; k++) {
                    bits.add(Bit.cube(Ink.ICE_CUBE, hit.at, 10, RANDOM).speed(new Vec3(between(-0.07, 0.07), between(0.08, 0.16), between(-0.07, 0.07))).fall(0.04, 0.96).floor(hit.at.y).lit().size(0.05, 0.03));
                }
                if (RANDOM.nextInt(4) == 0) {
                    bits.add(Bit.sprite(Ink.PUFF, hit.at, 8, RANDOM).color(0xF0F8FF, 0.5).lit().size(0.15, 0.4));
                }
                if (near && RANDOM.nextInt(14) == 0) {
                    level.playLocalSound(hit.at.x, hit.at.y, hit.at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.WEATHER, 0.3F * (float) skyShown, (float) between(1.4, 1.9), false);
                }
            }
            hits.removeIf(hit -> age >= hit.born);
        }

        private void terrain(double n) {
            List<Column> cells = disc(fieldRadius());
            if (cells.isEmpty()) {
                return;
            }
            Vec3 middle = middle();
            n *= area();
            switch (field) {
                case ELECTRIC -> {
                    for (int i = count(n * 2.5); i > 0; i--) {
                        // Des étincelles sautent du sol et retombent
                        Vec3 at = inCell(cells);
                        bits.add(Bit.sprite(Ink.GLOW, at.add(0, 0.05, 0), RANDOM.nextInt(12, 20), RANDOM).speed(new Vec3(between(-0.04, 0.04), between(0.08, 0.16), between(-0.04, 0.04)))
                                .fall(0.015, 0.96).color(RANDOM.nextBoolean() ? Zap.YELLOW : 0xFFFFFF, 1).size(0.16, 0.05));
                    }
                    if (inside(camera()) > 0 && RANDOM.nextInt(70) == 0) {
                        Voice.common("electric.zap", inCell(cells), 0.18F * (float) fieldShown, 1.4F);
                    }
                }
                case GRASSY -> {
                    for (int i = count(n * 0.6); i > 0; i--) {
                        // Des feuilles montent doucement en tournant
                        bits.add(Bit.flat(Ink.LEAF, inCell(cells).add(0, 0.1, 0), RANDOM.nextInt(40, 60), RANDOM).speed(new Vec3(0, 0.03, 0)).whirl(middle, 0.01).size(0.22, 0.12));
                    }
                    for (int i = count(n * 1.5); i > 0; i--) {
                        bits.add(Bit.sprite(Ink.GLOW, inCell(cells).add(0, between(0.1, 1.2), 0), RANDOM.nextInt(36, 50), RANDOM).speed(new Vec3(0, 0.015, 0))
                                .color(RANDOM.nextBoolean() ? 0xB8F090 : 0xF0FFD0, 0.8).size(0.1, 0.04));
                    }
                }
                case MISTY -> {
                    for (int i = count(n * 1.8); i > 0; i--) {
                        // Une brume rose traîne au ras du sol
                        bits.add(Bit.sprite(Ink.PUFF, inCell(cells).add(0, between(0.1, 0.5), 0), RANDOM.nextInt(44, 60), RANDOM).speed(new Vec3(between(-0.01, 0.01), 0.003, between(-0.01, 0.01)))
                                .color(RANDOM.nextBoolean() ? 0xFFB8E6 : 0xF8D8FF, 0.24).lit().size(1, 2.4));
                    }
                    for (int i = count(n * 1.5); i > 0; i--) {
                        bits.add(Bit.sprite(Ink.GLOW, inCell(cells).add(0, between(0.1, 1.4), 0), RANDOM.nextInt(24, 36), RANDOM).speed(new Vec3(0, 0.02, 0))
                                .color(RANDOM.nextBoolean() ? Field.MISTY.color : 0xFFFFFF, 0.9).size(0.14, 0.04));
                    }
                }
                case PSYCHIC -> {
                    for (int i = count(n * 2); i > 0; i--) {
                        // Des lueurs violettes montent et ondulent
                        bits.add(Bit.sprite(Ink.GLOW, inCell(cells).add(0, between(0.05, 0.6), 0), RANDOM.nextInt(30, 44), RANDOM).speed(new Vec3(0, 0.03, 0)).whirl(middle, 0.015)
                                .color(RANDOM.nextBoolean() ? Field.PSYCHIC.color : Field.PSYCHIC.pale, 0.9).size(0.16, 0.05));
                    }
                }
                default -> { }
            }
        }

        /** Un point au hasard sur une case du champ. */
        private Vec3 inCell(List<Column> cells) {
            Column column = cells.get(RANDOM.nextInt(cells.size()));
            return new Vec3(column.x + RANDOM.nextDouble(), column.top, column.z + RANDOM.nextDouble());
        }

        // ---- Le dessin ----

        void draw(Brush brush) {
            float time = time(brush.partialTick);
            if (cover != null) {
                cover.draw(brush, time);
            }
            if (carpet != null) {
                carpet.draw(brush, time);
            }
            if (garden != null) {
                garden.draw(brush, time);
            }
            if (withered != null) {
                withered.draw(brush, time);
            }
            marks.forEach(mark -> mark.draw(brush));
            for (Ripple ripple : ripples) {
                float done = (age + brush.partialTick - ripple.born) / 8F;
                if (done < 0 || done > 1) {
                    continue;
                }
                double radius = 0.06 + 0.32 * done;
                brush.litAt(ripple.at.add(0, 0.3, 0)).color(0xE8F2FF, 0.55 * (1 - done) * skyShown);
                for (int x = Mth.floor(ripple.at.x - radius); x <= Mth.floor(ripple.at.x + radius); x++) {
                    for (int z = Mth.floor(ripple.at.z - radius); z <= Mth.floor(ripple.at.z + radius); z++) {
                        brush.floor(Ink.RING, ripple.at, radius, x, z, ripple.at.y);
                    }
                }
            }
            bits.forEach(bit -> bit.draw(brush));
            if (sky != Sky.NONE && skyShown > 0) {
                drawSky(brush, time, Attack.ease(skyShown));
            }
            if (field != Field.NONE && fieldShown > 0) {
                drawField(brush, time, Attack.ease(fieldShown));
            }
            brush.bright();
        }

        private void drawSky(Brush brush, float time, double shown) {
            Vec3 middle = middle();
            switch (sky) {
                case SUN -> {
                    // Un soleil blanc, écrasant, et ses rayons brûlants qui tombent sur le terrain
                    Vec3 sun = middle.add(Math.cos(wind) * 4, 14, Math.sin(wind) * 4);
                    brush.bright().color(heavy() ? 0xFF6A18 : 0xFF9030, 0.7 * shown).sprite(Ink.GLOW, 0, sun, 9, 0);
                    brush.color(0xFFF4E0, 0.95 * shown).sprite(Ink.GLOW, 0, sun, 3.2, 0);
                    int rays = heavy() ? 9 : 6;
                    for (int i = 0; i < rays; i++) {
                        double angle = Math.PI * 2 * i / rays + time * 0.04;
                        double far = reach() * (0.3 + 0.4 * ((i * 5) % rays) / (rays - 1.0));
                        Vec3 foot = ground(middle.x + Math.cos(angle) * far, middle.z + Math.sin(angle) * far);
                        double flicker = 0.75 + 0.25 * Math.sin(time * 1.3 + i * 1.7);
                        brush.color(heavy() ? 0xFF5A18 : 0xFF7A28, (heavy() ? 0.38 : 0.3) * shown * flicker).crossed(Ink.RAY, 0, sun, foot, heavy() ? 2.6 : 2, i);
                    }
                    // Le sol cuit : une lueur orange qui palpite comme une fournaise
                    double heat = 0.8 + 0.2 * Math.sin(time * 3.1) * Math.sin(time * 1.7 + 1);
                    brush.color(heavy() ? 0xFF5A18 : 0xFF7A28, (heavy() ? 0.36 : 0.26) * shown * heat);
                    for (Column column : disc(reach() * 0.8)) {
                        brush.floor(Ink.GLOW, middle, reach(), column.x, column.z, column.top + 0.03);
                    }
                    // Les bouches de lave rougeoient
                    for (Vec3 vent : vents) {
                        double glow = 0.7 + 0.3 * Math.sin(time * 4 + vent.x);
                        for (int x = Mth.floor(vent.x - 1.6); x <= Mth.floor(vent.x + 1.6); x++) {
                            for (int z = Mth.floor(vent.z - 1.6); z <= Mth.floor(vent.z + 1.6); z++) {
                                Column column = column(x + 0.5, z + 0.5);
                                if (Math.abs(column.top - vent.y) < 1) {
                                    brush.litAt(new Vec3(x + 0.5, column.top + 0.5, z + 0.5)).color(0xFFFFFF, shown).floor(Ink.SCORCH, vent, 1.6, x, z, column.top + 0.04);
                                    brush.bright().color(0xFFFFFF, glow * shown).floor(Ink.SCORCH_GLOW, vent, 1.6, x, z, column.top + 0.045);
                                    brush.color(0xFF6A18, 0.5 * glow * shown).floor(Ink.GLOW, vent, 1.2, x, z, column.top + 0.05);
                                }
                            }
                        }
                    }
                }
                case RAIN -> {
                    double flash = flash(brush.partialTick);
                    if (flash > 0 && boltFoot != null) {
                        // L'éclair, du plafond de nuages jusqu'au sol, avec une branche
                        Vec3 top = boltFoot.add(way().scale(-2)).add(0, CLOUDS + 1, 0);
                        Zap.bolt(brush, top, boltFoot, 0.35, flash, 0xE8F0FF, boltSeed);
                        RandomSource shape = RandomSource.create(boltSeed);
                        Vec3 bend = top.lerp(boltFoot, 0.4);
                        Zap.bolt(brush, bend, bend.add(shape.nextDouble() * 5 - 2.5, -1 - shape.nextDouble() * 3, shape.nextDouble() * 5 - 2.5), 0.18, flash * 0.8, 0xC8DCFF, boltSeed + 1);
                        brush.bright().color(0xD8E8FF, 0.8 * flash).sprite(Ink.GLOW, 0, boltFoot.add(0, 0.3, 0), 4, 0);
                        brush.color(0xD8E8FF, 0.5 * flash).sprite(Ink.GLOW, 0, top, 9, 0);
                    }
                }
                case SAND -> {
                    // Un mur de sable tourne vite autour du combat
                    for (int i = 0; i < 4; i++) {
                        double radius = reach() * (0.58 + 0.12 * i);
                        brush.litAt(middle.add(0, 1, 0)).color(0xDCC088, 0.5 * shown).band(Ink.WIND, middle.add(0, 0.1 + 1.1 * i, 0), radius, radius * 1.05, 1.4, 12, time * (1.8 + 0.3 * i));
                    }
                    if (devil != null) {
                        // Le tourbillon de poussière, en entonnoir
                        double life = devilLife(brush.partialTick) * shown;
                        Vec3 foot = ground(devil.x, devil.z);
                        for (int k = 0; k < 5; k++) {
                            double height = 0.3 + k * 0.75;
                            double radius = 0.35 + height * 0.3;
                            brush.litAt(foot.add(0, 1, 0)).color(0xD8BC80, 0.55 * life).band(Ink.WIND, foot.add(0, height, 0), radius, radius * 1.15, 0.7, 6, time * (4 - k * 0.3));
                        }
                    }
                }
                case SNOW -> {
                    // Le blizzard tourne autour du combat
                    for (int i = 0; i < 3; i++) {
                        double radius = reach() * (0.6 + 0.15 * i);
                        brush.litAt(middle.add(0, 1, 0)).color(0xF4F8FF, 0.32 * shown).band(Ink.WIND, middle.add(0, 0.1 + 1.2 * i, 0), radius, radius * 1.05, 1.3, 12, time * (1.6 + 0.3 * i));
                    }
                }
                case WIND -> {
                    for (int i = 0; i < 3; i++) {
                        double radius = reach() * (0.6 + 0.15 * i);
                        brush.bright().color(0xE0FFF4, 0.42 * shown).band(Ink.WIND, middle.add(0, 0.4 + 1.2 * i, 0), radius, radius * 1.05, 1.2, 10, time * (2.6 + 0.4 * i));
                    }
                }
                default -> { }
            }
        }

        private void drawField(Brush brush, float time, double shown) {
            double radius = fieldRadius();
            List<Column> cells = disc(radius);
            if (cells.isEmpty()) {
                return;
            }
            Vec3 middle = middle();
            double beat = 0.85 + 0.15 * Math.sin(time * 2.2);
            // Le sol prend la couleur du champ, plus fort au milieu
            if (field == Field.PSYCHIC) {
                // Un violet profond, mêlé au sol, pour que l'herbe ne le blanchisse pas
                brush.bright().color(0x5A1CA8, 0.42 * shown * beat);
                for (Column column : cells) {
                    brush.pattern(Ink.VEIL, middle, radius, 1, 0, column.x, column.z, column.top + 0.03);
                }
            } else {
                brush.bright().color(field.color, 0.34 * shown * beat);
                for (Column column : cells) {
                    brush.floor(Ink.GLOW, middle, radius * 1.2, column.x, column.z, column.top + 0.03);
                }
            }
            switch (field) {
                case PSYCHIC -> {
                    // Un pavage d'hexagones qui tourne lentement, et des ondes qui partent du milieu
                    brush.color(0x9A40F0, 0.6 * shown * beat);
                    for (Column column : cells) {
                        brush.pattern(Ink.HEX_GLOW, middle, radius, radius / 1.2, time * 0.05, column.x, column.z, column.top + 0.035);
                    }
                    for (int k = 0; k < 2; k++) {
                        double phase = (time * 0.45 + k * 0.5) % 1;
                        brush.color(field.color, 0.5 * (1 - phase) * shown).band(Ink.HALO, middle.add(0, 0.05, 0), radius * phase, radius * phase * 1.04 + 0.05, 0.25 + 0.5 * (1 - phase), 24, time);
                    }
                }
                case ELECTRIC -> {
                    // Le courant court au ras du sol, ici et là
                    for (int i = 0; i < 8; i++) {
                        long seed = Zap.flicker(time, 40 + i);
                        Column column = cells.get(Math.floorMod(seed, cells.size()));
                        Zap.crackle(brush, new Vec3(column.x + 0.5, column.top + 0.15, column.z + 0.5), 0.8, 2, 0.04, shown, Zap.YELLOW, seed);
                    }
                    brush.bright().color(Zap.PALE, 0.3 * shown * beat);
                    for (Column column : cells) {
                        brush.pattern(Ink.HEX_GLOW, middle, radius, radius / 1.5, 0, column.x, column.z, column.top + 0.035);
                    }
                }
                default -> { }
            }
            // Un grand dôme fermé monte du sol : assez large pour que la caméra et les spectateurs soient dedans, assez pâle pour bien voir
            double wide = radius + 4;
            double tall = wide * 0.7 * shown;
            if (field == Field.ELECTRIC) {
                // Le courant brille sur le ciel
                brush.bright().color(field.color, 0.14 * shown * beat).dome(Ink.HEX_GLOW, middle, wide, tall, 44, time * 0.01);
            } else {
                // Les autres teintent le ciel de leur couleur, sans l'éclaircir
                brush.bright().color(field.color, (field == Field.MISTY ? 0.26 : 0.32) * shown * beat).dome(Ink.HEX, middle, wide, tall, 44, time * 0.01);
            }
            brush.color(field.color, 0.22 * shown).band(Ink.HALO, middle.add(0, -0.2, 0), wide, wide, 0.9, 40, -time * 0.05);
            if (field == Field.ELECTRIC) {
                // Le courant court aussi sur le dôme
                for (int i = 0; i < 4; i++) {
                    long seed = Zap.flicker(time, 90 + i);
                    RandomSource where = RandomSource.create(seed);
                    double around = where.nextDouble() * Math.PI * 2;
                    double up = where.nextDouble() * Math.PI / 2.4;
                    Vec3 spot = middle.add(Math.cos(around) * Math.sin(up + 0.3) * wide, Math.cos(up + 0.3) * tall, Math.sin(around) * Math.sin(up + 0.3) * wide);
                    Zap.crackle(brush, spot, 1.4, 2, 0.05, shown * 0.8, Zap.YELLOW, seed);
                }
            }
            // Le bord du champ
            brush.bright().color(field.color, 0.45 * shown).band(Ink.HALO, middle.add(0, 0.02, 0), radius, radius * 1.02, 0.3, 32, time * 0.15);
            brush.color(field.pale, 0.6 * shown).band(Ink.BEAM, middle.add(0, 0.02, 0), radius * 0.99, radius, 0.06, 32, -time * 0.2);
        }
    }
}
