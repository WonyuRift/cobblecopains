package fr.cobblecopains.client.attack;

import com.mojang.blaze3d.pipeline.RenderTarget;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.attack.AttackPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Les attaques en train de se jouer chez le joueur. Pour en ajouter une : sa classe, sa ligne ici, et son fichier dans {@code action_effects}. */
public final class ClientAttacks {
    private static final Map<String, Function<Attack.Setup, Attack>> KINDS = new HashMap<>();

    static {
        // Au contact
        KINDS.put("tackle", setup -> new TackleAttack(setup, TackleAttack.Style.TACKLE));
        KINDS.put("take_down", setup -> new TackleAttack(setup, TackleAttack.Style.TAKE_DOWN));
        KINDS.put("skull_bash", setup -> new TackleAttack(setup, TackleAttack.Style.SKULL_BASH));
        KINDS.put("wave_crash", setup -> new TackleAttack(setup, TackleAttack.Style.WAVE_CRASH));
        KINDS.put("flare_blitz", setup -> new TackleAttack(setup, TackleAttack.Style.FLARE_BLITZ));
        KINDS.put("scratch", setup -> new SlashAttack(setup, SlashAttack.Style.SCRATCH));
        KINDS.put("slash", setup -> new SlashAttack(setup, SlashAttack.Style.SLASH));
        KINDS.put("dragon_claw", setup -> new SlashAttack(setup, SlashAttack.Style.DRAGON_CLAW));
        KINDS.put("wing_attack", setup -> new SlashAttack(setup, SlashAttack.Style.WING_ATTACK));
        KINDS.put("aqua_tail", setup -> new SlashAttack(setup, SlashAttack.Style.AQUA_TAIL));
        KINDS.put("quick_attack", setup -> new TackleAttack(setup, TackleAttack.Style.QUICK_ATTACK));
        KINDS.put("double_edge", setup -> new TackleAttack(setup, TackleAttack.Style.DOUBLE_EDGE));
        KINDS.put("flame_charge", setup -> new TackleAttack(setup, TackleAttack.Style.FLAME_CHARGE));
        KINDS.put("flame_wheel", setup -> new RollAttack(setup, RollAttack.Style.FLAME_WHEEL));
        KINDS.put("rollout", setup -> new RollAttack(setup, RollAttack.Style.ROLLOUT));
        KINDS.put("gyro_ball", setup -> new RollAttack(setup, RollAttack.Style.GYRO_BALL));
        KINDS.put("body_slam", SlamAttack::new);
        KINDS.put("rage", setup -> new FuryAttack(setup, FuryAttack.Style.RAGE));
        KINDS.put("thrash", setup -> new FuryAttack(setup, FuryAttack.Style.THRASH));
        KINDS.put("flail", setup -> new FuryAttack(setup, FuryAttack.Style.FLAIL));
        KINDS.put("chip_away", setup -> new FuryAttack(setup, FuryAttack.Style.CHIP_AWAY));
        KINDS.put("superpower", setup -> new FuryAttack(setup, FuryAttack.Style.SUPERPOWER));
        KINDS.put("bite", setup -> new BiteAttack(setup, BiteAttack.Style.BITE));
        KINDS.put("fire_fang", setup -> new BiteAttack(setup, BiteAttack.Style.FIRE_FANG));
        KINDS.put("ice_fang", setup -> new BiteAttack(setup, BiteAttack.Style.ICE_FANG));
        KINDS.put("crunch", setup -> new BiteAttack(setup, BiteAttack.Style.CRUNCH));
        KINDS.put("rapid_spin", setup -> new SpinAttack(setup, Look.NORMAL, 2));
        KINDS.put("petal_dance", setup -> new SpinAttack(setup, Look.PETAL, 4));
        KINDS.put("vine_whip", setup -> new VineWhipAttack(setup, false));
        KINDS.put("power_whip", setup -> new VineWhipAttack(setup, true));
        // Les projectiles
        KINDS.put("ember", EmberAttack::new);
        KINDS.put("flame_burst", setup -> new OrbAttack(setup, OrbAttack.Style.FLAME_BURST));
        KINDS.put("dragon_rage", setup -> new OrbAttack(setup, OrbAttack.Style.DRAGON_RAGE));
        KINDS.put("water_pulse", setup -> new OrbAttack(setup, OrbAttack.Style.WATER_PULSE));
        KINDS.put("smokescreen", setup -> new OrbAttack(setup, OrbAttack.Style.SMOKESCREEN));
        KINDS.put("razor_leaf", setup -> new BladeAttack(setup, BladeAttack.Style.RAZOR_LEAF));
        KINDS.put("magical_leaf", setup -> new BladeAttack(setup, BladeAttack.Style.MAGICAL_LEAF));
        KINDS.put("swift", setup -> new BladeAttack(setup, BladeAttack.Style.SWIFT));
        KINDS.put("air_slash", setup -> new BladeAttack(setup, BladeAttack.Style.AIR_SLASH));
        KINDS.put("infernal_parade", ParadeAttack::new);
        KINDS.put("eruption", EruptionAttack::new);
        KINDS.put("bubble", BubbleAttack::new);
        KINDS.put("seed_bomb", setup -> new SeedAttack(setup, SeedAttack.Style.SEED_BOMB));
        KINDS.put("leech_seed", setup -> new SeedAttack(setup, SeedAttack.Style.LEECH_SEED));
        KINDS.put("worry_seed", setup -> new SeedAttack(setup, SeedAttack.Style.WORRY_SEED));
        KINDS.put("natural_gift", setup -> new SeedAttack(setup, SeedAttack.Style.NATURAL_GIFT));
        // Les jets et les rayons
        KINDS.put("water_gun", setup -> new StreamAttack(setup, StreamAttack.Style.WATER_GUN));
        KINDS.put("hydro_pump", setup -> new StreamAttack(setup, StreamAttack.Style.HYDRO_PUMP));
        KINDS.put("flamethrower", setup -> new StreamAttack(setup, StreamAttack.Style.FLAMETHROWER));
        KINDS.put("overheat", setup -> new StreamAttack(setup, StreamAttack.Style.OVERHEAT));
        KINDS.put("dragon_breath", setup -> new StreamAttack(setup, StreamAttack.Style.DRAGON_BREATH));
        KINDS.put("flash_cannon", setup -> new StreamAttack(setup, StreamAttack.Style.FLASH_CANNON));
        KINDS.put("solar_beam", setup -> new StreamAttack(setup, StreamAttack.Style.SOLAR_BEAM));
        // Les zones
        KINDS.put("fire_spin", setup -> new VortexAttack(setup, false));
        KINDS.put("inferno", setup -> new VortexAttack(setup, true));
        KINDS.put("heat_wave", setup -> new WaveAttack(setup, WaveAttack.Style.HEAT_WAVE));
        KINDS.put("lava_plume", setup -> new WaveAttack(setup, WaveAttack.Style.LAVA_PLUME));
        KINDS.put("petal_blizzard", setup -> new WaveAttack(setup, WaveAttack.Style.PETAL_BLIZZARD));
        KINDS.put("giga_drain", DrainAttack::new);
        KINDS.put("sleep_powder", setup -> new PowderAttack(setup, PowderAttack.Style.SLEEP));
        KINDS.put("poison_powder", setup -> new PowderAttack(setup, PowderAttack.Style.POISON));
        KINDS.put("sweet_scent", setup -> new PowderAttack(setup, PowderAttack.Style.SCENT));
        KINDS.put("rain_dance", RainDanceAttack::new);
        // Les attaques de statut
        KINDS.put("growl", setup -> new TauntAttack(setup, TauntAttack.Style.GROWL));
        KINDS.put("tail_whip", setup -> new TauntAttack(setup, TauntAttack.Style.TAIL_WHIP));
        KINDS.put("scary_face", setup -> new TauntAttack(setup, TauntAttack.Style.SCARY_FACE));
        KINDS.put("leer", setup -> new TauntAttack(setup, TauntAttack.Style.LEER));
        KINDS.put("screech", setup -> new TauntAttack(setup, TauntAttack.Style.SCREECH));
        KINDS.put("reflect", setup -> new ScreenAttack(setup, ScreenAttack.Style.REFLECT));
        KINDS.put("light_screen", setup -> new ScreenAttack(setup, ScreenAttack.Style.LIGHT_SCREEN));
        KINDS.put("safeguard", setup -> new GuardAttack(setup, GuardAttack.Style.SAFEGUARD));
        KINDS.put("defense_curl", setup -> new GuardAttack(setup, GuardAttack.Style.DEFENSE_CURL));
        KINDS.put("protect", setup -> new GuardAttack(setup, GuardAttack.Style.PROTECT));
        KINDS.put("withdraw", setup -> new GuardAttack(setup, GuardAttack.Style.WITHDRAW));
        KINDS.put("iron_defense", setup -> new GuardAttack(setup, GuardAttack.Style.IRON_DEFENSE));
        KINDS.put("shell_smash", setup -> new GuardAttack(setup, GuardAttack.Style.SHELL_SMASH));
        KINDS.put("synthesis", setup -> new BoostAttack(setup, BoostAttack.Style.SYNTHESIS));
        KINDS.put("growth", setup -> new BoostAttack(setup, BoostAttack.Style.GROWTH));
        KINDS.put("agility", setup -> new BoostAttack(setup, BoostAttack.Style.AGILITY));
        // Le premier tour des attaques qui en prennent deux
        KINDS.put("solar_charge", setup -> new BoostAttack(setup, BoostAttack.Style.SOLAR_CHARGE));
        KINDS.put("skull_charge", setup -> new BoostAttack(setup, BoostAttack.Style.SKULL_CHARGE));
    }

    private static final List<Attack> RUNNING = new ArrayList<>();
    private static ClientLevel level;
    private static MultiBufferSource.BufferSource buffers;

    private ClientAttacks() { }

    public static void register(IEventBus bus) {
        bus.addListener((ClientTickEvent.Post event) -> tick());
        bus.addListener(ClientAttacks::draw);
        bus.addListener(Shake::apply);
        // En dernier : si un autre mod annule le dessin, nous n'avons rien à remettre en place
        bus.addListener(EventPriority.LOWEST, Nudge::beforeRender);
        bus.addListener(EventPriority.LOWEST, Nudge::afterRender);
    }

    public static void start(AttackPayload payload) {
        ClientLevel world = Minecraft.getInstance().level;
        Entity attacker = world == null ? null : world.getEntity(payload.attacker());
        Function<Attack.Setup, Attack> kind = KINDS.get(payload.attack());
        if (kind == null) {
            Cobblecopains.LOGGER.warn("Attaque animée inconnue : {}", payload.attack());
        }
        if (attacker == null || kind == null) {
            return;
        }
        boolean lead = true;
        for (AttackPayload.Target target : payload.targets()) {
            Entity entity = world.getEntity(target.entity());
            if (entity != null) {
                RUNNING.add(kind.apply(new Attack.Setup(world, attacker, entity, target.hit(), lead, payload.charge(), payload.travel())));
                lead = false;
            }
        }
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            RUNNING.clear();
            Nudge.clear();
            level = minecraft.level;
        }
        if (!minecraft.isPaused()) {
            RUNNING.removeIf(attack -> !attack.tickAll());
            Nudge.apply();
            Shake.tick();
        }
    }

    private static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || RUNNING.isEmpty() || level == null) {
            return;
        }
        if (buffers == null) {
            buffers = Ink.buffers();
        }
        // En graphismes « Fabuleux », Minecraft dessine les particules sur un calque où nos lumières deviennent des taches sombres
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget layer = Minecraft.useShaderTransparency() ? minecraft.levelRenderer.getParticlesTarget() : null;
        if (layer != null) {
            minecraft.getMainRenderTarget().bindWrite(false);
        }
        Brush brush = new Brush(buffers, level, event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        RUNNING.forEach(attack -> attack.drawAll(brush));
        brush.finish();
        if (layer != null) {
            layer.bindWrite(false);
        }
    }
}
