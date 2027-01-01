package net.minecraft.world.storage;

import java.util.HashMap;
import java.util.Map;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketCustomPayload;

/**
 * Aero Client (Minecraft 1.20 batch 18): the Data Packs screen talking to the server (the world runs on the
 * integrated server, in a worker in the browser). "AERO|Packs": the screen asks for the list, or to turn a pack on
 * or off; the server answers with an error key (or nothing) and a line per pack: id, on, description, format.
 * "AERO|PackUp": a pack's .zip, sent in pieces. Both need the player to be allowed to use /datapack.
 */
public final class AeroDataPackNet {
	public static final String LIST = "AERO|Packs";
	public static final String UPLOAD = "AERO|PackUp";
	/** A piece of an upload (a client payload can be 32767 bytes at most). */
	public static final int PIECE = 30000;
	public static final int MAX_SIZE = AeroDataPacks.MAX_SIZE;

	private static final Map<String, byte[][]> UPLOADS = new HashMap<String, byte[][]>();

	private AeroDataPackNet() {
	}

	/** Handles one of the screen's payloads on the server; false if the channel isn't one of these. */
	public static boolean handle(EntityPlayerMP player, String channel, PacketBuffer b) {
		if (LIST.equals(channel)) {
			String what = b.readStringFromBuffer(32767);

			if (!player.canCommandSenderUseCommand(2, "datapack")) {
				reply(player, "commands.generic.permission");
				return true;
			}

			AeroDataPacks packs = AeroDataPacks.current();

			if (packs == null) {
				reply(player, "commands.generic.exception");
				return true;
			}

			String error = "";

			if (what.startsWith("enable ")) {
				String id = what.substring(7);

				if (packs.pack(id) != null && !packs.isEnabled(id)) {
					packs.enable(id, "last", null);
					player.mcServer.func_193031_aM();
				}
			} else if (what.startsWith("disable ")) {
				String id = what.substring(8);

				if (AeroDataPacks.VANILLA.equals(id)) {
					error = "aero.commands.datapack.vanilla";
				} else if (packs.isEnabled(id)) {
					packs.disable(id);
					player.mcServer.func_193031_aM();
				}
			}

			reply(player, error);
			return true;
		}

		if (UPLOAD.equals(channel)) {
			String name = b.readStringFromBuffer(256);
			int pieces = b.readVarIntFromBuffer();
			int index = b.readVarIntFromBuffer();
			byte[] bytes = b.readByteArray();

			if (!player.canCommandSenderUseCommand(2, "datapack")) {
				reply(player, "commands.generic.permission");
				return true;
			}

			String key = player.getName() + "\n" + name;

			if (pieces < 1 || (long) pieces * PIECE > MAX_SIZE + PIECE || index < 0 || index >= pieces || bytes.length > PIECE) {
				UPLOADS.remove(key);
				reply(player, "aero.datapack.upload.failed");
				return true;
			}

			byte[][] parts = UPLOADS.get(key);

			if (parts == null || parts.length != pieces) {
				UPLOADS.put(key, parts = new byte[pieces][]);
			}

			parts[index] = bytes;
			int total = 0;

			for (byte[] p : parts) {
				if (p == null) {
					return true; // (more to come)
				}

				total += p.length;
			}

			UPLOADS.remove(key);
			byte[] zip = new byte[total];
			int at = 0;

			for (byte[] p : parts) {
				System.arraycopy(p, 0, zip, at, p.length);
				at += p.length;
			}

			AeroDataPacks packs = AeroDataPacks.current();
			String id = packs == null ? null : packs.add(name, zip);

			if (id == null) {
				reply(player, "aero.datapack.upload.notapack");
			} else {
				player.mcServer.func_193031_aM();
				reply(player, "");
			}

			return true;
		}

		return false;
	}

	/** Sends the screen the packs (and an error key, or ""). */
	static void reply(EntityPlayerMP player, String error) {
		StringBuilder s = new StringBuilder(error);
		AeroDataPacks packs = AeroDataPacks.current();

		if (packs != null) {
			// (the enabled ones first, in their order, then the rest)
			java.util.List<String> ids = new java.util.ArrayList<String>(packs.enabled());
			ids.addAll(packs.availableIds());

			for (String id : ids) {
				AeroDataPacks.Pack p = packs.pack(id);
				s.append('\n').append(id).append('\t').append(packs.isEnabled(id)).append('\t')
						.append(p.description.replace('\t', ' ').replace('\n', ' ')).append('\t').append(p.format);
			}
		}

		String text = s.length() > 32000 ? s.substring(0, 32000) : s.toString();
		PacketBuffer b = new PacketBuffer(Unpooled.buffer());
		b.writeString(text);
		player.connection.sendPacket(new SPacketCustomPayload(LIST, b));
	}

	/** For the tests: forgets half-sent uploads. */
	public static void clear() {
		UPLOADS.clear();
	}
}
