package net.minecraft.client.model;

/**
 * Aero Client (Minecraft 1.20): 1.20's villager model. Like 1.12's, with
 * 1.20's longer robe (20 pixels) and the hat and its rim that some types
 * and jobs wear; drawn with 1.20's own textures in layers (see
 * LayerAeroVillagerClothes).
 */
public class ModelAeroVillager extends ModelVillager implements ModelAeroVillagerHat {
	public ModelRenderer hat, hatRim;

	public ModelAeroVillager() {
		super(0.0F);
		this.villagerHead = new ModelRenderer(this).setTextureSize(64, 64);
		this.villagerHead.setTextureOffset(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.0F);
		this.hat = new ModelRenderer(this).setTextureSize(64, 64);
		this.hat.setTextureOffset(32, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.51F);
		this.villagerHead.addChild(this.hat);
		this.hatRim = new ModelRenderer(this).setTextureSize(64, 64);
		this.hatRim.setTextureOffset(30, 47).addBox(-8.0F, -8.0F, -6.0F, 16, 16, 1, 0.0F);
		this.hatRim.rotateAngleX = -(float) Math.PI / 2F;
		this.hat.addChild(this.hatRim);
		this.villagerNose = new ModelRenderer(this).setTextureSize(64, 64);
		this.villagerNose.setRotationPoint(0.0F, -2.0F, 0.0F);
		this.villagerNose.setTextureOffset(24, 0).addBox(-1.0F, -1.0F, -6.0F, 2, 4, 2, 0.0F);
		this.villagerHead.addChild(this.villagerNose);
		this.villagerBody = new ModelRenderer(this).setTextureSize(64, 64);
		this.villagerBody.setTextureOffset(16, 20).addBox(-4.0F, 0.0F, -3.0F, 8, 12, 6, 0.0F);
		this.villagerBody.setTextureOffset(0, 38).addBox(-4.0F, 0.0F, -3.0F, 8, 20, 6, 0.5F);
		this.villagerArms = new ModelRenderer(this).setTextureSize(64, 64);
		this.villagerArms.setRotationPoint(0.0F, 3.0F, -1.0F);
		this.villagerArms.setTextureOffset(44, 22).addBox(-8.0F, -2.0F, -2.0F, 4, 8, 4, 0.0F);
		this.villagerArms.mirror = true;
		this.villagerArms.setTextureOffset(44, 22).addBox(4.0F, -2.0F, -2.0F, 4, 8, 4, 0.0F);
		this.villagerArms.mirror = false;
		this.villagerArms.setTextureOffset(40, 38).addBox(-4.0F, 2.0F, -2.0F, 8, 4, 4, 0.0F);
		this.rightVillagerLeg = new ModelRenderer(this, 0, 22).setTextureSize(64, 64);
		this.rightVillagerLeg.setRotationPoint(-2.0F, 12.0F, 0.0F);
		this.rightVillagerLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
		this.leftVillagerLeg = new ModelRenderer(this, 0, 22).setTextureSize(64, 64);
		this.leftVillagerLeg.mirror = true;
		this.leftVillagerLeg.setRotationPoint(2.0F, 12.0F, 0.0F);
		this.leftVillagerLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
	}

	public void aeroHatVisible(boolean visible) {
		this.villagerHead.showModel = visible;
		this.hat.showModel = visible;
		this.hatRim.showModel = visible;
	}
}
