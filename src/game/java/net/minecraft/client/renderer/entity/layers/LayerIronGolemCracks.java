package net.minecraft.client.renderer.entity.layers;

import net.minecraft.client.renderer.entity.RenderIronGolem;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 18): 1.20's IronGolemCrackinessLayer. A hurt iron golem shows cracks: a few
 * under 3/4 health, more under half, and most under a quarter.
 */
public class LayerIronGolemCracks implements LayerRenderer<EntityIronGolem> {
	private static final ResourceLocation[] CRACKS = {
			new ResourceLocation("textures/entity/iron_golem/iron_golem_crackiness_low.png"),
			new ResourceLocation("textures/entity/iron_golem/iron_golem_crackiness_medium.png"),
			new ResourceLocation("textures/entity/iron_golem/iron_golem_crackiness_high.png") };

	private final RenderIronGolem renderer;

	public LayerIronGolemCracks(RenderIronGolem renderer) {
		this.renderer = renderer;
	}

	public void doRenderLayer(EntityIronGolem golem, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		int cracks = golem.aeroCrackiness();

		if (cracks == 0 || golem.isInvisible()) {
			return;
		}

		this.renderer.bindTexture(CRACKS[cracks - 1]);
		this.renderer.getMainModel().render(golem, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
	}

	public boolean shouldCombineTextures() {
		return true;
	}
}
