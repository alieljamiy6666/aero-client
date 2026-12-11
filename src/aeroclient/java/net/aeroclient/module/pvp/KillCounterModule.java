package net.aeroclient.module.pvp;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.Category;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.pvp.HitTracker;
import net.aeroclient.theme.Theme;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Counts what you've defeated since you joined: players and mobs. A kill
 * counts when something you hit dies within a few seconds.
 */
public class KillCounterModule extends TextHudModule {

	private final BooleanSetting mobs = add(new BooleanSetting("Count Mobs", "Count mobs too, not just players.", true));

	private int players, mobsKilled;

	public KillCounterModule() {
		super("Kill Counter", "Counts the players and mobs you've defeated this session.", Category.PVP, 0,
				Anchor.TOP_LEFT, 0.008F, 0.52F);
		listen(ServerJoinEvent.class, e -> {
			this.players = 0;
			this.mobsKilled = 0;
		});
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onKill(EntityLivingBase target) {
				if (target instanceof EntityPlayer) {
					players++;
				} else {
					mobsKilled++;
				}
			}
		});
	}

	@Override
	protected void refresh() {
		int p = isPreview() ? 3 : this.players, m = isPreview() ? 12 : this.mobsKilled;
		setLine(0, "Kills: ", String.valueOf(p), Theme.accentLight);
		if (this.mobs.isOn()) {
			setLine(1, "Mobs: ", String.valueOf(m), Theme.text);
			setLineCount(2);
		} else {
			setLineCount(1);
		}
	}
}
