package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityAllay;
import net.minecraft.util.math.MathHelper;

/** Aero Client (Minecraft 1.20): 1.20's AllayModel (32x32), with its wings, arms, holding and dancing. */
public class ModelAllay extends ModelBase {
	public final ModelRenderer root, head, body, rightArm, leftArm, rightWing, leftWing;

	public ModelAllay() {
		this.textureWidth = 32;
		this.textureHeight = 32;
		this.root = new ModelRenderer(this, 0, 0);
		this.root.setRotationPoint(0.0F, 23.5F, 0.0F);
		this.head = new ModelRenderer(this, 0, 0);
		this.head.addBox(-2.5F, -5.0F, -2.5F, 5, 5, 5, 0.0F);
		this.head.setRotationPoint(0.0F, -3.99F, 0.0F);
		this.root.addChild(this.head);
		this.body = new ModelRenderer(this, 0, 10);
		this.body.addBox(-1.5F, 0.0F, -1.0F, 3, 4, 2, 0.0F);
		this.body.setTextureOffset(0, 16).addBox(-1.5F, 0.0F, -1.0F, 3, 5, 2, -0.2F);
		this.body.setRotationPoint(0.0F, -4.0F, 0.0F);
		this.root.addChild(this.body);
		this.rightArm = new ModelRenderer(this, 23, 0);
		this.rightArm.addBox(-0.75F, -0.5F, -1.0F, 1, 4, 2, -0.01F);
		this.rightArm.setRotationPoint(-1.75F, 0.5F, 0.0F);
		this.body.addChild(this.rightArm);
		this.leftArm = new ModelRenderer(this, 23, 6);
		this.leftArm.addBox(-0.25F, -0.5F, -1.0F, 1, 4, 2, -0.01F);
		this.leftArm.setRotationPoint(1.75F, 0.5F, 0.0F);
		this.body.addChild(this.leftArm);
		this.rightWing = new ModelRenderer(this, 16, 14);
		this.rightWing.addBox(0.0F, 1.0F, 0.0F, 0, 5, 8, 0.0F);
		this.rightWing.setRotationPoint(-0.5F, 0.0F, 0.6F);
		this.body.addChild(this.rightWing);
		this.leftWing = new ModelRenderer(this, 16, 14);
		this.leftWing.addBox(0.0F, 1.0F, 0.0F, 0, 5, 8, 0.0F);
		this.leftWing.setRotationPoint(0.5F, 0.0F, 0.6F);
		this.body.addChild(this.leftWing);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.root.render(scale);
	}

	private static void reset(ModelRenderer m, float x, float y, float z) {
		m.setRotationPoint(x, y, z);
		m.rotateAngleX = m.rotateAngleY = m.rotateAngleZ = 0.0F;
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			float scaleFactor, Entity entityIn) {
		reset(this.root, 0.0F, 23.5F, 0.0F);
		reset(this.head, 0.0F, -3.99F, 0.0F);
		reset(this.body, 0.0F, -4.0F, 0.0F);
		reset(this.rightArm, -1.75F, 0.5F, 0.0F);
		reset(this.leftArm, 1.75F, 0.5F, 0.0F);
		reset(this.rightWing, -0.5F, 0.0F, 0.6F);
		reset(this.leftWing, 0.5F, 0.0F, 0.6F);
		EntityAllay allay = (EntityAllay) entityIn;
		float deg = (float) Math.PI / 180F;
		float f = ageInTicks * 20.0F * deg + limbSwing;
		float f1 = MathHelper.cos(f) * (float) Math.PI * 0.15F + limbSwingAmount;
		float pt = ageInTicks - (float) allay.ticksExisted;
		float f3 = ageInTicks * 9.0F * deg;
		float f4 = Math.min(limbSwingAmount / 0.3F, 1.0F);
		float f5 = 1.0F - f4;
		float f6 = allay.getHoldingItemAnimationProgress(pt);

		if (allay.isDancing()) {
			float f7 = ageInTicks * 8.0F * deg + limbSwingAmount;
			float f8 = MathHelper.cos(f7) * 16.0F * deg;
			float f9 = allay.getSpinningProgress(pt);
			float f10 = MathHelper.cos(f7) * 14.0F * deg;
			float f11 = MathHelper.cos(f7) * 30.0F * deg;
			this.root.rotateAngleY = allay.isSpinning() ? 12.566371F * f9 : this.root.rotateAngleY;
			this.root.rotateAngleZ = f8 * (1.0F - f9);
			this.head.rotateAngleY = f11 * (1.0F - f9);
			this.head.rotateAngleZ = f10 * (1.0F - f9);
		} else {
			this.head.rotateAngleX = headPitch * deg;
			this.head.rotateAngleY = netHeadYaw * deg;
		}

		this.rightWing.rotateAngleX = 0.43633232F * (1.0F - f4);
		this.rightWing.rotateAngleY = -0.7853982F + f1;
		this.leftWing.rotateAngleX = 0.43633232F * (1.0F - f4);
		this.leftWing.rotateAngleY = 0.7853982F - f1;
		this.body.rotateAngleX = f4 * ((float) Math.PI / 4F);
		float f12 = f6 * (-(float) Math.PI / 3F + f4 * (-1.134464F + (float) Math.PI / 3F));
		this.root.rotationPointY += (float) Math.cos((double) f3) * 0.25F * f5;
		this.rightArm.rotateAngleX = f12;
		this.leftArm.rotateAngleX = f12;
		float f13 = f5 * (1.0F - f6);
		float f14 = 0.43633232F - MathHelper.cos(f3 + ((float) Math.PI * 1.5F)) * (float) Math.PI * 0.075F * f13;
		this.leftArm.rotateAngleZ = -f14;
		this.rightArm.rotateAngleZ = f14;
		this.rightArm.rotateAngleY = 0.27925268F * f6;
		this.leftArm.rotateAngleY = -0.27925268F * f6;
	}
}
