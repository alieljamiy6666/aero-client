package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.AbstractIllager;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

public class ModelIllager extends ModelBase {
	public ModelRenderer field_191217_a;
	public ModelRenderer field_193775_b;
	public ModelRenderer field_191218_b;
	public ModelRenderer field_191219_c;
	public ModelRenderer field_191220_d;
	public ModelRenderer field_191221_e;
	public ModelRenderer field_191222_f;
	public ModelRenderer field_191223_g;
	public ModelRenderer field_191224_h;

	public ModelIllager(float p_i47227_1_, float p_i47227_2_, int p_i47227_3_, int p_i47227_4_) {
		this.field_191217_a = (new ModelRenderer(this)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191217_a.setRotationPoint(0.0F, 0.0F + p_i47227_2_, 0.0F);
		this.field_191217_a.setTextureOffset(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, p_i47227_1_);
		this.field_193775_b = (new ModelRenderer(this, 32, 0)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_193775_b.addBox(-4.0F, -10.0F, -4.0F, 8, 12, 8, p_i47227_1_ + 0.45F);
		this.field_191217_a.addChild(this.field_193775_b);
		this.field_193775_b.showModel = false;
		this.field_191222_f = (new ModelRenderer(this)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191222_f.setRotationPoint(0.0F, p_i47227_2_ - 2.0F, 0.0F);
		this.field_191222_f.setTextureOffset(24, 0).addBox(-1.0F, -1.0F, -6.0F, 2, 4, 2, p_i47227_1_);
		this.field_191217_a.addChild(this.field_191222_f);
		this.field_191218_b = (new ModelRenderer(this)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191218_b.setRotationPoint(0.0F, 0.0F + p_i47227_2_, 0.0F);
		this.field_191218_b.setTextureOffset(16, 20).addBox(-4.0F, 0.0F, -3.0F, 8, 12, 6, p_i47227_1_);
		this.field_191218_b.setTextureOffset(0, 38).addBox(-4.0F, 0.0F, -3.0F, 8, 18, 6, p_i47227_1_ + 0.5F);
		this.field_191219_c = (new ModelRenderer(this)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191219_c.setRotationPoint(0.0F, 0.0F + p_i47227_2_ + 2.0F, 0.0F);
		this.field_191219_c.setTextureOffset(44, 22).addBox(-8.0F, -2.0F, -2.0F, 4, 8, 4, p_i47227_1_);
		ModelRenderer modelrenderer = (new ModelRenderer(this, 44, 22)).setTextureSize(p_i47227_3_, p_i47227_4_);
		modelrenderer.mirror = true;
		modelrenderer.addBox(4.0F, -2.0F, -2.0F, 4, 8, 4, p_i47227_1_);
		this.field_191219_c.addChild(modelrenderer);
		this.field_191219_c.setTextureOffset(40, 38).addBox(-4.0F, 2.0F, -2.0F, 8, 4, 4, p_i47227_1_);
		this.field_191220_d = (new ModelRenderer(this, 0, 22)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191220_d.setRotationPoint(-2.0F, 12.0F + p_i47227_2_, 0.0F);
		this.field_191220_d.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, p_i47227_1_);
		this.field_191221_e = (new ModelRenderer(this, 0, 22)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191221_e.mirror = true;
		this.field_191221_e.setRotationPoint(2.0F, 12.0F + p_i47227_2_, 0.0F);
		this.field_191221_e.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, p_i47227_1_);
		this.field_191223_g = (new ModelRenderer(this, 40, 46)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191223_g.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, p_i47227_1_);
		this.field_191223_g.setRotationPoint(-5.0F, 2.0F + p_i47227_2_, 0.0F);
		this.field_191224_h = (new ModelRenderer(this, 40, 46)).setTextureSize(p_i47227_3_, p_i47227_4_);
		this.field_191224_h.mirror = true;
		this.field_191224_h.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, p_i47227_1_);
		this.field_191224_h.setRotationPoint(5.0F, 2.0F + p_i47227_2_, 0.0F);
	}

	/**
	 * Sets the models various rotation angles then renders the model.
	 */
	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.field_191217_a.render(scale);
		this.field_191218_b.render(scale);
		this.field_191220_d.render(scale);
		this.field_191221_e.render(scale);
		AbstractIllager abstractillager = (AbstractIllager) entityIn;

		if (abstractillager.func_193077_p() == AbstractIllager.IllagerArmPose.CROSSED) {
			this.field_191219_c.render(scale);
		} else {
			this.field_191223_g.render(scale);
			this.field_191224_h.render(scale);
		}
	}

	/**
	 * Aero Client (Minecraft 1.20): IllagerModel.setupAnim - arms swing while
	 * walking, the riding pose (on a ravager), and the 1.20 arm poses (crossbow
	 * hold and charge, celebrating) next to the 1.12 ones.
	 */
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		ModelRenderer head = this.field_191217_a, arms = this.field_191219_c, rightLeg = this.field_191220_d,
				leftLeg = this.field_191221_e, rightArm = this.field_191223_g, leftArm = this.field_191224_h;
		head.rotateAngleY = netHeadYaw * 0.017453292F;
		head.rotateAngleX = headPitch * 0.017453292F;
		arms.rotationPointY = 3.0F;
		arms.rotationPointZ = -1.0F;
		arms.rotateAngleX = -0.75F;
		rightArm.rotationPointX = -5.0F;
		rightArm.rotationPointZ = 0.0F;
		leftArm.rotationPointX = 5.0F;
		leftArm.rotationPointZ = 0.0F;

		if (this.isRiding) {
			rightArm.rotateAngleX = -((float) Math.PI / 5F);
			rightArm.rotateAngleY = 0.0F;
			rightArm.rotateAngleZ = 0.0F;
			leftArm.rotateAngleX = -((float) Math.PI / 5F);
			leftArm.rotateAngleY = 0.0F;
			leftArm.rotateAngleZ = 0.0F;
			rightLeg.rotateAngleX = -1.4137167F;
			rightLeg.rotateAngleY = ((float) Math.PI / 10F);
			rightLeg.rotateAngleZ = 0.07853982F;
			leftLeg.rotateAngleX = -1.4137167F;
			leftLeg.rotateAngleY = -((float) Math.PI / 10F);
			leftLeg.rotateAngleZ = -0.07853982F;
		} else {
			rightArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 2.0F * limbSwingAmount * 0.5F;
			rightArm.rotateAngleY = 0.0F;
			rightArm.rotateAngleZ = 0.0F;
			leftArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 2.0F * limbSwingAmount * 0.5F;
			leftArm.rotateAngleY = 0.0F;
			leftArm.rotateAngleZ = 0.0F;
			rightLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount * 0.5F;
			rightLeg.rotateAngleY = 0.0F;
			rightLeg.rotateAngleZ = 0.0F;
			leftLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount * 0.5F;
			leftLeg.rotateAngleY = 0.0F;
			leftLeg.rotateAngleZ = 0.0F;
		}

		AbstractIllager illager = (AbstractIllager) entityIn;
		AbstractIllager.IllagerArmPose pose = illager.func_193077_p();
		boolean rightHanded = illager.getPrimaryHand() == EnumHandSide.RIGHT;

		if (pose == AbstractIllager.IllagerArmPose.ATTACKING) {
			float f = MathHelper.sin(this.swingProgress * (float) Math.PI);
			float f1 = MathHelper.sin((1.0F - (1.0F - this.swingProgress) * (1.0F - this.swingProgress)) * (float) Math.PI);
			rightArm.rotateAngleZ = 0.0F;
			leftArm.rotateAngleZ = 0.0F;

			if (illager.getHeldItemMainhand().func_190926_b()) {
				// AnimationUtils.animateZombieArms (aggressive)
				rightArm.rotateAngleY = -(0.1F - f * 0.6F);
				leftArm.rotateAngleY = 0.1F - f * 0.6F;
				rightArm.rotateAngleX = -((float) Math.PI / 1.5F) + f * 1.2F - f1 * 0.4F;
				leftArm.rotateAngleX = -((float) Math.PI / 1.5F) + f * 1.2F - f1 * 0.4F;
			} else {
				// AnimationUtils.swingWeaponDown
				rightArm.rotateAngleY = 0.15707964F;
				leftArm.rotateAngleY = -0.15707964F;

				if (rightHanded) {
					rightArm.rotateAngleX = -1.8849558F + MathHelper.cos(ageInTicks * 0.09F) * 0.15F + f * 2.2F - f1 * 0.4F;
					leftArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.19F) * 0.5F + f * 1.2F - f1 * 0.4F;
				} else {
					rightArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.19F) * 0.5F + f * 1.2F - f1 * 0.4F;
					leftArm.rotateAngleX = -1.8849558F + MathHelper.cos(ageInTicks * 0.09F) * 0.15F + f * 2.2F - f1 * 0.4F;
				}
			}

			// AnimationUtils.bobArms
			rightArm.rotateAngleZ += MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
			leftArm.rotateAngleZ -= MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
			rightArm.rotateAngleX += MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
			leftArm.rotateAngleX -= MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
		} else if (pose == AbstractIllager.IllagerArmPose.SPELLCASTING) {
			rightArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.6662F) * 0.25F;
			leftArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.6662F) * 0.25F;
			rightArm.rotateAngleZ = 2.3561945F;
			leftArm.rotateAngleZ = -2.3561945F;
			rightArm.rotateAngleY = 0.0F;
			leftArm.rotateAngleY = 0.0F;
		} else if (pose == AbstractIllager.IllagerArmPose.BOW_AND_ARROW) {
			rightArm.rotateAngleY = -0.1F + head.rotateAngleY;
			rightArm.rotateAngleX = -((float) Math.PI / 2F) + head.rotateAngleX;
			leftArm.rotateAngleX = -0.9424779F + head.rotateAngleX;
			leftArm.rotateAngleY = head.rotateAngleY - 0.4F;
			leftArm.rotateAngleZ = ((float) Math.PI / 2F);
		} else if (pose == AbstractIllager.IllagerArmPose.CROSSBOW_HOLD) {
			// AnimationUtils.animateCrossbowHold (right handed)
			rightArm.rotateAngleY = -0.3F + head.rotateAngleY;
			leftArm.rotateAngleY = 0.6F + head.rotateAngleY;
			rightArm.rotateAngleX = -((float) Math.PI / 2F) + head.rotateAngleX + 0.1F;
			leftArm.rotateAngleX = -1.5F + head.rotateAngleX;
		} else if (pose == AbstractIllager.IllagerArmPose.CROSSBOW_CHARGE) {
			// AnimationUtils.animateCrossbowCharge (right handed)
			rightArm.rotateAngleY = -0.8F;
			rightArm.rotateAngleX = -0.97079635F;
			leftArm.rotateAngleX = rightArm.rotateAngleX;
			float duration = (float) net.minecraft.item.ItemCrossbow.chargeDuration(illager.getActiveItemStack());
			float used = MathHelper.clamp((float) illager.getItemInUseMaxCount(), 0.0F, duration);
			float t = duration <= 0.0F ? 1.0F : used / duration;
			leftArm.rotateAngleY = 0.4F + (0.85F - 0.4F) * t;
			leftArm.rotateAngleX = leftArm.rotateAngleX + (-((float) Math.PI / 2F) - leftArm.rotateAngleX) * t;
		} else if (pose == AbstractIllager.IllagerArmPose.CELEBRATING) {
			rightArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.6662F) * 0.05F;
			rightArm.rotateAngleZ = 2.670354F;
			rightArm.rotateAngleY = 0.0F;
			leftArm.rotateAngleX = MathHelper.cos(ageInTicks * 0.6662F) * 0.05F;
			leftArm.rotateAngleZ = -2.3561945F;
			leftArm.rotateAngleY = 0.0F;
		}
	}

	public ModelRenderer func_191216_a(EnumHandSide p_191216_1_) {
		return p_191216_1_ == EnumHandSide.LEFT ? this.field_191224_h : this.field_191223_g;
	}
}
