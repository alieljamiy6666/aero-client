package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the tropical fish (1.20's TropicalFishModelA
 * and TropicalFishModelB): the small, slim kind (A) and the large, tall kind
 * (B). The tail swings, faster out of water. The pattern layer uses the same
 * boxes with the pattern texture.
 */
public class ModelTropicalFish extends ModelBase {
	private final ModelRenderer body, tail, rightFin, leftFin, topFin, bottomFin;

	public ModelTropicalFish(boolean large) {
		this.textureWidth = 32;
		this.textureHeight = 32;

		if (!large) {
			this.body = part(0.0F, 22.0F, 0.0F);
			this.body.setTextureOffset(0, 0).addBox(-1.0F, -1.5F, -3.0F, 2, 3, 6);
			this.tail = part(0.0F, 22.0F, 3.0F);
			this.tail.setTextureOffset(22, -6).addBox(0.0F, -1.5F, 0.0F, 0, 3, 6);
			this.rightFin = part(-1.0F, 22.5F, 0.0F);
			this.rightFin.setTextureOffset(2, 16).addBox(-2.0F, -1.0F, 0.0F, 2, 2, 0);
			this.leftFin = part(1.0F, 22.5F, 0.0F);
			this.leftFin.setTextureOffset(2, 12).addBox(0.0F, -1.0F, 0.0F, 2, 2, 0);
			this.topFin = part(0.0F, 20.5F, -3.0F);
			this.topFin.setTextureOffset(10, -5).addBox(0.0F, -3.0F, 0.0F, 0, 3, 6);
			this.bottomFin = null;
		} else {
			this.body = part(0.0F, 19.0F, 0.0F);
			this.body.setTextureOffset(0, 20).addBox(-1.0F, -3.0F, -3.0F, 2, 6, 6);
			this.tail = part(0.0F, 19.0F, 3.0F);
			this.tail.setTextureOffset(21, 16).addBox(0.0F, -3.0F, 0.0F, 0, 6, 5);
			this.rightFin = part(-1.0F, 20.0F, 0.0F);
			this.rightFin.setTextureOffset(2, 16).addBox(-2.0F, 0.0F, 0.0F, 2, 2, 0);
			this.leftFin = part(1.0F, 20.0F, 0.0F);
			this.leftFin.setTextureOffset(2, 12).addBox(0.0F, 0.0F, 0.0F, 2, 2, 0);
			this.topFin = part(0.0F, 16.0F, -3.0F);
			this.topFin.setTextureOffset(20, 11).addBox(0.0F, -4.0F, 0.0F, 0, 4, 6);
			this.bottomFin = part(0.0F, 22.0F, -3.0F);
			this.bottomFin.setTextureOffset(20, 21).addBox(0.0F, 0.0F, 0.0F, 0, 4, 6);
		}

		this.rightFin.rotateAngleY = ((float) Math.PI / 4F);
		this.leftFin.rotateAngleY = (-(float) Math.PI / 4F);
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(32, 32);
		r.setRotationPoint(x, y, z);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);
		this.tail.render(scale);
		this.rightFin.render(scale);
		this.leftFin.render(scale);
		this.topFin.render(scale);

		if (this.bottomFin != null) {
			this.bottomFin.render(scale);
		}
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		float f = entityIn.isInWater() ? 1.0F : 1.5F;
		this.tail.rotateAngleY = -f * 0.45F * MathHelper.sin(0.6F * ageInTicks);
	}
}
