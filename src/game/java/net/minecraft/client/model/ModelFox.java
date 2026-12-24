package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityFox;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's FoxModel (48x32 fox.png): a head with
 * ears and snout, the body with its bushy tail and four short legs. It
 * crouches (and wiggles) while stalking, sits, curls up asleep with its head
 * turned back, and kicks its legs when stuck in snow. Babies get 1.20's bigger
 * head (head 0.75, body 1/2).
 */
public class ModelFox extends ModelBase {
	public final ModelRenderer head;
	private final ModelRenderer body, tail, rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg;
	private float legMotionPos;

	public ModelFox() {
		this.textureWidth = 48;
		this.textureHeight = 32;
		this.head = new ModelRenderer(this, 1, 5);
		this.head.addBox(-3.0F, -2.0F, -5.0F, 8, 6, 6);
		this.head.setRotationPoint(-1.0F, 16.5F, -3.0F);
		ModelRenderer rightEar = new ModelRenderer(this, 8, 1);
		rightEar.addBox(-3.0F, -4.0F, -4.0F, 2, 2, 1);
		this.head.addChild(rightEar);
		ModelRenderer leftEar = new ModelRenderer(this, 15, 1);
		leftEar.addBox(3.0F, -4.0F, -4.0F, 2, 2, 1);
		this.head.addChild(leftEar);
		ModelRenderer nose = new ModelRenderer(this, 6, 18);
		nose.addBox(-1.0F, 2.01F, -8.0F, 4, 2, 3);
		this.head.addChild(nose);
		this.body = new ModelRenderer(this, 24, 15);
		this.body.addBox(-3.0F, 3.999F, -3.5F, 6, 11, 6);
		this.body.setRotationPoint(0.0F, 16.0F, -6.0F);
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.tail = new ModelRenderer(this, 30, 0);
		this.tail.addBox(2.0F, 0.0F, -1.0F, 4, 9, 5);
		this.tail.setRotationPoint(-4.0F, 15.0F, -1.0F);
		this.tail.rotateAngleX = -0.05235988F;
		this.body.addChild(this.tail);
		this.rightHindLeg = this.leg(13, -5.0F, 7.0F);
		this.leftHindLeg = this.leg(4, -1.0F, 7.0F);
		this.rightFrontLeg = this.leg(13, -5.0F, 0.0F);
		this.leftFrontLeg = this.leg(4, -1.0F, 0.0F);
	}

	private ModelRenderer leg(int u, float x, float z) {
		ModelRenderer r = new ModelRenderer(this, u, 24);
		r.addBox(2.0F, 0.5F, -1.0F, 2, 6, 2, 0.001F);
		r.setRotationPoint(x, 17.5F, z);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			// 1.20's AgeableListModel(true, 8, 3.35): head 1.5/2, body 1/2 (moved down 24)
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.75F, 0.75F, 0.75F);
			GlStateManager.translate(0.0F, 8.0F * scale, 3.35F * scale);
			this.head.render(scale);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			this.renderBody(scale);
			GlStateManager.popMatrix();
		} else {
			this.head.render(scale);
			this.renderBody(scale);
		}
	}

	private void renderBody(float scale) {
		this.body.render(scale);
		this.rightHindLeg.render(scale);
		this.leftHindLeg.render(scale);
		this.rightFrontLeg.render(scale);
		this.leftFrontLeg.render(scale);
	}

	/** 1.20's FoxModel.prepareMobModel: the crouching, sleeping and sitting poses. */
	public void setLivingAnimations(EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTick) {
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.tail.rotateAngleX = -0.05235988F;
		this.rightHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
		this.leftHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.rightFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.leftFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
		this.head.setRotationPoint(-1.0F, 16.5F, -3.0F);
		this.head.rotateAngleY = 0.0F;
		this.head.rotateAngleZ = e instanceof EntityFox ? ((EntityFox) e).getHeadRollAngle(partialTick) : 0.0F;
		this.rightHindLeg.showModel = true;
		this.leftHindLeg.showModel = true;
		this.rightFrontLeg.showModel = true;
		this.leftFrontLeg.showModel = true;
		this.body.setRotationPoint(0.0F, 16.0F, -6.0F);
		this.body.rotateAngleZ = 0.0F;
		this.tail.setRotationPoint(-4.0F, 15.0F, -1.0F);
		this.rightHindLeg.setRotationPoint(-5.0F, 17.5F, 7.0F);
		this.leftHindLeg.setRotationPoint(-1.0F, 17.5F, 7.0F);
		this.rightHindLeg.rotateAngleZ = 0.0F;
		this.leftHindLeg.rotateAngleZ = 0.0F;
		this.rightFrontLeg.rotateAngleZ = 0.0F;
		this.leftFrontLeg.rotateAngleZ = 0.0F;
		this.body.rotateAngleY = 0.0F;

		if (!(e instanceof EntityFox)) {
			return;
		}

		EntityFox fox = (EntityFox) e;

		if (fox.isCrouching()) {
			this.body.rotateAngleX = 1.6755161F;
			float f = fox.getCrouchAmount(partialTick);
			this.body.setRotationPoint(0.0F, 16.0F + f, -6.0F);
			this.head.setRotationPoint(-1.0F, 16.5F + f, -3.0F);
			this.head.rotateAngleY = 0.0F;
		} else if (fox.isFoxSleeping()) {
			this.body.rotateAngleZ = -((float) Math.PI / 2F);
			this.body.setRotationPoint(0.0F, 21.0F, -6.0F);
			this.tail.rotateAngleX = -2.6179938F;

			if (this.isChild) {
				this.tail.rotateAngleX = -2.1816616F;
				this.body.setRotationPoint(0.0F, 21.0F, -2.0F);
			}

			this.head.setRotationPoint(1.0F, 19.49F, -3.0F);
			this.head.rotateAngleX = 0.0F;
			this.head.rotateAngleY = -2.0943952F;
			this.head.rotateAngleZ = 0.0F;
			this.rightHindLeg.showModel = false;
			this.leftHindLeg.showModel = false;
			this.rightFrontLeg.showModel = false;
			this.leftFrontLeg.showModel = false;
		} else if (fox.isFoxSitting()) {
			this.body.rotateAngleX = 0.5235988F;
			this.body.setRotationPoint(0.0F, 9.0F, -3.0F);
			this.tail.rotateAngleX = 0.7853982F;
			this.tail.setRotationPoint(-4.0F, 15.0F, -2.0F);
			this.head.setRotationPoint(-1.0F, 10.0F, -0.25F);
			this.head.rotateAngleX = 0.0F;
			this.head.rotateAngleY = 0.0F;

			if (this.isChild) {
				this.head.setRotationPoint(-1.0F, 13.0F, -3.75F);
			}

			this.rightHindLeg.rotateAngleX = -1.3089969F;
			this.rightHindLeg.setRotationPoint(-5.0F, 21.5F, 6.75F);
			this.leftHindLeg.rotateAngleX = -1.3089969F;
			this.leftHindLeg.setRotationPoint(-1.0F, 21.5F, 6.75F);
			this.rightFrontLeg.rotateAngleX = -0.2617994F;
			this.leftFrontLeg.rotateAngleX = -0.2617994F;
		}
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		if (!(entityIn instanceof EntityFox)) {
			return;
		}

		EntityFox fox = (EntityFox) entityIn;

		if (!fox.isFoxSleeping() && !fox.isFaceplanted() && !fox.isCrouching()) {
			this.head.rotateAngleX = headPitch * 0.017453292F;
			this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		}

		if (fox.isFoxSleeping()) {
			this.head.rotateAngleX = 0.0F;
			this.head.rotateAngleY = -2.0943952F;
			this.head.rotateAngleZ = MathHelper.cos(ageInTicks * 0.027F) / 22.0F;
		}

		if (fox.isCrouching()) {
			float f = MathHelper.cos(ageInTicks) * 0.01F;
			this.body.rotateAngleY = f;
			this.rightHindLeg.rotateAngleZ = f;
			this.leftHindLeg.rotateAngleZ = f;
			this.rightFrontLeg.rotateAngleZ = f / 2.0F;
			this.leftFrontLeg.rotateAngleZ = f / 2.0F;
		}

		if (fox.isFaceplanted()) {
			this.legMotionPos += 0.67F;
			this.rightHindLeg.rotateAngleX = MathHelper.cos(this.legMotionPos * 0.4662F) * 0.1F;
			this.leftHindLeg.rotateAngleX = MathHelper.cos(this.legMotionPos * 0.6662F + (float) Math.PI) * 0.1F;
			this.rightFrontLeg.rotateAngleX = MathHelper.cos(this.legMotionPos * 0.6662F + (float) Math.PI) * 0.1F;
			this.leftFrontLeg.rotateAngleX = MathHelper.cos(this.legMotionPos * 0.4662F) * 0.1F;
		}
	}
}
