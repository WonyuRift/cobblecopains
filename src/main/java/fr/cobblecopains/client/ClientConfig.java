package fr.cobblecopains.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Les réglages du joueur, dans son propre jeu. On les retrouve dans Mods, Cobblecopains, Configurer. */
public final class ClientConfig {
    public static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<BattleCamera.View> BATTLE_CAMERA;
    public static final ModConfigSpec.IntValue BATTLE_MUSIC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        BATTLE_CAMERA = builder.comment("La caméra pendant les combats. Le bouton de l'interface de combat change ce réglage.")
                .defineEnum("battle_camera", BattleCamera.View.NORMAL);
        BATTLE_MUSIC = builder.comment("Le volume de la musique des combats, en pour cent : 0 la coupe. Il ne dépend pas du réglage Musique de Minecraft.")
                .defineInRange("battle_music", 100, 0, 100);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
