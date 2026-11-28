package net.aeroclient.server;

import io.netty.buffer.Unpooled;
import net.aeroclient.AeroClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;

/**
 * Tells servers that you're playing on Aero Client, so a server can (for
 * example) welcome Aero players or turn on extras made for them.
 *
 * When you join, two small messages are sent, both normal Minecraft
 * "plugin messages":
 * <ul>
 * <li>{@code MC|Brand}: the client's name, {@value #BRAND}. Every Minecraft
 * client sends this one (normal clients send "vanilla").</li>
 * <li>{@value #CHANNEL}: the name and version, for servers that want to know
 * exactly which Aero Client you have.</li>
 * </ul>
 * Nothing else about you or your computer is sent. See
 * docs/server-integration.md for how a server reads them.
 */
public final class AeroBrand {

	/** What the server sees as your client brand. */
	public static final String BRAND = AeroClient.NAME;
	/** Plugin channel with the name and version (at most 20 letters, a Minecraft 1.12 limit). */
	public static final String CHANNEL = "aeroclient:brand";
	/** Format of the {@link #CHANNEL} message; goes up if it ever changes. */
	public static final int FORMAT = 1;

	private AeroBrand() {
	}

	/** Builds the {@code MC|Brand} message. */
	public static CPacketCustomPayload brandPacket() {
		return new CPacketCustomPayload("MC|Brand", new PacketBuffer(Unpooled.buffer()).writeString(BRAND));
	}

	/**
	 * Sends the {@value #CHANNEL} message: first "REGISTER" (so the server
	 * knows Aero Client understands this channel), then the format number,
	 * name and version.
	 */
	public static void sendHello(NetHandlerPlayClient net) {
		if (net == null) {
			return;
		}
		try {
			PacketBuffer reg = new PacketBuffer(Unpooled.buffer());
			reg.writeBytes(CHANNEL.getBytes("UTF-8"));
			net.sendPacket(new CPacketCustomPayload("REGISTER", reg));

			PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
			buf.writeByte(FORMAT);
			buf.writeString(AeroClient.NAME);
			buf.writeString(AeroClient.VERSION);
			net.sendPacket(new CPacketCustomPayload(CHANNEL, buf));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't send the Aero Client brand: " + t);
		}
	}
}
