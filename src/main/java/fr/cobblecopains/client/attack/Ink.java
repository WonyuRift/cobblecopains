package fr.cobblecopains.client.attack;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/** Les images des attaques. Elles sont dessinées dans cet ordre : les pleines, les transparentes, puis les lumineuses. */
enum Ink {
    /** Un voile sur tout l'écran : le premier, pour ne pas cacher les attaques. */
    VEIL("veil", 1, Paint.SOFT),
    VINE("vine", 1, Paint.SOLID),
    BARK("bark", 1, Paint.SOLID),
    LEAF("leaf", 1, Paint.SOLID),
    MAGIC_LEAF("magic_leaf", 1, Paint.SOLID),
    PETAL("petal", 1, Paint.SOLID),
    STAR("star", 1, Paint.SOLID),
    ANGER("anger", 1, Paint.SOLID),
    SHELL("shell", 1, Paint.SOLID),
    SEED("seed", 1, Paint.SOLID),
    BERRY("berry", 1, Paint.SOLID),
    CRYSTAL("crystal", 1, Paint.SOLID),
    JAW("jaw", 1, Paint.SOLID),
    FLAME("flame", 8, Paint.SOLID),
    DRAGON_FLAME("dragon_flame", 8, Paint.SOLID),
    GHOST_FLAME("ghost_flame", 8, Paint.SOLID),
    FIRE_CUBE("fire_cube", 1, Paint.SOLID),
    WATER_CUBE("water_cube", 1, Paint.SOLID),
    DRAGON_CUBE("dragon_cube", 1, Paint.SOLID),
    STEEL_CUBE("steel_cube", 1, Paint.SOLID),
    DUST_CUBE("dust_cube", 1, Paint.SOLID),
    DARK_CUBE("dark_cube", 1, Paint.SOLID),
    ICE_CUBE("ice_cube", 1, Paint.SOLID),
    ROCK_CUBE("rock_cube", 1, Paint.SOLID),
    MAGMA_CUBE("magma_cube", 1, Paint.SOLID),
    MUD_CUBE("mud_cube", 1, Paint.SOLID),
    KNUCKLE("knuckle", 1, Paint.SOLID),
    FEATHER("feather", 1, Paint.SOLID),
    QUESTION("question", 1, Paint.SOLID),
    HEART("heart", 1, Paint.SOLID),
    NOTE("note", 1, Paint.SOLID),
    STREAM_CORE("stream", 1, Paint.SOLID),
    FIRE_CORE("fire_stream", 1, Paint.SOLID),
    DRAGON_CORE("dragon_stream", 1, Paint.SOLID),
    MUD_CORE("mud_stream", 1, Paint.SOLID),
    BEAM_CORE("beam", 1, Paint.SOLID),
    SPRAY("spray", 1, Paint.SOLID),
    SCORCH("scorch", 1, Paint.SOFT),
    PUDDLE("puddle", 1, Paint.SOFT),
    CRACK("crack", 1, Paint.SOFT),
    FROST("frost", 1, Paint.SOFT),
    STREAM("stream", 1, Paint.SOFT),
    FIRE_STREAM("fire_stream", 1, Paint.SOFT),
    DRAGON_STREAM("dragon_stream", 1, Paint.SOFT),
    DARK_STREAM("dark_stream", 1, Paint.SOFT),
    MUD_STREAM("mud_stream", 1, Paint.SOFT),
    MUD("mud", 1, Paint.SOFT),
    EYE("eye", 1, Paint.SOFT),
    FACE("face", 1, Paint.SOFT),
    EYES("eyes", 1, Paint.SOFT),
    AURA("aura", 8, Paint.SOFT),
    RAIN("rain", 1, Paint.SOFT),
    BUBBLE("bubble", 1, Paint.SOFT),
    PUFF("puff", 8, Paint.SOFT),
    RING("ring", 1, Paint.SOFT),
    SLASH("slash", 1, Paint.SOFT),
    HEX("hex", 1, Paint.SOFT),
    /** Le même pavage, mais qui brille : pour les champs et les dômes. */
    HEX_GLOW("hex", 1, Paint.GLOW),
    PANE("pane", 1, Paint.SOFT),
    RUNE("rune", 1, Paint.SOFT),
    WIND("wind", 1, Paint.SOFT),
    BEAM("beam", 1, Paint.SOFT),
    SCORCH_GLOW("scorch_glow", 1, Paint.GLOW),
    HALO("beam", 1, Paint.GLOW),
    RAY("ray", 1, Paint.GLOW),
    GLOW("glow", 1, Paint.GLOW),
    SPARK("spark", 1, Paint.GLOW),
    FLASH("flash", 1, Paint.GLOW);

    private enum Paint { SOLID, SOFT, GLOW }

    /** Combien d'images se suivent de haut en bas dans la texture. */
    final int frames;
    final RenderType type;

    Ink(String texture, int frames, Paint paint) {
        this.frames = frames;
        this.type = Paints.create(name(), texture, paint);
    }

    /** Une flamme monte toujours, la pluie tombe toujours : elles ne se couchent pas. */
    boolean upright() {
        return this == FLAME || this == DRAGON_FLAME || this == GHOST_FLAME || this == AURA || this == RAIN;
    }

    /** Une réserve par image : sans cela, changer d'image au milieu d'un dessin le coupe. */
    static MultiBufferSource.BufferSource buffers() {
        SequencedMap<RenderType, ByteBufferBuilder> buffers = new LinkedHashMap<>();
        for (Ink ink : values()) {
            buffers.put(ink.type, new ByteBufferBuilder(1536));
        }
        return MultiBufferSource.immediateWithBuffers(buffers, new ByteBufferBuilder(256));
    }

    /** Hérite de RenderType pour accéder aux réglages que Minecraft réserve à ses propres classes. */
    private abstract static class Paints extends RenderType {
        private Paints() {
            super("", DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 0, false, false, () -> { }, () -> { });
        }

        static RenderType create(String name, String texture, Paint paint) {
            return RenderType.create("cobblecopains_attack_" + name, DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 1536, false, false,
                    CompositeState.builder()
                            .setShaderState(new ShaderStateShard(GameRenderer::getParticleShader))
                            .setTextureState(new TextureStateShard(Cobblecopains.id("textures/attack/" + texture + ".png"), false, false))
                            .setTransparencyState(switch (paint) {
                                case SOLID -> NO_TRANSPARENCY;
                                case SOFT -> TRANSLUCENT_TRANSPARENCY;
                                case GLOW -> LIGHTNING_TRANSPARENCY;
                            })
                            .setWriteMaskState(paint == Paint.SOLID ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .setLightmapState(LIGHTMAP)
                            .createCompositeState(false));
        }
    }
}
