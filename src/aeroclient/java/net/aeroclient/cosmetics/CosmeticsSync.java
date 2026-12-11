package net.aeroclient.cosmetics;

import java.util.HashMap;
import java.util.Map;

import io.netty.buffer.Unpooled;
import net.aeroclient.AeroClient;
import net.aeroclient.module.cosmetics.CosmeticsModule;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.network.play.server.SPacketCustomPayload;

/**
 * Optional cape sharing through a plugin message channel, so a server (like
 * Youth Center SMP) can show Aero capes to other Aero players. It's off until
 * you turn on "Share With Server", and does nothing at all on servers that
 * don't support it. Only built-in capes are shared, never your own picture.
 *
 * The full description for server plugin makers is in
 * docs/cosmetics-protocol.md. In short, every message on the channel
 * {@value #CHANNEL} starts with a version byte (1) and a type byte:
 *
 * <pre>
 * client to server   1 HELLO   capeId   (sent after joining)
 *                    2 SET     capeId   (sent when you pick another cape)
 * server to client  16 PLAYER  uuid, capeId ("none" removes it)
 *                   17 CLEAR             (forget every other player's cape)
 * </pre>
 *
 * Strings are Minecraft strings (VarInt length + UTF-8), at most 32 characters.
 */
public final class CosmeticsSync {

	/** The plugin message channel. Exactly 20 characters, the longest name Minecraft 1.12 allows. */
	public static final String CHANNEL = "aeroclient:cosmetics";
	public static final int VERSION = 1;
	public static final int HELLO = 1, SET = 2, PLAYER = 16, CLEAR = 17;
	private static final int MAX_ID = 32;
	/** Most other players remembered, so a misbehaving server can't fill up memory. */
	private static final int MAX_PLAYERS = 1000;

	private static final Map<EaglercraftUUID, String> others = new HashMap<>();
	private static boolean registered = false;

	private CosmeticsSync() {
	}

	/** Joined a server or world: forget the old server's capes, then say hello if sharing is on. */
	public static void onJoin() {
		others.clear();
		registered = false;
		if (CosmeticsModule.sharing()) {
			hello();
		}
	}

	/** Sharing was turned on or off while playing. */
	public static void onSharingChanged(boolean on) {
		if (on) {
			hello();
		} else {
			send(SET, Capes.NONE); // tell the server to stop showing our cape
			others.clear();
		}
	}

	/** You picked another cape. */
	public static void onCapeChanged() {
		if (CosmeticsModule.sharing() && registered) {
			send(SET, sharedId());
		}
	}

	/** The built-in cape another player is wearing, as told by the server, or null. */
	public static String capeOf(EaglercraftUUID player) {
		return others.isEmpty() ? null : others.get(player);
	}

	private static String sharedId() {
		String id = CosmeticsModule.selectedId();
		return Capes.isBuiltIn(id) ? id : Capes.NONE; // your own picture stays on your computer
	}

	private static void hello() {
		NetHandlerPlayClient net = Minecraft.getMinecraft().getConnection();
		if (net == null) {
			return;
		}
		try {
			// "REGISTER" tells the server we understand this channel
			PacketBuffer reg = new PacketBuffer(Unpooled.buffer());
			reg.writeBytes(CHANNEL.getBytes("UTF-8"));
			net.sendPacket(new CPacketCustomPayload("REGISTER", reg));
			registered = true;
			send(HELLO, sharedId());
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't start cape sharing: " + t);
		}
	}

	private static void send(int type, String capeId) {
		NetHandlerPlayClient net = Minecraft.getMinecraft().getConnection();
		if (net == null || !registered) {
			return;
		}
		try {
			PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
			buf.writeByte(VERSION);
			buf.writeByte(type);
			buf.writeString(capeId);
			net.sendPacket(new CPacketCustomPayload(CHANNEL, buf));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't send cape: " + t);
		}
	}

	/**
	 * A plugin message arrived. Returns true if it was on our channel (it's
	 * then used up, even if it was broken or sharing is off).
	 */
	public static boolean handle(SPacketCustomPayload packet) {
		if (!CHANNEL.equals(packet.getChannelName())) {
			return false;
		}
		if (!CosmeticsModule.sharing()) {
			return true; // not sharing: ignore what the server says
		}
		try {
			PacketBuffer buf = packet.getBufferData();
			if (buf.readUnsignedByte() != VERSION) { // reading past the end throws, and is ignored below
				return true; // a version we don't know: ignore it safely
			}
			int type = buf.readUnsignedByte();
			if (type == PLAYER) {
				EaglercraftUUID uuid = buf.readUuid();
				String id = buf.readStringFromBuffer(MAX_ID);
				if (Capes.isBuiltIn(id)) {
					if (others.size() < MAX_PLAYERS || others.containsKey(uuid)) {
						others.put(uuid, id);
					}
				} else {
					others.remove(uuid); // "none", or a cape this version doesn't have
				}
			} else if (type == CLEAR) {
				others.clear();
			}
		} catch (Throwable t) {
			// a broken message: ignore it, never crash or disconnect
		}
		return true;
	}
}
