package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the strider (1.20's StriderModel): a body with
 * six bristles that wave as it walks and in the air, on two long legs. The
 * saddle layer uses the same boxes.
 */
public class ModelStrider extends ModelBase {
	private final ModelRenderer rightLeg, leftLeg, body;
	private final ModelRenderer rightBottom, rightMiddle, rightTop, leftTop, leftMiddle, leftBottom;

	public ModelStrider() {
		this.textureWidth = 64;
		this.textureHeight = 128;
		this.rightLeg = part(-4.0F, 8.0F, 0.0F);
		this.rightLeg.setTextureOffset(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4, 16, 4);
		this.leftLeg = part(4.0F, 8.0F, 0.0F);
		this.leftLeg.setTextureOffset(0, 55).addBox(-2.0F, 0.0F, -2.0F, 4, 16, 4);
		this.body = part(0.0F, 1.0F, 0.0F);
		this.body.setTextureOffset(0, 0).addBox(-8.0F, -6.0F, -8.0F, 16, 14, 16);
		this.rightBottom = bristle(16, 65, -8.0F, 4.0F, true);
		this.rightMiddle = bristle(16, 49, -8.0F, -1.0F, true);
		this.rightTop = bristle(16, 33, -8.0F, -5.0F, true);
		this.leftTop = bristle(16, 33, 8.0F, -6.0F, false);
		this.leftMiddle = bristle(16, 49, 8.0F, -2.0F, false);
		this.leftBottom = bristle(16, 65, 8.0F, 3.0F, false);
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(64, 128);
		r.setRotationPoint(x, y, z);
		return r;
	}

	private ModelRenderer bristle(int u, int v, float x, float y, boolean right) {
		ModelRenderer r = part(x, y, -8.0F);
		r.mirror = right;
		r.setTextureOffset(u, v).addBox(right ? -12.0F : 0.0F, 0.0F, 0.0F, 12, 0, 16);
		this.body.addChild(r);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);
		this.rightLeg.render(scale);
		this.leftLeg.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		limbSwingAmount = Math.min(limbSwingAmount, 0.25F);

		if (!entityIn.isBeingRidden()) {
			this.body.rotateAngleX = headPitch * 0.017453292F;
			this.body.rotateAngleY = netHeadYaw * 0.017453292F;
		} else {
			this.body.rotateAngleX = 0.0F;
			this.body.rotateAngleY = 0.0F;
		}

		float s = 1.5F;
		this.body.rotateAngleZ = 0.1F * MathHelper.sin(limbSwing * s) * 4.0F * limbSwingAmount;
		this.body.rotationPointY = 2.0F - 2.0F * MathHelper.cos(limbSwing * s) * 2.0F * limbSwingAmount;
		float pi = (float) Math.PI;
		this.leftLeg.rotateAngleX = MathHelper.sin(limbSwing * s * 0.5F) * 2.0F * limbSwingAmount;
		this.rightLeg.rotateAngleX = MathHelper.sin(limbSwing * s * 0.5F + pi) * 2.0F * limbSwingAmount;
		this.leftLeg.rotateAngleZ = 0.17453292F * MathHelper.cos(limbSwing * s * 0.5F) * limbSwingAmount;
		this.rightLeg.rotateAngleZ = 0.17453292F * MathHelper.cos(limbSwing * s * 0.5F + pi) * limbSwingAmount;
		this.leftLeg.rotationPointY = 8.0F + 2.0F * MathHelper.sin(limbSwing * s * 0.5F + pi) * 2.0F * limbSwingAmount;
		this.rightLeg.rotationPointY = 8.0F + 2.0F * MathHelper.sin(limbSwing * s * 0.5F) * 2.0F * limbSwingAmount;
		this.rightBottom.rotateAngleZ = -1.2217305F;
		this.rightMiddle.rotateAngleZ = -1.134464F;
		this.rightTop.rotateAngleZ = -0.87266463F;
		this.leftTop.rotateAngleZ = 0.87266463F;
		this.leftMiddle.rotateAngleZ = 1.134464F;
		this.leftBottom.rotateAngleZ = 1.2217305F;
		float w = MathHelper.cos(limbSwing * s + pi) * limbSwingAmount;
		this.rightBottom.rotateAngleZ += w * 1.3F;
		this.rightMiddle.rotateAngleZ += w * 1.2F;
		this.rightTop.rotateAngleZ += w * 0.6F;
		this.leftTop.rotateAngleZ += w * 0.6F;
		this.leftMiddle.rotateAngleZ += w * 1.2F;
		this.leftBottom.rotateAngleZ += w * 1.3F;
		this.rightBottom.rotateAngleZ += 0.05F * MathHelper.sin(ageInTicks * -0.4F);
		this.rightMiddle.rotateAngleZ += 0.1F * MathHelper.sin(ageInTicks * 0.2F);
		this.rightTop.rotateAngleZ += 0.1F * MathHelper.sin(ageInTicks * 0.4F);
		this.leftTop.rotateAngleZ += 0.1F * MathHelper.sin(ageInTicks * 0.4F);
		this.leftMiddle.rotateAngleZ += 0.1F * MathHelper.sin(ageInTicks * 0.2F);
		this.leftBottom.rotateAngleZ += 0.05F * MathHelper.sin(ageInTicks * -0.4F);
	}
}
