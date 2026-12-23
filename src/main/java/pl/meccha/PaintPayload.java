package pl.meccha;

import java.util.UUID;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Skora 64x64 (ARGB, 4 bajty na piksel). Pusta tablica = brak farby. */
public record PaintPayload(UUID player, byte[] pixels) implements CustomPacketPayload {
	public static final int SIZE = 64 * 64 * 4;

	public static final Type<PaintPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("meccha_crafterleon", "paint"));

	public static final StreamCodec<FriendlyByteBuf, PaintPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeUUID(payload.player());
				buf.writeByteArray(payload.pixels());
			},
			buf -> new PaintPayload(buf.readUUID(), buf.readByteArray(SIZE)));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
