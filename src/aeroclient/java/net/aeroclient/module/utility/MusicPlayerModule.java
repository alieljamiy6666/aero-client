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
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;

/**
 * Play your own songs while you play: add music files (mp3, ogg, wav, m4a...)
 * and they're kept in the browser, so they're still there next time. The
 * Music Player screen has your song list, back / play / next, shuffle,
 * repeat, volume and a bar to jump around in the song. While your music
 * plays, Minecraft's own music waits. The same songs can go under a replay
 * video (Replay Editor, Export Video). Works in the browser version.
 */
public class MusicPlayerModule extends Module {

	private static final String FOLDER = "aeroclient/music";
	private static final int MAX_SONGS = 50;
	private static final int MAX_BYTES = 20 * 1024 * 1024;
	public static final String REPEAT_ALL = "All Songs", REPEAT_ONE = "This Song", REPEAT_OFF = "Off";

	private static MusicPlayerModule instance;

	private final NumberSetting volume = add(new NumberSetting("Volume", "How loud the music is (%).", 50, 0, 100, 5));
	private final BooleanSetting shuffle = add(new BooleanSetting("Shuffle", "Play the songs in a random order.", false));
	private final ModeSetting repeat = add(new ModeSetting("Repeat", "When a song ends: the next one, the same one again, or stop at the end of the list.",
			REPEAT_ALL, REPEAT_ALL, REPEAT_ONE, REPEAT_OFF));
	private final BooleanSetting popups = add(new BooleanSetting("Now Playing", "Show the song's name when it starts.", true));
	private final BooleanSetting quietMinecraft = add(new BooleanSetting("Pause Minecraft Music",
			"While your music plays, Minecraft's own background music waits.", true));
	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens the Music Player.", 0));
	private final KeybindSetting playKey = add(new KeybindSetting("Play/Pause Key", "Plays or pauses the music.", 0));
	private final KeybindSetting nextKey = add(new KeybindSetting("Next Song Key", "Skips to the next song.", 0));
	private final ButtonSetting openButton = add(new ButtonSetting("Open Music Player", "Your songs, and the play buttons.",
			() -> button(MusicPlayerModule::openScreen)));
	private final ButtonSetting addButton = add(new ButtonSetting("Add a Song", "Pick a music file.", () -> button(this::chooseFile)));

	private List<String> songs = new ArrayList<>();
	private int current = -1;
	private boolean waitingForFile;
	private boolean started;
	/** The songs played so far (for Back with Shuffle on). */
	private final List<Integer> history = new ArrayList<>();

	public MusicPlayerModule() {
		super("Music Player", "Play your own songs while you play (browser version).", Category.UTILITY, 0);
		instance = this;
		this.volume.onChange(v -> AeroExtras.musicSetVolume(v.floatValue() / 100.0F));
		listen(TickEvent.class, e -> tick());
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null) {
				return;
			}
			if (e.getKey() == this.openKey.getKey()) {
				openScreen();
			} else if (e.getKey() == this.playKey.getKey()) {
				playPause();
			} else if (e.getKey() == this.nextKey.getKey()) {
				next();
			}
		});
	}

	/** The Music Player (it exists from the start; it may be off). */
	public static MusicPlayerModule get() {
		return instance;
	}

	private static void openScreen() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		mc.displayGuiScreen(new net.aeroclient.gui.AeroMusicScreen(mc.currentScreen));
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

	// ---------------- the song list (kept in the browser) ----------------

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

	/** Your songs (file names), in order. */
	public List<String> songs() {
		if (this.songs.isEmpty()) {
			this.songs = listSongs();
		}
		return this.songs;
	}

	/** The bytes of a song file (for the Replay Editor's video music), or null. */
	public static byte[] songBytes(String file) {
		try {
			return new VFile2(FOLDER, file).getAllBytes();
		} catch (Throwable t) {
			return null;
		}
	}

	private boolean supported() {
		if (AeroExtras.musicSupported()) {
			return true;
		}
		Toasts.info("Music Player", "This works in the browser version of Aero Client.");
		return false;
	}

	/** Opens the file picker to add a song. */
	public void chooseFile() {
		if (!supported()) {
			return;
		}
		if (songs().size() >= MAX_SONGS) {
			Toasts.error("Too many songs", "Remove one first (" + MAX_SONGS + " at most).");
			return;
		}
		if (!isEnabled()) {
			setEnabled(true);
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
			songEnded();
		} else if (this.started && AeroExtras.musicState() == AeroExtras.MUSIC_FAILED) {
			this.started = false;
			Toasts.error("Couldn't play that song", "The file might be broken, or your browser can't play that kind.");
			AeroExtras.musicStop();
		}
	}

	/** Adds a song file (also used by the self-test). */
	public void addSong(String name, byte[] data) {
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
		Toasts.success("Song added", title(safe));
		play(this.songs.indexOf(safe));
	}

	public static String mime(String name) {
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
	public static String title(String file) {
		int dot = file.lastIndexOf('.');
		return dot > 0 ? file.substring(0, dot) : file;
	}

	// ---------------- playing ----------------

	/** The song playing (or paused), or -1. */
	public int current() {
		return this.started ? this.current : -1;
	}

	public boolean playing() {
		return this.started && AeroExtras.musicState() == AeroExtras.MUSIC_PLAYING;
	}

	/** True while your music plays, so Minecraft's own music waits. */
	public static boolean holdsMinecraftMusic() {
		MusicPlayerModule m = instance;
		return m != null && m.isEnabled() && m.quietMinecraft.isOn() && m.playing();
	}

	public void play(int index) {
		List<String> list = songs();
		if (index < 0 || index >= list.size()) {
			return;
		}
		String name = list.get(index);
		byte[] data = songBytes(name);
		if (data == null) {
			return;
		}
		if (!isEnabled()) {
			setEnabled(true);
		}
		if (this.current != index && this.started) {
			this.history.add(this.current);
			if (this.history.size() > 50) {
				this.history.remove(0);
			}
		}
		this.current = index;
		AeroExtras.musicPlay(data, mime(name) == null ? "audio/mpeg" : mime(name), this.volume.getFloat() / 100.0F);
		this.started = true;
		if (this.popups.isOn() && !(this.mc.currentScreen instanceof net.aeroclient.gui.AeroMusicScreen)) {
			Toasts.info("Now playing", title(name));
		}
	}

	public void playPause() {
		if (!supported()) {
			return;
		}
		if (songs().isEmpty()) {
			Toasts.info("No songs yet", "Open the Music Player and tap Add a Song.");
			return;
		}
		int state = AeroExtras.musicState();
		if (this.started && state == AeroExtras.MUSIC_PLAYING) {
			AeroExtras.musicPause();
		} else if (this.started && state == AeroExtras.MUSIC_PAUSED) {
			AeroExtras.musicResume();
		} else {
			play(this.current < 0 || this.current >= songs().size() ? 0 : this.current);
		}
	}

	private int nextIndex() {
		int n = songs().size();
		if (this.shuffle.isOn() && n > 1) {
			int i;
			do {
				i = (int) (Math.random() * n);
			} while (i == this.current);
			return i;
		}
		return (this.current + 1) % n;
	}

	public void next() {
		if (songs().isEmpty() || !AeroExtras.musicSupported()) {
			return;
		}
		play(nextIndex());
	}

	/** Back: the start of this song if it's been playing a while, else the song before. */
	public void previous() {
		if (songs().isEmpty() || !AeroExtras.musicSupported()) {
			return;
		}
		if (this.started && AeroExtras.musicPosition() > 3.0F) {
			AeroExtras.musicSeek(0.0F);
			return;
		}
		int n = songs().size();
		int i;
		if (this.shuffle.isOn() && !this.history.isEmpty()) {
			i = this.history.remove(this.history.size() - 1);
		} else {
			i = this.current <= 0 ? n - 1 : this.current - 1;
		}
		int before = this.history.size();
		play(Math.max(0, Math.min(n - 1, i)));
		while (this.history.size() > before) { // (going back isn't a new step to go back to)
			this.history.remove(this.history.size() - 1);
		}
	}

	private void songEnded() {
		String r = this.repeat.get();
		if (REPEAT_ONE.equals(r)) {
			play(this.current);
		} else if (REPEAT_OFF.equals(r) && !this.shuffle.isOn() && this.current >= songs().size() - 1) {
			this.started = false; // (the end of the list)
			AeroExtras.musicStop();
		} else {
			next();
		}
	}

	public void seek(float seconds) {
		if (this.started) {
			AeroExtras.musicSeek(seconds);
		}
	}

	public void remove(int index) {
		List<String> list = songs();
		if (index < 0 || index >= list.size()) {
			return;
		}
		String name = list.get(index);
		if (index == this.current) {
			AeroExtras.musicStop();
			this.started = false;
			this.current = -1;
		} else if (index < this.current) {
			this.current--;
		}
		try {
			new VFile2(FOLDER, name).delete();
		} catch (Throwable t) {
			// already gone
		}
		this.history.clear();
		this.songs = listSongs();
		Toasts.info("Song removed", title(name));
	}

	public boolean shuffleOn() {
		return this.shuffle.isOn();
	}

	public void toggleShuffle() {
		this.shuffle.set(!this.shuffle.isOn());
	}

	public String repeatMode() {
		return this.repeat.get();
	}

	/** Repeat: All Songs, then This Song, then Off. */
	public void nextRepeat() {
		String r = this.repeat.get();
		this.repeat.set(REPEAT_ALL.equals(r) ? REPEAT_ONE : REPEAT_ONE.equals(r) ? REPEAT_OFF : REPEAT_ALL);
	}

	public float volume() {
		return this.volume.getFloat() / 100.0F;
	}

	public void setVolume(float v) {
		this.volume.set((double) Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 100.0F));
	}
}
