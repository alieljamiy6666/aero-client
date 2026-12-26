package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the bamboo raft (1.20's RaftModel: a flat
 * two-layer deck and two paddles) and the chest raft (ChestRaftModel: the
 * same with a chest at the back). Same paddle animation as 1.12's boat.
 */
public class ModelBambooRaft extends ModelBase {
	private final ModelRenderer bottom;
	private final ModelRenderer[] paddles = new ModelRenderer[2];
	private final ModelRenderer chestBottom, chestLid, chestLock;

	public ModelBambooRaft(boolean chest) {
		int texH = chest ? 128 : 64;
		this.bottom = new ModelRenderer(this, 0, 0).setTextureSize(128, texH);
		this.bottom.addBox(-14.0F, -11.0F, -4.0F, 28, 20, 4, 0.0F);
		this.bottom.addBox(-14.0F, -9.0F, -8.0F, 28, 16, 4, 0.0F);
		this.bottom.setRotationPoint(0.0F, -2.1F, 1.0F);
		this.bottom.rotateAngleX = (float) Math.PI / 2F;
		this.paddles[0] = new ModelRenderer(this, 0, 24).setTextureSize(128, texH);
		this.paddles[0].addBox(-1.0F, 0.0F, -5.0F, 2, 2, 18);
		this.paddles[0].addBox(-1.001F, -3.0F, 8.0F, 1, 6, 7);
		this.paddles[0].setRotationPoint(3.0F, -4.0F, 9.0F);
		this.paddles[0].rotateAngleZ = 0.19634955F;
		this.paddles[1] = new ModelRenderer(this, 40, 24).setTextureSize(128, texH);
		this.paddles[1].addBox(-1.0F, 0.0F, -5.0F, 2, 2, 18);
		this.paddles[1].addBox(0.001F, -3.0F, 8.0F, 1, 6, 7);
		this.paddles[1].setRotationPoint(3.0F, -4.0F, -9.0F);
		this.paddles[1].rotateAngleY = (float) Math.PI;
		this.paddles[1].rotateAngleZ = 0.19634955F;

		if (chest) {
			this.chestBottom = new ModelRenderer(this, 0, 76).setTextureSize(128, 128);
			this.chestBottom.addBox(0.0F, 0.0F, 0.0F, 12, 8, 12);
			this.chestBottom.setRotationPoint(-2.0F, -10.1F, -6.0F);
			this.chestBottom.rotateAngleY = -(float) Math.PI / 2F;
			this.chestLid = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
			this.chestLid.addBox(0.0F, 0.0F, 0.0F, 12, 4, 12);
			this.chestLid.setRotationPoint(-2.0F, -14.1F, -6.0F);
			this.chestLid.rotateAngleY = -(float) Math.PI / 2F;
			this.chestLock = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
			this.chestLock.addBox(0.0F, 0.0F, 0.0F, 2, 4, 1);
			this.chestLock.setRotationPoint(-1.0F, -11.1F, -1.0F);
			this.chestLock.rotateAngleY = -(float) Math.PI / 2F;
		} else {
			this.chestBottom = this.chestLid = this.chestLock = null;
		}
	}

	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
		EntityBoat boat = (EntityBoat) entityIn;
		this.bottom.render(scale);

		if (this.chestBottom != null) {
			this.chestBottom.render(scale);
			this.chestLid.render(scale);
			this.chestLock.render(scale);
		}

		this.renderPaddle(boat, 0, scale, limbSwing);
		this.renderPaddle(boat, 1, scale, limbSwing);
	}

	/** 1.12's ModelBoat.renderPaddle. */
	private void renderPaddle(EntityBoat boat, int paddle, float scale, float limbSwing) {
		float f = boat.getRowingTime(paddle, limbSwing);
		ModelRenderer m = this.paddles[paddle];
		m.rotateAngleX = (float) MathHelper.clampedLerp(-1.0471975803375244D, -0.2617993950843811D,
				(double) ((MathHelper.sin(-f) + 1.0F) / 2.0F));
		m.rotateAngleY = (float) MathHelper.clampedLerp(-(Math.PI / 4D), (Math.PI / 4D),
				(double) ((MathHelper.sin(-f + 1.0F) + 1.0F) / 2.0F));

		if (paddle == 1) {
			m.rotateAngleY = (float) Math.PI - m.rotateAngleY;
		}

		m.render(scale);
	}
}
