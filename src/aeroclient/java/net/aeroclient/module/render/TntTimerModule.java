package net.aeroclient.module.render;

import java.util.List;

import net.aeroclient.event.Render3DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.WorldMarker;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;

/**
 * Shows how many seconds are left above lit TNT, going from green to red as
 * it gets close to exploding. Only TNT you can see (not through walls).
 */
public class TntTimerModule extends Module {

	private final NumberSetting range = add(new NumberSetting("Range", "How far away (in blocks) to show timers.", 32,
			8, 64, 4));

	public TntTimerModule() {
		super("TNT Timer", "Shows the seconds left above lit TNT.", Category.RENDER, 0);
		listen(Render3DEvent.class, e -> draw(e.getPartialTicks()));
	}

	private void draw(float pt) {
		if (this.mc.world == null || this.mc.player == null) {
			return;
		}
		List<Entity> list = this.mc.world.loadedEntityList;
		double max = this.range.getInt();
		max *= max;
		boolean any = false;
		RenderManager rm = this.mc.getRenderManager();
		for (int i = 0, n = list.size(); i < n; i++) {
			Entity e = list.get(i);
			if (!(e instanceof EntityTNTPrimed)) {
				continue;
			}
			double d2 = e.getDistanceSqToEntity(this.mc.player);
			if (d2 > max) {
				continue;
			}
			if (!any) {
				any = true;
				GlStateManager.disableLighting();
				GlStateManager.enableBlend();
				GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
				GlStateManager.depthMask(false);
			}
			float left = Math.max(0.0F, (((EntityTNTPrimed) e).getFuse() - pt) / 20.0F);
			float f = Math.min(1.0F, left / 4.0F); // 4 s or more: green
			int color = left > 2.0F ? Theme.mix(0xFFFACC15, 0xFF4ADE80, (left - 2.0F) / 2.0F)
					: Theme.mix(0xFFEF4444, 0xFFFACC15, left / 2.0F);
			double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt - rm.viewerPosX;
			double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt - rm.viewerPosY + 1.4D;
			double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt - rm.viewerPosZ;
			String text = net.aeroclient.util.TextUtil.oneDecimal(left) + "s";
			WorldMarker.label(this.mc, x, y, z, text, f < 1.0F ? color : 0xFF4ADE80, Math.sqrt(d2));
		}
		if (any) {
			GlStateManager.depthMask(true);
			GlStateManager.disableBlend();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}
}
