package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;

/**
 * Chests, signs, banners, heads, beds and other "block entities" are drawn
 * like little models every frame, and sign text is extra work. Minecraft draws
 * them up to 64 blocks away; this draws them only up to the distance you pick.
 * Great for big bases and spawn areas full of signs. Beacon beams are never
 * hidden.
 */
public class BlockEntityDistanceModule extends Module {

	private static BlockEntityDistanceModule instance;

	private final NumberSetting distance = add(new NumberSetting("Distance",
			"Chests, signs, banners and heads farther than this many blocks aren't drawn.", 32, 8, 64, 4));

	public BlockEntityDistanceModule() {
		super("Block Entity Distance", "Doesn't draw far-away chests, signs, banners and heads.",
				Category.PERFORMANCE, 0);
		instance = this;
	}

	/** True if this block entity is too far away to draw. Always false while the module is off. */
	public static boolean isTooFar(TileEntity te) {
		if (instance == null || !instance.isEnabled() || te instanceof TileEntityBeacon) {
			return false;
		}
		double max = instance.distance.get();
		return te.getDistanceSq(TileEntityRendererDispatcher.staticPlayerX, TileEntityRendererDispatcher.staticPlayerY,
				TileEntityRendererDispatcher.staticPlayerZ) > max * max;
	}

	/** Used by the Low-end preset. */
	void applyLowEnd() {
		this.distance.set(24.0D);
	}
}
