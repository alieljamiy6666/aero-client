package net.minecraft.tileentity;

/**
 * Aero Client (Minecraft 1.20): a hanging sign's text. Two-sided, dyeable,
 * glowing and waxable like every 1.20 sign (see {@link TileEntitySign}); it
 * only has its own text layout. Drawn by
 * {@link net.minecraft.client.renderer.tileentity.TileEntityHangingSignRenderer}.
 */
public class TileEntityHangingSign extends TileEntitySign {
	/** 1.20's HangingSignBlockEntity: lines are 9 pixels apart and at most 60 pixels wide. */
	public static final int LINE_HEIGHT = 9;
	public static final int MAX_LINE_WIDTH = 60;
}
