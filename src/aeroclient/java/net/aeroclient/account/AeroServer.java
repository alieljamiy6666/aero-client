package net.aeroclient.account;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/**
 * Where the Aero server is, if there is one. GitHub writes its address into
 * assets/minecraft/aeroclient/server.txt when it builds the game (only if
 * someone set one up, see docs/SERVER.md). With no server, Aero Client uses
 * its built-in network (aeronet.js) for accounts, friends, chats and the
 * party, so nothing needs setting up.
 */
public final class AeroServer {

	private static final ResourceLocation FILE = new ResourceLocation("aeroclient/server.txt");
	private static String url;

	private AeroServer() {
	}

	/** The server's address without a "/" at the end, or "" if there isn't one. */
	public static String url() {
		if (url == null) {
			String found = AeroExtras.serverOverride();
			if (found == null || found.trim().isEmpty()) {
				found = "";
				try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(FILE).getInputStream()) {
					byte[] all = new byte[4096];
					int n = 0, r;
					while (n < all.length && (r = in.read(all, n, all.length - n)) > 0) {
						n += r;
					}
					found = new String(all, 0, n, StandardCharsets.UTF_8);
				} catch (Throwable t) {
					found = "";
				}
			}
			found = found.trim();
			while (found.endsWith("/")) {
				found = found.substring(0, found.length() - 1);
			}
			// only real web addresses (https, or http for testing on this computer)
			if (!found.startsWith("https://") && !found.startsWith("http://localhost") && !found.startsWith("http://127.0.0.1")) {
				found = "";
			}
			url = found;
		}
		return url;
	}

	/** True when accounts, friends and the party work: with an Aero server, or with the built-in network. */
	public static boolean isSetUp() {
		return !url().isEmpty() || builtIn();
	}

	private static final ResourceLocation NET = new ResourceLocation("aeroclient/aeronet.js");
	private static int netState = -1; // -1 not checked yet, 0 no, 1 yes

	/**
	 * True when there's no Aero server and the built-in network is used
	 * instead: accounts, chats, groups and the party go (locked) through free
	 * public message relays. Browser only.
	 */
	public static boolean builtIn() {
		if (!url().isEmpty()) {
			return false;
		}
		if (netState < 0) {
			netState = 0;
			try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(NET).getInputStream()) {
				java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
				byte[] buf = new byte[16384];
				int r;
				while ((r = in.read(buf)) > 0) {
					out.write(buf, 0, r);
				}
				AeroExtras.netInstall(new String(out.toByteArray(), StandardCharsets.UTF_8));
				netState = AeroExtras.netSupported() ? 1 : 0;
			} catch (Throwable t) {
				netState = 0;
			}
			net.aeroclient.AeroClient.LOGGER.info(netState == 1 ? "Aero accounts: using the built-in network (no server needed)"
					: "Aero accounts: no server and no built-in network here");
		}
		return netState == 1;
	}
}
