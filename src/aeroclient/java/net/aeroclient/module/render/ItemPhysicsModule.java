package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.entity.item.EntityItem;

/**
 * Dropped items lie flat on the ground (and blocks sit on it) instead of
 * floating and spinning, and they tumble while they fall. Each item keeps its
 * own direction, so a pile looks natural. Only how they look changes.
 */
public class ItemPhysicsModule extends Module {

	private static ItemPhysicsModule instance;

	private final BooleanSetting tumble = add(new BooleanSetting("Tumble While Falling",
			"Items spin as they fly through the air.", true));

	public ItemPhysicsModule() {
		super("Item Physics", "Dropped items lie on the ground instead of floating and spinning.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/**
	 * Places a dropped item for drawing instead of Minecraft's float and spin.
	 * Runs before the item's own "ground" placement is applied.
	 */
	public static void place(EntityItem item, double x, double y, double z, float partialTicks, IBakedModel model) {
		boolean block = model.isGui3d();
		float yaw = (item.hoverStart * 57.29578F * 7.0F) % 360.0F; // a fixed direction for each item
		boolean flying = !item.onGround && instance.tumble.isOn();
		float spin = flying ? ((float) item.getAge() + partialTicks) * 12.0F : 0.0F;
		if (block) {
			// a block's ground placement lifts it by 1/16 and shrinks it to a quarter: sit its bottom on the floor
			float scale = model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GROUND).scale.y;
			GlStateManager.translate((float) x, (float) y + 0.25F * scale - 0.125F, (float) z);
			GlStateManager.rotate(yaw + spin, 0.0F, 1.0F, 0.0F);
			if (flying) {
				GlStateManager.rotate(spin * 0.7F, 1.0F, 0.0F, 0.0F);
			}
		} else {
			// a flat item: lie down on its back, just above the floor so it doesn't flicker into it
			GlStateManager.translate((float) x, (float) y + 0.02F, (float) z);
			GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate(-90.0F + spin, 1.0F, 0.0F, 0.0F);
		}
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
