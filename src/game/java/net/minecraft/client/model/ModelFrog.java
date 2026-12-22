package net.minecraft.client.model;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityFrog;

/**
 * Aero Client (Minecraft 1.20): 1.20's FrogModel (48 x 48 texture) and its
 * animations: walking, swimming, floating still in water, the long jump,
 * croaking (the vocal sac puffs up) and the tongue.
 */
public class ModelFrog extends ModelBase {
	private final Map<String, AeroKeyframes.Part> parts = new HashMap<String, AeroKeyframes.Part>();
	private final AeroKeyframes.Part body, leftLeg, rightLeg, croakingBody, tongue;

	private AeroKeyframes.Part part(String name, int u, int v) {
		AeroKeyframes.Part p = new AeroKeyframes.Part(this, u, v);
		this.parts.put(name, p);
		return p;
	}

	public ModelFrog() {
		this.textureWidth = 48;
		this.textureHeight = 48;
		// (1.20's root is at y 24; its children are placed here directly)
		this.body = part("body", 3, 1).rest(0.0F, 22.0F, 4.0F);
		this.body.addBox(-3.5F, -2.0F, -8.0F, 7, 3, 9);
		this.body.setTextureOffset(23, 22).addBox(-3.5F, -1.0F, -8.0F, 7, 0, 9);
		AeroKeyframes.Part head = part("head", 23, 13).rest(0.0F, -2.0F, -1.0F);
		head.addBox(-3.5F, -1.0F, -7.0F, 7, 0, 9);
		head.setTextureOffset(0, 13).addBox(-3.5F, -2.0F, -7.0F, 7, 3, 9);
		this.body.addChild(head);
		AeroKeyframes.Part eyes = part("eyes", 0, 0).rest(-0.5F, 0.0F, 2.0F);
		head.addChild(eyes);
		AeroKeyframes.Part rightEye = part("right_eye", 0, 0).rest(-1.5F, -3.0F, -6.5F);
		rightEye.addBox(-1.5F, -1.0F, -1.5F, 3, 2, 3);
		eyes.addChild(rightEye);
		AeroKeyframes.Part leftEye = part("left_eye", 0, 5).rest(2.5F, -3.0F, -6.5F);
		leftEye.addBox(-1.5F, -1.0F, -1.5F, 3, 2, 3);
		eyes.addChild(leftEye);
		this.croakingBody = part("croaking_body", 26, 5).rest(0.0F, -1.0F, -5.0F);
		this.croakingBody.addBox(-3.5F, -0.1F, -2.9F, 7, 2, 3, -0.1F);
		this.body.addChild(this.croakingBody);
		this.tongue = part("tongue", 17, 13).rest(0.0F, -1.01F, 1.0F);
		this.tongue.addBox(-2.0F, 0.0F, -7.1F, 4, 0, 7);
		this.body.addChild(this.tongue);
		AeroKeyframes.Part leftArm = part("left_arm", 0, 32).rest(4.0F, -1.0F, -6.5F);
		leftArm.addBox(-1.0F, 0.0F, -1.0F, 2, 3, 3);
		this.body.addChild(leftArm);
		AeroKeyframes.Part leftHand = part("left_hand", 18, 40).rest(0.0F, 3.0F, -1.0F);
		leftHand.addBox(-4.0F, 0.01F, -4.0F, 8, 0, 8);
		leftArm.addChild(leftHand);
		AeroKeyframes.Part rightArm = part("right_arm", 0, 38).rest(-4.0F, -1.0F, -6.5F);
		rightArm.addBox(-1.0F, 0.0F, -1.0F, 2, 3, 3);
		this.body.addChild(rightArm);
		AeroKeyframes.Part rightHand = part("right_hand", 2, 40).rest(0.0F, 3.0F, 0.0F);
		rightHand.addBox(-4.0F, 0.01F, -5.0F, 8, 0, 8);
		rightArm.addChild(rightHand);
		this.leftLeg = part("left_leg", 14, 25).rest(3.5F, 21.0F, 4.0F);
		this.leftLeg.addBox(-1.0F, 0.0F, -2.0F, 3, 3, 4);
		AeroKeyframes.Part leftFoot = part("left_foot", 2, 32).rest(2.0F, 3.0F, 0.0F);
		leftFoot.addBox(-4.0F, 0.01F, -4.0F, 8, 0, 8);
		this.leftLeg.addChild(leftFoot);
		this.rightLeg = part("right_leg", 0, 25).rest(-3.5F, 21.0F, 4.0F);
		this.rightLeg.addBox(-2.0F, 0.0F, -2.0F, 3, 3, 4);
		AeroKeyframes.Part rightFoot = part("right_foot", 18, 32).rest(-2.0F, 3.0F, 0.0F);
		rightFoot.addBox(-4.0F, 0.01F, -4.0F, 8, 0, 8);
		this.rightLeg.addChild(rightFoot);
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.body.render(scale);
		this.leftLeg.render(scale);
		this.rightLeg.render(scale);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		for (AeroKeyframes.Part p : this.parts.values()) {
			p.reset();
		}

		if (!(entityIn instanceof EntityFrog)) {
			return;
		}

		EntityFrog frog = (EntityFrog) entityIn;
		float age = ageInTicks;
		float jump = frog.aeroAnimSeconds(EntityFrog.POSE_LONG_JUMPING, age);
		float croak = frog.aeroAnimSeconds(EntityFrog.POSE_CROAKING, age);
		float tongue = frog.aeroAnimSeconds(EntityFrog.POSE_USING_TONGUE, age);

		if (jump >= 0.0F) {
			AeroKeyframes.apply(this.parts, AeroKeyframes.JUMP, jump, 1.0F);
		}

		if (croak >= 0.0F) {
			AeroKeyframes.apply(this.parts, AeroKeyframes.CROAK, croak, 1.0F);
		}

		if (tongue >= 0.0F) {
			AeroKeyframes.apply(this.parts, AeroKeyframes.TONGUE, tongue, 1.0F);
		}

		// (1.20's animateWalk: time from the walked distance, faded in with speed)
		if (frog.isInWater()) {
			AeroKeyframes.apply(this.parts, AeroKeyframes.SWIM, limbSwing * 0.05F, Math.min(limbSwingAmount * 2.5F, 1.0F));
		} else {
			AeroKeyframes.apply(this.parts, AeroKeyframes.WALK, limbSwing * 0.075F, Math.min(limbSwingAmount * 2.5F, 1.0F));
		}

		float idle = frog.aeroSwimIdleSeconds(age);

		if (idle >= 0.0F) {
			AeroKeyframes.apply(this.parts, AeroKeyframes.IDLE_WATER, idle, 1.0F);
		}

		this.croakingBody.isHidden = croak < 0.0F;
	}
}
