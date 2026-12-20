package net.minecraft.client.model;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the cod, salmon and pufferfish models (1.20's
 * CodModel, SalmonModel and PufferfishSmallModel / PufferfishMidModel /
 * PufferfishBigModel), all on 32x32 textures.
 */
public abstract class ModelAeroFish extends ModelBase {
	protected ModelRenderer part(float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(this).setTextureSize(32, 32);
		r.setRotationPoint(x, y, z);
		return r;
	}

	protected ModelAeroFish() {
		this.textureWidth = 32;
		this.textureHeight = 32;
	}

	/** The cod: the tail fin swings, faster out of water. */
	public static class Cod extends ModelAeroFish {
		private final ModelRenderer body, head, nose, rightFin, leftFin, tailFin, topFin;

		public Cod() {
			this.body = part(0.0F, 22.0F, 0.0F);
			this.body.setTextureOffset(0, 0).addBox(-1.0F, -2.0F, 0.0F, 2, 4, 7);
			this.head = part(0.0F, 22.0F, 0.0F);
			this.head.setTextureOffset(11, 0).addBox(-1.0F, -2.0F, -3.0F, 2, 4, 3);
			this.nose = part(0.0F, 22.0F, -3.0F);
			this.nose.setTextureOffset(0, 0).addBox(-1.0F, -2.0F, -1.0F, 2, 3, 1);
			this.rightFin = part(-1.0F, 23.0F, 0.0F);
			this.rightFin.setTextureOffset(22, 1).addBox(-2.0F, 0.0F, -1.0F, 2, 0, 2);
			this.rightFin.rotateAngleZ = -((float) Math.PI / 4F);
			this.leftFin = part(1.0F, 23.0F, 0.0F);
			this.leftFin.setTextureOffset(22, 4).addBox(0.0F, 0.0F, -1.0F, 2, 0, 2);
			this.leftFin.rotateAngleZ = (float) Math.PI / 4F;
			this.tailFin = part(0.0F, 22.0F, 7.0F);
			this.tailFin.setTextureOffset(22, 3).addBox(0.0F, -2.0F, 0.0F, 0, 4, 4);
			this.topFin = part(0.0F, 20.0F, 0.0F);
			this.topFin.setTextureOffset(20, -6).addBox(0.0F, -1.0F, -1.0F, 0, 1, 6);
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, e);
			this.body.render(scale);
			this.head.render(scale);
			this.nose.render(scale);
			this.rightFin.render(scale);
			this.leftFin.render(scale);
			this.tailFin.render(scale);
			this.topFin.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scaleFactor, Entity e) {
			float f = e.isInWater() ? 1.0F : 1.5F;
			this.tailFin.rotateAngleY = -f * 0.45F * MathHelper.sin(0.6F * ageInTicks);
		}
	}

	/** The salmon: the back half of the body (with the tail) swings. */
	public static class Salmon extends ModelAeroFish {
		private final ModelRenderer bodyFront, bodyBack, head, rightFin, leftFin;

		public Salmon() {
			this.bodyFront = part(0.0F, 20.0F, 0.0F);
			this.bodyFront.setTextureOffset(0, 0).addBox(-1.5F, -2.5F, 0.0F, 3, 5, 8);
			this.bodyBack = part(0.0F, 20.0F, 8.0F);
			this.bodyBack.setTextureOffset(0, 13).addBox(-1.5F, -2.5F, 0.0F, 3, 5, 8);
			this.head = part(0.0F, 20.0F, 0.0F);
			this.head.setTextureOffset(22, 0).addBox(-1.0F, -2.0F, -3.0F, 2, 4, 3);
			ModelRenderer backFin = part(0.0F, 0.0F, 8.0F);
			backFin.setTextureOffset(20, 10).addBox(0.0F, -2.5F, 0.0F, 0, 5, 6);
			this.bodyBack.addChild(backFin);
			ModelRenderer topFrontFin = part(0.0F, -4.5F, 5.0F);
			topFrontFin.setTextureOffset(2, 1).addBox(0.0F, 0.0F, 0.0F, 0, 2, 3);
			this.bodyFront.addChild(topFrontFin);
			ModelRenderer topBackFin = part(0.0F, -4.5F, -1.0F);
			topBackFin.setTextureOffset(0, 2).addBox(0.0F, 0.0F, 0.0F, 0, 2, 4);
			this.bodyBack.addChild(topBackFin);
			this.rightFin = part(-1.5F, 21.5F, 0.0F);
			this.rightFin.setTextureOffset(-4, 0).addBox(-2.0F, 0.0F, 0.0F, 2, 0, 2);
			this.rightFin.rotateAngleZ = -((float) Math.PI / 4F);
			this.leftFin = part(1.5F, 21.5F, 0.0F);
			this.leftFin.setTextureOffset(0, 0).addBox(0.0F, 0.0F, 0.0F, 2, 0, 2);
			this.leftFin.rotateAngleZ = (float) Math.PI / 4F;
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, e);
			this.bodyFront.render(scale);
			this.bodyBack.render(scale);
			this.head.render(scale);
			this.rightFin.render(scale);
			this.leftFin.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scaleFactor, Entity e) {
			float f = 1.0F, f1 = 1.0F;

			if (!e.isInWater()) {
				f = 1.3F;
				f1 = 1.7F;
			}

			this.bodyBack.rotateAngleY = -f * 0.25F * MathHelper.sin(f1 * 0.6F * ageInTicks);
		}
	}

	/** The pufferfish, deflated (0), halfway (1) or puffed up (2): the blue side fins flap. */
	public static class Pufferfish extends ModelAeroFish {
		private final java.util.List<ModelRenderer> parts = new java.util.ArrayList<ModelRenderer>();
		private final ModelRenderer rightFin, leftFin;

		private ModelRenderer add(int u, int v, float px, float py, float pz, float bx, float by, float bz, int w, int h,
				int d, float rx, float ry, boolean mirror) {
			ModelRenderer r = part(px, py, pz);
			r.mirror = mirror;
			r.setTextureOffset(u, v).addBox(bx, by, bz, w, h, d);
			r.rotateAngleX = rx;
			r.rotateAngleY = ry;
			this.parts.add(r);
			return r;
		}

		public Pufferfish(int puff) {
			float q = (float) Math.PI / 4F;

			if (puff == 0) {
				add(0, 27, 0.0F, 23.0F, 0.0F, -1.5F, -2.0F, -1.5F, 3, 2, 3, 0, 0, false);
				add(24, 6, 0.0F, 20.0F, 0.0F, -1.5F, 0.0F, -1.5F, 1, 1, 1, 0, 0, false);
				add(28, 6, 0.0F, 20.0F, 0.0F, 0.5F, 0.0F, -1.5F, 1, 1, 1, 0, 0, false);
				add(-3, 0, 0.0F, 22.0F, 1.5F, -1.5F, 0.0F, 0.0F, 3, 0, 3, 0, 0, false);
				this.rightFin = add(25, 0, -1.5F, 22.0F, -1.5F, -1.0F, 0.0F, 0.0F, 1, 0, 2, 0, 0, false);
				this.leftFin = add(25, 0, 1.5F, 22.0F, -1.5F, 0.0F, 0.0F, 0.0F, 1, 0, 2, 0, 0, true);
			} else if (puff == 1) {
				add(12, 22, 0.0F, 22.0F, 0.0F, -2.5F, -5.0F, -2.5F, 5, 5, 5, 0, 0, false);
				this.rightFin = add(24, 0, -2.5F, 17.0F, -1.5F, -2.0F, 0.0F, 0.0F, 2, 0, 2, 0, 0, false);
				this.leftFin = add(24, 3, 2.5F, 17.0F, -1.5F, 0.0F, 0.0F, 0.0F, 2, 0, 2, 0, 0, false);
				add(15, 16, 0.0F, 17.0F, -2.5F, -2.5F, -1.0F, 0.0F, 5, 1, 0, q, 0, false);
				add(10, 16, 0.0F, 17.0F, 2.5F, -2.5F, -1.0F, 0.0F, 5, 1, 0, -q, 0, false);
				add(8, 16, -2.5F, 22.0F, -2.5F, -1.0F, -5.0F, 0.0F, 1, 5, 0, 0, -q, false);
				add(8, 16, -2.5F, 22.0F, 2.5F, -1.0F, -5.0F, 0.0F, 1, 5, 0, 0, q, false);
				add(4, 16, 2.5F, 22.0F, 2.5F, 0.0F, -5.0F, 0.0F, 1, 5, 0, 0, -q, false);
				add(0, 16, 2.5F, 22.0F, -2.5F, 0.0F, -5.0F, 0.0F, 1, 5, 0, 0, q, false);
				add(8, 22, 0.5F, 22.0F, 2.5F, 0.0F, 0.0F, 0.0F, 1, 1, 0, q, 0, false);
				add(17, 21, 0.0F, 22.0F, -2.5F, -2.5F, 0.0F, 0.0F, 5, 1, 0, -q, 0, false);
			} else {
				add(0, 0, 0.0F, 22.0F, 0.0F, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0, 0, false);
				this.rightFin = add(24, 0, -4.0F, 15.0F, -2.0F, -2.0F, 0.0F, -1.0F, 2, 1, 2, 0, 0, false);
				this.leftFin = add(24, 3, 4.0F, 15.0F, -2.0F, 0.0F, 0.0F, -1.0F, 2, 1, 2, 0, 0, false);
				add(15, 17, 0.0F, 14.0F, -4.0F, -4.0F, -1.0F, 0.0F, 8, 1, 0, q, 0, false);
				add(14, 16, 0.0F, 14.0F, 0.0F, -4.0F, -1.0F, 0.0F, 8, 1, 1, 0, 0, false);
				add(23, 18, 0.0F, 14.0F, 4.0F, -4.0F, -1.0F, 0.0F, 8, 1, 0, -q, 0, false);
				add(5, 17, -4.0F, 22.0F, -4.0F, -1.0F, -8.0F, 0.0F, 1, 8, 0, 0, -q, false);
				add(1, 17, 4.0F, 22.0F, -4.0F, 0.0F, -8.0F, 0.0F, 1, 8, 0, 0, q, false);
				add(15, 20, 0.0F, 22.0F, -4.0F, -4.0F, 0.0F, 0.0F, 8, 1, 0, -q, 0, false);
				add(15, 20, 0.0F, 22.0F, 0.0F, -4.0F, 0.0F, 0.0F, 8, 1, 0, 0, 0, false);
				add(15, 20, 0.0F, 22.0F, 4.0F, -4.0F, 0.0F, 0.0F, 8, 1, 0, q, 0, false);
				add(9, 17, -4.0F, 22.0F, 4.0F, -1.0F, -8.0F, 0.0F, 1, 8, 0, 0, q, false);
				add(9, 17, 4.0F, 22.0F, 4.0F, 0.0F, -8.0F, 0.0F, 1, 8, 0, 0, -q, false);
			}
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, e);

			for (ModelRenderer r : this.parts) {
				r.render(scale);
			}
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
				float headPitch, float scaleFactor, Entity e) {
			this.rightFin.rotateAngleZ = -0.2F + 0.4F * MathHelper.sin(ageInTicks * 0.2F);
			this.leftFin.rotateAngleZ = 0.2F - 0.4F * MathHelper.sin(ageInTicks * 0.2F);
		}
	}
}
