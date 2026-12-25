package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.AnvilConverterException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.WorldSummary;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiListWorldSelection extends GuiListExtended {
	private static final Logger LOGGER = LogManager.getLogger();
	private final GuiWorldSelection worldSelectionObj;
	private final List<GuiListWorldSelectionEntry> entries = Lists.<GuiListWorldSelectionEntry>newArrayList();

	/** Index to the currently selected world */
	private int selectedIdx = -1;

	public GuiListWorldSelection(GuiWorldSelection p_i46590_1_, Minecraft clientIn, int p_i46590_3_, int p_i46590_4_,
			int p_i46590_5_, int p_i46590_6_, int p_i46590_7_) {
		super(clientIn, p_i46590_3_, p_i46590_4_, p_i46590_5_, p_i46590_6_, p_i46590_7_);
		this.worldSelectionObj = p_i46590_1_;
		this.refreshList();
	}

	public void refreshList() {
		ISaveFormat isaveformat = this.mc.getSaveLoader();
		List<WorldSummary> list = Lists.newArrayList();

		try {
			list = isaveformat.getSaveList();
		} catch (AnvilConverterException anvilconverterexception) {
			LOGGER.error("Couldn't load level list", (Throwable) anvilconverterexception);
			this.mc.displayGuiScreen(new GuiErrorScreen(I18n.format("selectWorld.unable_to_load"),
					anvilconverterexception.getMessage()));
			return;
		}

		Collections.sort(list);
		this.allWorlds = list;
		LOGGER.info("World list: {} worlds", list.size()); // Aero Client: for tests
		net.aeroclient.world.WorldListPrefs.forgetMissing(list); // Aero Client
		this.arrange();
	}

	/** Aero Client: every world, before the search and folder; see arrange(). */
	private List<WorldSummary> allWorlds = Lists.newArrayList();

	/** Aero Client: shows the worlds matching the search and folder, favorites first, sorted as chosen. */
	public void arrange() {
		String selected = this.getSelectedWorld() == null ? null : this.getSelectedWorld().aeroFolder();
		this.entries.clear();
		this.selectedIdx = -1;
		for (WorldSummary worldsummary : net.aeroclient.world.WorldListPrefs.arrange(this.allWorlds)) {
			this.entries.add(new GuiListWorldSelectionEntry(this, worldsummary, this.mc.getSaveLoader()));
			if (worldsummary.getFileName().equals(selected)) {
				this.selectedIdx = this.entries.size() - 1;
			}
		}
		this.worldSelectionObj.selectWorld(this.getSelectedWorld());
	}

	/** Aero Client: how many worlds there are in all, and how many are shown. */
	public int aeroAllCount() {
		return this.allWorlds.size();
	}

	/** Aero Client: the entry under the mouse, or null. */
	@Nullable
	public GuiListWorldSelectionEntry aeroEntryAt(int x, int y) {
		int i = this.getSlotIndexFromScreenCoords(x, y);
		return i >= 0 && i < this.entries.size() ? this.entries.get(i) : null;
	}

	/**
	 * Gets the IGuiListEntry object for the given index
	 */
	public GuiListWorldSelectionEntry getListEntry(int index) {
		return this.entries.get(index);
	}

	protected int getSize() {
		return this.entries.size();
	}

	protected int getScrollBarX() {
		return super.getScrollBarX() + 20;
	}

	/**
	 * Gets the width of the list
	 */
	public int getListWidth() {
		return super.getListWidth() + 50;
	}

	public void selectWorld(int idx) {
		this.selectedIdx = idx;
		this.worldSelectionObj.selectWorld(this.getSelectedWorld());
	}

	/**
	 * Returns true if the element passed in is currently selected
	 */
	protected boolean isSelected(int slotIndex) {
		return slotIndex == this.selectedIdx;
	}

	@Nullable
	public GuiListWorldSelectionEntry getSelectedWorld() {
		return this.selectedIdx >= 0 && this.selectedIdx < this.getSize() ? this.getListEntry(this.selectedIdx) : null;
	}

	public GuiWorldSelection getGuiWorldSelection() {
		return this.worldSelectionObj;
	}
}
