package net.aeroclient.module.chat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * A pop-up and a sound when someone sends you a private message, so you don't
 * miss it in a busy chat. Knows vanilla /msg and the formats of common server
 * plugins ("[Name -> me]", "From Name:", "Name whispers to you:").
 */
public class PrivateMessageAlertsModule extends Module {

	private static final String NAME = "(?:\\[[^\\]]{1,24}\\] ?)?([A-Za-z0-9_]{1,16})";
	private static final Pattern[] PATTERNS = {
			Pattern.compile("^\\[" + NAME + " ?(?:->|→|»|>>) ?(?:me|Me|you|You)\\] ?:? ?(.*)$"),
			Pattern.compile("^" + NAME + " whispers(?: to you)?: (.*)$"),
			Pattern.compile("^From " + NAME + ": ?(.*)$"),
			Pattern.compile("^\\(From " + NAME + "\\):? ?(.*)$"),
			Pattern.compile("^\\[?MSG\\]? ?\\[?" + NAME + " ?(?:->|→|»|>>) ?(?:me|Me|you|You)\\]?:? ?(.*)$"),
			Pattern.compile("^" + NAME + " ?(?:->|→|»|>>) ?(?:me|Me|you|You):? (.*)$") };

	private final BooleanSetting popup = add(new BooleanSetting("Pop-up", "Show a pop-up with the message.", true));
	private final BooleanSetting sound = add(new BooleanSetting("Sound", "Play a chime.", true));
	private final NumberSetting volume = add(new NumberSetting("Sound Volume", "How loud the chime is.", 80, 10, 100, 5));

	public PrivateMessageAlertsModule() {
		super("Private Message Alerts", "A pop-up and a chime when someone messages you.", Category.CHAT, 0);
		enabledByDefault();
		this.volume.visibleWhen(this.sound::isOn);
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO) {
				check(e.getMessage());
			}
		});
	}

	private void check(ITextComponent message) {
		String from = null, text = null;
		if (message instanceof TextComponentTranslation
				&& "commands.message.display.incoming".equals(((TextComponentTranslation) message).getKey())) {
			Object[] args = ((TextComponentTranslation) message).getFormatArgs();
			if (args.length >= 2) {
				from = args[0] instanceof ITextComponent ? ((ITextComponent) args[0]).getUnformattedText() : String.valueOf(args[0]);
				text = args[1] instanceof ITextComponent ? ((ITextComponent) args[1]).getUnformattedText() : String.valueOf(args[1]);
			}
		} else {
			String plain = ChatText.plain(message);
			for (Pattern p : PATTERNS) {
				Matcher m = p.matcher(plain);
				if (m.matches()) {
					from = m.group(1);
					text = m.group(2);
					break;
				}
			}
		}
		if (from == null || from.equalsIgnoreCase("me") || from.equalsIgnoreCase("you")
				|| (this.mc.player != null && from.equals(this.mc.player.getName()))) {
			return;
		}
		if (this.popup.isOn()) {
			Toasts.info("Message from " + from, text.length() > 80 ? text.substring(0, 79) + "…" : text);
		}
		if (this.sound.isOn()) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.func_194007_a(SoundEvents.BLOCK_NOTE_CHIME, 1.4F,
					this.volume.getFloat() / 100.0F));
		}
	}
}
