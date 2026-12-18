package net.aeroclient.module.render;

import java.util.List;

import net.aeroclient.event.Render3DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;

/**
 * A soft beam of light over dropped items, colored by how rare they are
 * (yellow, aqua, purple), so loot is easy to spot. Beams don't show through
 * walls.
 */
public class LootBeamsModule extends Module {

	private final BooleanSetting common = add(new BooleanSetting("Common Items",
			"Show white beams over everyday items too (not just rare ones).", false));
	private final NumberSetting height = add(new NumberSetting("Height", "How tall the beams are, in blocks.", 3, 1,
			10, 1));
	private final NumberSetting opacity = add(new NumberSetting("Opacity", "How strong the beams are, in percent.", 50,
			10, 100, 5));
	private final NumberSetting range = add(new NumberSetting("Range", "How far away (in blocks) to show beams.", 24, 8,
			64, 4));

	public LootBeamsModule() {
		super("Loot Beams", "Beams of light over dropped items, colored by rarity.", Category.RENDER, 0);
		listen(Render3DEvent.class, e -> draw(e.getPartialTicks()));
	}

	private static int color(EnumRarity r) {
		switch (r) {
		case UNCOMMON:
			return 0xFFFF55;
		case RARE:
			return 0x55FFFF;
		case EPIC:
			return 0xFF55FF;
		default:
			return 0xFFFFFF;
		}
	}

	private void draw(float pt) {
		if (this.mc.world == null || this.mc.player == null) {
			return;
		}
		List<Entity> list = this.mc.world.loadedEntityList;
		double max = this.range.getInt();
		max *= max;
		RenderManager rm = this.mc.getRenderManager();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getBuffer();
		boolean any = false;
		boolean showCommon = this.common.isOn();
		float alpha = this.opacity.getInt() / 100.0F * 0.6F;
		double h = this.height.getInt();
		for (int i = 0, n = list.size(); i < n; i++) {
			Entity e = list.get(i);
			if (!(e instanceof EntityItem) || e.getDistanceSqToEntity(this.mc.player) > max) {
				continue;
			}
			ItemStack stack = ((EntityItem) e).getEntityItem();
			if (stack == null || stack.func_190926_b()) {
				continue;
			}
			EnumRarity rarity = stack.getRarity();
			if (rarity == EnumRarity.COMMON && !showCommon) {
				continue;
			}
			if (!any) {
				any = true;
				GlStateManager.disableLighting();
				GlStateManager.disableTexture2D();
				GlStateManager.disableCull();
				GlStateManager.enableBlend();
				GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0); // light adds up, like a glow
				GlStateManager.depthMask(false);
				wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
			}
			int c = color(rarity);
			float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
			double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt - rm.viewerPosX;
			double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt - rm.viewerPosY;
			double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt - rm.viewerPosZ;
			double w = 0.12D;
			// two crossed quads, bright at the bottom and fading out at the top
			wr.pos(x - w, y, z).color(r, g, b, alpha).endVertex();
			wr.pos(x + w, y, z).color(r, g, b, alpha).endVertex();
			wr.pos(x + w, y + h, z).color(r, g, b, 0.0F).endVertex();
			wr.pos(x - w, y + h, z).color(r, g, b, 0.0F).endVertex();
			wr.pos(x, y, z - w).color(r, g, b, alpha).endVertex();
			wr.pos(x, y, z + w).color(r, g, b, alpha).endVertex();
			wr.pos(x, y + h, z + w).color(r, g, b, 0.0F).endVertex();
			wr.pos(x, y + h, z - w).color(r, g, b, 0.0F).endVertex();
		}
		if (any) {
			t.draw();
			GlStateManager.depthMask(true);
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
			GlStateManager.disableBlend();
			GlStateManager.enableCull();
			GlStateManager.enableTexture2D();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}
}
