package fr.cobblecopains.text;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/** Un texte écrit en jeu, en français et en anglais. S'il manque une langue, l'autre la remplace. */
public record LocalizedText(String fr, String en) {
    public static final int MAX_LENGTH = 500;
    public static final LocalizedText EMPTY = new LocalizedText("", "");

    public static final Codec<LocalizedText> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("fr", "").forGetter(LocalizedText::fr),
            Codec.STRING.optionalFieldOf("en", "").forGetter(LocalizedText::en)
    ).apply(instance, LocalizedText::new));
    public static final StreamCodec<ByteBuf, LocalizedText> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_LENGTH), LocalizedText::fr,
            ByteBufCodecs.stringUtf8(MAX_LENGTH), LocalizedText::en,
            LocalizedText::new);

    public boolean isBlank() {
        return fr.isBlank() && en.isBlank();
    }

    /** Vrai si le texte existe dans une seule des deux langues. */
    public boolean isHalfTranslated() {
        return fr.isBlank() != en.isBlank();
    }

    /** @param language un code de langue de Minecraft, comme {@code fr_fr} */
    public String get(String language) {
        boolean french = language.startsWith("fr");
        String wanted = french ? fr : en;
        return wanted.isBlank() ? (french ? en : fr) : wanted;
    }

    public MutableComponent forPlayer(ServerPlayer player) {
        return Component.literal(get(player.clientInformation().language()));
    }
}
