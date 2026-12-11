package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.aeroclient.AeroClient;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;

/**
 * Play your own songs while you play: add music files (mp3, ogg, wav, m4a)
 * from your computer and they're kept in the browser, so they're still there
 * next time. Play, pause and skip with keys or the buttons in the settings.
 * Works in the browser version.
 */
public class MusicPlayerModule extends Module {

	private static final String FOLDER = "aeroclient/music";
	private static final int MAX_SONGS = 30;
	private static final int MAX_BYTES = 20 * 1024 * 1024;

	private final NumberSetting volume = add(new NumberSetting("Volume", "How loud the music is (%).", 50, 0, 100, 5));
	private final BooleanSetting shuffle = add(new BooleanSetting("Shuffle", "Play the songs in a random order.", false));
	private final BooleanSetting popups = add(new BooleanSetting("Now Playing", "Show the song's name when it starts.", true));
	private final KeybindSetting playKey = add(new KeybindSetting("Play/Pause Key", "Plays or pauses the music.", 0));
	private final KeybindSetting nextKey = add(new KeybindSetting("Next Song Key", "Skips to the next song.", 0));
	private final ButtonSetting addButton = add(new ButtonSetting("Add a Song", "Pick a music file from your computer.", () -> button(this::chooseFile)));
	private final ButtonSetting playButton = add(new ButtonSetting("Play / Pause", "Plays or pauses the music.", () -> button(this::playPause)));
	private final ButtonSetting nextButton = add(new ButtonSetting("Next Song", "Skips to the next song.", () -> button(this::next)));
	private final ButtonSetting removeButton = add(new ButtonSetting("Remove This Song", "Deletes the song that's playing from your list.", () -> button(this::removeCurrent)));

	private List<String> songs = new ArrayList<>();
	private int current = -1;
	private boolean waitingForFile;
	private boolean started;

	public MusicPlayerModule() {
		super("Music Player", "Play your own songs while you play (browser version).", Category.UTILITY, 0);
		this.volume.onChange(v -> AeroExtras.musicSetVolume(v.floatValue() / 100.0F));
		listen(TickEvent.class, e -> tick());
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null) {
				return;
			}
			if (e.getKey() == this.playKey.getKey()) {
				playPause();
			} else if (e.getKey() == this.nextKey.getKey()) {
				next();
			}
		});
	}

	@Override
	protected void onEnable() {
		this.songs = listSongs();
	}

	@Override
	protected void onDisable() {
		AeroExtras.musicStop();
		this.started = false;
	}

	/** The buttons turn the module on first, so the next song still follows when one ends. */
	private void button(Runnable action) {
		if (!isEnabled()) {
			setEnabled(true);
		}
		action.run();
	}

	private static List<String> listSongs() {
		List<String> out = new ArrayList<>();
		try {
			for (String path : new VFile2(FOLDER).listFilenames(false)) {
				out.add(VFile2.getNameFromPath(path));
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't list songs");
		}
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	private boolean supported() {
		if (AeroExtras.musicSupported()) {
			return true;
		}
		Toasts.info("Music Player", "This works in the browser version of Aero Client.");
		return false;
	}

	private void chooseFile() {
		if (!supported()) {
			return;
		}
		if (this.songs.size() >= MAX_SONGS) {
			Toasts.error("Too many songs", "Remove one first (" + MAX_SONGS + " at most).");
			return;
		}
		this.waitingForFile = true;
		EagRuntime.displayFileChooser("audio/*", "mp3");
	}

	private void tick() {
		if (this.waitingForFile && EagRuntime.fileChooserHasResult()) {
			this.waitingForFile = false;
			FileChooserResult r = EagRuntime.getFileChooserResult();
			EagRuntime.clearFileChooserResult();
			if (r != null && r.fileData != null) {
				addSong(r.fileName, r.fileData);
			}
		}
		if (this.started && AeroExtras.musicState() == AeroExtras.MUSIC_ENDED) {
			next();
		} else if (this.started && AeroExtras.musicState() == AeroExtras.MUSIC_FAILED) {
			this.started = false;
			Toasts.error("Couldn't play that song", "The file might be broken, or your browser can't play that kind.");
			AeroExtras.musicStop();
		}
	}

	private void addSong(String name, byte[] data) {
		if (mime(name) == null) {
			Toasts.error("Not a music file", "Pick an mp3, ogg, wav, m4a, webm or flac file.");
			return;
		}
		if (data.length > MAX_BYTES) {
			Toasts.error("That song is too big", "Songs can be up to 20 MB.");
			return;
		}
		String safe = name.replaceAll("[\\\\/:*?\"<>|]", "_");
		try {
			new VFile2(FOLDER, safe).setAllBytes(data);
		} catch (Throwable t) {
			Toasts.error("Couldn't save the song", "The browser's storage may be full.");
			return;
		}
		this.songs = listSongs();
		this.current = this.songs.indexOf(safe);
		Toasts.success("Song added", title(safe));
		play(this.current);
	}

	private static String mime(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.endsWith(".mp3")) {
			return "audio/mpeg";
		} else if (n.endsWith(".ogg") || n.endsWith(".oga")) {
			return "audio/ogg";
		} else if (n.endsWith(".wav")) {
			return "audio/wav";
		} else if (n.endsWith(".m4a") || n.endsWith(".aac")) {
			return "audio/mp4";
		} else if (n.endsWith(".webm")) {
			return "audio/webm";
		} else if (n.endsWith(".flac")) {
			return "audio/flac";
		}
		return null;
	}

	/** "My Song" from "My Song.mp3". */
	private static String title(String file) {
		int dot = file.lastIndexOf('.');
		return dot > 0 ? file.substring(0, dot) : file;
	}

	private void play(int index) {
		if (index < 0 || index >= this.songs.size()) {
			return;
		}
		String name = this.songs.get(index);
		byte[] data;
		try {
			data = new VFile2(FOLDER, name).getAllBytes();
		} catch (Throwable t) {
			data = null;
		}
		if (data == null) {
			return;
		}
		this.current = index;
		AeroExtras.musicPlay(data, mime(name) == null ? "audio/mpeg" : mime(name), this.volume.getFloat() / 100.0F);
		this.started = true;
		if (this.popups.isOn()) {
			Toasts.info("Now playing", title(name));
		}
	}

	private void playPause() {
		if (!supported()) {
			return;
		}
		if (this.songs.isEmpty()) {
			this.songs = listSongs();
		}
		if (this.songs.isEmpty()) {
			Toasts.info("No songs yet", "Click \"Add a Song\" in the Music Player's settings.");
			return;
		}
		int state = AeroExtras.musicState();
		if (state == AeroExtras.MUSIC_PLAYING) {
			AeroExtras.musicPause();
		} else if (state == AeroExtras.MUSIC_PAUSED) {
			AeroExtras.musicResume();
		} else {
			play(this.current < 0 ? 0 : this.current);
		}
	}

	private void next() {
		if (this.songs.isEmpty() || !AeroExtras.musicSupported()) {
			return;
		}
		int n = this.songs.size();
		int i;
		if (this.shuffle.isOn() && n > 1) {
			do {
				i = (int) (Math.random() * n);
			} while (i == this.current);
		} else {
			i = (this.current + 1) % n;
		}
		play(i);
	}

	private void removeCurrent() {
		if (this.current < 0 || this.current >= this.songs.size()) {
			Toasts.info("Nothing playing", "Play the song you want to remove first.");
			return;
		}
		String name = this.songs.get(this.current);
		AeroExtras.musicStop();
		this.started = false;
		try {
			new VFile2(FOLDER, name).delete();
		} catch (Throwable t) {
			// already gone
		}
		this.songs = listSongs();
		this.current = -1;
		Toasts.info("Song removed", title(name));
	}
}
