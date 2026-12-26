package net.minecraft.client.gui;

import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import java.io.IOException;
import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.sp.gui.GuiScreenCreateWorldSelection;
import net.minecraft.client.resources.I18n;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiWorldSelection extends GuiScreen {
	private static final Logger LOGGER = LogManager.getLogger();

	/** The screen to return to when this closes (always Main Menu). */
	protected GuiScreen prevScreen;
	protected String title = "Select world";

	/**
	 * Tooltip displayed a world whose version is different from this client's
	 */
	private String worldVersTooltip;
	private GuiButton deleteButton;
	private GuiButton selectButton;
	private GuiButton renameButton;
	private GuiButton copyButton;
	private GuiListWorldSelection selectionList;

	public GuiWorldSelection(GuiScreen screenIn) {
		this.prevScreen = screenIn;
	}

	/**
	 * Adds the buttons (and other controls) to the screen in question. Called when
	 * the GUI is displayed and when the window resizes, the buttonList is cleared
	 * beforehand.
	 */
	public void initGui() {
		this.title = I18n.format("selectWorld.title");
		this.selectionList = new GuiListWorldSelection(this, this.mc, this.width, this.height, 32, this.height - 64,
				36);
		this.postInit();
	}

	/**
	 * Handles mouse input.
	 */
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.selectionList.handleMouseInput();
	}

	// Aero Client: the better world list's top bar (search, sort, folders); right-click a world for more
	private GuiTextField aeroSearch;
	private GuiButton aeroSort, aeroFolders;

	private void aeroTopBar() {
		String keep = this.aeroSearch == null ? net.aeroclient.world.WorldListPrefs.search : this.aeroSearch.getText();
		this.aeroSearch = new GuiTextField(90, this.fontRendererObj, this.width / 2 - 153, 7, 138, 18);
		this.aeroSearch.setMaxStringLength(40);
		this.aeroSearch.setText(keep);
		this.aeroSort = this.addButton(new GuiButton(91, this.width / 2 - 10, 6, 80, 20, aeroSortLabel()));
		this.aeroFolders = this.addButton(new GuiButton(92, this.width / 2 + 74, 6, 80, 20, aeroFolderLabel()));
	}

	private static String aeroSortLabel() {
		return "Sort: " + net.aeroclient.world.WorldListPrefs.SORTS[net.aeroclient.world.WorldListPrefs.sortIndex()];
	}

	private String aeroFolderLabel() {
		return net.aeroclient.util.TextUtil.trim(this.fontRendererObj, net.aeroclient.world.WorldListPrefs.folderLabel(), 72);
	}

	/** Aero Client: shows the list again after the search, sort, a folder or a favorite changed. */
	public void aeroArrange() {
		net.aeroclient.world.WorldListPrefs.search = this.aeroSearch == null ? "" : this.aeroSearch.getText();
		this.selectionList.arrange();
		if (this.aeroSort != null) {
			this.aeroSort.displayString = aeroSortLabel();
			this.aeroFolders.displayString = aeroFolderLabel();
		}
	}

	public void postInit() {
		this.aeroTopBar(); // Aero Client
		this.selectButton = this.addButton(
				new GuiButton(1, this.width / 2 - 154, this.height - 52, 150, 20, I18n.format("selectWorld.select")));
		this.addButton(
				new GuiButton(3, this.width / 2 + 4, this.height - 52, 150, 20, I18n.format("selectWorld.create")));
		this.renameButton = this.addButton(
				new GuiButton(4, this.width / 2 - 154, this.height - 28, 72, 20, I18n.format("selectWorld.edit")));
		this.deleteButton = this.addButton(
				new GuiButton(2, this.width / 2 - 76, this.height - 28, 72, 20, I18n.format("selectWorld.delete")));
		this.copyButton = this.addButton(
				new GuiButton(5, this.width / 2 + 4, this.height - 28, 72, 20, I18n.format("selectWorld.recreate")));
		this.addButton(new GuiButton(0, this.width / 2 + 82, this.height - 28, 72, 20, I18n.format("gui.cancel")));
		this.selectButton.enabled = false;
		this.deleteButton.enabled = false;
		this.renameButton.enabled = false;
		this.copyButton.enabled = false;
	}

	/**
	 * Called by the controls from the buttonList when activated. (Mouse pressed for
	 * buttons)
	 */
	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.enabled) {
			GuiListWorldSelectionEntry guilistworldselectionentry = this.selectionList.getSelectedWorld();

			if (button.id == 2) {
				if (guilistworldselectionentry != null) {
					guilistworldselectionentry.deleteWorld();
				}
			} else if (button.id == 1) {
				if (guilistworldselectionentry != null) {
					guilistworldselectionentry.joinWorld();
				}
			} else if (button.id == 3) {
				this.mc.displayGuiScreen(new GuiScreenCreateWorldSelection(this));
			} else if (button.id == 4) {
				if (guilistworldselectionentry != null) {
					guilistworldselectionentry.editWorld();
				}
			} else if (button.id == 0) {
				this.mc.displayGuiScreen(this.prevScreen);
			} else if (button.id == 5 && guilistworldselectionentry != null) {
				guilistworldselectionentry.recreateWorld();
			} else if (button.id == 91) { // Aero Client: sort
				net.aeroclient.world.WorldListPrefs.nextSort();
				this.aeroArrange();
			} else if (button.id == 92) { // Aero Client: which folder
				if (net.aeroclient.world.WorldListPrefs.folders().isEmpty()) {
					net.aeroclient.toast.Toasts.info("No folders yet", net.aeroclient.input.TouchInput.touchMode() ? "Hold a world to put it in a folder." : "Right-click a world to put it in a folder."); // Aero Client: phones hold
				}
				net.aeroclient.world.WorldListPrefs.nextFolderShown();
				this.aeroArrange();
			}
		}
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.worldVersTooltip = null;
		this.selectionList.drawScreen(mouseX, mouseY, partialTicks);
		// Aero Client: the search box instead of the title
		this.aeroSearch.drawTextBox();
		if (this.aeroSearch.getText().isEmpty() && !this.aeroSearch.isFocused()) {
			this.fontRendererObj.drawString("Search worlds...", this.width / 2 - 149, 12, 0xFF8A93A0);
		}
		if (this.selectionList.getSize() == 0 && this.selectionList.aeroAllCount() > 0) {
			this.drawCenteredString(this.fontRendererObj, "No worlds match", this.width / 2, this.height / 2 - 30, 0xFFAAAAAA);
		} else if (this.selectionList.getSize() > 0 && this.height >= 250) {
			this.drawCenteredString(this.fontRendererObj, net.aeroclient.input.TouchInput.touchMode() ? "Hold a world: favorite, folder, backup" // Aero Client: phones
					: "Right-click a world: favorite, folder, backup", this.width / 2,
					this.height - 62, 0xFF707A88);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);

		if (this.worldVersTooltip != null) {
			this.drawHoveringText(Lists.newArrayList(Splitter.on("\n").split(this.worldVersTooltip)), mouseX, mouseY);
		}
	}

	/**
	 * Called when the mouse is clicked. Args : mouseX, mouseY, clickedButton
	 */
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.aeroSearch.mouseClicked(mouseX, mouseY, mouseButton); // Aero Client
		if (mouseButton == 1) { // Aero Client: right-click a world for favorite, folder and backup
			GuiListWorldSelectionEntry e = this.selectionList.aeroEntryAt(mouseX, mouseY);
			if (e != null) {
				this.mc.displayGuiScreen(new net.aeroclient.world.AeroWorldOptionsScreen(this, e.aeroFolder(), e.aeroName()));
				return;
			}
		}
		this.selectionList.mouseClicked(mouseX, mouseY, mouseButton);
	}

	/** Aero Client: typing goes into the search box when it's clicked. */
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.aeroSearch.isFocused() && keyCode != 1) {
			String before = this.aeroSearch.getText();
			this.aeroSearch.textboxKeyTyped(typedChar, keyCode);
			if (!before.equals(this.aeroSearch.getText())) {
				this.aeroArrange();
			}
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	public void updateScreen() {
		super.updateScreen();
		this.aeroSearch.updateCursorCounter(); // Aero Client
		if (!this.aeroImportChecked) { // Aero Client: a world a friend sent is added here (the world worker is ready)
			this.aeroImportChecked = true;
			net.aeroclient.world.WorldTransfer.importPending(this, new GuiWorldSelection(this.prevScreen));
		}
	}

	private boolean aeroImportChecked = false;

	/**
	 * Called when a mouse button is released.
	 */
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.selectionList.mouseReleased(mouseX, mouseY, state);
	}

	/**
	 * Called back by selectionList when we call its drawScreen method, from ours.
	 */
	public void setVersionTooltip(String p_184861_1_) {
		this.worldVersTooltip = p_184861_1_;
	}

	public void selectWorld(@Nullable GuiListWorldSelectionEntry entry) {
		if (this.selectButton == null) {
			return; // Aero Client: the list arranges itself before the buttons exist
		}
		boolean flag = entry != null;
		this.selectButton.enabled = flag;
		this.deleteButton.enabled = flag;
		this.renameButton.enabled = flag;
		this.copyButton.enabled = flag;
	}
}
