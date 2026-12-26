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
        KINDS.put("body_slam", setup -> new SlamAttack(setup, SlamAttack.Style.BODY_SLAM));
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
        KINDS.put("pound", setup -> new PunchAttack(setup, PunchAttack.Style.POUND));
        KINDS.put("peck", setup -> new PunchAttack(setup, PunchAttack.Style.PECK));
        KINDS.put("fire_punch", setup -> new PunchAttack(setup, PunchAttack.Style.FIRE_PUNCH));
        KINDS.put("assurance", setup -> new PunchAttack(setup, PunchAttack.Style.ASSURANCE));
        KINDS.put("rock_smash", setup -> new PunchAttack(setup, PunchAttack.Style.ROCK_SMASH));
        KINDS.put("reversal", setup -> new PunchAttack(setup, PunchAttack.Style.REVERSAL));
        KINDS.put("sky_uppercut", setup -> new PunchAttack(setup, PunchAttack.Style.SKY_UPPERCUT));
        KINDS.put("hammer_arm", setup -> new PunchAttack(setup, PunchAttack.Style.HAMMER_ARM));
        KINDS.put("dual_chop", setup -> new PunchAttack(setup, PunchAttack.Style.DUAL_CHOP));
        KINDS.put("double_kick", setup -> new PunchAttack(setup, PunchAttack.Style.DOUBLE_KICK));
        KINDS.put("blaze_kick", setup -> new PunchAttack(setup, PunchAttack.Style.BLAZE_KICK));
        KINDS.put("high_jump_kick", setup -> new PunchAttack(setup, PunchAttack.Style.HIGH_JUMP_KICK));
        KINDS.put("close_combat", setup -> new PunchAttack(setup, PunchAttack.Style.CLOSE_COMBAT));
        KINDS.put("slam", setup -> new SlashAttack(setup, SlashAttack.Style.SLAM));
        KINDS.put("fury_cutter", setup -> new SlashAttack(setup, SlashAttack.Style.FURY_CUTTER));
        KINDS.put("false_swipe", setup -> new SlashAttack(setup, SlashAttack.Style.FALSE_SWIPE));
        KINDS.put("x_scissor", setup -> new SlashAttack(setup, SlashAttack.Style.X_SCISSOR));
        KINDS.put("leaf_blade", setup -> new SlashAttack(setup, SlashAttack.Style.LEAF_BLADE));
        KINDS.put("night_slash", setup -> new SlashAttack(setup, SlashAttack.Style.NIGHT_SLASH));
        KINDS.put("aerial_ace", setup -> new SlashAttack(setup, SlashAttack.Style.AERIAL_ACE));
        KINDS.put("pursuit", setup -> new TackleAttack(setup, TackleAttack.Style.PURSUIT));
        KINDS.put("brave_bird", setup -> new BraveBirdAttack(setup));
        KINDS.put("endeavor", setup -> new FuryAttack(setup, FuryAttack.Style.ENDEAVOR));
        KINDS.put("bounce", setup -> new SlamAttack(setup, SlamAttack.Style.BOUNCE));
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
        KINDS.put("infernal_parade", setup -> new ParadeAttack(setup, ParadeAttack.Style.INFERNAL_PARADE));
        KINDS.put("eruption", setup -> new EruptionAttack(setup, false));
        KINDS.put("bubble", setup -> new BubbleAttack(setup, BubbleAttack.Style.BUBBLE));
        KINDS.put("seed_bomb", setup -> new SeedAttack(setup, SeedAttack.Style.SEED_BOMB));
        KINDS.put("leech_seed", setup -> new SeedAttack(setup, SeedAttack.Style.LEECH_SEED));
        KINDS.put("worry_seed", setup -> new SeedAttack(setup, SeedAttack.Style.WORRY_SEED));
        KINDS.put("natural_gift", setup -> new SeedAttack(setup, SeedAttack.Style.NATURAL_GIFT));
        KINDS.put("leafage", setup -> new BladeAttack(setup, BladeAttack.Style.LEAFAGE));
        KINDS.put("energy_ball", setup -> new OrbAttack(setup, OrbAttack.Style.ENERGY_BALL));
        KINDS.put("mud_bomb", setup -> new OrbAttack(setup, OrbAttack.Style.MUD_BOMB));
        KINDS.put("sand_attack", setup -> new MudAttack(setup, MudAttack.Style.SAND_ATTACK));
        KINDS.put("mud_slap", setup -> new MudAttack(setup, MudAttack.Style.MUD_SLAP));
        KINDS.put("mud_shot", setup -> new MudAttack(setup, MudAttack.Style.MUD_SHOT));
        KINDS.put("rock_throw", setup -> new RockAttack(setup, RockAttack.Style.ROCK_THROW));
        KINDS.put("rock_slide", setup -> new RockAttack(setup, RockAttack.Style.ROCK_SLIDE));
        // Les jets et les rayons
        KINDS.put("water_gun", setup -> new StreamAttack(setup, StreamAttack.Style.WATER_GUN));
        KINDS.put("hydro_pump", setup -> new StreamAttack(setup, StreamAttack.Style.HYDRO_PUMP));
        KINDS.put("flamethrower", setup -> new StreamAttack(setup, StreamAttack.Style.FLAMETHROWER));
        KINDS.put("overheat", setup -> new StreamAttack(setup, StreamAttack.Style.OVERHEAT));
        KINDS.put("dragon_breath", setup -> new StreamAttack(setup, StreamAttack.Style.DRAGON_BREATH));
        KINDS.put("flash_cannon", setup -> new StreamAttack(setup, StreamAttack.Style.FLASH_CANNON));
        KINDS.put("solar_beam", setup -> new StreamAttack(setup, StreamAttack.Style.SOLAR_BEAM));
        KINDS.put("leaf_storm", LeafStormAttack::new);
        // Les zones
        KINDS.put("fire_spin", setup -> new VortexAttack(setup, VortexAttack.Style.FIRE_SPIN));
        KINDS.put("inferno", setup -> new VortexAttack(setup, VortexAttack.Style.INFERNO));
        KINDS.put("heat_wave", setup -> new WaveAttack(setup, WaveAttack.Style.HEAT_WAVE));
        KINDS.put("lava_plume", setup -> new WaveAttack(setup, WaveAttack.Style.LAVA_PLUME));
        KINDS.put("petal_blizzard", setup -> new WaveAttack(setup, WaveAttack.Style.PETAL_BLIZZARD));
        KINDS.put("giga_drain", setup -> new DrainAttack(setup, DrainAttack.Style.GIGA_DRAIN));
        KINDS.put("sleep_powder", setup -> new PowderAttack(setup, PowderAttack.Style.SLEEP));
        KINDS.put("poison_powder", setup -> new PowderAttack(setup, PowderAttack.Style.POISON));
        KINDS.put("sweet_scent", setup -> new PowderAttack(setup, PowderAttack.Style.SCENT));
        KINDS.put("rain_dance", RainDanceAttack::new);
        KINDS.put("absorb", setup -> new DrainAttack(setup, DrainAttack.Style.ABSORB));
        KINDS.put("mega_drain", setup -> new DrainAttack(setup, DrainAttack.Style.MEGA_DRAIN));
        KINDS.put("earthquake", setup -> new QuakeAttack(setup, false));
        KINDS.put("surf", setup -> new SurfAttack(setup, SurfAttack.Style.SURF));
        KINDS.put("muddy_water", setup -> new SurfAttack(setup, SurfAttack.Style.MUDDY_WATER));
        KINDS.put("feather_dance", setup -> new PowderAttack(setup, PowderAttack.Style.FEATHER));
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
        KINDS.put("supersonic", setup -> new TauntAttack(setup, TauntAttack.Style.SUPERSONIC));
        KINDS.put("foresight", setup -> new SightAttack(setup, SightAttack.Style.FORESIGHT));
        KINDS.put("detect", setup -> new SightAttack(setup, SightAttack.Style.DETECT));
        KINDS.put("quick_guard", setup -> new ScreenAttack(setup, ScreenAttack.Style.QUICK_GUARD));
        KINDS.put("double_team", CloneAttack::new);
        KINDS.put("mirror_move", setup -> new MirrorAttack(setup, MirrorAttack.Style.MIRROR_MOVE));
        KINDS.put("shed_tail", ShedTailAttack::new);
        KINDS.put("focus_energy", setup -> new BoostAttack(setup, BoostAttack.Style.FOCUS_ENERGY));
        KINDS.put("bulk_up", setup -> new BoostAttack(setup, BoostAttack.Style.BULK_UP));
        KINDS.put("amnesia", setup -> new BoostAttack(setup, BoostAttack.Style.AMNESIA));
        KINDS.put("bide", setup -> new BoostAttack(setup, BoostAttack.Style.BIDE));
        // 4e génération
        KINDS.put("curse", setup -> new MindAttack(setup, MindAttack.Style.CURSE));
        KINDS.put("wood_hammer", setup -> new PunchAttack(setup, PunchAttack.Style.WOOD_HAMMER));
        KINDS.put("headlong_rush", setup -> new TackleAttack(setup, TackleAttack.Style.HEADLONG_RUSH));
        KINDS.put("taunt", setup -> new TeaseAttack(setup, TeaseAttack.Style.TAUNT));
        KINDS.put("fury_swipes", setup -> new SlashAttack(setup, SlashAttack.Style.FURY_SWIPES));
        KINDS.put("nasty_plot", setup -> new MindAttack(setup, MindAttack.Style.NASTY_PLOT));
        KINDS.put("torment", setup -> new TeaseAttack(setup, TeaseAttack.Style.TORMENT));
        KINDS.put("facade", setup -> new TackleAttack(setup, TackleAttack.Style.FACADE));
        KINDS.put("acrobatics", setup -> new TackleAttack(setup, TackleAttack.Style.ACROBATICS));
        KINDS.put("slack_off", setup -> new MindAttack(setup, MindAttack.Style.SLACK_OFF));
        KINDS.put("mach_punch", setup -> new PunchAttack(setup, PunchAttack.Style.MACH_PUNCH));
        KINDS.put("feint", setup -> new TackleAttack(setup, TackleAttack.Style.FEINT));
        KINDS.put("punishment", setup -> new PunchAttack(setup, PunchAttack.Style.PUNISHMENT));
        KINDS.put("power_up_punch", setup -> new PunchAttack(setup, PunchAttack.Style.POWER_UP_PUNCH));
        KINDS.put("calm_mind", setup -> new MindAttack(setup, MindAttack.Style.CALM_MIND));
        KINDS.put("raging_fury", setup -> new FuryAttack(setup, FuryAttack.Style.RAGING_FURY));
        KINDS.put("water_sport", setup -> new MistAttack(setup, MistAttack.Style.WATER_SPORT));
        KINDS.put("charm", setup -> new TeaseAttack(setup, TeaseAttack.Style.CHARM));
        KINDS.put("bubble_beam", setup -> new BubbleAttack(setup, BubbleAttack.Style.BUBBLE_BEAM));
        KINDS.put("fury_attack", setup -> new PunchAttack(setup, PunchAttack.Style.FURY_ATTACK));
        KINDS.put("brine", setup -> new OrbAttack(setup, OrbAttack.Style.BRINE));
        KINDS.put("whirlpool", setup -> new VortexAttack(setup, VortexAttack.Style.WHIRLPOOL));
        KINDS.put("mist", setup -> new MistAttack(setup, MistAttack.Style.MIST));
        KINDS.put("drill_peck", setup -> new TackleAttack(setup, TackleAttack.Style.DRILL_PECK));
        KINDS.put("metal_claw", setup -> new SlashAttack(setup, SlashAttack.Style.METAL_CLAW));
        KINDS.put("swagger", setup -> new TeaseAttack(setup, TeaseAttack.Style.SWAGGER));
        KINDS.put("aqua_jet", setup -> new TackleAttack(setup, TackleAttack.Style.AQUA_JET));
        KINDS.put("swords_dance", setup -> new MindAttack(setup, MindAttack.Style.SWORDS_DANCE));
        KINDS.put("wrap", setup -> new BindAttack(setup, BindAttack.Style.WRAP));
        KINDS.put("wring_out", setup -> new BindAttack(setup, BindAttack.Style.WRING_OUT));
        KINDS.put("leaf_tornado", setup -> new VortexAttack(setup, VortexAttack.Style.LEAF_TORNADO));
        KINDS.put("coil", setup -> new MindAttack(setup, MindAttack.Style.COIL));
        KINDS.put("gastro_acid", setup -> new OrbAttack(setup, OrbAttack.Style.GASTRO_ACID));
        KINDS.put("odor_sleuth", setup -> new SightAttack(setup, SightAttack.Style.ODOR_SLEUTH));
        KINDS.put("endure", setup -> new MindAttack(setup, MindAttack.Style.ENDURE));
        KINDS.put("smog", setup -> new OrbAttack(setup, OrbAttack.Style.SMOG));
        KINDS.put("heat_crash", setup -> new SlamAttack(setup, SlamAttack.Style.HEAT_CRASH));
        KINDS.put("head_smash", setup -> new TackleAttack(setup, TackleAttack.Style.HEAD_SMASH));
        KINDS.put("roar", setup -> new TauntAttack(setup, TauntAttack.Style.ROAR));
        KINDS.put("arm_thrust", setup -> new PunchAttack(setup, PunchAttack.Style.ARM_THRUST));
        KINDS.put("soak", setup -> new StreamAttack(setup, StreamAttack.Style.SOAK));
        KINDS.put("razor_shell", setup -> new SlashAttack(setup, SlashAttack.Style.RAZOR_SHELL));
        KINDS.put("encore", setup -> new TeaseAttack(setup, TeaseAttack.Style.ENCORE));
        KINDS.put("retaliate", setup -> new TackleAttack(setup, TackleAttack.Style.RETALIATE));
        KINDS.put("megahorn", setup -> new MegahornAttack(setup));
        KINDS.put("pin_missile", setup -> new BladeAttack(setup, BladeAttack.Style.PIN_MISSILE));
        KINDS.put("pain_split", setup -> new DrainAttack(setup, DrainAttack.Style.PAIN_SPLIT));
        KINDS.put("needle_arm", setup -> new PunchAttack(setup, PunchAttack.Style.NEEDLE_ARM));
        KINDS.put("belly_drum", setup -> new MindAttack(setup, MindAttack.Style.BELLY_DRUM));
        KINDS.put("spiky_shield", setup -> new GuardAttack(setup, GuardAttack.Style.SPIKY_SHIELD));
        KINDS.put("giga_impact", setup -> new GigaImpactAttack(setup));
        KINDS.put("howl", setup -> new MindAttack(setup, MindAttack.Style.HOWL));
        KINDS.put("psybeam", setup -> new StreamAttack(setup, StreamAttack.Style.PSYBEAM));
        KINDS.put("lucky_chant", setup -> new GuardAttack(setup, GuardAttack.Style.LUCKY_CHANT));
        KINDS.put("psyshock", setup -> new BladeAttack(setup, BladeAttack.Style.PSYSHOCK));
        KINDS.put("will_o_wisp", setup -> new ParadeAttack(setup, ParadeAttack.Style.WILL_O_WISP));
        KINDS.put("psychic", setup -> new PsyAttack(setup, PsyAttack.Style.PSYCHIC));
        KINDS.put("fire_blast", setup -> new OrbAttack(setup, OrbAttack.Style.FIRE_BLAST));
        KINDS.put("magic_room", setup -> new PsyAttack(setup, PsyAttack.Style.MAGIC_ROOM));
        KINDS.put("future_sight", setup -> new PsyAttack(setup, PsyAttack.Style.FUTURE_SIGHT));
        KINDS.put("role_play", setup -> new PsyAttack(setup, PsyAttack.Style.ROLE_PLAY));
        KINDS.put("switcheroo", setup -> new PsyAttack(setup, PsyAttack.Style.SWITCHEROO));
        KINDS.put("shadow_ball", setup -> new OrbAttack(setup, OrbAttack.Style.SHADOW_BALL));
        KINDS.put("mystical_fire", setup -> new StreamAttack(setup, StreamAttack.Style.MYSTICAL_FIRE));
        KINDS.put("water_shuriken", setup -> new BladeAttack(setup, BladeAttack.Style.WATER_SHURIKEN));
        KINDS.put("extrasensory", setup -> new PsyAttack(setup, PsyAttack.Style.EXTRASENSORY));
        KINDS.put("sunny_day", SunnyDayAttack::new);
        KINDS.put("lick", LickAttack::new);
        KINDS.put("round", setup -> new TauntAttack(setup, TauntAttack.Style.ROUND));
        KINDS.put("fling", setup -> new RockAttack(setup, RockAttack.Style.FLING));
        KINDS.put("smack_down", setup -> new RockAttack(setup, RockAttack.Style.SMACK_DOWN));
        KINDS.put("substitute", SubstituteAttack::new);
        KINDS.put("mat_block", MatBlockAttack::new);
        KINDS.put("feint_attack", setup -> new TackleAttack(setup, TackleAttack.Style.FEINT_ATTACK));
        KINDS.put("haze", setup -> new MistAttack(setup, MistAttack.Style.HAZE));
        KINDS.put("shadow_sneak", setup -> new TackleAttack(setup, TackleAttack.Style.SHADOW_SNEAK));
        KINDS.put("spikes", setup -> new RockAttack(setup, RockAttack.Style.SPIKES));
        KINDS.put("astonish", setup -> new TackleAttack(setup, TackleAttack.Style.ASTONISH));
        KINDS.put("pluck", setup -> new PunchAttack(setup, PunchAttack.Style.PLUCK));
        KINDS.put("sucker_punch", setup -> new PunchAttack(setup, PunchAttack.Style.SUCKER_PUNCH));
        KINDS.put("spirit_shackle", setup -> new BladeAttack(setup, BladeAttack.Style.SPIRIT_SHACKLE));
        KINDS.put("phantom_force", setup -> new TackleAttack(setup, TackleAttack.Style.PHANTOM_FORCE));
        KINDS.put("u_turn", setup -> new TackleAttack(setup, TackleAttack.Style.U_TURN));
        KINDS.put("spite", setup -> new TeaseAttack(setup, TeaseAttack.Style.SPITE));
        KINDS.put("darkest_lariat", setup -> new TackleAttack(setup, TackleAttack.Style.DARKEST_LARIAT));
        KINDS.put("throat_chop", setup -> new PunchAttack(setup, PunchAttack.Style.THROAT_CHOP));
        KINDS.put("outrage", setup -> new FuryAttack(setup, FuryAttack.Style.OUTRAGE));
        KINDS.put("cross_chop", setup -> new PunchAttack(setup, PunchAttack.Style.CROSS_CHOP));
        KINDS.put("disarming_voice", setup -> new TauntAttack(setup, TauntAttack.Style.DISARMING_VOICE));
        KINDS.put("baby_doll_eyes", setup -> new TeaseAttack(setup, TeaseAttack.Style.BABY_DOLL_EYES));
        KINDS.put("icy_wind", setup -> new WaveAttack(setup, WaveAttack.Style.ICY_WIND));
        KINDS.put("sing", setup -> new TauntAttack(setup, TauntAttack.Style.SING));
        KINDS.put("misty_terrain", setup -> new MistAttack(setup, MistAttack.Style.MISTY_TERRAIN));
        KINDS.put("hyper_voice", setup -> new TauntAttack(setup, TauntAttack.Style.HYPER_VOICE));
        KINDS.put("moonblast", setup -> new OrbAttack(setup, OrbAttack.Style.MOONBLAST));
        KINDS.put("double_slap", setup -> new PunchAttack(setup, PunchAttack.Style.DOUBLE_SLAP));
        KINDS.put("captivate", setup -> new TeaseAttack(setup, TeaseAttack.Style.CAPTIVATE));
        KINDS.put("sparkling_aria", setup -> new BubbleAttack(setup, BubbleAttack.Style.SPARKLING_ARIA));
        KINDS.put("branch_poke", setup -> new PunchAttack(setup, PunchAttack.Style.BRANCH_POKE));
        KINDS.put("knock_off", setup -> new PunchAttack(setup, PunchAttack.Style.KNOCK_OFF));
        KINDS.put("uproar", setup -> new TauntAttack(setup, TauntAttack.Style.UPROAR));
        KINDS.put("double_hit", setup -> new PunchAttack(setup, PunchAttack.Style.DOUBLE_HIT));
        KINDS.put("drum_beating", DrumAttack::new);
        KINDS.put("grassy_terrain", setup -> new MistAttack(setup, MistAttack.Style.GRASSY_TERRAIN));
        KINDS.put("noble_roar", setup -> new TauntAttack(setup, TauntAttack.Style.NOBLE_ROAR));
        KINDS.put("boomburst", setup -> new TauntAttack(setup, TauntAttack.Style.BOOMBURST));
        KINDS.put("headbutt", setup -> new TackleAttack(setup, TackleAttack.Style.HEADBUTT));
        KINDS.put("counter", setup -> new PunchAttack(setup, PunchAttack.Style.COUNTER));
        KINDS.put("pyro_ball", setup -> new OrbAttack(setup, OrbAttack.Style.PYRO_BALL));
        KINDS.put("court_change", CourtChangeAttack::new);
        KINDS.put("tearful_look", setup -> new TeaseAttack(setup, TeaseAttack.Style.TEARFUL_LOOK));
        KINDS.put("liquidation", setup -> new TackleAttack(setup, TackleAttack.Style.LIQUIDATION));
        KINDS.put("snipe_shot", setup -> new BladeAttack(setup, BladeAttack.Style.SNIPE_SHOT));
        KINDS.put("bind", setup -> new BindAttack(setup, BindAttack.Style.BIND));
        KINDS.put("hone_claws", setup -> new MindAttack(setup, MindAttack.Style.HONE_CLAWS));
        KINDS.put("play_rough", setup -> new TackleAttack(setup, TackleAttack.Style.PLAY_ROUGH));
        KINDS.put("flower_trick", setup -> new OrbAttack(setup, OrbAttack.Style.FLOWER_TRICK));
        KINDS.put("trick", setup -> new PsyAttack(setup, PsyAttack.Style.TRICK));
        KINDS.put("incinerate", setup -> new StreamAttack(setup, StreamAttack.Style.INCINERATE));
        KINDS.put("yawn", setup -> new OrbAttack(setup, OrbAttack.Style.YAWN));
        KINDS.put("snarl", setup -> new TauntAttack(setup, TauntAttack.Style.SNARL));
        KINDS.put("torch_song", setup -> new TauntAttack(setup, TauntAttack.Style.TORCH_SONG));
        KINDS.put("hex", HexAttack::new);
        KINDS.put("work_up", setup -> new MindAttack(setup, MindAttack.Style.WORK_UP));
        KINDS.put("aqua_cutter", setup -> new BladeAttack(setup, BladeAttack.Style.AQUA_CUTTER));
        KINDS.put("low_sweep", setup -> new PunchAttack(setup, PunchAttack.Style.LOW_SWEEP));
        KINDS.put("aqua_step", setup -> new TackleAttack(setup, TackleAttack.Style.AQUA_STEP));
        KINDS.put("mega_kick", setup -> new PunchAttack(setup, PunchAttack.Style.MEGA_KICK));
        // Les attaques célèbres : la famille de Pikachu
        KINDS.put("thunder_shock", setup -> new BoltAttack(setup, BoltAttack.Style.THUNDER_SHOCK));
        KINDS.put("thunderbolt", setup -> new BoltAttack(setup, BoltAttack.Style.THUNDERBOLT));
        KINDS.put("thunder", setup -> new ThunderAttack(setup));
        KINDS.put("discharge", setup -> new BoltAttack(setup, BoltAttack.Style.DISCHARGE));
        KINDS.put("thunder_wave", setup -> new BoltAttack(setup, BoltAttack.Style.THUNDER_WAVE));
        KINDS.put("electro_ball", setup -> new OrbAttack(setup, OrbAttack.Style.ELECTRO_BALL));
        KINDS.put("spark", setup -> new TackleAttack(setup, TackleAttack.Style.SPARK));
        KINDS.put("nuzzle", setup -> new TackleAttack(setup, TackleAttack.Style.NUZZLE));
        KINDS.put("iron_tail", setup -> new SlashAttack(setup, SlashAttack.Style.IRON_TAIL));
        KINDS.put("thunder_punch", setup -> new PunchAttack(setup, PunchAttack.Style.THUNDER_PUNCH));
        KINDS.put("sweet_kiss", setup -> new TeaseAttack(setup, TeaseAttack.Style.SWEET_KISS));
        KINDS.put("play_nice", setup -> new TeaseAttack(setup, TeaseAttack.Style.PLAY_NICE));
        // La famille d'Ectoplasma
        KINDS.put("hypnosis", setup -> new SpellAttack(setup, SpellAttack.Style.HYPNOSIS));
        KINDS.put("confuse_ray", setup -> new SpellAttack(setup, SpellAttack.Style.CONFUSE_RAY));
        KINDS.put("mean_look", setup -> new SpellAttack(setup, SpellAttack.Style.MEAN_LOOK));
        KINDS.put("nightmare", setup -> new SpellAttack(setup, SpellAttack.Style.NIGHTMARE));
        KINDS.put("destiny_bond", setup -> new SpellAttack(setup, SpellAttack.Style.DESTINY_BOND));
        KINDS.put("perish_song", setup -> new SpellAttack(setup, SpellAttack.Style.PERISH_SONG));
        KINDS.put("payback", setup -> new PunchAttack(setup, PunchAttack.Style.PAYBACK));
        KINDS.put("shadow_punch", setup -> new PunchAttack(setup, PunchAttack.Style.SHADOW_PUNCH));
        KINDS.put("dark_pulse", setup -> new StreamAttack(setup, StreamAttack.Style.DARK_PULSE));
        KINDS.put("night_shade", setup -> new StreamAttack(setup, StreamAttack.Style.NIGHT_SHADE));
        KINDS.put("dream_eater", setup -> new DrainAttack(setup, DrainAttack.Style.DREAM_EATER));
        KINDS.put("reflect_type", setup -> new PsyAttack(setup, PsyAttack.Style.REFLECT_TYPE));
        // La famille de Lucario
        KINDS.put("aura_sphere", setup -> new OrbAttack(setup, OrbAttack.Style.AURA_SPHERE));
        KINDS.put("vacuum_wave", setup -> new OrbAttack(setup, OrbAttack.Style.VACUUM_WAVE));
        KINDS.put("force_palm", setup -> new PunchAttack(setup, PunchAttack.Style.FORCE_PALM));
        KINDS.put("meteor_mash", setup -> new PunchAttack(setup, PunchAttack.Style.METEOR_MASH));
        KINDS.put("bone_rush", setup -> new PunchAttack(setup, PunchAttack.Style.BONE_RUSH));
        KINDS.put("extreme_speed", setup -> new TackleAttack(setup, TackleAttack.Style.EXTREME_SPEED));
        KINDS.put("final_gambit", setup -> new TackleAttack(setup, TackleAttack.Style.FINAL_GAMBIT));
        KINDS.put("dragon_pulse", setup -> new StreamAttack(setup, StreamAttack.Style.DRAGON_PULSE));
        KINDS.put("metal_sound", setup -> new TauntAttack(setup, TauntAttack.Style.METAL_SOUND));
        KINDS.put("laser_focus", setup -> new MindAttack(setup, MindAttack.Style.LASER_FOCUS));
        KINDS.put("copycat", setup -> new MirrorAttack(setup, MirrorAttack.Style.COPYCAT));
        KINDS.put("me_first", setup -> new MirrorAttack(setup, MirrorAttack.Style.ME_FIRST));
        KINDS.put("heal_pulse", setup -> new CareAttack(setup, CareAttack.Style.HEAL_PULSE));
        KINDS.put("life_dew", setup -> new CareAttack(setup, CareAttack.Style.LIFE_DEW));
        KINDS.put("helping_hand", setup -> new CareAttack(setup, CareAttack.Style.HELPING_HAND));
        // Les familles de Dracolosse et de Léviator
        KINDS.put("twister", setup -> new VortexAttack(setup, VortexAttack.Style.TWISTER));
        KINDS.put("hurricane", setup -> new VortexAttack(setup, VortexAttack.Style.HURRICANE));
        KINDS.put("dragon_rush", setup -> new TackleAttack(setup, TackleAttack.Style.DRAGON_RUSH));
        KINDS.put("waterfall", setup -> new TackleAttack(setup, TackleAttack.Style.WATERFALL));
        KINDS.put("dragon_dance", setup -> new MindAttack(setup, MindAttack.Style.DRAGON_DANCE));
        KINDS.put("splash", setup -> new MindAttack(setup, MindAttack.Style.SPLASH));
        KINDS.put("hyper_beam", setup -> new HyperBeamAttack(setup));
        KINDS.put("roost", setup -> new CareAttack(setup, CareAttack.Style.ROOST));
        KINDS.put("dragon_tail", setup -> new SlashAttack(setup, SlashAttack.Style.DRAGON_TAIL));
        // Les familles de Mewtwo et de Mew
        KINDS.put("confusion", setup -> new PsyAttack(setup, PsyAttack.Style.CONFUSION));
        KINDS.put("psywave", setup -> new PsyAttack(setup, PsyAttack.Style.PSYWAVE));
        KINDS.put("psystrike", setup -> new PsystrikeAttack(setup));
        KINDS.put("power_swap", setup -> new PsyAttack(setup, PsyAttack.Style.POWER_SWAP));
        KINDS.put("guard_swap", setup -> new PsyAttack(setup, PsyAttack.Style.GUARD_SWAP));
        KINDS.put("disable", setup -> new PsyAttack(setup, PsyAttack.Style.DISABLE));
        KINDS.put("transform", setup -> new PsyAttack(setup, PsyAttack.Style.TRANSFORM));
        KINDS.put("miracle_eye", setup -> new SightAttack(setup, SightAttack.Style.MIRACLE_EYE));
        KINDS.put("barrier", setup -> new ScreenAttack(setup, ScreenAttack.Style.BARRIER));
        KINDS.put("ancient_power", setup -> new RockAttack(setup, RockAttack.Style.ANCIENT_POWER));
        KINDS.put("psycho_cut", setup -> new BladeAttack(setup, BladeAttack.Style.PSYCHO_CUT));
        KINDS.put("recover", setup -> new CareAttack(setup, CareAttack.Style.RECOVER));
        KINDS.put("baton_pass", setup -> new CareAttack(setup, CareAttack.Style.BATON_PASS));
        KINDS.put("metronome", setup -> new MindAttack(setup, MindAttack.Style.METRONOME));
        // Les familles de Ronflex et de Rondoudou
        KINDS.put("recycle", setup -> new CareAttack(setup, CareAttack.Style.RECYCLE));
        KINDS.put("covet", setup -> new TackleAttack(setup, TackleAttack.Style.COVET));
        KINDS.put("stockpile", setup -> new BellyAttack(setup, BellyAttack.Style.STOCKPILE));
        KINDS.put("swallow", setup -> new BellyAttack(setup, BellyAttack.Style.SWALLOW));
        KINDS.put("spit_up", setup -> new BellyAttack(setup, BellyAttack.Style.SPIT_UP));
        KINDS.put("belch", setup -> new BellyAttack(setup, BellyAttack.Style.BELCH));
        KINDS.put("last_resort", setup -> new TackleAttack(setup, TackleAttack.Style.LAST_RESORT));
        KINDS.put("block", BlockAttack::new);
        KINDS.put("rest", setup -> new SleepAttack(setup, SleepAttack.Style.REST));
        KINDS.put("sleep_talk", setup -> new SleepAttack(setup, SleepAttack.Style.SLEEP_TALK));
        KINDS.put("snore", setup -> new SleepAttack(setup, SleepAttack.Style.SNORE));
        KINDS.put("heavy_slam", setup -> new SlamAttack(setup, SlamAttack.Style.HEAVY_SLAM));
        KINDS.put("high_horsepower", setup -> new TackleAttack(setup, TackleAttack.Style.HIGH_HORSEPOWER));
        KINDS.put("wake_up_slap", setup -> new PunchAttack(setup, PunchAttack.Style.WAKE_UP_SLAP));
        KINDS.put("echoed_voice", setup -> new TauntAttack(setup, TauntAttack.Style.ECHOED_VOICE));
        KINDS.put("mimic", setup -> new MirrorAttack(setup, MirrorAttack.Style.MIMIC));
        // Les familles de Miaouss et de Carchacrok
        KINDS.put("fake_out", setup -> new PunchAttack(setup, PunchAttack.Style.FAKE_OUT));
        KINDS.put("pay_day", setup -> new RockAttack(setup, RockAttack.Style.PAY_DAY));
        KINDS.put("power_gem", setup -> new StreamAttack(setup, StreamAttack.Style.POWER_GEM));
        KINDS.put("quash", setup -> new TeaseAttack(setup, TeaseAttack.Style.QUASH));
        KINDS.put("iron_head", setup -> new TackleAttack(setup, TackleAttack.Style.IRON_HEAD));
        KINDS.put("metal_burst", MetalBurstAttack::new);
        KINDS.put("sand_tomb", setup -> new VortexAttack(setup, VortexAttack.Style.SAND_TOMB));
        KINDS.put("bulldoze", setup -> new QuakeAttack(setup, true));
        KINDS.put("dig", DigAttack::new);
        KINDS.put("sandstorm", setup -> new StormAttack(setup, StormAttack.Style.SANDSTORM));
        // Évoli et ses évolutions
        KINDS.put("refresh", setup -> new CareAttack(setup, CareAttack.Style.REFRESH));
        KINDS.put("aqua_ring", setup -> new CareAttack(setup, CareAttack.Style.AQUA_RING));
        KINDS.put("morning_sun", setup -> new CareAttack(setup, CareAttack.Style.MORNING_SUN));
        KINDS.put("moonlight", setup -> new CareAttack(setup, CareAttack.Style.MOONLIGHT));
        KINDS.put("trump_card", setup -> new RockAttack(setup, RockAttack.Style.TRUMP_CARD));
        KINDS.put("aurora_beam", setup -> new StreamAttack(setup, StreamAttack.Style.AURORA_BEAM));
        KINDS.put("acid_armor", setup -> new GuardAttack(setup, GuardAttack.Style.ACID_ARMOR));
        KINDS.put("thunder_fang", setup -> new BiteAttack(setup, BiteAttack.Style.THUNDER_FANG));
        KINDS.put("psych_up", setup -> new PsyAttack(setup, PsyAttack.Style.PSYCH_UP));
        KINDS.put("skill_swap", setup -> new PsyAttack(setup, PsyAttack.Style.SKILL_SWAP));
        KINDS.put("grass_whistle", setup -> new TauntAttack(setup, TauntAttack.Style.GRASS_WHISTLE));
        KINDS.put("ice_shard", setup -> new BladeAttack(setup, BladeAttack.Style.ICE_SHARD));
        KINDS.put("snowscape", setup -> new StormAttack(setup, StormAttack.Style.SNOWSCAPE));
        KINDS.put("freeze_dry", setup -> new FreezeAttack(setup, false));
        KINDS.put("mirror_coat", setup -> new MirrorAttack(setup, MirrorAttack.Style.MIRROR_COAT));
        KINDS.put("blizzard", setup -> new WaveAttack(setup, WaveAttack.Style.BLIZZARD));
        KINDS.put("fairy_wind", setup -> new WaveAttack(setup, WaveAttack.Style.FAIRY_WIND));
        KINDS.put("draining_kiss", setup -> new DrainAttack(setup, DrainAttack.Style.DRAINING_KISS));
        // Artikodin, Électhor et Sulfura
        KINDS.put("gust", setup -> new VortexAttack(setup, VortexAttack.Style.GUST));
        KINDS.put("powder_snow", setup -> new WaveAttack(setup, WaveAttack.Style.POWDER_SNOW));
        KINDS.put("tailwind", TailwindAttack::new);
        KINDS.put("ice_beam", setup -> new StreamAttack(setup, StreamAttack.Style.ICE_BEAM));
        KINDS.put("mind_reader", setup -> new SightAttack(setup, SightAttack.Style.MIND_READER));
        KINDS.put("sheer_cold", setup -> new FreezeAttack(setup, true));
        KINDS.put("psycho_shift", setup -> new PsyAttack(setup, PsyAttack.Style.PSYCHO_SHIFT));
        KINDS.put("freezing_glare", setup -> new StreamAttack(setup, StreamAttack.Style.FREEZING_GLARE));
        KINDS.put("trick_room", setup -> new PsyAttack(setup, PsyAttack.Style.TRICK_ROOM));
        KINDS.put("charge", setup -> new BoostAttack(setup, BoostAttack.Style.CHARGE));
        KINDS.put("magnetic_flux", setup -> new BoostAttack(setup, BoostAttack.Style.MAGNETIC_FLUX));
        KINDS.put("zap_cannon", setup -> new OrbAttack(setup, OrbAttack.Style.ZAP_CANNON));
        KINDS.put("brick_break", setup -> new PunchAttack(setup, PunchAttack.Style.BRICK_BREAK));
        KINDS.put("thunderous_kick", setup -> new PunchAttack(setup, PunchAttack.Style.THUNDEROUS_KICK));
        KINDS.put("burn_up", setup -> new StreamAttack(setup, StreamAttack.Style.BURN_UP));
        KINDS.put("sky_attack", setup -> new TackleAttack(setup, TackleAttack.Style.SKY_ATTACK));
        KINDS.put("sky_charge", setup -> new BoostAttack(setup, BoostAttack.Style.SKY_CHARGE));
        KINDS.put("after_you", setup -> new TeaseAttack(setup, TeaseAttack.Style.AFTER_YOU));
        KINDS.put("fiery_wrath", setup -> new VortexAttack(setup, VortexAttack.Style.FIERY_WRATH));
        KINDS.put("memento", MementoAttack::new);
        // Rayquaza, Kyogre et Groudon
        KINDS.put("dragon_ascent", setup -> new SlamAttack(setup, SlamAttack.Style.DRAGON_ASCENT));
        KINDS.put("fly", setup -> new SlamAttack(setup, SlamAttack.Style.FLY));
        KINDS.put("fly_charge", setup -> new BoostAttack(setup, BoostAttack.Style.FLY_CHARGE));
        KINDS.put("origin_pulse", setup -> new StreamAttack(setup, StreamAttack.Style.ORIGIN_PULSE));
        KINDS.put("water_spout", setup -> new EruptionAttack(setup, true));
        KINDS.put("precipice_blades", setup -> new GroundAttack(setup, GroundAttack.Style.PRECIPICE_BLADES));
        KINDS.put("earth_power", setup -> new GroundAttack(setup, GroundAttack.Style.EARTH_POWER));
        KINDS.put("fissure", setup -> new GroundAttack(setup, GroundAttack.Style.FISSURE));
        // Mackogneur, Métalosse, Tyranocif et Alakazam
        KINDS.put("low_kick", setup -> new PunchAttack(setup, PunchAttack.Style.LOW_KICK));
        KINDS.put("karate_chop", setup -> new PunchAttack(setup, PunchAttack.Style.KARATE_CHOP));
        KINDS.put("revenge", setup -> new PunchAttack(setup, PunchAttack.Style.REVENGE));
        KINDS.put("dynamic_punch", setup -> new PunchAttack(setup, PunchAttack.Style.DYNAMIC_PUNCH));
        KINDS.put("bullet_punch", setup -> new PunchAttack(setup, PunchAttack.Style.BULLET_PUNCH));
        KINDS.put("seismic_toss", setup -> new ThrowAttack(setup, ThrowAttack.Style.SEISMIC_TOSS));
        KINDS.put("vital_throw", setup -> new ThrowAttack(setup, ThrowAttack.Style.VITAL_THROW));
        KINDS.put("submission", setup -> new ThrowAttack(setup, ThrowAttack.Style.SUBMISSION));
        KINDS.put("strength", setup -> new ThrowAttack(setup, ThrowAttack.Style.STRENGTH));
        KINDS.put("wide_guard", setup -> new ScreenAttack(setup, ScreenAttack.Style.WIDE_GUARD));
        KINDS.put("zen_headbutt", setup -> new TackleAttack(setup, TackleAttack.Style.ZEN_HEADBUTT));
        KINDS.put("magnet_rise", setup -> new BoostAttack(setup, BoostAttack.Style.MAGNET_RISE));
        KINDS.put("explosion", ExplosionAttack::new);
        KINDS.put("stomping_tantrum", TantrumAttack::new);
        KINDS.put("stone_edge", setup -> new GroundAttack(setup, GroundAttack.Style.STONE_EDGE));
        KINDS.put("teleport", setup -> new TeleportAttack(setup, false));
        KINDS.put("ally_switch", setup -> new TeleportAttack(setup, true));
        KINDS.put("kinesis", KinesisAttack::new);
        // Le premier tour des attaques qui en prennent deux
        KINDS.put("solar_charge", setup -> new BoostAttack(setup, BoostAttack.Style.SOLAR_CHARGE));
        KINDS.put("skull_charge", setup -> new BoostAttack(setup, BoostAttack.Style.SKULL_CHARGE));
        KINDS.put("bounce_charge", setup -> new BoostAttack(setup, BoostAttack.Style.BOUNCE_CHARGE));
        KINDS.put("phantom_charge", setup -> new BoostAttack(setup, BoostAttack.Style.PHANTOM_CHARGE));
        KINDS.put("dig_charge", setup -> new BoostAttack(setup, BoostAttack.Style.DIG_CHARGE));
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
