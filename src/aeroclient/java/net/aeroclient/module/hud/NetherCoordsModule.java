package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.util.math.MathHelper;

/**
 * Shows where you'd be in the other dimension: in the Overworld, the Nether
 * coordinates (divided by 8); in the Nether, the Overworld ones (times 8).
 * That's how portals link up, so it helps to build a portal in the right
 * place, or to travel fast through the Nether. Just math, no hidden info.
 */
public class NetherCoordsModule extends TextHudModule {

	private final BooleanSetting showY = add(new BooleanSetting("Show Y",
			"Also show the height (it stays the same in both dimensions).", false));

	private int shownDim = 99;
	private long shownX = Long.MIN_VALUE, shownY, shownZ;
	private boolean shownWithY;
	private String label = "", text = "";

	public NetherCoordsModule() {
		super("Nether Coordinates", "Shows where you'd be in the Nether (or the Overworld from the Nether).", 0,
				Anchor.TOP_LEFT, 0.008F, 0.62F);
	}

	@Override
	protected long refreshInterval() {
		return 100L;
	}

	@Override
	protected void refresh() {
		int dim;
		double x, y, z;
		if (isPreview() || this.mc.player == null) {
			dim = 0;
			x = 1500.0D;
			y = 64.0D;
			z = -824.0D;
		} else {
			dim = this.mc.player.dimension;
			x = this.mc.player.posX;
			y = this.mc.player.posY;
			z = this.mc.player.posZ;
		}
		if (dim != 0 && dim != -1) {
			setLineCount(0); // the End has no matching place
			return;
		}
		double scale = dim == 0 ? 0.125D : 8.0D;
		long ox = MathHelper.floor(x * scale), oy = MathHelper.floor(y), oz = MathHelper.floor(z * scale);
		boolean withY = this.showY.isOn();
		if (dim != this.shownDim || ox != this.shownX || oy != this.shownY || oz != this.shownZ || withY != this.shownWithY) {
			this.shownDim = dim;
			this.shownX = ox;
			this.shownY = oy;
			this.shownZ = oz;
			this.shownWithY = withY;
			this.label = dim == 0 ? "Nether: " : "Overworld: ";
			this.text = withY ? ox + " / " + oy + " / " + oz : ox + " / " + oz;
		}
		setLine(0, this.label, this.text);
		setLineCount(1);
	}
}
