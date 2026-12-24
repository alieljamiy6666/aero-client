package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityRavager;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's RavagerModel (128x128 ravager.png): a
 * neck holding the big head (horns, a mouth that opens), the body and four
 * long legs. The neck lunges and the mouth snaps when it bites, the head
 * shakes while it's stunned and the mouth opens wide when it roars.
 */
public class ModelRavager extends ModelBase {
	private final ModelRenderer neck, head, mouth, body, rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg;

	public ModelRavager() {
		this.textureWidth = 128;
		this.textureHeight = 128;
		this.neck = new ModelRenderer(this, 68, 73);
		this.neck.addBox(-5.0F, -1.0F, -18.0F, 10, 10, 18);
		this.neck.setRotationPoint(0.0F, -7.0F, 5.5F);
		this.head = new ModelRenderer(this, 0, 0);
		this.head.addBox(-8.0F, -20.0F, -14.0F, 16, 20, 16);
		this.head.addBox(-2.0F, -6.0F, -18.0F, 4, 8, 4);
		this.head.setRotationPoint(0.0F, 16.0F, -17.0F);
		this.neck.addChild(this.head);
		ModelRenderer rightHorn = new ModelRenderer(this, 74, 55);
		rightHorn.addBox(0.0F, -14.0F, -2.0F, 2, 14, 4);
		rightHorn.setRotationPoint(-10.0F, -14.0F, -8.0F);
		rightHorn.rotateAngleX = 1.0995574F;
		this.head.addChild(rightHorn);
		ModelRenderer leftHorn = new ModelRenderer(this, 74, 55);
		leftHorn.mirror = true;
		leftHorn.addBox(0.0F, -14.0F, -2.0F, 2, 14, 4);
		leftHorn.setRotationPoint(8.0F, -14.0F, -8.0F);
		leftHorn.rotateAngleX = 1.0995574F;
		this.head.addChild(leftHorn);
		this.mouth = new ModelRenderer(this, 0, 36);
		this.mouth.addBox(-8.0F, 0.0F, -16.0F, 16, 3, 16);
		this.mouth.setRotationPoint(0.0F, -2.0F, 2.0F);
		this.head.addChild(this.mouth);
		this.body = new ModelRenderer(this, 0, 55);
		this.body.addBox(-7.0F, -10.0F, -7.0F, 14, 16, 20);
		this.body.setTextureOffset(0, 91).addBox(-6.0F, 6.0F, -7.0F, 12, 13, 18);
		this.body.setRotationPoint(0.0F, 1.0F, 2.0F);
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.rightHindLeg = this.leg(96, false, -8.0F, -13.0F, 18.0F);
		this.leftHindLeg = this.leg(96, true, 8.0F, -13.0F, 18.0F);
		this.rightFrontLeg = this.leg(64, false, -8.0F, -13.0F, -5.0F);
		this.leftFrontLeg = this.leg(64, true, 8.0F, -13.0F, -5.0F);
	}

	private ModelRenderer leg(int u, boolean mirror, float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this, u, 0);
		r.mirror = mirror;
		r.addBox(-4.0F, 0.0F, -4.0F, 8, 37, 8);
		r.setRotationPoint(x, y, z);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.neck.render(scale);
		this.body.render(scale);
		this.rightHindLeg.render(scale);
		this.leftHindLeg.render(scale);
		this.rightFrontLeg.render(scale);
		this.leftFrontLeg.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		this.head.rotateAngleX = headPitch * 0.017453292F;
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		float f = 0.4F * limbSwingAmount;
		this.rightHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * f;
		this.leftHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * f;
		this.rightFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * f;
		this.leftFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * f;
	}

	/** Mth.triangleWave. */
	private static float triangleWave(float x, float period) {
		return (Math.abs(x % period - period * 0.5F) - period * 0.25F) / (period * 0.25F);
	}

	/** 1.20's RavagerModel.prepareMobModel: the bite, the stun shake and the roar. */
	public void setLivingAnimations(EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTick) {
		super.setLivingAnimations(e, limbSwing, limbSwingAmount, partialTick);

		if (!(e instanceof EntityRavager)) {
			return;
		}

		EntityRavager r = (EntityRavager) e;
		int stun = r.getStunnedTick(), roar = r.getRoarTick(), attack = r.getAttackTick();

		if (attack > 0) {
			float f = triangleWave(attack - partialTick, 10.0F);
			float f1 = (1.0F + f) * 0.5F;
			float f2 = f1 * f1 * f1 * 12.0F;
			float f3 = f2 * MathHelper.sin(this.neck.rotateAngleX);
			this.neck.rotationPointZ = -6.5F + f2;
			this.neck.rotationPointY = -7.0F - f3;

			if (attack > 5) {
				this.mouth.rotateAngleX = MathHelper.sin((-4 + attack - partialTick) / 4.0F) * (float) Math.PI * 0.4F;
			} else {
				this.mouth.rotateAngleX = 0.15707964F * MathHelper.sin((float) Math.PI * (attack - partialTick) / 10.0F);
			}
		} else {
			float f6 = -1.0F * MathHelper.sin(this.neck.rotateAngleX);
			this.neck.rotationPointX = 0.0F;
			this.neck.rotationPointY = -7.0F - f6;
			this.neck.rotationPointZ = 5.5F;
			boolean stunned = stun > 0;
			this.neck.rotateAngleX = stunned ? 0.21991149F : 0.0F;
			this.mouth.rotateAngleX = (float) Math.PI * (stunned ? 0.05F : 0.01F);

			if (stunned) {
				double d0 = stun / 40.0D;
				this.neck.rotationPointX = (float) Math.sin(d0 * 10.0D) * 3.0F;
			} else if (roar > 0) {
				float f7 = MathHelper.sin((20 - roar - partialTick) / 20.0F * (float) Math.PI * 0.25F);
				this.mouth.rotateAngleX = ((float) Math.PI / 2F) * f7;
			}
		}
	}
}
