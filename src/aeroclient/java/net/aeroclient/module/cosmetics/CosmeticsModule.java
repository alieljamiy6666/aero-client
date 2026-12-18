package net.aeroclient.module.cosmetics;

import net.aeroclient.cosmetics.Cape;
import net.aeroclient.cosmetics.Capes;
import net.aeroclient.cosmetics.CosmeticsSync;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * Wear an Aero Client or Youth Center SMP cape, or your own picture. Pick one
 * in the Cosmetics menu (the cape button on the title screen or in the Right
 * Shift menu), which has a rotating preview.
 *
 * Capes are drawn on your computer, so other players don't see them, unless
 * the server supports Aero's cape sharing and you turn on Share With Server.
 */
public class CosmeticsModule extends Module {

	private static CosmeticsModule instance;

	/** Names shown in the Cape list, in the same order as the ids below. */
	private static final String[] NAMES;
	private static final String[] IDS;

	static {
		java.util.List<Cape> capes = Capes.builtIn();
		NAMES = new String[capes.size() + 2];
		IDS = new String[capes.size() + 2];
		NAMES[0] = "None";
		IDS[0] = Capes.NONE;
		for (int i = 0; i < capes.size(); ++i) {
			NAMES[i + 1] = capes.get(i).name;
			IDS[i + 1] = capes.get(i).id;
		}
		NAMES[capes.size() + 1] = "Your Cape";
		IDS[capes.size() + 1] = Capes.CUSTOM;
	}

	private final ModeSetting cape = add(new ModeSetting("Cape", "The cape you wear. The Cosmetics menu shows a preview.",
			"None", NAMES));
	private final BooleanSetting animated = add(new BooleanSetting("Animated Capes",
			"Capes play their little animation (falling snow, waves, lightning...). Turn off for still capes.", true));
	private final BooleanSetting share = add(new BooleanSetting("Share With Server",
			"On servers that support it, other Aero players see your cape and you see theirs. Only built-in capes are shared.",
			false));

	public CosmeticsModule() {
		super("Cosmetics", "Wear an Aero Client or Youth Center SMP cape.", Category.COSMETICS, 0);
		instance = this;
		enabledByDefault();
		this.cape.onChange(v -> CosmeticsSync.onCapeChanged());
		this.share.onChange(v -> {
			if (this.isEnabled()) {
				CosmeticsSync.onSharingChanged(v);
			}
		});
		listen(ServerJoinEvent.class, e -> CosmeticsSync.onJoin());
	}

	@Override
	protected void onEnable() {
		CosmeticsSync.onCapeChanged();
	}

	@Override
	protected void onDisable() {
		if (this.share.isOn()) {
			CosmeticsSync.onSharingChanged(false);
		}
	}

	public static boolean active() {
		return instance != null && instance.isEnabled();
	}

	/** True if capes should play their animation. */
	public static boolean animatedCapes() {
		return instance == null || instance.animated.isOn();
	}

	/** True if cape sharing with the server is turned on. */
	public static boolean sharing() {
		return active() && instance.share.isOn();
	}

	/** Turns the module on (used when you pick a cape in the Cosmetics menu). */
	public static void turnOn() {
		if (!instance.isEnabled()) {
			instance.setEnabled(true);
		}
	}

	public static void setAnimatedCapes(boolean on) {
		instance.animated.set(on);
	}

	public static void setSharing(boolean on) {
		instance.share.set(on);
	}

	/** The id of the chosen cape ("none", "custom" or a built-in id). */
	public static String selectedId() {
		String name = instance.cape.get();
		for (int i = 0; i < NAMES.length; ++i) {
			if (NAMES[i].equals(name)) {
				return IDS[i];
			}
		}
		return Capes.NONE;
	}

	/** Picks a cape by id. */
	public static void select(String id) {
		for (int i = 0; i < IDS.length; ++i) {
			if (IDS[i].equals(id)) {
				instance.cape.set(NAMES[i]);
				return;
			}
		}
	}

	/** The cape another player shares: through the server's plugin (when Cosmetics is on) or Aero+. */
	private static String sharedCape(AbstractClientPlayer player) {
		String id = active() ? CosmeticsSync.capeOf(player.getUniqueID()) : null;
		return id != null ? id : AeroPlusModule.capeOf(player);
	}

	/** The chosen cape, or null for none. */
	public static Cape selected() {
		return Capes.get(selectedId());
	}

	/** The elytra texture to use with this player's Aero cape, or null for the normal elytra. */
	public static ResourceLocation elytraFor(AbstractClientPlayer player) {
		if (capeFor(player) == null) {
			return null;
		}
		Cape c = player == instance.mc.player
				|| (instance.mc.player != null && player.getUniqueID().equals(instance.mc.player.getUniqueID()))
						? selected() : Capes.get(sharedCape(player));
		return c == null ? null : c.elytraTexture();
	}

	/**
	 * The Aero cape to draw on this player, or null to use the normal one.
	 * You get your chosen cape; other players get the one the server shared.
	 */
	public static ResourceLocation capeFor(AbstractClientPlayer player) {
		if (instance == null) {
			return null;
		}
		if (player == instance.mc.player
				|| (instance.mc.player != null && player.getUniqueID().equals(instance.mc.player.getUniqueID()))) {
			if (!active()) {
				return null;
			}
			Cape c = selected();
			return c == null ? null : c.texture();
		}
		String shared = sharedCape(player);
		if (shared != null) {
			Cape c = Capes.get(shared);
			return c == null ? null : c.texture();
		}
		return null;
	}
}
