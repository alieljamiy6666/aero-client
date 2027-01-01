package net.minecraft.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.Unpooled;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.world.storage.AeroDataPackNet;
import net.minecraft.world.storage.AeroDataPacks;

/**
 * Aero Client (Minecraft 1.20 batch 18): 1.20's Select Data Packs screen for the world being played (singleplayer):
 * the available packs on the left, the selected (enabled) ones on the right; clicking a pack moves it across, and
 * "Add Data Pack..." takes a .zip from your device into the world's datapacks folder. Changes reload the world's
 * data, as /datapack does.
 */
public class GuiAeroDataPacks extends GuiScreen {
	private static GuiAeroDataPacks open;

	private final GuiScreen parent;
	private final List<String[]> packs = new ArrayList<String[]>();
	private String error = "";
	private String status = "";
	private boolean waiting = true;

	public GuiAeroDataPacks(GuiScreen parent) {
		this.parent = parent;
	}

	public void initGui() {
		open = this;
		this.buttonList.clear();
		this.buttonList.add(new GuiButton(1, this.width / 2 - 154, this.height - 48, 150, 20, I18n.format("aero.datapack.add")));
		this.buttonList.add(new GuiButton(0, this.width / 2 + 4, this.height - 48, 150, 20, I18n.format("gui.done")));
		this.send("list");
	}

	/** The world keeps running (a paused integrated server wouldn't answer the screen). */
	public boolean doesGuiPauseGame() {
		return false;
	}

	public void onGuiClosed() {
		if (open == this) {
			open = null;
		}
	}

	void send(String what) {
		if (this.mc.getConnection() != null) {
			PacketBuffer b = new PacketBuffer(Unpooled.buffer());
			b.writeString(what);
			this.mc.getConnection().sendPacket(new CPacketCustomPayload(AeroDataPackNet.LIST, b));
			this.waiting = true;
		}
	}

	/** The server's answer (NetHandlerPlayClient). */
	public static void handle(PacketBuffer b) {
		String text = b.readStringFromBuffer(32767);
		GuiAeroDataPacks g = open;

		if (g == null) {
			return;
		}

		String[] lines = text.split("\n", -1);
		g.error = lines[0];
		g.packs.clear();

		for (int i = 1; i < lines.length; ++i) {
			String[] parts = lines[i].split("\t", -1);

			if (parts.length >= 4) {
				g.packs.add(parts);
			}
		}

		g.waiting = false;
		g.status = "";
	}

	/** For the tests: the packs as the screen has them ("id true|false"). */
	public List<String> aeroRows() {
		List<String> out = new ArrayList<String>();

		for (String[] p : this.packs) {
			out.add(p[0] + " " + p[1]);
		}

		return out;
	}

	public String aeroError() {
		return this.error;
	}

	public boolean aeroWaiting() {
		return this.waiting;
	}

	/** Sends a pack's .zip to the server, in pieces. */
	public void aeroUpload(String name, byte[] zip) {
		if (this.mc.getConnection() == null) {
			return;
		}

		int pieces = Math.max(1, (zip.length + AeroDataPackNet.PIECE - 1) / AeroDataPackNet.PIECE);

		for (int i = 0; i < pieces; ++i) {
			int from = i * AeroDataPackNet.PIECE, to = Math.min(zip.length, from + AeroDataPackNet.PIECE);
			byte[] piece = new byte[to - from];
			System.arraycopy(zip, from, piece, 0, piece.length);
			PacketBuffer b = new PacketBuffer(Unpooled.buffer());
			b.writeString(name);
			b.writeVarIntToBuffer(pieces);
			b.writeVarIntToBuffer(i);
			b.writeByteArray(piece);
			this.mc.getConnection().sendPacket(new CPacketCustomPayload(AeroDataPackNet.UPLOAD, b));
		}

		this.waiting = true;
		this.status = I18n.format("aero.datapack.uploading", name);
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.id == 0) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == 1) {
			EagRuntime.displayFileChooser("application/zip", "zip");
		}
	}

	public void updateScreen() {
		if (EagRuntime.fileChooserHasResult()) {
			FileChooserResult f = EagRuntime.getFileChooserResult();
			EagRuntime.clearFileChooserResult();

			if (f != null) {
				if (f.fileData.length > AeroDataPackNet.MAX_SIZE) {
					this.error = "aero.datapack.upload.toobig";
				} else {
					this.aeroUpload(f.fileName, f.fileData);
				}
			}
		}
	}

	private static final int ROW = 24, TOP = 48, COLUMN = 200;

	private int columnX(boolean selected) {
		return selected ? this.width / 2 + 4 : this.width / 2 - 204;
	}

	/** The packs in one column: the selected ones with the last one on (which wins) at the top, as in 1.20. */
	private List<String[]> column(boolean selected) {
		List<String[]> out = new ArrayList<String[]>();

		for (String[] p : this.packs) {
			if (Boolean.parseBoolean(p[1]) == selected) {
				out.add(selected ? 0 : out.size(), p);
			}
		}

		return out;
	}

	/** The pack under the mouse, or null. */
	private String[] at(int mouseX, int mouseY) {
		for (boolean selected : new boolean[] { false, true }) {
			List<String[]> col = this.column(selected);
			int x = this.columnX(selected);

			for (int i = 0; i < col.size(); ++i) {
				int y = TOP + i * ROW;

				if (y + ROW > this.height - 56) {
					break;
				}

				if (mouseX >= x && mouseX < x + COLUMN && mouseY >= y && mouseY < y + ROW - 2) {
					return col.get(i);
				}
			}
		}

		return null;
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);

		if (mouseButton != 0 || this.waiting) {
			return;
		}

		String[] p = this.at(mouseX, mouseY);

		if (p != null && !AeroDataPacks.VANILLA.equals(p[0])) {
			this.mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord
					.getMasterRecord(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 1.0F));
			this.send((Boolean.parseBoolean(p[1]) ? "disable " : "enable ") + p[0]);
		}
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(this.fontRendererObj, I18n.format("dataPack.title"), this.width / 2, 12, 16777215);
		String[] over = this.at(mouseX, mouseY);

		for (boolean selected : new boolean[] { false, true }) {
			int x = this.columnX(selected);
			this.drawCenteredString(this.fontRendererObj, I18n.format(selected ? "pack.selected.title" : "pack.available.title"), x + COLUMN / 2, 32,
					16777215);
			List<String[]> col = this.column(selected);

			for (int i = 0; i < col.size(); ++i) {
				String[] p = col.get(i);
				int y = TOP + i * ROW;

				if (y + ROW > this.height - 56) {
					break;
				}

				boolean hot = p == over && !AeroDataPacks.VANILLA.equals(p[0]);
				drawRect(x, y, x + COLUMN, y + ROW - 2, hot ? 0x60FFFFFF : 0x40000000);
				String name = p[0].startsWith("file/") ? p[0].substring(5) : p[0];
				this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(name, COLUMN - 8), x + 4, y + 2, 16777215);
				String desc = p[2];
				int format = 0;

				try {
					format = Integer.parseInt(p[3]);
				} catch (NumberFormatException e) {
					// (none)
				}

				if (format != 0 && format != AeroDataPacks.PACK_FORMAT) {
					desc = "\u00a7c" + I18n.format("pack.incompatible") + " \u00a77" + desc;
				}

				this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(desc, COLUMN - 8), x + 4, y + 12, 0xA0A0A0);
			}
		}

		String line = !this.status.isEmpty() ? this.status
				: !this.error.isEmpty() ? "\u00a7c" + I18n.format(this.error) : I18n.format("aero.datapack.hint");
		this.drawCenteredString(this.fontRendererObj, line, this.width / 2, this.height - 22, 0xA0A0A0);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
