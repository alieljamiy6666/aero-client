package net.aeroclient.world;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.module.utility.WorldBackupModule;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerBusy;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket05RequestData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * World backups: a copy of a singleplayer world as an .epk file in your downloads. Browsers (school Chromebooks most of
 * all) can clear their saved data, and the worlds go with it; a backup can be loaded again with Create New World, Load
 * EPK File. Remembers when each world was last backed up, and after you leave a world it reminds you (or backs it up by
 * itself), as set in the World Backup module.
 */
public final class WorldBackup {

	private static final String STORAGE_KEY = "aeroBackups";
	private static final long DAY = 24L * 60L * 60L * 1000L;

	private static JSONObject data;
	private static String sessionWorld;
	private static long sessionStart;

	private WorldBackup() {
	}

	// ---- what's saved ----

	private static JSONObject data() {
		if (data == null) {
			try {
				byte[] b = EagRuntime.getStorage(STORAGE_KEY);
				data = b == null ? null : new JSONObject(new String(b, StandardCharsets.UTF_8));
			} catch (Throwable t) {
				data = null;
			}
			if (data == null || data.optInt("v", 0) != 1) {
				data = new JSONObject();
				data.put("v", 1);
			}
			if (data.optJSONObject("worlds") == null) {
				data.put("worlds", new JSONObject());
			}
		}
		return data;
	}

	private static JSONObject world(String folder, boolean make) {
		JSONObject worlds = data().getJSONObject("worlds");
		JSONObject w = worlds.optJSONObject(folder);
		if (w == null && make) {
			w = new JSONObject();
			worlds.put(folder, w);
		}
		return w;
	}

	private static void save() {
		try {
			EagRuntime.setStorage(STORAGE_KEY, data().toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
		}
	}

	/** When this world was last backed up (milliseconds), or 0 if never. */
	public static long lastBackup(String folder) {
		JSONObject w = folder == null ? null : world(folder, false);
		return w == null ? 0L : w.optLong("last", 0L);
	}

	/** Forgets everything about a world's backups (a deleted world, or a test starting over). */
	public static void forget(String folder) {
		if (data().getJSONObject("worlds").remove(folder) != null) {
			save();
		}
	}

	public static boolean neverAsk(String folder) {
		JSONObject w = folder == null ? null : world(folder, false);
		return w != null && w.optBoolean("never", false);
	}

	public static void setNeverAsk(String folder, boolean never) {
		world(folder, true).put("never", never);
		save();
	}

	/** "Backed up today", "Backed up 3 days ago", "Not backed up yet". */
	public static String status(String folder) {
		long last = lastBackup(folder);
		if (last <= 0L) {
			return "Not backed up yet";
		}
		long days = (System.currentTimeMillis() - last) / DAY;
		return days <= 0 ? "Backed up today" : days == 1 ? "Backed up yesterday" : "Backed up " + days + " days ago";
	}

	// ---- playing time ----

	/** Called when a singleplayer world starts. */
	public static void noteStarted(String folder) {
		sessionWorld = folder;
		sessionStart = System.currentTimeMillis();
	}

	private static long minutesPlayed(String folder) {
		if (folder == null || !folder.equals(sessionWorld) || sessionStart <= 0L) {
			return 0L;
		}
		return (System.currentTimeMillis() - sessionStart) / 60000L;
	}

	// ---- leaving a world ----

	/**
	 * The screen to show after you leave your own singleplayer world and it has stopped: the reminder, the automatic
	 * backup, or just {@code next}, as set in the World Backup module.
	 */
	public static GuiScreen afterQuit(GuiScreen next) {
		try {
			String folder = AeroClient.singleplayerWorld;
			WorldBackupModule m = WorldBackupModule.get();
			if (folder == null || m == null || !m.isEnabled() || neverAsk(folder)) {
				return next;
			}
			if (minutesPlayed(folder) < m.minMinutes()) {
				return next;
			}
			String shown = HostWorld.loadedWorldName == null || HostWorld.loadedWorldName.isEmpty() ? folder : HostWorld.loadedWorldName;
			long since = System.currentTimeMillis() - lastBackup(folder);
			if (m.automatic()) {
				return since >= DAY ? new Starter(next, folder, shown, true) : next;
			}
			return since >= m.remindDays() * DAY ? new AeroBackupPromptScreen(next, folder, shown) : next;
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("World backup: " + t);
			return next;
		}
	}

	// ---- making a backup ----

	/** Makes a backup of a world now (it must not be open) and puts the file in your downloads, then shows next. */
	public static void download(GuiScreen next, String folder, String shownName) {
		Minecraft.getMinecraft().displayGuiScreen(new Starter(next, folder, shownName, false));
	}

	/** Makes a backup of a world in memory for something else (sending it to a friend): then(bytes), null if it failed. */
	public static void export(GuiScreen next, String folder, String shownName, java.util.function.Consumer<byte[]> then) {
		Starter s = new Starter(next, folder, shownName, false);
		s.then = then;
		Minecraft.getMinecraft().displayGuiScreen(s);
	}

	static String fileName(String shownName) {
		String clean = shownName.replaceAll("[\\\\/:*?\"<>|]+", "").trim();
		if (clean.isEmpty()) {
			clean = "world";
		}
		return clean + " backup " + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + ".epk";
	}

	/** Starts the export on its first tick (the world has stopped by then), and shows the "Exporting" screen. */
	static final class Starter extends GuiScreen {

		private final GuiScreen next;
		private final String folder, shown;
		private final boolean auto;
		private boolean started;
		java.util.function.Consumer<byte[]> then;

		Starter(GuiScreen next, String folder, String shown, boolean auto) {
			this.next = next;
			this.folder = folder;
			this.shown = shown;
			this.auto = auto;
		}

		@Override
		public void updateScreen() {
			if (this.started) {
				return;
			}
			this.started = true;
			if (!SingleplayerServerController.isReady()) {
				Toasts.warning("Backup not made", "The world was still busy. Try again from Edit in the world list.");
				this.mc.displayGuiScreen(this.next);
				if (this.then != null) {
					this.then.accept(null);
				}
				return;
			}
			AeroClient.LOGGER.info("World backup: exporting \"" + this.folder + "\"");
			SingleplayerServerController.exportWorld(this.folder, IPCPacket05RequestData.REQUEST_LEVEL_EAG);
			Finisher f = new Finisher(this.next, this.folder, this.shown, this.auto);
			f.then = this.then;
			this.mc.displayGuiScreen(new GuiScreenIntegratedServerBusy(f, "singleplayer.busy.exporting.1",
					"singleplayer.failed.exporting.1", SingleplayerServerController::isReady));
		}

		@Override
		public void drawScreen(int mouseX, int mouseY, float partialTicks) {
			this.drawDefaultBackground();
			this.drawCenteredString(this.fontRendererObj, "Backing up " + this.shown + "...", this.width / 2, this.height / 2 - 4,
					0xFFFFFF);
		}
	}

	/** Gets the file from the export and downloads it. */
	static final class Finisher extends GuiScreen {

		private final GuiScreen next;
		private final String folder, shown;
		private final boolean auto;
		java.util.function.Consumer<byte[]> then;

		Finisher(GuiScreen next, String folder, String shown, boolean auto) {
			this.next = next;
			this.folder = folder;
			this.shown = shown;
			this.auto = auto;
		}

		@Override
		public void updateScreen() {
			byte[] file = SingleplayerServerController.getExportResponse();
			if (this.then != null) { // for something else (sending it to a friend), not a download
				this.mc.displayGuiScreen(this.next);
				if (file == null || file.length == 0) {
					Toasts.error("Couldn't read the world", "Your world is still fine. Try again.");
					this.then.accept(null);
				} else {
					this.then.accept(file);
				}
				return;
			}
			if (file == null || file.length == 0) {
				Toasts.error("Backup failed", "Couldn't make a backup of " + this.shown + ". Your world is still fine.");
			} else {
				String name = fileName(this.shown);
				EagRuntime.downloadFileWithName(name, file);
				world(this.folder, true).put("last", System.currentTimeMillis());
				save();
				String size = file.length >= 1048576 ? (file.length / 1048576) + "." + (file.length % 1048576 * 10 / 1048576) + " MB"
						: (file.length / 1024 + 1) + " KB";
				Toasts.success(this.auto ? "World backed up by itself" : "World backed up",
						name + " (" + size + ") is in your downloads.");
				AeroClient.LOGGER.info("World backup: saved \"" + name + "\" (" + file.length + " bytes)");
			}
			this.mc.displayGuiScreen(this.next);
		}

		@Override
		public void drawScreen(int mouseX, int mouseY, float partialTicks) {
			this.drawDefaultBackground();
		}
	}
}
