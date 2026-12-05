package net.aeroclient.module.hud;

import java.util.List;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.resources.ResourcePackRepository;

/**
 * Shows which resource pack you're using (the one on top wins where packs
 * change the same thing), and whether the server sent its own pack. Nice for
 * videos and screenshots, so people can ask which pack it is.
 */
public class PackDisplayModule extends TextHudModule {

	private static final int MAX_SHOWN = 6;

	private final BooleanSetting showAll = add(new BooleanSetting("Show All Packs",
			"List every pack you have on, not just the top one.", false));

	private int shownHash = 0;

	public PackDisplayModule() {
		super("Pack Display", "Shows which resource pack you're using.", 0, Anchor.BOTTOM_RIGHT, 0.008F, 0.3F);
	}

	@Override
	protected long refreshInterval() {
		return 1000L;
	}

	@Override
	protected void refresh() {
		if (isPreview()) {
			this.shownHash = 0; // write the real lines again afterwards
			setLine(0, "Pack: ", "Faithful 32x", Theme.text);
			setLineCount(1);
			return;
		}
		ResourcePackRepository repo = this.mc.getResourcePackRepository();
		List<ResourcePackRepository.Entry> packs = repo == null ? null : repo.getRepositoryEntries();
		boolean server = repo != null && repo.getResourcePackInstance() != null;
		boolean all = this.showAll.isOn();
		int hash = (packs == null ? 0 : packs.hashCode()) * 31 + (server ? 1 : 0) + (all ? 2 : 0);
		if (hash == this.shownHash && this.shownHash != 0) {
			return; // nothing changed
		}
		this.shownHash = hash;
		int line = 0;
		if (server) {
			setLine(line++, "Pack: ", "from the server", Theme.accentLight);
		}
		if (packs == null || packs.isEmpty()) {
			if (!server) {
				setLine(line++, "Pack: ", "Default", Theme.textFaded);
			}
		} else if (!all) {
			// the last one in the list is the one on top
			setLine(line++, server ? "Yours: " : "Pack: ", name(packs.get(packs.size() - 1)), Theme.text);
			if (packs.size() > 1) {
				setLine(line++, "", "+" + (packs.size() - 1) + " more", Theme.textFaded);
			}
		} else {
			for (int i = packs.size() - 1; i >= 0 && line < MAX_SHOWN; i--) {
				setLine(line, line == 0 || (server && line == 1) ? "Packs: " : "", name(packs.get(i)), Theme.text);
				line++;
			}
		}
		setLineCount(line);
	}

	private static String name(ResourcePackRepository.Entry e) {
		String n;
		try {
			n = e.getResourcePackEaglerDisplayName();
		} catch (Throwable t) {
			n = null;
		}
		if (n == null || n.isEmpty()) {
			n = e.getResourcePackName();
		}
		if (n == null) {
			return "-";
		}
		if (n.endsWith(".zip")) {
			n = n.substring(0, n.length() - 4);
		}
		return n.length() > 32 ? n.substring(0, 31) + "..." : n;
	}
}
