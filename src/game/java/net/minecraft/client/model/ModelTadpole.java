package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/** Aero Client (Minecraft 1.20): 1.20's TadpoleModel (16 x 16): a body and a waving tail. */
public class ModelTadpole extends ModelBase {
	private final ModelRenderer body, tail;

	public ModelTadpole() {
		this.textureWidth = 16;
		this.textureHeight = 16;
		this.body = new ModelRenderer(this, 0, 0);
		this.body.addBox(-1.5F, -1.0F, 0.0F, 3, 2, 3);
		this.body.setRotationPoint(0.0F, 22.0F, -3.0F);
		this.tail = new ModelRenderer(this, 0, 0);
		this.tail.addBox(0.0F, -1.0F, 0.0F, 0, 2, 7);
		this.tail.setRotationPoint(0.0F, 22.0F, 0.0F);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);
		this.tail.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		float f = entityIn.isInWater() ? 1.0F : 1.5F;
		this.tail.rotateAngleY = -f * 0.25F * MathHelper.sin(0.3F * ageInTicks);
	}
}
