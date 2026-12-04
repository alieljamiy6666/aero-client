package net.minecraft.client.renderer.entity;

import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.item.EntityCushionSeat;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client: the cushion seat is invisible, so this renderer draws nothing.
 */
public class RenderCushionSeat extends Render<EntityCushionSeat> {

	public RenderCushionSeat(RenderManager renderManagerIn) {
		super(renderManagerIn);
	}

	public boolean shouldRender(EntityCushionSeat livingEntity, ICamera camera, double camX, double camY,
			double camZ) {
		return false;
	}

	public void doRender(EntityCushionSeat entity, double x, double y, double z, float entityYaw,
			float partialTicks) {
	}

	protected ResourceLocation getEntityTexture(EntityCushionSeat entity) {
		return null;
	}
}
