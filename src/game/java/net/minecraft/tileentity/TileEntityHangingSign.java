package net.minecraft.tileentity;

/**
 * Aero Client (Minecraft 1.20): a hanging sign's text. Same data and editing
 * as a normal sign (4 lines), drawn smaller by
 * {@link net.minecraft.client.renderer.tileentity.TileEntityHangingSignRenderer}.
 */
public class TileEntityHangingSign extends TileEntitySign {
	/** 1.20's HangingSignBlockEntity: lines are 9 pixels apart and at most 60 pixels wide. */
	public static final int LINE_HEIGHT = 9;
	public static final int MAX_LINE_WIDTH = 60;
}
