package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.client.Minecraft;

/**
 * With Fancy graphics, every side of every leaf block is drawn, even the sides
 * pressed against other leaves deep inside a tree, which nobody can see. In a
 * forest that's a huge number of hidden faces. Smart Leaves skips the sides
 * between two leaf blocks, so trees still look fancy from outside but cost far
 * less to build and draw. (Fast graphics already does this.)
 */
public class SmartLeavesModule extends Module {

	private static SmartLeavesModule instance;

	public SmartLeavesModule() {
		super("Smart Leaves", "Fancy trees without drawing the hidden leaves inside them.", Category.PERFORMANCE, 0);
		instance = this;
	}

	/** True while the module is on. */
	public static boolean active() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void onEnable() {
		rebuildWorld();
	}

	@Override
	protected void onDisable() {
		rebuildWorld();
	}

	/** The leaves are part of the chunk models, so those are rebuilt. */
	private static void rebuildWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world != null && mc.renderGlobal != null) {
			mc.renderGlobal.loadRenderers();
		}
	}
}
