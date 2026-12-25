package net.aeroclient.util;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.apache.logging.log4j.LogManager;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Module;
import net.aeroclient.world.HostWorld;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.Minecraft;

/**
 * Builds the text of a bug report: what went wrong (in your words), the Aero version, browser, graphics, screen, where
 * you were, a few settings, the modules that are on and the last game messages. Everything goes through
 * {@link Privacy#scrub}, so it has no IPs, server addresses, keys or your names.
 */
public final class BugReports {

	public static final String[] KINDS = { "Glitched textures", "Slow or froze", "Crashed", "Menu or button",
			"Friends / Host World", "Something else" };
	/** The same, short enough for the buttons. */
	public static final String[] SHORT = { "Glitches", "Slow or froze", "Crashed", "Menu or button", "Friends & Host",
			"Something else" };

	/** How many of the last game messages go in. */
	private static final int LOG_LINES = 60;

	private static final long STARTED = System.currentTimeMillis();

	private BugReports() {
	}

	public static String build(String kind, String note) {
		StringBuilder b = new StringBuilder();
		b.append("Aero Client bug report\n");
		b.append("What went wrong: ").append(kind == null ? "(not picked)" : kind).append('\n');
		b.append("What happened: ").append(note == null || note.trim().isEmpty() ? "(not written)" : note.trim()).append("\n\n");
		Minecraft mc = Minecraft.getMinecraft();
		line(b, "Aero Client", AeroClient.VERSION + " (Minecraft 1.12.2, " + safe(EagRuntime::getVersion) + ")");
		line(b, "Platform", safe(() -> String.valueOf(EagRuntime.getPlatformType())));
		line(b, "Browser", safe(EagRuntime::getUserAgentString));
		line(b, "Graphics", safe(net.lax1dude.eaglercraft.internal.PlatformRuntime::getGLRenderer) + " ("
				+ safe(net.lax1dude.eaglercraft.internal.PlatformRuntime::getGLVersion) + ")");
		line(b, "Screen", mc.displayWidth + "x" + mc.displayHeight + ", GUI scale " + mc.gameSettings.guiScale + ", "
				+ Minecraft.getDebugFPS() + " FPS");
		line(b, "Where", where(mc));
		line(b, "Settings", "render distance " + mc.gameSettings.renderDistanceChunks + ", max framerate "
				+ (mc.gameSettings.limitFramerate >= 260 ? "unlimited" : String.valueOf(mc.gameSettings.limitFramerate))
				+ ", graphics " + (mc.gameSettings.fancyGraphics ? "fancy" : "fast") + ", profile "
				+ safe(net.aeroclient.config.ConfigManager::getActiveProfile));
		List<String> on = new ArrayList<>();
		try {
			for (Module m : AeroClient.MODULES.getModules()) {
				if (m.isEnabled()) {
					on.add(m.getName());
				}
			}
		} catch (Throwable t) {
		}
		line(b, "Modules on (" + on.size() + ")", String.join(", ", on));
		long played = (System.currentTimeMillis() - STARTED) / 60000L;
		line(b, "Time", new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()) + " (game open " + played + " min)");
		b.append("\nLast game messages:\n");
		List<String> log = LogManager.recentLines();
		for (int i = Math.max(0, log.size() - LOG_LINES); i < log.size(); i++) {
			b.append(log.get(i)).append('\n');
		}
		return Privacy.scrub(b.toString());
	}

	private static String where(Minecraft mc) {
		try {
			if (mc.world == null) {
				return "a menu (" + (mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName()) + ")";
			}
			if (HostWorld.isHosting()) {
				return "Host World (hosting your world for friends)";
			}
			if (HostWorld.inFriendsWorld()) {
				return "a friend's world (Host World)";
			}
			if (mc.isIntegratedServerRunning()) {
				return "a singleplayer world";
			}
			return "a server";
		} catch (Throwable t) {
			return "unknown";
		}
	}

	private static void line(StringBuilder b, String name, String value) {
		b.append(name).append(": ").append(value).append('\n');
	}

	private interface Getter {
		String get() throws Throwable;
	}

	private static String safe(Getter g) {
		try {
			String s = g.get();
			return s == null ? "unknown" : s;
		} catch (Throwable t) {
			return "unknown";
		}
	}
}
