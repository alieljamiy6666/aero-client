package net.minecraft.client.renderer.tileentity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.BlockCampfire;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityCampfire;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;

/**
 * Aero Client (Minecraft 1.20): the food cooking on a campfire, lying flat on
 * the logs, one on each side (1.20's CampfireRenderer).
 */
public class TileEntityCampfireRenderer extends TileEntitySpecialRenderer<TileEntityCampfire> {
	public void func_192841_a(TileEntityCampfire te, double x, double y, double z, float partialTicks,
			int destroyStage, float alpha) {
		NonNullList<ItemStack> items = te.getItems();
		boolean any = false;

		for (ItemStack s : items) {
			any |= !s.func_190926_b();
		}

		if (!any) {
			return;
		}

		EnumFacing facing = EnumFacing.NORTH;

		if (te.hasWorldObj()) {
			IBlockState state = te.getWorld().getBlockState(te.getPos());

			if (state.getBlock() instanceof BlockCampfire) {
				facing = (EnumFacing) state.getValue(BlockCampfire.FACING);
			}
		}

		for (int j = 0; j < items.size(); ++j) {
			ItemStack stack = items.get(j);

			if (stack.func_190926_b()) {
				continue;
			}

			EnumFacing d = EnumFacing.getHorizontal((j + facing.getHorizontalIndex()) & 3);
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) x + 0.5F, (float) y + 0.44921875F, (float) z + 0.5F);
			GlStateManager.rotate(-d.getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
			GlStateManager.translate(-0.3125F, -0.3125F, 0.0F);
			GlStateManager.scale(0.375F, 0.375F, 0.375F);
			GlStateManager.pushLightCoords();
			RenderHelper.enableStandardItemLighting();
			Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIXED);
			RenderHelper.disableStandardItemLighting();
			GlStateManager.popLightCoords();
			GlStateManager.popMatrix();
		}
	}
}
