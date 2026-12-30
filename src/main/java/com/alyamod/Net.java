package com.alyamod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import java.util.UUID;

public final class Net {
    private static <T extends CustomPayload> CustomPayload.Id<T> id(String n) { return new CustomPayload.Id<>(Identifier.of("alyamod", n)); }
    public record Use(int ability) implements CustomPayload {
        public static final CustomPayload.Id<Use> ID = id("use");
        public static final PacketCodec<RegistryByteBuf, Use> CODEC = PacketCodec.of((p, b) -> b.writeInt(p.ability), b -> new Use(b.readInt()));
        public CustomPayload.Id<Use> getId() { return ID; }
    }
    public record Cooldown(int ability, int ticks) implements CustomPayload {
        public static final CustomPayload.Id<Cooldown> ID = id("cooldown");
        public static final PacketCodec<RegistryByteBuf, Cooldown> CODEC = PacketCodec.of(
            (p, b) -> { b.writeInt(p.ability); b.writeInt(p.ticks); }, b -> new Cooldown(b.readInt(), b.readInt()));
        public CustomPayload.Id<Cooldown> getId() { return ID; }
    }
    public record Power(UUID player) implements CustomPayload {
        public static final CustomPayload.Id<Power> ID = id("power");
        public static final PacketCodec<RegistryByteBuf, Power> CODEC = PacketCodec.of(
            (p, b) -> Uuids.PACKET_CODEC.encode(b, p.player), b -> new Power(Uuids.PACKET_CODEC.decode(b)));
        public CustomPayload.Id<Power> getId() { return ID; }
    }
}
