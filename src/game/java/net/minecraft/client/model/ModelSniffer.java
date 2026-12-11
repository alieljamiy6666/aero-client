package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntitySniffer;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the sniffer. The shape is Mojang's sniffer
 * model (1.20's SnifferModel boxes and texture layout, converted from the
 * official Bedrock geometry). The animations are drawn here: a six-legged
 * walk, head looking, sniffing (nose twitching), scenting (head up), digging
 * (nose in the ground), rising and a happy head shake.
 */
public class ModelSniffer extends ModelBase {
	private final ModelRenderer bone, body, head, leftEar, rightEar, nose, lowerBeak;
	private final ModelRenderer rightFrontLeg, rightMidLeg, rightHindLeg, leftFrontLeg, leftMidLeg, leftHindLeg;
	private EntitySniffer.State state = EntitySniffer.State.IDLING;
	private float stateTime;

	public ModelSniffer() {
		this.textureWidth = 192;
		this.textureHeight = 192;
		this.bone = part(0.0F, 5.0F, 0.0F);
		this.body = part(0.0F, 19.0F, 0.0F);
		this.body.cubeList.add(new ModelBox(this.body, 62, 0, -12.5F, -33.0F, -20.0F, 25, 24, 40, 0.5F, false));
		this.body.cubeList.add(new ModelBox(this.body, 62, 68, -12.5F, -33.0F, -20.0F, 25, 29, 40, 0.0F, false));
		this.body.cubeList.add(new ModelBox(this.body, 87, 68, -12.5F, -8.0F, -20.0F, 25, 0, 40, 0.0F, false));
		this.bone.addChild(this.body);
		this.head = part(0.0F, -13.5F, -19.4F);
		this.head.cubeList.add(new ModelBox(this.head, 8, 15, -6.5F, -7.5F, -11.5F, 13, 18, 11, 0.0F, false));
		this.head.cubeList.add(new ModelBox(this.head, 8, 4, -6.5F, 7.5F, -11.5F, 13, 0, 11, 0.0F, false));
		this.body.addChild(this.head);
		this.leftEar = part(6.4F, -7.5F, -4.5F);
		this.leftEar.cubeList.add(new ModelBox(this.leftEar, 2, 0, 0.0F, 0.0F, -3.0F, 1, 19, 7, 0.0F, false));
		this.head.addChild(this.leftEar);
		this.rightEar = part(-6.4F, -7.5F, -4.5F);
		this.rightEar.cubeList.add(new ModelBox(this.rightEar, 48, 0, -1.0F, 0.0F, -3.0F, 1, 19, 7, 0.0F, false));
		this.head.addChild(this.rightEar);
		this.nose = part(0.0F, -4.5F, -11.5F);
		this.nose.cubeList.add(new ModelBox(this.nose, 10, 45, -6.5F, -2.0F, -9.0F, 13, 2, 9, 0.0F, false));
		this.head.addChild(this.nose);
		this.lowerBeak = part(0.0F, 2.5F, -12.5F);
		this.lowerBeak.cubeList.add(new ModelBox(this.lowerBeak, 10, 57, -6.5F, -7.0F, -8.0F, 13, 12, 9, 0.0F, false));
		this.head.addChild(this.lowerBeak);
		this.rightFrontLeg = leg(-7.5F, -15.0F, 32, 87);
		this.rightMidLeg = leg(-7.5F, 0.0F, 32, 105);
		this.rightHindLeg = leg(-7.5F, 15.0F, 32, 123);
		this.leftFrontLeg = leg(7.5F, -15.0F, 0, 87);
		this.leftMidLeg = leg(7.5F, 0.0F, 0, 105);
		this.leftHindLeg = leg(7.5F, 15.0F, 0, 123);
	}

	private ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(192, 192);
		r.setRotationPoint(x, y, z);
		return r;
	}

	private ModelRenderer leg(float x, float z, int u, int v) {
		ModelRenderer r = this.part(x, 10.0F, z);
		r.cubeList.add(new ModelBox(r, u, v, -3.5F, -1.0F, -4.0F, 7, 10, 8, 0.0F, false));
		this.bone.addChild(r);
		return r;
	}

	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
			float partialTickTime) {
		if (entity instanceof EntitySniffer) {
			this.state = ((EntitySniffer) entity).getState();
			this.stateTime = (float) ((EntitySniffer) entity).stateTicks + partialTickTime;
		}
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.bone.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		float t = this.stateTime;
		this.head.rotateAngleY = MathHelper.clamp(netHeadYaw, -25.0F, 25.0F) * 0.017453292F;
		this.head.rotateAngleX = MathHelper.clamp(headPitch, -20.0F, 20.0F) * 0.017453292F * 0.5F;
		this.head.rotateAngleZ = 0.0F;
		this.body.rotateAngleX = 0.0F;
		this.body.rotationPointY = 19.0F;
		this.nose.rotateAngleX = 0.0F;
		this.lowerBeak.rotateAngleX = 0.0F;

		// six legs in two triangles, like a beetle
		float amount = Math.min(limbSwingAmount, 1.0F);
		float a = MathHelper.cos(limbSwing * 0.6662F) * 0.8F * amount;
		this.leftFrontLeg.rotateAngleX = a;
		this.rightMidLeg.rotateAngleX = a;
		this.leftHindLeg.rotateAngleX = a;
		this.rightFrontLeg.rotateAngleX = -a;
		this.leftMidLeg.rotateAngleX = -a;
		this.rightHindLeg.rotateAngleX = -a;
		float earSwing = MathHelper.sin(limbSwing * 0.6662F) * 0.25F * amount;
		this.leftEar.rotateAngleZ = -0.05F - earSwing;
		this.rightEar.rotateAngleZ = 0.05F + earSwing;

		switch (this.state) {
		case SCENTING: {
			// head up, nose flaring
			float up = MathHelper.clamp(t / 10.0F, 0.0F, 1.0F) * MathHelper.clamp((60.0F - t) / 10.0F, 0.0F, 1.0F);
			this.head.rotateAngleX -= 0.55F * up;
			this.nose.rotateAngleX = -MathHelper.abs(MathHelper.sin(ageInTicks * 0.9F)) * 0.15F * up;
			break;
		}

		case SNIFFING:
		case SEARCHING:
			// nose to the ground, twitching
			this.head.rotateAngleX += 0.3F;
			this.nose.rotateAngleX = -MathHelper.abs(MathHelper.sin(ageInTicks * 1.2F)) * 0.12F;
			break;

		case DIGGING: {
			// body tips forward, the beak goes into the ground and scoops
			float down = MathHelper.clamp(t / 15.0F, 0.0F, 1.0F);
			this.body.rotateAngleX = 0.22F * down;
			this.body.rotationPointY = 19.0F + 2.0F * down;
			this.head.rotateAngleX += (0.95F + MathHelper.sin(ageInTicks * 0.5F) * 0.15F) * down;
			this.lowerBeak.rotateAngleX = (0.2F + MathHelper.sin(ageInTicks * 0.5F) * 0.15F) * down;
			break;
		}

		case RISING: {
			float down = 1.0F - MathHelper.clamp(t / 30.0F, 0.0F, 1.0F);
			this.body.rotateAngleX = 0.22F * down;
			this.body.rotationPointY = 19.0F + 2.0F * down;
			this.head.rotateAngleX += 0.95F * down;
			break;
		}

		case FEELING_HAPPY:
			// a happy head shake with the ears flapping
			this.head.rotateAngleZ = MathHelper.sin(ageInTicks * 0.9F) * 0.2F;
			this.leftEar.rotateAngleZ = -0.3F - MathHelper.sin(ageInTicks * 0.9F) * 0.3F;
			this.rightEar.rotateAngleZ = 0.3F + MathHelper.sin(ageInTicks * 0.9F) * 0.3F;
			break;

		default:
			break;
		}
	}
}
