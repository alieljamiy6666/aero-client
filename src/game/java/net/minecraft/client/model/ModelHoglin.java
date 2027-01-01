package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityHoglin;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the hoglin. Boxes and texture layout from
 * Mojang's official hoglin geometry (centered on the entity like 1.20's
 * HoglinModel): body with a mane, a heavy head tilted down 50° with tusks and
 * ears, four legs. The head tosses up when it attacks.
 */
public class ModelHoglin extends ModelBase {
	private final ModelRenderer body, head, rightEar, leftEar;
	private final ModelRenderer rightFrontLeg, leftFrontLeg, rightHindLeg, leftHindLeg;
	private float partialTicks;

	public ModelHoglin() {
		this.textureWidth = 128;
		this.textureHeight = 64;
		this.body = part(0.0F, 5.0F, -9.0F);
		this.body.cubeList.add(new ModelBox(this.body, 1, 1, -8.0F, -6.0F, -4.0F, 16, 14, 26, 0.02F, false));
		this.body.cubeList.add(new ModelBox(this.body, 90, 33, 0.0F, -13.0F, -7.0F, 0, 10, 19, 0.02F, false));
		this.head = part(0.0F, -3.0F, -2.0F);
		this.head.rotateAngleX = 0.87266463F;
		this.head.cubeList.add(new ModelBox(this.head, 61, 1, -7.0F, -5.0F, -19.0F, 14, 6, 19, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 10, 13, -8.0F, -11.0F, -14.0F, 2, 11, 2, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 1, 13, 6.0F, -11.0F, -14.0F, 2, 11, 2, 0.0F, false));
		this.body.addChild(this.head);
		this.rightEar = part(-7.0F, -5.0F, -2.0F);
		this.rightEar.rotateAngleZ = -0.87266463F;
		this.rightEar.cubeList.add(new ModelBox(this.rightEar, 1, 1, -6.0F, 0.0F, -3.0F, 6, 1, 4, 0.0F, false));
		this.head.addChild(this.rightEar);
		this.leftEar = part(7.0F, -5.0F, -2.0F);
		this.leftEar.rotateAngleZ = 0.87266463F;
		this.leftEar.cubeList.add(new ModelBox(this.leftEar, 1, 6, 0.0F, 0.0F, -3.0F, 6, 1, 4, 0.0F, false));
		this.head.addChild(this.leftEar);
		this.rightHindLeg = part(6.0F, 16.0F, 11.0F);
		this.rightHindLeg.cubeList.add(new ModelBox(this.rightHindLeg, 21, 45, -14.0F, -3.0F, -4.0F, 5, 11, 5, 0.0F, false));
		this.leftHindLeg = part(-6.0F, 16.0F, 11.0F);
		this.leftHindLeg.cubeList.add(new ModelBox(this.leftHindLeg, 0, 45, 9.0F, -3.0F, -4.0F, 5, 11, 5, 0.0F, false));
		this.rightFrontLeg = part(-6.0F, 12.0F, -9.0F);
		this.rightFrontLeg.cubeList.add(new ModelBox(this.rightFrontLeg, 66, 42, -2.0F, -2.0F, -3.0F, 6, 14, 6, 0.0F, false));
		this.leftFrontLeg = part(6.0F, 12.0F, -9.0F);
		this.leftFrontLeg.cubeList.add(new ModelBox(this.leftFrontLeg, 41, 42, -4.0F, -2.0F, -3.0F, 6, 14, 6, 0.0F, false));
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(128, 64);
		r.setRotationPoint(x, y, z);
		return r;
	}

	public void setLivingAnimations(net.minecraft.entity.EntityLivingBase entity, float limbSwing,
			float limbSwingAmount, float partialTickTime) {
		this.partialTicks = partialTickTime;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			// Aero Client (Minecraft 1.20 batch 16): a baby, as 1.20's AgeableListModel(true, 8, 6, 1.9, 2, 24)
			// draws it: the body at half size, the head bigger than that
			this.head.isHidden = true;
			net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
			net.lax1dude.eaglercraft.opengl.GlStateManager.scale(0.5F, 0.5F, 0.5F);
			net.lax1dude.eaglercraft.opengl.GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			this.renderBody(scale);
			net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
			this.head.isHidden = false;
			net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
			float f = 1.5F / 1.9F;
			net.lax1dude.eaglercraft.opengl.GlStateManager.scale(f, f, f);
			net.lax1dude.eaglercraft.opengl.GlStateManager.translate(0.0F, 8.0F * scale, 6.0F * scale);
			this.body.postRender(scale);
			this.head.render(scale);
			net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
			return;
		}

		this.renderBody(scale);
	}

	private void renderBody(float scale) {
		this.body.render(scale);
		this.rightFrontLeg.render(scale);
		this.leftFrontLeg.render(scale);
		this.rightHindLeg.render(scale);
		this.leftHindLeg.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		float attack = entityIn instanceof EntityHoglin ? ((EntityHoglin) entityIn).attackAnimation - this.partialTicks : 0.0F;
		// 1.20: the head swings up and back down over 10 ticks of the attack
		float toss = attack > 0.0F ? MathHelper.sin((10.0F - attack) / 10.0F * (float) Math.PI) : 0.0F;
		this.head.rotateAngleX = 0.87266463F - toss * 1.2F;
		float amount = Math.min(limbSwingAmount, 1.0F);
		float swing = MathHelper.cos(limbSwing * 0.6662F) * 1.2F * amount;
		this.rightFrontLeg.rotateAngleX = swing;
		this.leftFrontLeg.rotateAngleX = -swing;
		this.rightHindLeg.rotateAngleX = -swing;
		this.leftHindLeg.rotateAngleX = swing;
		float ear = MathHelper.sin(ageInTicks * 0.1F + limbSwing * 0.5F) * 0.1F;
		this.rightEar.rotateAngleZ = -0.87266463F + ear;
		this.leftEar.rotateAngleZ = 0.87266463F - ear;
	}
}
