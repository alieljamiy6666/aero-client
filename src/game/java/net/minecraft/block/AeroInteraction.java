package net.minecraft.block;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IInteractionObject;

/**
 * Aero Client: a block's menu (stonecutter, grindstone, loom, cartography
 * table): its GUI id, title key and the server side container.
 */
public class AeroInteraction implements IInteractionObject {
	public interface Factory {
		Container create(InventoryPlayer inv, EntityPlayer player);
	}

	private final String guiId, titleKey;
	private final Factory factory;

	public AeroInteraction(String guiId, String titleKey, Factory factory) {
		this.guiId = guiId;
		this.titleKey = titleKey;
		this.factory = factory;
	}

	public String getName() {
		return this.titleKey;
	}

	public boolean hasCustomName() {
		return false;
	}

	public ITextComponent getDisplayName() {
		return new TextComponentTranslation(this.titleKey, new Object[0]);
	}

	public Container createContainer(InventoryPlayer playerInventory, EntityPlayer playerIn) {
		return this.factory.create(playerInventory, playerIn);
	}

	public String getGuiID() {
		return this.guiId;
	}
}
