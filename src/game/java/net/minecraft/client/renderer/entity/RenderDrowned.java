package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelDrowned;
import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.monster.EntityDrowned;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws the drowned (1.20's DrownedRenderer):
 * its body, then its outer layer of seaweed and rags over it.
 */
public class RenderDrowned extends RenderBiped<EntityDrowned> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/zombie/drowned.png");
	private static final ResourceLocation OUTER = new ResourceLocation(
			"textures/entity/zombie/drowned_outer_layer.png");

	public RenderDrowned(RenderManager renderManagerIn) {
		super(renderManagerIn, new ModelDrowned(0.0F), 0.5F);
		final RenderDrowned self = this;
		this.addLayer(new LayerBipedArmor(this) {
			protected void initArmor() {
				this.modelLeggings = new ModelZombie(0.5F, true);
				this.modelArmor = new ModelZombie(1.0F, true);
			}
		});
		this.addLayer(new LayerRenderer<EntityDrowned>() {
			private final ModelDrowned outer = new ModelDrowned(0.25F);

			public void doRenderLayer(EntityDrowned e, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				if (e.isInvisible()) {
					return;
				}

				this.outer.setModelAttributes(self.getMainModel());
				this.outer.setLivingAnimations(e, limbSwing, limbSwingAmount, partialTicks);
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				self.bindTexture(OUTER);
				this.outer.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
			}

			public boolean shouldCombineTextures() {
				return true;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityDrowned entity) {
		return TEXTURE;
	}
}
