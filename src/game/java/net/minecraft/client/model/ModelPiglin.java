package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityPiglin;
import net.minecraft.item.ItemCrossbow;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the piglin and piglin brute. 1.20's
 * PiglinModel: the player body (with its outer layer) and the piglin's wide
 * head with snout, tusks and floppy ears (boxes and texture layout from
 * Mojang's official piglin geometry). Loads and aims crossbows, looks down at
 * gold it admires, ears flap as it walks.
 */
public class ModelPiglin extends ModelPlayer {
	private final ModelRenderer leftEar, rightEar;

	public ModelPiglin() {
		super(0.0F, false);
		this.bipedHead = new ModelRenderer(this).setTextureSize(64, 64);
		this.bipedHead.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.bipedHead.cubeList.add(new ModelBox(this.bipedHead, 0, 0, -5.0F, -8.0F, -4.0F, 10, 8, 8, -0.02F, false));
		this.bipedHead.cubeList.add(new ModelBox(this.bipedHead, 31, 1, -2.0F, -4.0F, -5.0F, 4, 4, 1, 0.0F, false));
		this.bipedHead.cubeList.add(new ModelBox(this.bipedHead, 2, 4, 2.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F, false));
		this.bipedHead.cubeList.add(new ModelBox(this.bipedHead, 2, 0, -3.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F, false));
		this.leftEar = new ModelRenderer(this).setTextureSize(64, 64);
		this.leftEar.setRotationPoint(5.0F, -6.0F, 0.0F);
		this.leftEar.cubeList.add(new ModelBox(this.leftEar, 51, 6, -1.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F, false));
		this.bipedHead.addChild(this.leftEar);
		this.rightEar = new ModelRenderer(this).setTextureSize(64, 64);
		this.rightEar.setRotationPoint(-5.0F, -6.0F, 0.0F);
		this.rightEar.cubeList.add(new ModelBox(this.rightEar, 39, 6, 0.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F, false));
		this.bipedHead.addChild(this.rightEar);
		this.bipedHeadwear = new ModelRenderer(this, 32, 0).setTextureSize(64, 64);
		this.bipedHeadwear.showModel = false;
	}

	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
			float partialTickTime) {
		this.rightArmPose = ModelBiped.ArmPose.EMPTY;
		this.leftArmPose = ModelBiped.ArmPose.EMPTY;

		if (!entity.getHeldItemMainhand().func_190926_b()) {
			this.rightArmPose = ModelBiped.ArmPose.ITEM;
		}

		// 1.20's Piglin.getArmPose: loading the crossbow, or aiming it at the target
		if (entity instanceof EntityPiglin && entity.getHeldItemMainhand().getItem() instanceof ItemCrossbow) {
			ModelBiped.ArmPose pose = entity.isHandActive() ? ModelBiped.ArmPose.CROSSBOW_CHARGE
					: ((EntityPiglin) entity).isAiming() ? ModelBiped.ArmPose.CROSSBOW_HOLD : null;

			if (pose != null) {
				if (entity.getPrimaryHand() == EnumHandSide.RIGHT) {
					this.rightArmPose = pose;
				} else {
					this.leftArmPose = pose;
				}
			}
		}

		if (!entity.getHeldItemOffhand().func_190926_b()) {
			this.leftArmPose = ModelBiped.ArmPose.ITEM;
		}

		super.setLivingAnimations(entity, limbSwing, limbSwingAmount, partialTickTime);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);
		// 1.20's PiglinModel ears: 30 degrees out, flapping with the walk and a little all the time
		float k = 0.5235988F;
		float flap = ageInTicks * 0.1F + limbSwing * 0.5F;
		float amount = 0.08F + limbSwingAmount * 0.4F;
		this.leftEar.rotateAngleZ = -k - MathHelper.cos(flap * 1.2F) * amount;
		this.rightEar.rotateAngleZ = k + MathHelper.cos(flap) * amount;

		// admiring gold: the offhand comes up in front, the head looks at it
		if (entityIn instanceof EntityPiglin && ((EntityPiglin) entityIn).isAdmiring()) {
			this.bipedHead.rotateAngleX = 0.5F;
			this.bipedHead.rotateAngleY = 0.0F;
			this.bipedLeftArm.rotateAngleY = -0.5F;
			this.bipedLeftArm.rotateAngleX = -0.9F;
		}

		copyModelAngles(this.bipedLeftArm, this.bipedLeftArmwear);
		copyModelAngles(this.bipedRightArm, this.bipedRightArmwear);
		copyModelAngles(this.bipedHead, this.bipedHeadwear);
	}
}
