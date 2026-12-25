package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the piglin head (1.20's PiglinHeadModel): the
 * piglin's head with its snout, tusks and ears, which flap while the head is
 * powered or worn by a walking mob.
 */
public class ModelPiglinHead extends ModelBase {
	private final ModelRenderer head;
	private final ModelRenderer leftEar;
	private final ModelRenderer rightEar;

	public ModelPiglinHead() {
		this.textureWidth = 64;
		this.textureHeight = 64;
		this.head = new ModelRenderer(this);
		this.head.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.head.cubeList.add(new ModelBox(this.head, 0, 0, -5.0F, -8.0F, -4.0F, 10, 8, 8, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 31, 1, -2.0F, -4.0F, -5.0F, 4, 4, 1, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 2, 4, 2.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 2, 0, -3.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F, false));
		this.leftEar = new ModelRenderer(this);
		this.leftEar.setRotationPoint(4.5F, -6.0F, 0.0F);
		this.leftEar.cubeList.add(new ModelBox(this.leftEar, 51, 6, 0.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F, false));
		this.head.addChild(this.leftEar);
		this.rightEar = new ModelRenderer(this);
		this.rightEar.setRotationPoint(-4.5F, -6.0F, 0.0F);
		this.rightEar.cubeList.add(new ModelBox(this.rightEar, 39, 6, -1.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F, false));
		this.head.addChild(this.rightEar);
	}

	/** (limbSwing: the animation position; netHeadYaw: the head's turn) */
	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.head.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		this.head.rotateAngleY = netHeadYaw * 0.017453292F;
		this.head.rotateAngleX = headPitch * 0.017453292F;
		this.leftEar.rotateAngleZ = -(MathHelper.cos(limbSwing * (float) Math.PI * 0.2F * 1.2F) + 2.5F) * 0.2F;
		this.rightEar.rotateAngleZ = (MathHelper.cos(limbSwing * (float) Math.PI * 0.2F) + 2.5F) * 0.2F;
	}
}
