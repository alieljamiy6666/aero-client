package net.aeroclient.account;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/**
 * Where the Aero server is. GitHub writes its address into
 * assets/minecraft/aeroclient/server.txt when it builds the game (from the
 * Cloudflare setup in docs/SERVER.md). An empty file means it isn't set up
 * yet: then accounts and friends say so, and everything else works as normal.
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

	/** True when this copy of Aero Client has a server to talk to. */
	public static boolean isSetUp() {
		return !url().isEmpty();
	}
}
