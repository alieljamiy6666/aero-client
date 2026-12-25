package net.aeroclient.world;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.world.storage.WorldSummary;

/**
 * Storage: how much of the browser's space the game uses (and may use), and how big each world is, biggest first, so
 * you can back up and delete before it runs out. Sizes are added up a world at a time while the screen is open.
 */
public class AeroStorageScreen extends GuiScreen {

	private static final int ROWS = 7;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final List<String[]> worlds = new ArrayList<>(); // folder, name
	private final List<Long> sizes = new ArrayList<>();
	private int next;
	private float panelX, panelY, panelW, panelH;

	public AeroStorageScreen(GuiScreen parent) {
		this.parent = parent;
	}

	private static int watchTicks;

	/** Once a session, about 30 seconds in: a warning if the browser's space is almost full. */
	public static void watch() {
		net.aeroclient.AeroClient.EVENTS.subscribe(net.aeroclient.event.TickEvent.class, e -> {
			watchTicks++;
			if (watchTicks == 400) {
				AeroExtras.storageEstimate(true);
			} else if (watchTicks == 600) {
				long[] b = browser();
				if (b != null && b[1] > 0L && b[0] > b[1] * 0.85D) {
					net.aeroclient.toast.Toasts.warning("Storage almost full", size(b[0]) + " of " + size(b[1])
							+ " used. Back up and delete worlds you don't play (right-click a world, Storage).");
				}
			}
		});
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 16);
		this.panelH = Math.min(this.height - 8, 74 + ROWS * 14 + 30);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		this.buttonList.add(new GuiButton(1, this.width / 2 - 50, (int) (this.panelY + this.panelH) - 26, 100, 20, "Done"));
		if (this.worlds.isEmpty()) {
			try {
				for (WorldSummary w : this.mc.getSaveLoader().getSaveList()) {
					String name = w.getDisplayName() == null || w.getDisplayName().isEmpty() ? w.getFileName() : w.getDisplayName();
					this.worlds.add(new String[] { w.getFileName(), name });
					this.sizes.add(-1L);
				}
			} catch (Throwable t) {
				AeroClient.LOGGER.warn("Storage: couldn't list the worlds: " + t);
			}
			AeroExtras.storageEstimate(true);
		}
	}

	@Override
	public void updateScreen() {
		if (this.next < this.worlds.size()) { // one world a tick, so the screen stays smooth
			this.sizes.set(this.next, sizeOf(this.worlds.get(this.next)[0]));
			this.next++;
			if (this.next == this.worlds.size()) {
				sortBiggestFirst();
			}
		}
	}

	private long sizeOf(String folder) {
		try {
			VFile2 levelDat = this.mc.getSaveLoader().getFile(folder, "level.dat");
			long total = 0L;
			for (VFile2 f : new VFile2(levelDat.getParent()).listFiles(true)) {
				total += Math.max(0, f.length());
			}
			return total;
		} catch (Throwable t) {
			return 0L;
		}
	}

	private void sortBiggestFirst() {
		for (int i = 0; i < this.sizes.size(); i++) {
			for (int j = i + 1; j < this.sizes.size(); j++) {
				if (this.sizes.get(j) > this.sizes.get(i)) {
					long s = this.sizes.get(i);
					this.sizes.set(i, this.sizes.get(j));
					this.sizes.set(j, s);
					String[] w = this.worlds.get(i);
					this.worlds.set(i, this.worlds.get(j));
					this.worlds.set(j, w);
				}
			}
		}
	}

	static String size(long bytes) {
		if (bytes < 0L) {
			return "...";
		}
		if (bytes >= 1073741824L) {
			return (bytes / 1073741824L) + "." + (bytes % 1073741824L * 10L / 1073741824L) + " GB";
		}
		if (bytes >= 1048576L) {
			return (bytes / 1048576L) + "." + (bytes % 1048576L * 10L / 1048576L) + " MB";
		}
		return (bytes / 1024L + 1L) + " KB";
	}

	/** The browser's numbers: { used, allowed }, or null if it doesn't say. */
	static long[] browser() {
		try {
			String s = AeroExtras.storageEstimate(false);
			if (s == null || s.isEmpty() || s.indexOf(',') < 0) {
				return null;
			}
			String[] p = s.split(",");
			return new long[] { Long.parseLong(p[0].trim()), Long.parseLong(p[1].trim()) };
		} catch (Throwable t) {
			return null;
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCentered(this.fontRendererObj, "Storage", cx, y + 8, Theme.accentLight);
		long[] b = browser();
		String line;
		float used = 0.0F;
		if (b == null || b[1] <= 0L) {
			line = "This browser doesn't say how much space there is.";
		} else {
			used = Math.min(1.0F, b[0] / (float) b[1]);
			line = size(b[0]) + " used of " + size(b[1]) + " (" + (int) (used * 100.0F) + "%)";
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, line, cx, y + 22, (int) w - 20, Theme.text);
		RenderUtil.roundedRect(x + 14, y + 36, w - 28, 8, 4.0F, Theme.withAlpha(0xFF2B3646, a));
		if (used > 0.0F) {
			int color = used > 0.85F ? 0xFFEF5350 : used > 0.6F ? 0xFFFFB74D : Theme.accent;
			RenderUtil.roundedRect(x + 14, y + 36, Math.max(8, (w - 28) * used), 8, 4.0F, Theme.withAlpha(color, a));
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, used > 0.85F ? "Almost full: back up and delete worlds you don't play."
				: "Your worlds, biggest first:", cx, y + 52, (int) w - 20, used > 0.85F ? 0xFFEF9A9A : Theme.textFaded);
		int shown = Math.min(ROWS, this.worlds.size());
		for (int i = 0; i < shown; i++) {
			float ry = y + 66 + i * 14;
			String size = size(this.sizes.get(i));
			int sw = this.fontRendererObj.getStringWidth(size);
			TextUtil.drawTrimmed(this.fontRendererObj, this.worlds.get(i)[1], x + 16, ry, (int) w - 40 - sw, Theme.text);
			this.fontRendererObj.drawString(size, (int) (x + w - 16 - sw), (int) ry, Theme.textFaded);
		}
		if (this.worlds.size() > ROWS) {
			TextUtil.drawCentered(this.fontRendererObj, "and " + (this.worlds.size() - ROWS) + " more", cx, y + 66 + ROWS * 14,
					Theme.textFaded);
		} else if (this.worlds.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "No worlds yet.", cx, y + 66, Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
