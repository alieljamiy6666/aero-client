package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelTropicalFish;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityTropicalFish;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws tropical fish like 1.20's
 * TropicalFishRenderer: the slim or tall body in the base color, the pattern
 * on top in the pattern color, wiggling, and lying on its side out of water.
 */
public class RenderTropicalFish extends RenderLiving<EntityTropicalFish> {
	private static final ResourceLocation SMALL = new ResourceLocation("textures/entity/fish/tropical_a.png");
	private static final ResourceLocation LARGE = new ResourceLocation("textures/entity/fish/tropical_b.png");
	private static final ResourceLocation[] PATTERNS = new ResourceLocation[12];

	static {
		for (int i = 0; i < 12; ++i) {
			PATTERNS[i] = new ResourceLocation(
					"textures/entity/fish/tropical_" + (i < 6 ? "a" : "b") + "_pattern_" + (i % 6 + 1) + ".png");
		}
	}

	private final ModelTropicalFish small = new ModelTropicalFish(false);
	private final ModelTropicalFish large = new ModelTropicalFish(true);

	public RenderTropicalFish(RenderManager manager) {
		super(manager, new ModelTropicalFish(false), 0.15F);
		final RenderTropicalFish self = this;
		this.addLayer(new LayerRenderer<EntityTropicalFish>() {
			private final ModelTropicalFish patternSmall = new ModelTropicalFish(false);
			private final ModelTropicalFish patternLarge = new ModelTropicalFish(true);

			public void doRenderLayer(EntityTropicalFish e, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				if (e.isInvisible()) {
					return;
				}

				int variant = e.getVariant();
				ModelBase model = EntityTropicalFish.isLarge(variant) ? this.patternLarge : this.patternSmall;
				self.bindTexture(PATTERNS[EntityTropicalFish.patternIndex(variant)]);
				float[] c = EntityTropicalFish.patternColor(variant).func_193349_f();
				GlStateManager.color(c[0], c[1], c[2], 1.0F);
				model.setModelAttributes(self.getMainModel());
				model.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			}

			public boolean shouldCombineTextures() {
				return true;
			}
		});
	}

	public void doRender(EntityTropicalFish entity, double x, double y, double z, float entityYaw, float partialTicks) {
		this.mainModel = EntityTropicalFish.isLarge(entity.getVariant()) ? this.large : this.small;
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	protected ResourceLocation getEntityTexture(EntityTropicalFish entity) {
		return EntityTropicalFish.isLarge(entity.getVariant()) ? LARGE : SMALL;
	}

	/** The base texture in the base color. */
	protected void renderModel(EntityTropicalFish e, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scaleFactor) {
		float[] c = EntityTropicalFish.baseColor(e.getVariant()).func_193349_f();
		GlStateManager.color(c[0], c[1], c[2], 1.0F);
		super.renderModel(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	protected void rotateCorpse(EntityTropicalFish e, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
		GlStateManager.rotate(4.3F * (float) Math.sin((double) (0.6F * ageInTicks)), 0.0F, 1.0F, 0.0F);

		if (!e.isInWater()) {
			GlStateManager.translate(0.2F, 0.1F, 0.0F);
			GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
		}
	}
}
