package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.AeroItems;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;

/**
 * Aero Client (Minecraft 1.20): the drowned (1.20's DrownedModel): the zombie
 * on a 64x64 texture with its own left arm and leg, raising its trident over
 * its shoulder to throw it.
 */
public class ModelDrowned extends ModelZombie {
	public ModelDrowned(float modelSize) {
		super(modelSize, false);
		this.bipedLeftArm = new ModelRenderer(this, 32, 48);
		this.bipedLeftArm.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedLeftArm.setRotationPoint(5.0F, 2.0F, 0.0F);
		this.bipedLeftLeg = new ModelRenderer(this, 16, 48);
		this.bipedLeftLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedLeftLeg.setRotationPoint(1.9F, 12.0F, 0.0F);
	}

	public void setLivingAnimations(EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTickTime) {
		this.rightArmPose = ModelBiped.ArmPose.EMPTY;
		this.leftArmPose = ModelBiped.ArmPose.EMPTY;

		if (e.getHeldItem(EnumHand.MAIN_HAND).getItem() == AeroItems.TRIDENT && e.isHandActive()) {
			if (e.getPrimaryHand() == EnumHandSide.RIGHT) {
				this.rightArmPose = ModelBiped.ArmPose.THROW_SPEAR;
			} else {
				this.leftArmPose = ModelBiped.ArmPose.THROW_SPEAR;
			}
		}

		super.setLivingAnimations(e, limbSwing, limbSwingAmount, partialTickTime);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);

		if (this.leftArmPose == ModelBiped.ArmPose.THROW_SPEAR) {
			this.bipedLeftArm.rotateAngleX = this.bipedLeftArm.rotateAngleX * 0.5F - (float) Math.PI;
			this.bipedLeftArm.rotateAngleY = 0.0F;
		}

		if (this.rightArmPose == ModelBiped.ArmPose.THROW_SPEAR) {
			this.bipedRightArm.rotateAngleX = this.bipedRightArm.rotateAngleX * 0.5F - (float) Math.PI;
			this.bipedRightArm.rotateAngleY = 0.0F;
		}
	}
}
