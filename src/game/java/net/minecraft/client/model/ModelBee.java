package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the bee model, Mojang's 1.20.1 BeeModel box for
 * box (64x64 texture): a 7x7x10 body with a stinger and two antennae, two
 * flat wings and three pairs of flat legs, all on a "bone" that bobs up and
 * down while it flies. Babies are drawn at half size.
 */
public class ModelBee extends ModelBase {
	private final ModelRenderer bone;
	private final ModelRenderer body;
	private final ModelRenderer rightWing;
	private final ModelRenderer leftWing;
	private final ModelRenderer frontLeg;
	private final ModelRenderer midLeg;
	private final ModelRenderer backLeg;
	private final ModelRenderer stinger;
	private final ModelRenderer leftAntenna;
	private final ModelRenderer rightAntenna;
	private float rollAmount;

	public ModelBee() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.bone = new ModelRenderer(this);
		this.bone.setRotationPoint(0.0F, 19.0F, 0.0F);
		this.body = new ModelRenderer(this, 0, 0);
		this.body.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.body.addBox(-3.5F, -4.0F, -5.0F, 7, 7, 10, 0.0F);
		this.bone.addChild(this.body);
		this.stinger = new ModelRenderer(this, 26, 7);
		this.stinger.addBox(0.0F, -1.0F, 5.0F, 0, 1, 2, 0.0F);
		this.body.addChild(this.stinger);
		this.leftAntenna = new ModelRenderer(this, 2, 0);
		this.leftAntenna.setRotationPoint(0.0F, -2.0F, -5.0F);
		this.leftAntenna.addBox(1.5F, -2.0F, -3.0F, 1, 2, 3, 0.0F);
		this.body.addChild(this.leftAntenna);
		this.rightAntenna = new ModelRenderer(this, 2, 3);
		this.rightAntenna.setRotationPoint(0.0F, -2.0F, -5.0F);
		this.rightAntenna.addBox(-2.5F, -2.0F, -3.0F, 1, 2, 3, 0.0F);
		this.body.addChild(this.rightAntenna);
		this.rightWing = new ModelRenderer(this, 0, 18);
		this.rightWing.setRotationPoint(-1.5F, -4.0F, -3.0F);
		this.rightWing.rotateAngleY = -0.2618F;
		this.rightWing.addBox(-9.0F, 0.0F, 0.0F, 9, 0, 6, 0.001F);
		this.bone.addChild(this.rightWing);
		this.leftWing = new ModelRenderer(this, 0, 18);
		this.leftWing.setRotationPoint(1.5F, -4.0F, -3.0F);
		this.leftWing.rotateAngleY = 0.2618F;
		this.leftWing.mirror = true;
		this.leftWing.addBox(0.0F, 0.0F, 0.0F, 9, 0, 6, 0.001F);
		this.bone.addChild(this.leftWing);
		this.frontLeg = new ModelRenderer(this, 26, 1);
		this.frontLeg.setRotationPoint(1.5F, 3.0F, -2.0F);
		this.frontLeg.addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
		this.bone.addChild(this.frontLeg);
		this.midLeg = new ModelRenderer(this, 26, 3);
		this.midLeg.setRotationPoint(1.5F, 3.0F, 0.0F);
		this.midLeg.addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
		this.bone.addChild(this.midLeg);
		this.backLeg = new ModelRenderer(this, 26, 5);
		this.backLeg.setRotationPoint(1.5F, 3.0F, 2.0F);
		this.backLeg.addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
		this.bone.addChild(this.backLeg);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			this.bone.render(scale);
			GlStateManager.popMatrix();
		} else {
			this.bone.render(scale);
		}
	}

	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
			float partialTickTime) {
		super.setLivingAnimations(entity, limbSwing, limbSwingAmount, partialTickTime);

		if (entity instanceof EntityBee) {
			EntityBee bee = (EntityBee) entity;
			this.rollAmount = bee.getRollAmount(partialTickTime);
			this.stinger.showModel = !bee.hasStung();
		}
	}

	/** 1.20's BeeModel.setupAnim. */
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		this.rightWing.rotateAngleX = 0.0F;
		this.leftAntenna.rotateAngleX = 0.0F;
		this.rightAntenna.rotateAngleX = 0.0F;
		this.bone.rotateAngleX = 0.0F;
		this.bone.rotateAngleY = 0.0F;
		this.bone.rotateAngleZ = 0.0F;
		this.bone.rotationPointY = 19.0F;
		boolean resting = entityIn.onGround && entityIn.motionX * entityIn.motionX + entityIn.motionY * entityIn.motionY
				+ entityIn.motionZ * entityIn.motionZ < 1.0E-7D;

		if (resting) {
			this.rightWing.rotateAngleY = -0.2618F;
			this.rightWing.rotateAngleZ = 0.0F;
			this.leftWing.rotateAngleX = 0.0F;
			this.leftWing.rotateAngleY = 0.2618F;
			this.leftWing.rotateAngleZ = 0.0F;
			this.frontLeg.rotateAngleX = 0.0F;
			this.midLeg.rotateAngleX = 0.0F;
			this.backLeg.rotateAngleX = 0.0F;
		} else {
			float f = ageInTicks * 120.32113F * 0.017453292F;
			this.rightWing.rotateAngleY = 0.0F;
			this.rightWing.rotateAngleZ = MathHelper.cos(f) * (float) Math.PI * 0.15F;
			this.leftWing.rotateAngleX = this.rightWing.rotateAngleX;
			this.leftWing.rotateAngleY = this.rightWing.rotateAngleY;
			this.leftWing.rotateAngleZ = -this.rightWing.rotateAngleZ;
			this.frontLeg.rotateAngleX = ((float) Math.PI / 4F);
			this.midLeg.rotateAngleX = ((float) Math.PI / 4F);
			this.backLeg.rotateAngleX = ((float) Math.PI / 4F);
		}

		boolean angry = entityIn instanceof EntityBee && ((EntityBee) entityIn).isAngry();

		if (!angry && !resting) {
			float f1 = MathHelper.cos(ageInTicks * 0.18F);
			this.bone.rotateAngleX = 0.1F + f1 * (float) Math.PI * 0.025F;
			this.leftAntenna.rotateAngleX = f1 * (float) Math.PI * 0.03F;
			this.rightAntenna.rotateAngleX = f1 * (float) Math.PI * 0.03F;
			this.frontLeg.rotateAngleX = -f1 * (float) Math.PI * 0.1F + ((float) Math.PI / 8F);
			this.backLeg.rotateAngleX = -f1 * (float) Math.PI * 0.05F + ((float) Math.PI / 4F);
			this.bone.rotationPointY = 19.0F - MathHelper.cos(ageInTicks * 0.18F) * 0.9F;
		}

		if (this.rollAmount > 0.0F) {
			this.bone.rotateAngleX = rotlerpRad(this.bone.rotateAngleX, 3.0915928F, this.rollAmount);
		}
	}

	/** 1.20's ModelUtils.rotlerpRad: the short way round between two angles. */
	private static float rotlerpRad(float from, float to, float amount) {
		float f = to - from;

		while (f < -(float) Math.PI) {
			f += ((float) Math.PI * 2F);
		}

		while (f >= (float) Math.PI) {
			f -= ((float) Math.PI * 2F);
		}

		return from + amount * f;
	}
}
