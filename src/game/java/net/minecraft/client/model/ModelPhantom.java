package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityPhantom;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's PhantomModel (64x64 phantom.png): a
 * body with a two-part tail, two-part wings that flap and a small head.
 */
public class ModelPhantom extends ModelBase {
	private final ModelRenderer body, leftWingBase, leftWingTip, rightWingBase, rightWingTip, tailBase, tailTip;

	public ModelPhantom() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.body = new ModelRenderer(this, 0, 8);
		this.body.addBox(-3.0F, -2.0F, -8.0F, 5, 3, 9);
		this.body.rotateAngleX = -0.1F;
		this.tailBase = new ModelRenderer(this, 3, 20);
		this.tailBase.addBox(-2.0F, 0.0F, 0.0F, 3, 2, 6);
		this.tailBase.setRotationPoint(0.0F, -2.0F, 1.0F);
		this.body.addChild(this.tailBase);
		this.tailTip = new ModelRenderer(this, 4, 29);
		this.tailTip.addBox(-1.0F, 0.0F, 0.0F, 1, 1, 6);
		this.tailTip.setRotationPoint(0.0F, 0.5F, 6.0F);
		this.tailBase.addChild(this.tailTip);
		this.leftWingBase = new ModelRenderer(this, 23, 12);
		this.leftWingBase.addBox(0.0F, 0.0F, 0.0F, 6, 2, 9);
		this.leftWingBase.setRotationPoint(2.0F, -2.0F, -8.0F);
		this.body.addChild(this.leftWingBase);
		this.leftWingTip = new ModelRenderer(this, 16, 24);
		this.leftWingTip.addBox(0.0F, 0.0F, 0.0F, 13, 1, 9);
		this.leftWingTip.setRotationPoint(6.0F, 0.0F, 0.0F);
		this.leftWingBase.addChild(this.leftWingTip);
		this.rightWingBase = new ModelRenderer(this, 23, 12);
		this.rightWingBase.mirror = true;
		this.rightWingBase.addBox(-6.0F, 0.0F, 0.0F, 6, 2, 9);
		this.rightWingBase.setRotationPoint(-3.0F, -2.0F, -8.0F);
		this.body.addChild(this.rightWingBase);
		this.rightWingTip = new ModelRenderer(this, 16, 24);
		this.rightWingTip.mirror = true;
		this.rightWingTip.addBox(-13.0F, 0.0F, 0.0F, 13, 1, 9);
		this.rightWingTip.setRotationPoint(-6.0F, 0.0F, 0.0F);
		this.rightWingBase.addChild(this.rightWingTip);
		ModelRenderer head = new ModelRenderer(this, 0, 0);
		head.addBox(-4.0F, -2.0F, -5.0F, 7, 3, 5);
		head.setRotationPoint(0.0F, 1.0F, -7.0F);
		head.rotateAngleX = 0.2F;
		this.body.addChild(head);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		int offset = entityIn instanceof EntityPhantom ? ((EntityPhantom) entityIn).getFlapOffset() : 0;
		float f = (offset + ageInTicks) * 7.448451F * 0.017453292F;
		this.leftWingBase.rotateAngleZ = MathHelper.cos(f) * 16.0F * 0.017453292F;
		this.leftWingTip.rotateAngleZ = MathHelper.cos(f) * 16.0F * 0.017453292F;
		this.rightWingBase.rotateAngleZ = -this.leftWingBase.rotateAngleZ;
		this.rightWingTip.rotateAngleZ = -this.leftWingTip.rotateAngleZ;
		this.tailBase.rotateAngleX = -(5.0F + MathHelper.cos(f * 2.0F) * 5.0F) * 0.017453292F;
		this.tailTip.rotateAngleX = -(5.0F + MathHelper.cos(f * 2.0F) * 5.0F) * 0.017453292F;
	}
}
