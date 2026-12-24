package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityPanda;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's PandaModel (64x64 panda textures): the
 * big head with nose and ears, the body and four legs, with 1.20's poses:
 * sitting (eating, or scared by thunder), lying on its back kicking, rolling,
 * sneezing and shaking its head when it can't breed. Babies get 1.20's head
 * (1.5/2.7, raised 23, forward 4.8) and body (1/3, moved down 49).
 */
public class ModelPanda extends ModelBase {
	private final ModelRenderer head, body, rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg;
	private float sitAmount, lieOnBackAmount, rollAmount;

	public ModelPanda() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.head = new ModelRenderer(this, 0, 6);
		this.head.addBox(-6.5F, -5.0F, -4.0F, 13, 10, 9);
		this.head.setTextureOffset(45, 16).addBox(-3.5F, 0.0F, -6.0F, 7, 5, 2);
		this.head.setTextureOffset(52, 25).addBox(3.5F, -8.0F, -1.0F, 5, 4, 1);
		this.head.setTextureOffset(52, 25).addBox(-8.5F, -8.0F, -1.0F, 5, 4, 1);
		this.head.setRotationPoint(0.0F, 11.5F, -17.0F);
		this.body = new ModelRenderer(this, 0, 25);
		this.body.addBox(-9.5F, -13.0F, -6.5F, 19, 26, 13);
		this.body.setRotationPoint(0.0F, 10.0F, 0.0F);
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.rightHindLeg = this.leg(-5.5F, 15.0F, 9.0F);
		this.leftHindLeg = this.leg(5.5F, 15.0F, 9.0F);
		this.rightFrontLeg = this.leg(-5.5F, 15.0F, -9.0F);
		this.leftFrontLeg = this.leg(5.5F, 15.0F, -9.0F);
	}

	private ModelRenderer leg(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this, 40, 0);
		r.addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6);
		r.setRotationPoint(x, y, z);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			// 1.20's QuadrupedModel(true, 23, 4.8, 2.7, 3, 49)
			GlStateManager.pushMatrix();
			float f = 1.5F / 2.7F;
			GlStateManager.scale(f, f, f);
			GlStateManager.translate(0.0F, 23.0F * scale, 4.8F * scale);
			this.head.render(scale);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.0F / 3.0F, 1.0F / 3.0F, 1.0F / 3.0F);
			GlStateManager.translate(0.0F, 49.0F * scale, 0.0F);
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

	public void setLivingAnimations(EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTick) {
		if (e instanceof EntityPanda) {
			EntityPanda p = (EntityPanda) e;
			this.sitAmount = p.getSitAmount(partialTick);
			this.lieOnBackAmount = p.getLieOnBackAmount(partialTick);
			this.rollAmount = p.isChild() ? 0.0F : p.getRollAmount(partialTick);
		}
	}

	/** ModelUtils.rotlerpRad. */
	private static float rotlerpRad(float from, float to, float t) {
		float d = to - from;

		while (d < -(float) Math.PI) {
			d += ((float) Math.PI * 2F);
		}

		while (d >= (float) Math.PI) {
			d -= ((float) Math.PI * 2F);
		}

		return from + t * d;
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		// QuadrupedModel.setupAnim
		this.head.rotateAngleX = headPitch * 0.017453292F;
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		this.body.rotateAngleX = ((float) Math.PI / 2F);
		this.rightHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
		this.leftHindLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.rightFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
		this.leftFrontLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;

		if (!(entityIn instanceof EntityPanda)) {
			return;
		}

		EntityPanda p = (EntityPanda) entityIn;
		boolean unhappy = p.getUnhappyCounter() > 0;
		boolean sneezing = p.isSneezing();
		int sneeze = p.getSneezeCounter();
		boolean eating = p.isEating();
		boolean scared = p.isScared();

		if (unhappy) {
			this.head.rotateAngleY = 0.35F * MathHelper.sin(0.6F * ageInTicks);
			this.head.rotateAngleZ = 0.35F * MathHelper.sin(0.6F * ageInTicks);
			this.rightFrontLeg.rotateAngleX = -0.75F * MathHelper.sin(0.3F * ageInTicks);
			this.leftFrontLeg.rotateAngleX = 0.75F * MathHelper.sin(0.3F * ageInTicks);
		} else {
			this.head.rotateAngleZ = 0.0F;
		}

		if (sneezing) {
			if (sneeze < 15) {
				this.head.rotateAngleX = -((float) Math.PI / 4F) * sneeze / 14.0F;
			} else if (sneeze < 20) {
				float f = (float) ((sneeze - 15) / 5);
				this.head.rotateAngleX = -((float) Math.PI / 4F) + ((float) Math.PI / 4F) * f;
			}
		}

		if (this.sitAmount > 0.0F) {
			this.body.rotateAngleX = rotlerpRad(this.body.rotateAngleX, 1.7407963F, this.sitAmount);
			this.head.rotateAngleX = rotlerpRad(this.head.rotateAngleX, ((float) Math.PI / 2F), this.sitAmount);
			this.rightFrontLeg.rotateAngleZ = -0.27079642F;
			this.leftFrontLeg.rotateAngleZ = 0.27079642F;
			this.rightHindLeg.rotateAngleZ = 0.5707964F;
			this.leftHindLeg.rotateAngleZ = -0.5707964F;

			if (eating) {
				this.head.rotateAngleX = ((float) Math.PI / 2F) + 0.2F * MathHelper.sin(ageInTicks * 0.6F);
				this.rightFrontLeg.rotateAngleX = -0.4F - 0.2F * MathHelper.sin(ageInTicks * 0.6F);
				this.leftFrontLeg.rotateAngleX = -0.4F - 0.2F * MathHelper.sin(ageInTicks * 0.6F);
			}

			if (scared) {
				this.head.rotateAngleX = 2.1707964F;
				this.rightFrontLeg.rotateAngleX = -0.9F;
				this.leftFrontLeg.rotateAngleX = -0.9F;
			}
		} else {
			this.rightHindLeg.rotateAngleZ = 0.0F;
			this.leftHindLeg.rotateAngleZ = 0.0F;
			this.rightFrontLeg.rotateAngleZ = 0.0F;
			this.leftFrontLeg.rotateAngleZ = 0.0F;
		}

		if (this.lieOnBackAmount > 0.0F) {
			this.rightHindLeg.rotateAngleX = -0.6F * MathHelper.sin(ageInTicks * 0.15F);
			this.leftHindLeg.rotateAngleX = 0.6F * MathHelper.sin(ageInTicks * 0.15F);
			this.rightFrontLeg.rotateAngleX = 0.3F * MathHelper.sin(ageInTicks * 0.25F);
			this.leftFrontLeg.rotateAngleX = -0.3F * MathHelper.sin(ageInTicks * 0.25F);
			this.head.rotateAngleX = rotlerpRad(this.head.rotateAngleX, ((float) Math.PI / 2F), this.lieOnBackAmount);
		}

		if (this.rollAmount > 0.0F) {
			this.head.rotateAngleX = rotlerpRad(this.head.rotateAngleX, 2.0561945F, this.rollAmount);
			this.rightHindLeg.rotateAngleX = -0.5F * MathHelper.sin(ageInTicks * 0.5F);
			this.leftHindLeg.rotateAngleX = 0.5F * MathHelper.sin(ageInTicks * 0.5F);
			this.rightFrontLeg.rotateAngleX = 0.5F * MathHelper.sin(ageInTicks * 0.5F);
			this.leftFrontLeg.rotateAngleX = -0.5F * MathHelper.sin(ageInTicks * 0.5F);
		}
	}
}
