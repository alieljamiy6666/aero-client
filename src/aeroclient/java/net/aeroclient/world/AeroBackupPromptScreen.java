package net.aeroclient.world;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** After you leave a world: "Back up My World?" with Download Backup, Not Now and Don't Ask for This World. */
public class AeroBackupPromptScreen extends GuiScreen {

	private static final int ID_BACKUP = 1, ID_LATER = 2, ID_NEVER = 3;

	private final GuiScreen next;
	private final String folder, shown;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private float panelX, panelY, panelW, panelH;

	public AeroBackupPromptScreen(GuiScreen next, String folder, String shown) {
		this.next = next;
		this.folder = folder;
		this.shown = shown;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 16);
		this.panelH = 128;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, y = (int) this.panelY + 74;
		this.buttonList.add(new GuiButton(ID_BACKUP, cx - 100, y, 200, 20, "Download Backup"));
		this.buttonList.add(new GuiButton(ID_LATER, cx - 100, y + 24, 98, 20, "Not Now"));
		this.buttonList.add(new GuiButton(ID_NEVER, cx + 2, y + 24, 98, 20, "Don't Ask Again"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_BACKUP) {
			WorldBackup.download(this.next, this.folder, this.shown);
		} else if (button.id == ID_LATER) {
			this.mc.displayGuiScreen(this.next);
		} else if (button.id == ID_NEVER) {
			WorldBackup.setNeverAsk(this.folder, true);
			this.mc.displayGuiScreen(this.next);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.next);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);
		float cx = this.width / 2.0F, y = this.panelY;
		int w = (int) this.panelW - 20;
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Back up " + this.shown + "?", cx, y + 9, w, Theme.accentLight);
		long last = WorldBackup.lastBackup(this.folder);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, last <= 0L ? "This world has never been backed up."
				: WorldBackup.status(this.folder) + ".", cx, y + 24, w, Theme.text);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "If the browser's data gets cleared, a backup", cx, y + 38, w, Theme.textFaded);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "brings it back (Create New World, Load EPK File).", cx, y + 49, w,
				Theme.textFaded);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
