package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;

public class RenderVillager extends RenderLiving<EntityVillager> {
	/** Aero Client (1.20): the bare villager; its clothes are LayerAeroVillagerClothes. */
	private static final ResourceLocation VILLAGER_TEXTURES = new ResourceLocation(
			"textures/entity/aero_villager/villager.png");

	public RenderVillager(RenderManager renderManagerIn) {
		super(renderManagerIn, new net.minecraft.client.model.ModelAeroVillager(), 0.5F);
		this.addLayer(new net.minecraft.client.renderer.entity.layers.LayerAeroVillagerClothes(this, false));
		this.addLayer(new LayerCustomHead(this.getMainModel().villagerHead));
	}

	public ModelVillager getMainModel() {
		return (ModelVillager) super.getMainModel();
	}

	protected ResourceLocation getEntityTexture(EntityVillager entity) {
		return VILLAGER_TEXTURES;
	}

	/** Aero Client (1.20): the way its bed faces, while it sleeps in it. */
	private static net.minecraft.util.EnumFacing bedFacing(EntityVillager e) {
		net.minecraft.util.math.BlockPos bed = e.aeroSleepingPos();

		if (bed == null) {
			return null;
		}

		net.minecraft.block.state.IBlockState st = e.world.getBlockState(bed);
		return st.getBlock() instanceof net.minecraft.block.BlockBed ? st.getValue(net.minecraft.block.BlockBed.FACING) : null;
	}

	/** 1.20's LivingEntityRenderer: a sleeping villager lies with its head on the pillow. */
	protected void renderLivingAt(EntityVillager e, double x, double y, double z) {
		net.minecraft.util.EnumFacing dir = bedFacing(e);

		if (dir != null) {
			float f = e.getEyeHeight() - 0.1F;
			super.renderLivingAt(e, x - dir.getFrontOffsetX() * f, y, z - dir.getFrontOffsetZ() * f);
		} else {
			super.renderLivingAt(e, x, y, z);
		}
	}

	protected void rotateCorpse(EntityVillager e, float ageInTicks, float rotationYaw, float partialTicks) {
		net.minecraft.util.EnumFacing dir = bedFacing(e);

		if (dir != null && e.deathTime <= 0) {
			float r = dir == net.minecraft.util.EnumFacing.SOUTH ? 90.0F
					: dir == net.minecraft.util.EnumFacing.WEST ? 0.0F : dir == net.minecraft.util.EnumFacing.NORTH ? 270.0F : 180.0F;
			GlStateManager.rotate(r, 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
			GlStateManager.rotate(270.0F, 0.0F, 1.0F, 0.0F);
		} else {
			super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
		}
	}

	/**
	 * Allows the render to do state modifications necessary before the model is
	 * rendered.
	 */
	protected void preRenderCallback(EntityVillager entitylivingbaseIn, float partialTickTime) {
		float f = 0.9375F;

		if (entitylivingbaseIn.getGrowingAge() < 0) {
			f = (float) ((double) f * 0.5D);
			this.shadowSize = 0.25F;
		} else {
			this.shadowSize = 0.5F;
		}

		GlStateManager.scale(f, f, f);
	}
}
