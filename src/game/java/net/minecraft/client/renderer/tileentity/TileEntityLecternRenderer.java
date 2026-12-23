package net.minecraft.client.renderer.tileentity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.BlockLectern;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.model.ModelBook;
import net.minecraft.tileentity.TileEntityLectern;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): the open book on a lectern (1.20's LecternRenderer). */
public class TileEntityLecternRenderer extends TileEntitySpecialRenderer<TileEntityLectern> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/enchanting_table_book.png");
	private final ModelBook book = new ModelBook();

	public void func_192841_a(TileEntityLectern te, double x, double y, double z, float partialTicks,
			int destroyStage, float alpha) {
		if (te.getWorld() == null) {
			return;
		}

		IBlockState state = te.getWorld().getBlockState(te.getPos());

		if (!(state.getBlock() instanceof BlockLectern) || !state.getValue(BlockLectern.HAS_BOOK).booleanValue()) {
			return;
		}

		EnumFacing f = state.getValue(BlockLectern.FACING);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 1.0625F, (float) z + 0.5F);
		GlStateManager.rotate(-f.rotateY().getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(67.5F, 0.0F, 0.0F, 1.0F);
		GlStateManager.translate(0.0F, -0.125F, 0.0F);
		this.bindTexture(TEXTURE);
		GlStateManager.enableCull();
		this.book.render(null, 0.0F, 0.1F, 0.9F, 1.2F, 0.0F, 0.0625F);
		GlStateManager.popMatrix();
	}
}
