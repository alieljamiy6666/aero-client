package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityAxolotl;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the axolotl (1.20's AxolotlModel): a body with
 * a fin, a head with three pairs of gills, four little legs and a long flat
 * tail. Its poses (lying still, crawling, hovering in water, swimming,
 * playing dead) ease into each other: the angles of each axolotl are kept on
 * the entity and moved 5% of the way to the new pose each frame, like 1.20.
 */
public class ModelAxolotl extends ModelBase {
	private final ModelRenderer body, head, topGills, leftGills, rightGills;
	private final ModelRenderer leftHindLeg, rightHindLeg, leftFrontLeg, rightFrontLeg, tail;
	/** The parts in the order of {@link EntityAxolotl#modelAngles}. */
	private final ModelRenderer[] parts;

	public ModelAxolotl() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.body = part(0.0F, 20.0F, 5.0F);
		this.body.setTextureOffset(0, 11).addBox(-4.0F, -2.0F, -9.0F, 8, 4, 10);
		this.body.setTextureOffset(2, 17).addBox(0.0F, -3.0F, -8.0F, 0, 5, 9);
		this.head = part(0.0F, 0.0F, -9.0F);
		this.head.setTextureOffset(0, 1).addBox(-4.0F, -3.0F, -5.0F, 8, 5, 5, 0.001F);
		this.body.addChild(this.head);
		this.topGills = part(0.0F, -3.0F, -1.0F);
		this.topGills.setTextureOffset(3, 37).addBox(-4.0F, -3.0F, 0.0F, 8, 3, 0, 0.001F);
		this.leftGills = part(-4.0F, 0.0F, -1.0F);
		this.leftGills.setTextureOffset(0, 40).addBox(-3.0F, -5.0F, 0.0F, 3, 7, 0, 0.001F);
		this.rightGills = part(4.0F, 0.0F, -1.0F);
		this.rightGills.setTextureOffset(11, 40).addBox(0.0F, -5.0F, 0.0F, 3, 7, 0, 0.001F);
		this.head.addChild(this.topGills);
		this.head.addChild(this.leftGills);
		this.head.addChild(this.rightGills);
		this.rightHindLeg = leg(-3.5F, -1.0F, -2.0F);
		this.leftHindLeg = leg(3.5F, -1.0F, -1.0F);
		this.rightFrontLeg = leg(-3.5F, -8.0F, -2.0F);
		this.leftFrontLeg = leg(3.5F, -8.0F, -1.0F);
		this.tail = part(0.0F, 0.0F, 1.0F);
		this.tail.setTextureOffset(2, 19).addBox(0.0F, -3.0F, 0.0F, 0, 5, 12);
		this.body.addChild(this.tail);
		this.parts = new ModelRenderer[] { this.body, this.head, this.leftHindLeg, this.rightHindLeg, this.leftFrontLeg,
				this.rightFrontLeg, this.leftGills, this.rightGills, this.topGills, this.tail };
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(64, 64);
		r.setRotationPoint(x, y, z);
		return r;
	}

	private ModelRenderer leg(float x, float z, float boxX) {
		ModelRenderer r = part(x, 1.0F, z);
		r.setTextureOffset(2, 13).addBox(boxX, 0.0F, 0.0F, 3, 5, 0, 0.001F);
		this.body.addChild(r);
		return r;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);

		if (this.isChild) {
			// (1.20's AgeableListModel: half size, standing on the ground)
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			this.body.render(scale);
			GlStateManager.popMatrix();
		} else {
			this.body.render(scale);
		}
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		if (!(entityIn instanceof EntityAxolotl)) {
			return;
		}

		EntityAxolotl axolotl = (EntityAxolotl) entityIn;
		float[] saved = axolotl.modelAngles;
		this.body.rotationPointX = 0.0F;
		this.head.rotationPointY = 0.0F;
		this.body.rotationPointY = 20.0F;

		if (saved == null) {
			this.body.rotateAngleX = headPitch * 0.017453292F;
			this.body.rotateAngleY = netHeadYaw * 0.017453292F;
			this.body.rotateAngleZ = 0.0F;

			for (int i = 1; i < this.parts.length; ++i) {
				set(this.parts[i], 0.0F, 0.0F, 0.0F);
			}
		} else {
			for (int i = 0; i < this.parts.length; ++i) {
				set(this.parts[i], saved[i * 3], saved[i * 3 + 1], saved[i * 3 + 2]);
			}
		}

		if (axolotl.isPlayingDead()) {
			this.playDead(netHeadYaw);
		} else if (axolotl.isInWater()) {
			if (axolotl.isMovingForAnimation()) {
				this.swimming(ageInTicks, headPitch);
			} else {
				this.hovering(ageInTicks);
			}
		} else if (axolotl.onGround) {
			if (axolotl.isMovingForAnimation()) {
				this.crawling(ageInTicks, netHeadYaw);
			} else {
				this.layStill(ageInTicks, netHeadYaw);
			}
		}

		if (saved == null) {
			saved = new float[this.parts.length * 3];
			axolotl.modelAngles = saved;
		}

		for (int i = 0; i < this.parts.length; ++i) {
			saved[i * 3] = this.parts[i].rotateAngleX;
			saved[i * 3 + 1] = this.parts[i].rotateAngleY;
			saved[i * 3 + 2] = this.parts[i].rotateAngleZ;
		}
	}

	private static void set(ModelRenderer r, float x, float y, float z) {
		r.rotateAngleX = x;
		r.rotateAngleY = y;
		r.rotateAngleZ = z;
	}

	/** 1.20's Mth.rotLerp (applied to radians, as 1.20 does). */
	private static float lerpTo(float alpha, float from, float to) {
		return from + alpha * MathHelper.wrapDegrees(to - from);
	}

	private static float lerpTo(float from, float to) {
		return lerpTo(0.05F, from, to);
	}

	private static void lerpPart(ModelRenderer r, float x, float y, float z) {
		set(r, lerpTo(r.rotateAngleX, x), lerpTo(r.rotateAngleY, y), lerpTo(r.rotateAngleZ, z));
	}

	private void mirrorLegs() {
		lerpPart(this.rightHindLeg, this.leftHindLeg.rotateAngleX, -this.leftHindLeg.rotateAngleY, -this.leftHindLeg.rotateAngleZ);
		lerpPart(this.rightFrontLeg, this.leftFrontLeg.rotateAngleX, -this.leftFrontLeg.rotateAngleY, -this.leftFrontLeg.rotateAngleZ);
	}

	private void layStill(float ageInTicks, float netHeadYaw) {
		float f = ageInTicks * 0.09F;
		float f1 = MathHelper.sin(f);
		float f2 = MathHelper.cos(f);
		float f3 = f1 * f1 - 2.0F * f1;
		float f4 = f2 * f2 - 3.0F * f1;
		this.head.rotateAngleX = lerpTo(this.head.rotateAngleX, -0.09F * f3);
		this.head.rotateAngleY = lerpTo(this.head.rotateAngleY, 0.0F);
		this.head.rotateAngleZ = lerpTo(this.head.rotateAngleZ, -0.2F);
		this.tail.rotateAngleY = lerpTo(this.tail.rotateAngleY, -0.1F + 0.1F * f3);
		this.topGills.rotateAngleX = lerpTo(this.topGills.rotateAngleX, 0.6F + 0.05F * f4);
		this.leftGills.rotateAngleY = lerpTo(this.leftGills.rotateAngleY, -this.topGills.rotateAngleX);
		this.rightGills.rotateAngleY = lerpTo(this.rightGills.rotateAngleY, -this.leftGills.rotateAngleY);
		lerpPart(this.leftHindLeg, 1.1F, 1.0F, 0.0F);
		lerpPart(this.leftFrontLeg, 0.8F, 2.3F, -0.5F);
		this.mirrorLegs();
		this.body.rotateAngleX = lerpTo(0.2F, this.body.rotateAngleX, 0.0F);
		this.body.rotateAngleY = lerpTo(this.body.rotateAngleY, netHeadYaw * 0.017453292F);
		this.body.rotateAngleZ = lerpTo(this.body.rotateAngleZ, 0.0F);
	}

	private void crawling(float ageInTicks, float netHeadYaw) {
		float f = ageInTicks * 0.11F;
		float f1 = MathHelper.cos(f);
		float f2 = (f1 * f1 - 2.0F * f1) / 5.0F;
		float f3 = 0.7F * f1;
		this.head.rotateAngleX = lerpTo(this.head.rotateAngleX, 0.0F);
		this.head.rotateAngleY = lerpTo(this.head.rotateAngleY, 0.09F * f1);
		this.head.rotateAngleZ = lerpTo(this.head.rotateAngleZ, 0.0F);
		this.tail.rotateAngleY = lerpTo(this.tail.rotateAngleY, this.head.rotateAngleY);
		this.topGills.rotateAngleX = lerpTo(this.topGills.rotateAngleX, 0.6F - 0.08F * (f1 * f1 + 2.0F * MathHelper.sin(f)));
		this.leftGills.rotateAngleY = lerpTo(this.leftGills.rotateAngleY, -this.topGills.rotateAngleX);
		this.rightGills.rotateAngleY = lerpTo(this.rightGills.rotateAngleY, -this.leftGills.rotateAngleY);
		lerpPart(this.leftHindLeg, 0.9424779F, 1.5F - f2, -0.1F);
		lerpPart(this.leftFrontLeg, 1.0995574F, ((float) Math.PI / 2F) - f3, 0.0F);
		lerpPart(this.rightHindLeg, this.leftHindLeg.rotateAngleX, -1.0F - f2, 0.0F);
		lerpPart(this.rightFrontLeg, this.leftFrontLeg.rotateAngleX, (-(float) Math.PI / 2F) - f3, 0.0F);
		this.body.rotateAngleX = lerpTo(0.2F, this.body.rotateAngleX, 0.0F);
		this.body.rotateAngleY = lerpTo(this.body.rotateAngleY, netHeadYaw * 0.017453292F);
		this.body.rotateAngleZ = lerpTo(this.body.rotateAngleZ, 0.0F);
	}

	private void hovering(float ageInTicks) {
		float f = ageInTicks * 0.075F;
		float f1 = MathHelper.cos(f);
		float f2 = MathHelper.sin(f) * 0.15F;
		this.body.rotateAngleX = lerpTo(this.body.rotateAngleX, -0.15F + 0.075F * f1);
		this.body.rotationPointY -= f2;
		this.head.rotateAngleX = lerpTo(this.head.rotateAngleX, -this.body.rotateAngleX);
		this.topGills.rotateAngleX = lerpTo(this.topGills.rotateAngleX, 0.2F * f1);
		this.leftGills.rotateAngleY = lerpTo(this.leftGills.rotateAngleY, -0.3F * f1 - 0.19F);
		this.rightGills.rotateAngleY = lerpTo(this.rightGills.rotateAngleY, -this.leftGills.rotateAngleY);
		lerpPart(this.leftHindLeg, 2.3561945F - f1 * 0.11F, 0.47123894F, 1.7278761F);
		lerpPart(this.leftFrontLeg, ((float) Math.PI / 4F) - f1 * 0.2F, 2.042035F, 0.0F);
		this.mirrorLegs();
		this.tail.rotateAngleY = lerpTo(this.tail.rotateAngleY, 0.5F * f1);
		this.head.rotateAngleY = lerpTo(this.head.rotateAngleY, 0.0F);
		this.head.rotateAngleZ = lerpTo(this.head.rotateAngleZ, 0.0F);
	}

	private void swimming(float ageInTicks, float headPitch) {
		float f = ageInTicks * 0.33F;
		float f1 = MathHelper.sin(f);
		float f2 = MathHelper.cos(f);
		float f3 = 0.13F * f1;
		this.body.rotateAngleX = lerpTo(0.1F, this.body.rotateAngleX, headPitch * 0.017453292F + f3);
		this.head.rotateAngleX = -f3 * 1.8F;
		this.body.rotationPointY -= 0.45F * f2;
		this.topGills.rotateAngleX = lerpTo(this.topGills.rotateAngleX, -0.5F * f1 - 0.8F);
		this.leftGills.rotateAngleY = lerpTo(this.leftGills.rotateAngleY, 0.3F * f1 + 0.9F);
		this.rightGills.rotateAngleY = lerpTo(this.rightGills.rotateAngleY, -this.leftGills.rotateAngleY);
		lerpPart(this.leftHindLeg, 1.8849558F, -0.4F * f1, ((float) Math.PI / 2F));
		lerpPart(this.leftFrontLeg, 1.8849558F, -0.2F * f2 - 0.1F, ((float) Math.PI / 2F));
		this.mirrorLegs();
		this.tail.rotateAngleY = lerpTo(this.tail.rotateAngleY, 0.5F * f1);
		this.head.rotateAngleY = lerpTo(this.head.rotateAngleY, 0.0F);
		this.head.rotateAngleZ = lerpTo(this.head.rotateAngleZ, 0.0F);
	}

	private void playDead(float netHeadYaw) {
		lerpPart(this.leftHindLeg, 1.4137167F, 1.0995574F, ((float) Math.PI / 4F));
		lerpPart(this.leftFrontLeg, ((float) Math.PI / 4F), 2.042035F, 0.0F);
		this.body.rotateAngleX = lerpTo(this.body.rotateAngleX, -0.15F);
		this.body.rotateAngleZ = lerpTo(this.body.rotateAngleZ, 0.35F);
		this.mirrorLegs();
		this.body.rotateAngleY = lerpTo(this.body.rotateAngleY, netHeadYaw * 0.017453292F);
		this.head.rotateAngleX = lerpTo(this.head.rotateAngleX, 0.0F);
		this.head.rotateAngleY = lerpTo(this.head.rotateAngleY, 0.0F);
		this.head.rotateAngleZ = lerpTo(this.head.rotateAngleZ, 0.0F);
		this.tail.rotateAngleY = lerpTo(this.tail.rotateAngleY, 0.0F);
		lerpPart(this.topGills, 0.0F, 0.0F, 0.0F);
		lerpPart(this.leftGills, 0.0F, 0.0F, 0.0F);
		lerpPart(this.rightGills, 0.0F, 0.0F, 0.0F);
	}
}
