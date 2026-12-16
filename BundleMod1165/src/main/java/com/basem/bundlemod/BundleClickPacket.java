package com.basem.bundlemod;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server: request a bundle right-click interaction on a slot of the currently open container.
 * The server validates and recomputes the result from its own slot/cursor state (authoritative).
 */
public class BundleClickPacket {
    private final int windowId;
    private final int slotId;

    public BundleClickPacket(int windowId, int slotId) {
        this.windowId = windowId;
        this.slotId = slotId;
    }

    public int getWindowId() {
        return windowId;
    }

    public int getSlotId() {
        return slotId;
    }

    public static void encode(BundleClickPacket msg, PacketBuffer buf) {
        buf.writeInt(msg.windowId);
        buf.writeInt(msg.slotId);
    }

    public static BundleClickPacket decode(PacketBuffer buf) {
        return new BundleClickPacket(buf.readInt(), buf.readInt());
    }

    public static void handle(BundleClickPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> BundleMod.handleServerBundleClick(context.getSender(), msg.windowId, msg.slotId));
        context.setPacketHandled(true);
    }
}
