package net.aeroclient.module.pvp;

import net.aeroclient.event.Render2DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;

/**
 * Shows how far you've pulled your bow back, under the crosshair, and turns
 * green when it's fully drawn (the strongest shot).
 */
public class BowChargeModule extends Module {

	public BowChargeModule() {
		super("Bow Charge Indicator", "Shows how far your bow is drawn, and when it's full.", Category.PVP, 0);
		listen(Render2DEvent.class, e -> draw(e.getWidth(), e.getHeight()));
	}

	private void draw(int w, int h) {
		if (this.mc.player == null || !this.mc.player.isHandActive() || this.mc.currentScreen != null) {
			return;
		}
		ItemStack using = this.mc.player.getActiveItemStack();
		if (!(using.getItem() instanceof ItemBow)) {
			return;
		}
		float charge = ItemBow.getArrowVelocity(this.mc.player.getItemInUseMaxCount());
		float cx = w / 2.0F, cy = h / 2.0F;
		boolean full = charge >= 1.0F;
		int color = full ? Theme.success : Theme.accent;
		RenderUtil.roundedRect(cx - 15, cy + 14, 30, 4, 2.0F, 0xA0000000);
		RenderUtil.roundedRect(cx - 15, cy + 14, 30 * Math.min(1.0F, charge), 4, 2.0F, color);
		String s = full ? "Full!" : Math.round(charge * 100.0F) + "%";
		this.mc.fontRendererObj.drawStringWithShadow(s, cx - this.mc.fontRendererObj.getStringWidth(s) / 2.0F, cy + 20, color);
	}
}
