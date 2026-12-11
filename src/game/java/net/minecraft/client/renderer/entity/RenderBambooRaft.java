package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBambooRaft;
import net.minecraft.entity.item.EntityBambooRaft;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws the bamboo raft and chest raft with
 * Mojang's 1.20 textures. A raft has no inside, so no water-hiding pass.
 */
public class RenderBambooRaft extends RenderBoat {
	private static final ResourceLocation RAFT = new ResourceLocation("textures/entity/boat/bamboo.png");
	private static final ResourceLocation CHEST_RAFT = new ResourceLocation("textures/entity/chest_boat/bamboo.png");
	private final ModelBambooRaft raft = new ModelBambooRaft(false);
	private final ModelBambooRaft chestRaft = new ModelBambooRaft(true);

	public RenderBambooRaft(RenderManager manager) {
		super(manager);
	}

	public void doRender(EntityBoat entity, double x, double y, double z, float entityYaw, float partialTicks) {
		boolean chest = entity instanceof EntityBambooRaft && ((EntityBambooRaft) entity).hasChest();
		GlStateManager.pushMatrix();
		this.setupTranslation(x, y, z);
		this.setupRotation(entity, entityYaw, partialTicks);
		this.bindTexture(chest ? CHEST_RAFT : RAFT);
		(chest ? this.chestRaft : this.raft).render(entity, partialTicks, 0.0F, -0.1F, 0.0F, 0.0F, 0.0625F);
		GlStateManager.popMatrix();

		if (!this.renderOutlines) {
			this.renderName(entity, x, y, z);
		}
	}

	protected ResourceLocation getEntityTexture(EntityBoat entity) {
		return entity instanceof EntityBambooRaft && ((EntityBambooRaft) entity).hasChest() ? CHEST_RAFT : RAFT;
	}

	public boolean isMultipass() {
		return false;
	}
}
