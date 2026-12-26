package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityCamel;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the camel. The shape is Mojang's camel model
 * (the same boxes and texture layout as 1.20's CamelModel, converted from the
 * official Bedrock geometry). The animations are drawn here: a pacing walk
 * (both legs of a side together, like real camels), head looking, and the
 * sit-down / stand-up fold of 1.20's sitting pose.
 */
public class ModelCamel extends ModelBase {
	private final ModelRenderer body, saddle, tail, head, bridle, leftEar, rightEar, reins, hump;
	private final ModelRenderer rightFrontLeg, leftFrontLeg, leftHindLeg, rightHindLeg;
	private final ModelRenderer[] legs;
	private float sit;

	public ModelCamel() {
		this.textureWidth = 128;
		this.textureHeight = 128;
		this.body = part(0.5F, 4.0F, 9.5F);
		this.body.cubeList.add(new ModelBox(this.body, 0, 25, -8.0F, -12.0F, -23.5F, 15, 12, 27, 0.0F, false));
		this.saddle = part(0.0F, 0.0F, 0.0F);
		this.saddle.cubeList.add(new ModelBox(this.saddle, 74, 64, -5.0F, -17.0F, -15.5F, 9, 5, 11, 0.1F, false));
		this.saddle.cubeList.add(new ModelBox(this.saddle, 92, 114, -4.0F, -20.0F, -15.5F, 7, 3, 11, 0.1F, false));
		this.saddle.cubeList.add(new ModelBox(this.saddle, 0, 89, -8.0F, -12.0F, -23.5F, 15, 12, 27, 0.1F, false));
		this.body.addChild(this.saddle);
		this.tail = part(-0.5F, -9.0F, 3.5F);
		this.tail.cubeList.add(new ModelBox(this.tail, 122, 0, -1.5F, 0.0F, 0.0F, 3, 14, 0, 0.0F, false));
		this.body.addChild(this.tail);
		this.head = part(0.0F, -5.0F, -19.5F);
		this.head.cubeList.add(new ModelBox(this.head, 60, 24, -4.0F, -5.0F, -15.0F, 7, 8, 19, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 21, 0, -4.0F, -19.0F, -15.0F, 7, 14, 7, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 50, 0, -3.0F, -19.0F, -21.0F, 5, 5, 6, 0.0F, false));
		this.body.addChild(this.head);
		this.bridle = part(0.0F, 0.0F, 0.0F);
		this.bridle.cubeList.add(new ModelBox(this.bridle, 60, 87, -4.0F, -5.0F, -15.0F, 7, 8, 19, 0.1F, false));
		this.bridle.cubeList.add(new ModelBox(this.bridle, 21, 64, -4.0F, -19.0F, -15.0F, 7, 14, 7, 0.1F, false));
		this.bridle.cubeList.add(new ModelBox(this.bridle, 50, 64, -3.0F, -19.0F, -21.1F, 5, 5, 6, 0.1F, false));
		this.bridle.cubeList.add(new ModelBox(this.bridle, 74, 70, 2.0F, -17.0F, -18.0F, 1, 2, 2, 0.0F, false));
		this.bridle.cubeList.add(new ModelBox(this.bridle, 74, 70, -4.0F, -17.0F, -18.0F, 1, 2, 2, 0.0F, true));
		this.head.addChild(this.bridle);
		this.leftEar = part(2.5F, -18.0F, -9.5F);
		this.leftEar.cubeList.add(new ModelBox(this.leftEar, 45, 0, 0.0F, -0.5F, -1.0F, 3, 1, 2, 0.0F, false));
		this.head.addChild(this.leftEar);
		this.rightEar = part(-3.5F, -18.0F, -9.5F);
		this.rightEar.cubeList.add(new ModelBox(this.rightEar, 67, 0, -3.0F, -0.5F, -1.0F, 3, 1, 2, 0.0F, false));
		this.head.addChild(this.rightEar);
		this.reins = part(3.2F, -16.0F, -17.0F);
		this.reins.cubeList.add(new ModelBox(this.reins, 98, 42, 0.0F, 0.0F, 0.0F, 0, 7, 15, 0.0F, false));
		this.reins.cubeList.add(new ModelBox(this.reins, 84, 57, -7.4F, 0.0F, 15.0F, 7, 7, 0, 0.0F, false));
		this.reins.cubeList.add(new ModelBox(this.reins, 98, 42, -7.4F, 0.0F, 0.0F, 0, 7, 15, 0.0F, false));
		this.head.addChild(this.reins);
		this.hump = part(0.0F, -12.0F, -9.5F);
		this.hump.cubeList.add(new ModelBox(this.hump, 74, 0, -5.0F, -5.0F, -6.0F, 9, 5, 11, 0.0F, false));
		this.body.addChild(this.hump);
		this.rightFrontLeg = leg(-4.9F, -10.5F, 0, 26);
		this.leftFrontLeg = leg(4.9F, -10.5F, 0, 0);
		this.leftHindLeg = leg(4.9F, 9.5F, 58, 16);
		this.rightHindLeg = leg(-4.9F, 9.5F, 94, 16);
		this.legs = new ModelRenderer[] { this.rightFrontLeg, this.leftFrontLeg, this.leftHindLeg, this.rightHindLeg };
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(128, 128);
		r.setRotationPoint(x, y, z);
		return r;
	}

	private ModelRenderer leg(float x, float z, int u, int v) {
		ModelRenderer r = this.part(x, 1.0F, z);
		r.cubeList.add(new ModelBox(r, u, v, -2.5F, 2.0F, -2.5F, 5, 21, 5, 0.0F, false));
		return r;
	}

	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
			float partialTickTime) {
		this.sit = entity instanceof EntityCamel ? ((EntityCamel) entity).getSitAmount(partialTickTime) : 0.0F;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);

		for (ModelRenderer leg : this.legs) {
			leg.render(scale);
		}
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		EntityCamel camel = entityIn instanceof EntityCamel ? (EntityCamel) entityIn : null;
		boolean saddled = camel != null && camel.isHorseSaddled();
		this.saddle.showModel = saddled;
		this.bridle.showModel = saddled;
		this.reins.showModel = saddled && camel.isBeingRidden();

		float s = this.sit;
		float stand = 1.0F - s;

		// head: 1.20 clamps the look to ±30° sideways and -25..45° up/down
		this.head.rotateAngleY = MathHelper.clamp(netHeadYaw, -30.0F, 30.0F) * 0.017453292F * stand;
		this.head.rotateAngleX = MathHelper.clamp(headPitch, -25.0F, 45.0F) * 0.017453292F * stand;

		// pacing walk: legs on the same side move together
		float amount = Math.min(limbSwingAmount, 1.0F) * stand;
		float swing = MathHelper.cos(limbSwing * 0.6662F) * 0.9F * amount;
		this.leftFrontLeg.rotateAngleX = swing;
		this.leftHindLeg.rotateAngleX = swing;
		this.rightFrontLeg.rotateAngleX = -swing;
		this.rightHindLeg.rotateAngleX = -swing;
		this.head.rotateAngleX += MathHelper.sin(limbSwing * 0.6662F * 2.0F) * 0.05F * amount;
		this.tail.rotateAngleX = 0.1F + MathHelper.cos(limbSwing * 0.6662F) * 0.2F * amount;
		this.tail.rotateAngleZ = MathHelper.sin(ageInTicks * 0.05F) * 0.06F;
		this.leftEar.rotateAngleZ = -0.1F + MathHelper.sin(ageInTicks * 0.1F) * 0.05F;
		this.rightEar.rotateAngleZ = 0.1F - MathHelper.sin(ageInTicks * 0.1F) * 0.05F;

		// 1.20's sitting pose: the body drops 19.9 pixels, the legs fold forward along the ground
		this.body.rotationPointY = 4.0F + 19.9F * s;

		for (ModelRenderer leg : this.legs) {
			leg.rotationPointY = 1.0F + 20.5F * s;
			leg.rotateAngleX = leg.rotateAngleX * stand - ((float) Math.PI / 2F) * s;
		}

		// the body tips forward a little half way down, like a camel kneeling front first
		this.body.rotateAngleX = MathHelper.sin(s * (float) Math.PI) * 0.12F;
	}
}
