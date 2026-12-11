package net.aeroclient.module.pvp;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.pvp.HitTracker;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;

/**
 * A satisfying sound when your hit lands, so you know it counted. Only you
 * hear it.
 */
public class HitSoundsModule extends Module {

	private final ModeSetting sound = add(new ModeSetting("Sound", "Which sound plays on a hit.", "Ding", "Ding", "Click",
			"Pop", "Bell", "Hat"));
	private final NumberSetting volume = add(new NumberSetting("Volume", "How loud it is (%).", 70, 10, 100, 5));
	private final NumberSetting pitch = add(new NumberSetting("Pitch", "Higher or lower (1 is normal).", 1.4, 0.5, 2.0, 0.1));

	public HitSoundsModule() {
		super("Hit Sounds", "A sound when your hit lands. Only you hear it.", Category.PVP, 0);
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onHit(EntityLivingBase target) {
				if (isEnabled()) {
					play();
				}
			}
		});
	}

	private void play() {
		SoundEvent e;
		switch (this.sound.get()) {
		case "Click":
			e = SoundEvents.UI_BUTTON_CLICK;
			break;
		case "Pop":
			e = SoundEvents.ENTITY_ITEM_PICKUP;
			break;
		case "Bell":
			e = SoundEvents.BLOCK_NOTE_BELL;
			break;
		case "Hat":
			e = SoundEvents.BLOCK_NOTE_HAT;
			break;
		default:
			e = SoundEvents.BLOCK_NOTE_PLING;
			break;
		}
		this.mc.getSoundHandler().playSound(PositionedSoundRecord.func_194007_a(e, this.pitch.getFloat(),
				this.volume.getFloat() / 100.0F));
	}
}
