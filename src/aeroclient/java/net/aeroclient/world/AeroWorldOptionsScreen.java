package net.aeroclient.world;

import java.io.IOException;
import java.util.List;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * Right-click a world in the world list: favorite (always at the top), put it in a folder (type a name, or pick a
 * folder you already have), or download a backup.
 */
public class AeroWorldOptionsScreen extends GuiScreen {

	private static final int ID_FAV = 1, ID_BACKUP = 2, ID_DONE = 3, ID_NONE = 4, ID_SEND = 5, ID_STORAGE = 6, ID_FOLDER = 100,
			MAX_CHIPS = 6;

	private final GuiScreen parent;
	private final String world, shown;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private GuiTextField folder;
	private List<String> folders;
	private float panelX, panelY, panelW, panelH;
	private int backupY;

	public AeroWorldOptionsScreen(GuiScreen parent, String world, String shown) {
		this.parent = parent;
		this.world = world;
		this.shown = shown;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.folders = WorldListPrefs.folders();
		int chips = Math.min(MAX_CHIPS, this.folders.size()) + 1;
		int chipRows = (chips + 2) / 3;
		this.panelW = Math.min(260, this.width - 16);
		this.panelH = 160 + chipRows * 18;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, y = (int) this.panelY + 26;
		this.buttonList.add(new GuiButton(ID_FAV, cx - 100, y, 200, 20, favLabel()));
		y += 40;
		String keep = this.folder == null ? WorldListPrefs.folderOf(this.world) : this.folder.getText();
		this.folder = new GuiTextField(0, this.fontRendererObj, cx - 98, y, 196, 16);
		this.folder.setMaxStringLength(WorldListPrefs.MAX_FOLDER);
		this.folder.setText(keep);
		y += 22;
		int cw = 64;
		for (int i = 0; i < chips; i++) {
			boolean none = i == chips - 1;
			String label = none ? "No folder" : TextUtil.trim(this.fontRendererObj, this.folders.get(i), cw - 6);
			this.buttonList.add(new GuiButton(none ? ID_NONE : ID_FOLDER + i, cx - 100 + (i % 3) * (cw + 4), y + (i / 3) * 18, cw,
					16, label));
		}
		y += chipRows * 18 + 16;
		this.backupY = y;
		this.buttonList.add(new GuiButton(ID_BACKUP, cx - 100, y, 98, 20, "Download Backup"));
		this.buttonList.add(new GuiButton(ID_SEND, cx + 2, y, 98, 20, "Send to a Friend"));
		this.buttonList.add(new GuiButton(ID_STORAGE, cx - 100, y + 24, 98, 20, "Storage..."));
		this.buttonList.add(new GuiButton(ID_DONE, cx + 2, y + 24, 98, 20, "Done"));
	}

	private String favLabel() {
		return WorldListPrefs.isFavorite(this.world) ? "Remove from Favorites" : "Add to Favorites (top of the list)";
	}

	private void saveFolder() {
		WorldListPrefs.setFolder(this.world, this.folder.getText());
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_FAV) {
			WorldListPrefs.setFavorite(this.world, !WorldListPrefs.isFavorite(this.world));
			button.displayString = favLabel();
		} else if (button.id == ID_NONE) {
			this.folder.setText("");
		} else if (button.id >= ID_FOLDER && button.id < ID_FOLDER + MAX_CHIPS) {
			this.folder.setText(this.folders.get(button.id - ID_FOLDER));
		} else if (button.id == ID_BACKUP) {
			saveFolder();
			WorldBackup.download(this.parent, this.world, this.shown);
		} else if (button.id == ID_DONE) {
			saveFolder();
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_SEND) {
			saveFolder();
			this.mc.displayGuiScreen(new AeroSendWorldScreen(this.parent, this.world, this.shown));
		} else if (button.id == ID_STORAGE) {
			saveFolder();
			this.mc.displayGuiScreen(new AeroStorageScreen(this.parent));
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1 || ((keyCode == 28 || keyCode == 156) && this.folder.isFocused())) {
			saveFolder();
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		this.folder.textboxKeyTyped(typedChar, keyCode);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.folder.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	public void updateScreen() {
		this.folder.updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.shown, cx, this.panelY + 9, (int) this.panelW - 20, Theme.accentLight);
		this.fontRendererObj.drawString("Folder (type a name or pick one)", (int) cx - 98, this.folder.yPosition - 11, Theme.textFaded);
		this.folder.drawTextBox();
		if (this.folder.getText().isEmpty() && !this.folder.isFocused()) {
			this.fontRendererObj.drawString("No folder", this.folder.xPosition + 4, this.folder.yPosition + 4, 0xFF8A93A0);
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, WorldBackup.status(this.world), cx, this.backupY - 11,
				(int) this.panelW - 20, Theme.textFaded);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
