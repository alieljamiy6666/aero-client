package net.minecraft.client.model;

import net.minecraft.entity.Entity;

/**
 * Aero Client (Minecraft 1.20): ChestBoatModel, the boat with a chest at the
 * back (chest bottom, lid and lock) on a 128 x 128 texture.
 */
public class ModelChestBoat extends ModelBoat {
	private final ModelRenderer chestBottom, chestLid, chestLock;

	public ModelChestBoat() {
		super(128);
		this.chestBottom = new ModelRenderer(this, 0, 76).setTextureSize(128, 128);
		this.chestBottom.addBox(0.0F, 0.0F, 0.0F, 12, 8, 12);
		this.chestBottom.setRotationPoint(-2.0F, -5.0F, -6.0F);
		this.chestBottom.rotateAngleY = -(float) Math.PI / 2F;
		this.chestLid = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
		this.chestLid.addBox(0.0F, 0.0F, 0.0F, 12, 4, 12);
		this.chestLid.setRotationPoint(-2.0F, -9.0F, -6.0F);
		this.chestLid.rotateAngleY = -(float) Math.PI / 2F;
		this.chestLock = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
		this.chestLock.addBox(0.0F, 0.0F, 0.0F, 2, 4, 1);
		this.chestLock.setRotationPoint(-1.0F, -6.0F, -1.0F);
		this.chestLock.rotateAngleY = -(float) Math.PI / 2F;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		super.render(entityIn, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		// (super.render turned the model 90 degrees; the chest goes in the same frame)
		this.chestBottom.render(scale);
		this.chestLid.render(scale);
		this.chestLock.render(scale);
	}
}
