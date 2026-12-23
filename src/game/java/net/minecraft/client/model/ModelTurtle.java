package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityTurtle;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the sea turtle, 1.20's TurtleModel (128x64,
 * Mojang's big_sea_turtle.png): head, shell with belly, an egg belly while it
 * carries eggs, flippers that paddle in water and shuffle on land (faster
 * while digging a nest). Babies are drawn at a sixth of the size.
 */
public class ModelTurtle extends ModelBase {
	private final ModelRenderer head;
	private final ModelRenderer body;
	private final ModelRenderer eggBelly;
	private final ModelRenderer rightHindLeg;
	private final ModelRenderer leftHindLeg;
	private final ModelRenderer rightFrontLeg;
	private final ModelRenderer leftFrontLeg;

	public ModelTurtle() {
		this.textureWidth = 128;
		this.textureHeight = 64;
		this.head = new ModelRenderer(this, 3, 0);
		this.head.addBox(-3.0F, -1.0F, -3.0F, 6, 5, 6);
		this.head.setRotationPoint(0.0F, 19.0F, -10.0F);
		this.body = new ModelRenderer(this, 7, 37);
		this.body.addBox(-9.5F, 3.0F, -10.0F, 19, 20, 6);
		this.body.setTextureOffset(31, 1).addBox(-5.5F, 3.0F, -13.0F, 11, 18, 3);
		this.body.setRotationPoint(0.0F, 11.0F, -10.0F);
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.eggBelly = new ModelRenderer(this, 70, 33);
		this.eggBelly.addBox(-4.5F, 3.0F, -14.0F, 9, 18, 1);
		this.eggBelly.setRotationPoint(0.0F, 11.0F, -10.0F);
		this.eggBelly.rotateAngleX = ((float) Math.PI / 2F);
		this.rightHindLeg = new ModelRenderer(this, 1, 23);
		this.rightHindLeg.addBox(-2.0F, 0.0F, 0.0F, 4, 1, 10);
		this.rightHindLeg.setRotationPoint(-3.5F, 22.0F, 11.0F);
		this.leftHindLeg = new ModelRenderer(this, 1, 12);
		this.leftHindLeg.addBox(-2.0F, 0.0F, 0.0F, 4, 1, 10);
		this.leftHindLeg.setRotationPoint(3.5F, 22.0F, 11.0F);
		this.rightFrontLeg = new ModelRenderer(this, 27, 30);
		this.rightFrontLeg.addBox(-13.0F, 0.0F, -2.0F, 13, 1, 5);
		this.rightFrontLeg.setRotationPoint(-5.0F, 21.0F, -4.0F);
		this.leftFrontLeg = new ModelRenderer(this, 27, 24);
		this.leftFrontLeg.addBox(0.0F, 0.0F, -2.0F, 13, 1, 5);
		this.leftFrontLeg.setRotationPoint(5.0F, 21.0F, -4.0F);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		boolean egg = this.eggBelly.showModel;
		GlStateManager.pushMatrix();

		if (egg) {
			GlStateManager.translate(0.0F, -0.08F, 0.0F);
		}

		if (this.isChild) {
			// (1.20: head and body at a sixth of the size, standing on the ground)
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.0F / 6.0F, 1.0F / 6.0F, 1.0F / 6.0F);
			GlStateManager.translate(0.0F, 120.0F * scale, 0.0F);
			this.head.render(scale);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.0F / 6.0F, 1.0F / 6.0F, 1.0F / 6.0F);
			GlStateManager.translate(0.0F, 120.0F * scale, 0.0F);
			this.renderBody(scale);
			GlStateManager.popMatrix();
		} else {
			this.head.render(scale);
			this.renderBody(scale);
		}

		GlStateManager.popMatrix();
	}

	private void renderBody(float scale) {
		this.body.render(scale);
		this.rightHindLeg.render(scale);
		this.leftHindLeg.render(scale);
		this.rightFrontLeg.render(scale);
		this.leftFrontLeg.render(scale);
		this.eggBelly.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		// (QuadrupedModel)
		this.head.rotateAngleX = headPitch * 0.017453292F;
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		// (TurtleModel)
		this.rightHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F * 0.6F) * 0.5F * limbSwingAmount;
		this.leftHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F * 0.6F + (float) Math.PI) * 0.5F * limbSwingAmount;
		this.rightFrontLeg.rotateAngleZ = MathHelper.cos(limbSwing * 0.6662F * 0.6F + (float) Math.PI) * 0.5F * limbSwingAmount;
		this.leftFrontLeg.rotateAngleZ = MathHelper.cos(limbSwing * 0.6662F * 0.6F) * 0.5F * limbSwingAmount;
		this.rightFrontLeg.rotateAngleX = 0.0F;
		this.leftFrontLeg.rotateAngleX = 0.0F;
		this.rightFrontLeg.rotateAngleY = 0.0F;
		this.leftFrontLeg.rotateAngleY = 0.0F;
		this.rightHindLeg.rotateAngleY = 0.0F;
		this.leftHindLeg.rotateAngleY = 0.0F;
		EntityTurtle turtle = entityIn instanceof EntityTurtle ? (EntityTurtle) entityIn : null;

		if (turtle != null && !turtle.isInWater() && turtle.onGround) {
			float f = turtle.isLayingEgg() ? 4.0F : 1.0F;
			float f1 = turtle.isLayingEgg() ? 2.0F : 1.0F;
			this.rightFrontLeg.rotateAngleY = MathHelper.cos(f * limbSwing * 5.0F + (float) Math.PI) * 8.0F * limbSwingAmount * f1;
			this.rightFrontLeg.rotateAngleZ = 0.0F;
			this.leftFrontLeg.rotateAngleY = MathHelper.cos(f * limbSwing * 5.0F) * 8.0F * limbSwingAmount * f1;
			this.leftFrontLeg.rotateAngleZ = 0.0F;
			this.rightHindLeg.rotateAngleY = MathHelper.cos(limbSwing * 5.0F + (float) Math.PI) * 3.0F * limbSwingAmount;
			this.rightHindLeg.rotateAngleX = 0.0F;
			this.leftHindLeg.rotateAngleY = MathHelper.cos(limbSwing * 5.0F) * 3.0F * limbSwingAmount;
			this.leftHindLeg.rotateAngleX = 0.0F;
		}

		this.eggBelly.showModel = !this.isChild && turtle != null && turtle.hasEgg();
	}
}
