package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityGoat;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's GoatModel (64x64 goat.png): head with
 * ears, goatee, nose and two horns (shown only while the goat has them), a
 * body with its shaggy front, and four legs. The head lowers while it rams.
 * Babies get 1.20's bigger head (AgeableListModel: head 1.5/2.5, body 1/2).
 */
public class ModelGoat extends ModelBase {
	private final ModelRenderer head, leftHorn, rightHorn, nose, body, leftHind, rightHind, leftFront, rightFront;

	public ModelGoat() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.head = new ModelRenderer(this, 2, 61);
		this.head.addBox(-6.0F, -11.0F, -10.0F, 3, 2, 1);
		this.head.mirror = true;
		this.head.addBox(2.0F, -11.0F, -10.0F, 3, 2, 1);
		this.head.mirror = false;
		this.head.setTextureOffset(23, 52).addBox(-0.5F, -3.0F, -14.0F, 0, 7, 5);
		this.head.setRotationPoint(1.0F, 14.0F, 0.0F);
		this.leftHorn = new ModelRenderer(this, 12, 55);
		this.leftHorn.addBox(-0.01F, -16.0F, -10.0F, 2, 7, 2);
		this.head.addChild(this.leftHorn);
		this.rightHorn = new ModelRenderer(this, 12, 55);
		this.rightHorn.addBox(-2.99F, -16.0F, -10.0F, 2, 7, 2);
		this.head.addChild(this.rightHorn);
		this.nose = new ModelRenderer(this, 34, 46);
		this.nose.addBox(-3.0F, -4.0F, -8.0F, 5, 7, 10);
		this.nose.setRotationPoint(0.0F, -8.0F, -8.0F);
		this.nose.rotateAngleX = 0.9599F;
		this.head.addChild(this.nose);
		this.body = new ModelRenderer(this, 1, 1);
		this.body.addBox(-4.0F, -17.0F, -7.0F, 9, 11, 16);
		this.body.setTextureOffset(0, 28).addBox(-5.0F, -18.0F, -8.0F, 11, 14, 11);
		this.body.setRotationPoint(0.0F, 24.0F, 0.0F);
		this.leftHind = leg(36, 29, 4.0F, 6, 1.0F, 14.0F, 4.0F);
		this.rightHind = leg(49, 29, 4.0F, 6, -3.0F, 14.0F, 4.0F);
		this.leftFront = leg(49, 2, 0.0F, 10, 1.0F, 14.0F, -6.0F);
		this.rightFront = leg(35, 2, 0.0F, 10, -3.0F, 14.0F, -6.0F);
	}

	private ModelRenderer leg(int u, int v, float y0, int h, float px, float py, float pz) {
		ModelRenderer r = new ModelRenderer(this, u, v);
		r.addBox(0.0F, y0, 0.0F, 3, h, 3);
		r.setRotationPoint(px, py, pz);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			GlStateManager.pushMatrix();
			float f = 1.5F / 2.5F;
			GlStateManager.scale(f, f, f);
			GlStateManager.translate(0.0F, 19.0F * scale, 1.0F * scale);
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
		this.leftHind.render(scale);
		this.rightHind.render(scale);
		this.leftFront.render(scale);
		this.rightFront.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		EntityGoat goat = entityIn instanceof EntityGoat ? (EntityGoat) entityIn : null;
		this.leftHorn.showModel = goat == null || goat.hasLeftHorn() && !goat.isChild();
		this.rightHorn.showModel = goat == null || goat.hasRightHorn() && !goat.isChild();
		this.head.rotateAngleX = headPitch * 0.017453292F;
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		this.rightHind.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
		this.leftHind.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.rightFront.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.leftFront.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;

		if (goat != null) {
			float ram = goat.getRammingXHeadRot(this.partialTicks);

			if (ram != 0.0F) {
				this.head.rotateAngleX = ram;
			}
		}
	}

	private float partialTicks;

	public void setLivingAnimations(EntityLivingBase entitylivingbaseIn, float limbSwing, float limbSwingAmount,
			float partialTickTime) {
		this.partialTicks = partialTickTime;
	}
}
