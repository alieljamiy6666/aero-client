package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityWarden;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's WardenModel (128x128 warden.png): a
 * body with two ribcage flaps, a head with two tendrils, long arms and short
 * legs. Each part's cubes are kept apart from its bone so that the glowing
 * layers can draw only some parts (as 1.20's WardenEmissiveLayer does) while
 * the parts still move together. Walking, the idle sway and the tendrils are
 * 1.20's; the attack, roar, sniff, sonic boom, digging and emerging follow
 * 1.20's animations.
 */
public class ModelWarden extends ModelBase {
	public static final int BODY = 1, HEAD = 2, RIGHT_ARM = 4, LEFT_ARM = 8, RIGHT_LEG = 16, LEFT_LEG = 32, RIBS = 64,
			TENDRILS = 128, ALL = 255;
	/** 1.20's layers: bioluminescent, pulsating spots, tendrils, heart. */
	public static final int BIOLUMINESCENT = HEAD | LEFT_ARM | RIGHT_ARM | LEFT_LEG | RIGHT_LEG;
	public static final int PULSATING_SPOTS = BODY | HEAD | LEFT_ARM | RIGHT_ARM | LEFT_LEG | RIGHT_LEG;

	private final ModelRenderer root, body, head, rightRib, leftRib, rightTendril, leftTendril, rightArm, leftArm, rightLeg,
			leftLeg;
	private final ModelRenderer bodyC, headC, rightRibC, leftRibC, rightTendrilC, leftTendrilC, rightArmC, leftArmC,
			rightLegC, leftLegC;

	public ModelWarden() {
		this.textureWidth = 128;
		this.textureHeight = 128;
		this.root = this.bone(null, 0.0F, 24.0F, 0.0F);
		this.body = this.bone(this.root, 0.0F, -21.0F, 0.0F);
		this.bodyC = this.cubes(this.body, 0, 0, -9.0F, -13.0F, -4.0F, 18, 21, 11, false);
		this.rightRib = this.bone(this.body, -7.0F, -2.0F, -4.0F);
		this.rightRibC = this.cubes(this.rightRib, 90, 11, -2.0F, -11.0F, -0.1F, 9, 21, 0, false);
		this.leftRib = this.bone(this.body, 7.0F, -2.0F, -4.0F);
		this.leftRibC = this.cubes(this.leftRib, 90, 11, -7.0F, -11.0F, -0.1F, 9, 21, 0, true);
		this.head = this.bone(this.body, 0.0F, -13.0F, 0.0F);
		this.headC = this.cubes(this.head, 0, 32, -8.0F, -16.0F, -5.0F, 16, 16, 10, false);
		this.rightTendril = this.bone(this.head, -8.0F, -12.0F, 0.0F);
		this.rightTendrilC = this.cubes(this.rightTendril, 52, 32, -16.0F, -13.0F, 0.0F, 16, 16, 0, false);
		this.leftTendril = this.bone(this.head, 8.0F, -12.0F, 0.0F);
		this.leftTendrilC = this.cubes(this.leftTendril, 58, 0, 0.0F, -13.0F, 0.0F, 16, 16, 0, false);
		this.rightArm = this.bone(this.body, -13.0F, -13.0F, 1.0F);
		this.rightArmC = this.cubes(this.rightArm, 44, 50, -4.0F, 0.0F, -4.0F, 8, 28, 8, false);
		this.leftArm = this.bone(this.body, 13.0F, -13.0F, 1.0F);
		this.leftArmC = this.cubes(this.leftArm, 0, 58, -4.0F, 0.0F, -4.0F, 8, 28, 8, false);
		this.rightLeg = this.bone(this.root, -5.9F, -13.0F, 0.0F);
		this.rightLegC = this.cubes(this.rightLeg, 76, 48, -3.1F, 0.0F, -3.0F, 6, 13, 6, false);
		this.leftLeg = this.bone(this.root, 5.9F, -13.0F, 0.0F);
		this.leftLegC = this.cubes(this.leftLeg, 76, 76, -2.9F, 0.0F, -3.0F, 6, 13, 6, false);
	}

	private ModelRenderer bone(ModelRenderer parent, float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this, 0, 0);
		r.setRotationPoint(x, y, z);

		if (parent != null) {
			parent.addChild(r);
		}

		return r;
	}

	private ModelRenderer cubes(ModelRenderer bone, int u, int v, float x, float y, float z, int w, int h, int d,
			boolean mirror) {
		ModelRenderer r = new ModelRenderer(this, u, v);
		r.mirror = mirror;
		r.addBox(x, y, z, w, h, d);
		bone.addChild(r);
		return r;
	}

	/** Which parts' cubes are drawn (a mask of the constants above). */
	public void setVisibleParts(int mask) {
		this.bodyC.showModel = (mask & BODY) != 0;
		this.headC.showModel = (mask & HEAD) != 0;
		this.rightArmC.showModel = (mask & RIGHT_ARM) != 0;
		this.leftArmC.showModel = (mask & LEFT_ARM) != 0;
		this.rightLegC.showModel = (mask & RIGHT_LEG) != 0;
		this.leftLegC.showModel = (mask & LEFT_LEG) != 0;
		this.rightRibC.showModel = this.leftRibC.showModel = (mask & RIBS) != 0;
		this.rightTendrilC.showModel = this.leftTendrilC.showModel = (mask & TENDRILS) != 0;
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.renderParts(entityIn, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, ALL);
	}

	public void renderParts(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale, int mask) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		this.setVisibleParts(mask);
		this.root.render(scale);
		this.setVisibleParts(ALL);
	}

	private void reset() {
		for (ModelRenderer r : new ModelRenderer[] { this.root, this.body, this.head, this.rightRib, this.leftRib,
				this.rightTendril, this.leftTendril, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg }) {
			r.rotateAngleX = r.rotateAngleY = r.rotateAngleZ = 0.0F;
		}

		this.rightArm.setRotationPoint(-13.0F, -13.0F, 1.0F);
		this.leftArm.setRotationPoint(13.0F, -13.0F, 1.0F);
	}

	/** 0 to 1 over [a, b] (smoothly), 1 until c, back to 0 by d. */
	private static float envelope(float t, float a, float b, float c, float d) {
		float s = t < a ? 0.0F : t < b ? (t - a) / (b - a) : t < c ? 1.0F : t < d ? 1.0F - (t - c) / (d - c) : 0.0F;
		return s * s * (3.0F - 2.0F * s);
	}

	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		this.reset();
		float deg = 0.017453292F;
		this.head.rotateAngleX = headPitch * deg;
		this.head.rotateAngleY = netHeadYaw * deg;
		// walking (1.20's animateWalk)
		float f = Math.min(0.5F, 3.0F * limbSwingAmount);
		float f1 = limbSwing * 0.8662F;
		float f2 = MathHelper.cos(f1), f3 = MathHelper.sin(f1);
		float f4 = Math.min(0.35F, f);
		this.head.rotateAngleZ += 0.3F * f3 * f;
		this.head.rotateAngleX += 1.2F * MathHelper.cos(f1 + (float) Math.PI / 2.0F) * f4;
		this.body.rotateAngleZ = 0.1F * f3 * f;
		this.body.rotateAngleX = 1.0F * f2 * f4;
		this.leftLeg.rotateAngleX = 1.0F * f2 * f;
		this.rightLeg.rotateAngleX = 1.0F * MathHelper.cos(f1 + (float) Math.PI) * f;
		this.leftArm.rotateAngleX = -(0.8F * f2 * f);
		this.rightArm.rotateAngleX = -(0.8F * f3 * f);
		// the idle sway
		float g = ageInTicks * 0.1F;
		this.head.rotateAngleZ += 0.06F * MathHelper.cos(g);
		this.head.rotateAngleX += 0.06F * MathHelper.sin(g);
		this.body.rotateAngleZ += 0.025F * MathHelper.sin(g);
		this.body.rotateAngleX += 0.025F * MathHelper.cos(g);

		if (!(entityIn instanceof EntityWarden)) {
			return;
		}

		EntityWarden w = (EntityWarden) entityIn;
		float pt = ageInTicks - w.ticksExisted;
		// tendrils twitch when it hears something
		float t = w.getTendrilAnimation(pt) * (float) (Math.cos(ageInTicks * 2.25D) * Math.PI * 0.1D);
		this.leftTendril.rotateAngleX = t;
		this.rightTendril.rotateAngleX = -t;

		if (w.attackAnimation > 0) {
			float p = MathHelper.clamp((10 - w.attackAnimation + pt) / 7.0F, 0.0F, 1.0F);
			float a = MathHelper.sin(p * (float) Math.PI);
			this.rightArm.rotateAngleX -= 2.2F * a;
			this.leftArm.rotateAngleX -= 2.2F * a;
			this.body.rotateAngleX += 0.25F * a;
		}

		float time = w.poseAnimationTicks + pt;

		switch (w.getPose()) {
		case EntityWarden.ROARING: {
			float s = envelope(time, 8.0F, 22.0F, 68.0F, 84.0F);
			this.head.rotateAngleX -= 0.75F * s;
			this.head.rotateAngleY += MathHelper.sin(time * 1.3F) * 0.12F * s;
			this.body.rotateAngleX -= 0.3F * s;
			this.rightArm.rotateAngleZ += 0.9F * s;
			this.leftArm.rotateAngleZ -= 0.9F * s;
			this.rightArm.rotateAngleX -= 0.4F * s;
			this.leftArm.rotateAngleX -= 0.4F * s;
			break;
		}
		case EntityWarden.SNIFFING: {
			float s = envelope(time, 0.0F, 10.0F, 70.0F, 84.0F);
			this.head.rotateAngleX -= 0.35F * s;
			this.head.rotateAngleY += MathHelper.sin(time * 0.25F) * 0.6F * s;
			this.body.rotateAngleX += 0.15F * s;
			break;
		}
		case EntityWarden.SONIC_BOOM: {
			float s = envelope(time, 0.0F, 20.0F, 36.0F, 54.0F);
			this.rightRib.rotateAngleY = 1.0F * s;
			this.leftRib.rotateAngleY = -1.0F * s;
			this.head.rotateAngleX -= 0.45F * s;
			this.body.rotateAngleX -= 0.2F * s;
			this.rightArm.rotateAngleX += 0.6F * s;
			this.leftArm.rotateAngleX += 0.6F * s;
			this.rightArm.rotateAngleZ += 0.35F * s;
			this.leftArm.rotateAngleZ -= 0.35F * s;
			break;
		}
		case EntityWarden.EMERGING: {
			// arms reach up out of the ground first
			float s = 1.0F - MathHelper.clamp((time - 20.0F) / 80.0F, 0.0F, 1.0F);
			this.rightArm.rotateAngleX -= 2.6F * s;
			this.leftArm.rotateAngleX -= 2.6F * s;
			this.head.rotateAngleX += 0.4F * s;
			break;
		}
		case EntityWarden.DIGGING: {
			float s = MathHelper.clamp((time - 40.0F) / 30.0F, 0.0F, 1.0F);
			this.rightArm.rotateAngleX -= 2.6F * s;
			this.leftArm.rotateAngleX -= 2.6F * s;
			this.head.rotateAngleX += 0.6F * MathHelper.clamp(time / 20.0F, 0.0F, 1.0F);
			break;
		}
		default:
		}
	}

	/** How far below the ground it is (in blocks) while emerging or digging. */
	public static float sinkDepth(EntityWarden w, float partialTicks) {
		float time = w.poseAnimationTicks + partialTicks;

		if (w.getPose() == EntityWarden.EMERGING) {
			float p = MathHelper.clamp((time - 10.0F) / 100.0F, 0.0F, 1.0F);
			return 3.2F * (1.0F - p) * (1.0F - p);
		}

		if (w.getPose() == EntityWarden.DIGGING) {
			float p = MathHelper.clamp((time - 20.0F) / 70.0F, 0.0F, 1.0F);
			return 3.2F * p * p;
		}

		return 0.0F;
	}
}
