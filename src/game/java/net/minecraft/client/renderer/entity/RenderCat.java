package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelOcelot;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityCat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Aero Client (Minecraft 1.20): the cat (1.20's CatRenderer): its kind's
 * texture, 0.8 of an ocelot's size, its collar (dyed) when tamed, and lying
 * on its side.
 */
public class RenderCat extends RenderLiving<EntityCat> {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityCat.VARIANTS.length];
	private static final ResourceLocation COLLAR = new ResourceLocation("textures/entity/cat/cat_collar.png");

	static {
		for (int i = 0; i < TEXTURES.length; ++i) {
			TEXTURES[i] = new ResourceLocation("textures/entity/cat/" + EntityCat.VARIANTS[i] + ".png");
		}
	}

	public RenderCat(RenderManager manager) {
		super(manager, new ModelOcelot(), 0.4F);
		this.addLayer(new LayerRenderer<EntityCat>() {
			public void doRenderLayer(EntityCat cat, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
					float netHeadYaw, float headPitch, float scale) {
				if (cat.isTamed() && !cat.isInvisible()) {
					RenderCat.this.bindTexture(COLLAR);
					float[] c = cat.getCollarColor().func_193349_f();
					GlStateManager.color(c[0], c[1], c[2]);
					RenderCat.this.getMainModel().setModelAttributes(RenderCat.this.getMainModel());
					RenderCat.this.getMainModel().render(cat, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
					GlStateManager.color(1.0F, 1.0F, 1.0F);
				}
			}

			public boolean shouldCombineTextures() {
				return true;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityCat entity) {
		return TEXTURES[entity.getVariant()];
	}

	protected void preRenderCallback(EntityCat cat, float partialTickTime) {
		super.preRenderCallback(cat, partialTickTime);
		GlStateManager.scale(0.8F, 0.8F, 0.8F);
	}

	protected void rotateCorpse(EntityCat cat, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(cat, ageInTicks, rotationYaw, partialTicks);
		float f = cat.getLieDownAmount(partialTicks);

		if (f > 0.0F) {
			GlStateManager.translate(0.4F * f, 0.15F * f, 0.1F * f);
			GlStateManager.rotate(f * 90.0F, 0.0F, 0.0F, 1.0F);

			for (EntityPlayer p : cat.world.getEntitiesWithinAABB(EntityPlayer.class, new AxisAlignedBB(cat.getPosition()).expandXyz(2.0D))) {
				if (p.isPlayerSleeping()) {
					GlStateManager.translate(0.15F * f, 0.0F, 0.0F);
					break;
				}
			}
		}
	}
}
