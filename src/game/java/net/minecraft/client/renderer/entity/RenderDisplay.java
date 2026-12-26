package net.minecraft.client.renderer.entity;

import java.util.List;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.display.EntityBlockDisplay;
import net.minecraft.entity.display.EntityDisplay;
import net.minecraft.entity.display.EntityItemDisplay;
import net.minecraft.entity.display.EntityTextDisplay;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.20's DisplayRenderer. The
 * billboard turns it (fixed: the entity's own rotation; vertical, horizontal,
 * center: towards the camera), then its transformation (interpolated) places
 * the block (from its corner), the item (centered, in its item_display view)
 * or the text (lines above the spot, 1/40 block a pixel, with its background).
 * Brightness overrides the light; shadow_radius and shadow_strength its
 * shadow; glow_color_override its glowing outline's color.
 */
public class RenderDisplay extends Render<EntityDisplay> {
	public RenderDisplay(RenderManager manager) {
		super(manager);
	}

	protected ResourceLocation getEntityTexture(EntityDisplay entity) {
		return TextureMap.LOCATION_BLOCKS_TEXTURE;
	}

	protected int getTeamColor(EntityDisplay entity) {
		return entity.glowColorOverride != -1 ? entity.glowColorOverride & 0xFFFFFF : super.getTeamColor(entity);
	}

	public void doRender(EntityDisplay e, double x, double y, double z, float entityYaw, float partialTicks) {
		float progress = e.progress(partialTicks);
		this.shadowSize = e.fromShadowRadius + (e.toShadowRadius - e.fromShadowRadius) * progress;
		this.shadowOpaque = e.fromShadowStrength + (e.toShadowStrength - e.fromShadowStrength) * progress;
		EntityDisplay.Transform t = EntityDisplay.Transform.lerp(e.from, e.to, progress);

		if (t == null) {
			return;
		}

		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x, (float) y, (float) z);
		// 1.20's calculateOrientation: rotationYXZ(-yaw, pitch, 0), the camera's for the billboarded axes
		float yaw = e.billboard == 1 || e.billboard == 3 ? this.renderManager.playerViewY - 180.0F
				: e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * partialTicks;
		float pitch = e.billboard == 2 || e.billboard == 3 ? -this.renderManager.playerViewX
				: e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * partialTicks;
		GlStateManager.rotate(-yaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(pitch, 1.0F, 0.0F, 0.0F);
		GlStateManager.multMatrix(t.toGl());
		GlStateManager.pushLightCoords();

		if (e.brightness >= 0) {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) ((e.brightness >> 4) * 16), (float) ((e.brightness & 15) * 16));
		}

		if (e instanceof EntityBlockDisplay) {
			this.renderBlock((EntityBlockDisplay) e);
		} else if (e instanceof EntityItemDisplay) {
			this.renderItem((EntityItemDisplay) e);
		} else if (e instanceof EntityTextDisplay) {
			this.renderText((EntityTextDisplay) e, progress);
		}

		GlStateManager.popLightCoords();
		GlStateManager.popMatrix();
		super.doRender(e, x, y, z, entityYaw, partialTicks);
	}

	/** 1.20's BlockDisplayRenderer: the block's model from (0, 0, 0) to (1, 1, 1). */
	private void renderBlock(EntityBlockDisplay e) {
		if (e.blockState.getBlock() == Blocks.AIR) {
			return;
		}

		// (as in 1.20, blocks drawn only by their block entity, like heads, banners and signs, show nothing)
		net.minecraft.item.ItemStack animated = e.blockState.getRenderType() == net.minecraft.util.EnumBlockRenderType.ENTITYBLOCK_ANIMATED
				? net.minecraft.entity.display.AeroFlattening.animatedItem(e.blockState, e.name120)
				: null;

		if (animated != null) {
			// a bed: its item drawn by its block entity, from (0, 0, 0), as 1.20 does
			GlStateManager.enableRescaleNormal();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer.instance.renderByItem(animated);
			GlStateManager.disableRescaleNormal();
			return;
		}

		this.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
		GlStateManager.enableRescaleNormal();
		// (1.12's renderModelBrightness turns the model a quarter round first: undone, it's in (0, 0, 0)-(1, 1, 1))
		GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
		Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(e.blockState, 1.0F);
		GlStateManager.disableRescaleNormal();
	}

	/** 1.20's ItemDisplayRenderer: turned half round, the item in its item_display view, centered. */
	private void renderItem(EntityItemDisplay e) {
		if (e.item.func_190926_b()) {
			return;
		}

		GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
		this.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
		GlStateManager.enableRescaleNormal();
		RenderHelper.enableStandardItemLighting();
		Minecraft.getMinecraft().getRenderItem().renderItem(e.item, e.transformType());
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
	}

	/** 1.20's TextDisplayRenderer. */
	private void renderText(EntityTextDisplay e, float progress) {
		FontRenderer font = this.getFontRendererFromRenderManager();
		List<String> lines = font.listFormattedStringToWidth(e.component.getFormattedText(), Math.max(1, e.lineWidth));
		int width = 0;

		for (String l : lines) {
			width = Math.max(width, font.getStringWidth(l));
		}

		int lineHeight = font.FONT_HEIGHT + 1, height = lines.size() * lineHeight;
		int bg = e.defaultBackground ? (int) (0.25F * 255.0F) << 24 /* (1.20's default text background) */ : e.background;
		GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
		GlStateManager.scale(-0.025F, -0.025F, -0.025F);
		GlStateManager.translate(1.0F - (float) width / 2.0F, (float) -height, 0.0F);
		GlStateManager.disableLighting();

		if (e.seeThrough) {
			GlStateManager.disableDepth();
		}

		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

		if ((bg >>> 24) != 0) {
			GlStateManager.disableTexture2D();
			Tessellator tess = Tessellator.getInstance();
			WorldRenderer buf = tess.getWorldRenderer();
			buf.begin(7, DefaultVertexFormats.POSITION_COLOR);
			float a = (float) (bg >>> 24) / 255.0F, r = (float) (bg >> 16 & 255) / 255.0F, g = (float) (bg >> 8 & 255) / 255.0F, b = (float) (bg & 255) / 255.0F;
			buf.pos(-1.0D, -1.0D, 0.01D).color(r, g, b, a).endVertex();
			buf.pos(-1.0D, (double) height, 0.01D).color(r, g, b, a).endVertex();
			buf.pos((double) width, (double) height, 0.01D).color(r, g, b, a).endVertex();
			buf.pos((double) width, -1.0D, 0.01D).color(r, g, b, a).endVertex();
			tess.draw();
			GlStateManager.enableTexture2D();
		}

		int alpha = e.textOpacity & 255;
		// (1.12's font draws any alpha below 4 fully)
		int color = Math.max(4, alpha) << 24 | 0xFFFFFF;
		float yy = 0.0F;
		GlStateManager.depthMask(!e.seeThrough);

		for (String l : lines) {
			int lw = font.getStringWidth(l);
			float xx = e.alignment == 1 ? 0.0F : e.alignment == 2 ? (float) (width - lw) : (float) width / 2.0F - (float) lw / 2.0F;
			font.drawString(l, xx, yy, color, e.shadow);
			yy += (float) lineHeight;
		}

		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.disableBlend();
		GlStateManager.enableLighting();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
