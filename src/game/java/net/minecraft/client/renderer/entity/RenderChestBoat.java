package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelChestBoat;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): draws chest boats with Mojang's 1.20 chest boat textures. */
public class RenderChestBoat extends RenderBoat {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityBoat.Type.values().length];

	static {
		for (EntityBoat.Type wood : EntityBoat.Type.values()) {
			TEXTURES[wood.ordinal()] = new ResourceLocation("textures/entity/chest_boat/" + wood.getName() + ".png");
		}
	}

	public RenderChestBoat(RenderManager manager) {
		super(manager);
		this.modelBoat = new ModelChestBoat();
	}

	protected ResourceLocation getEntityTexture(EntityBoat entity) {
		return TEXTURES[entity.getBoatType().ordinal()];
	}
}
