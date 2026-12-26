package net.aeroclient.social;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.lax1dude.eaglercraft.Base64;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

/**
 * Pictures, GIFs and voice messages in chats: picking and sending them, and
 * getting and showing the ones friends send (pictures become textures; GIFs
 * keep all their frames and play; voice messages play in the browser).
 */
public final class Media {

	/** A picture or GIF that's been downloaded (or is on its way). */
	public static final class Item {
		public final String id;
		public final String kind;
		public boolean loading = true, failed = false;
		public int width, height;
		final List<ResourceLocation> frames = new ArrayList<>();
		final List<Integer> delays = new ArrayList<>();
		int totalDelay;
		byte[] voice;
		/** A sent replay's file (once downloaded). */
		public byte[] file;
		String mime = "";

		Item(String id, String kind) {
			this.id = id;
			this.kind = kind;
		}

		/** The frame to show now (GIFs move). */
		public ResourceLocation frame() {
			if (this.frames.isEmpty()) {
				return null;
			}
			if (this.frames.size() == 1 || this.totalDelay <= 0) {
				return this.frames.get(0);
			}
			long t = System.currentTimeMillis() % this.totalDelay;
			for (int i = 0; i < this.frames.size(); i++) {
				t -= this.delays.get(i);
				if (t < 0) {
					return this.frames.get(i);
				}
			}
			return this.frames.get(0);
		}
	}

	private static final int MAX_SIDE = 320; // pictures are kept this big at most (they're shown small)
	private static final Map<String, Item> cache = new HashMap<>();
	private static String playing = null;

	private Media() {
	}

	// ---------------- showing ----------------

	/** A message's picture/GIF/voice message; starts downloading it the first time it's asked for. */
	public static Item get(String id, String kind) {
		Item it = cache.get(id);
		if (it == null) {
			if (cache.size() > 60) {
				clear(); // plenty: start over
			}
			it = new Item(id, kind);
			cache.put(id, it);
			download(it);
		}
		return it;
	}

	private static void download(Item it) {
		AeroHttp.request("/api/media?id=" + it.id, null, AeroAccount.getToken(), (status, json) -> {
			it.loading = false;
			if (status != 200) {
				it.failed = true;
				return;
			}
			try {
				byte[] bytes = Base64.decodeBase64(json.optString("data", ""));
				it.mime = json.optString("mime", "");
				if ("replay".equals(it.kind) || "plan".equals(it.kind)) {
					it.file = bytes;
				} else if ("voice".equals(it.kind)) {
					it.voice = bytes;
				} else if ("image/gif".equals(it.mime)) {
					GifDecoder.Gif gif = GifDecoder.decode(bytes, MAX_SIDE);
					if (gif == null) {
						it.failed = true;
						return;
					}
					it.width = gif.width;
					it.height = gif.height;
					for (int i = 0; i < gif.frames.size(); i++) {
						it.frames.add(upload(ImageData.swapRB(gif.frames.get(i)), gif.width, gif.height)); // GIF frames are ARGB
						it.delays.add(gif.delays.get(i));
						it.totalDelay += gif.delays.get(i);
					}
				} else {
					ImageData img = ImageData.loadImageFile(bytes, it.mime);
					if (img == null) {
						it.failed = true;
						return;
					}
					img = shrink(img);
					it.width = img.width;
					it.height = img.height;
					it.frames.add(upload(img.pixels, img.width, img.height));
				}
			} catch (Throwable t) {
				it.failed = true;
			}
		});
	}

	private static ImageData shrink(ImageData img) {
		int max = Math.max(img.width, img.height);
		if (max <= MAX_SIDE) {
			return img;
		}
		int w = Math.max(1, img.width * MAX_SIDE / max), h = Math.max(1, img.height * MAX_SIDE / max);
		int[] out = new int[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				out[y * w + x] = img.pixels[(y * img.height / h) * img.width + x * img.width / w];
			}
		}
		return new ImageData(w, h, out, true);
	}

	private static ResourceLocation upload(int[] px, int w, int h) {
		DynamicTexture tex = new DynamicTexture(w, h);
		System.arraycopy(px, 0, tex.getTextureData(), 0, Math.min(px.length, w * h));
		tex.updateDynamicTexture();
		return Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("aero_media", tex);
	}

	/** Forgets downloaded pictures (frees their textures). */
	public static void clear() {
		for (Item it : cache.values()) {
			for (ResourceLocation r : it.frames) {
				Minecraft.getMinecraft().getTextureManager().deleteTexture(r);
			}
		}
		cache.clear();
		stopVoice();
	}

	// ---------------- voice messages: playing ----------------

	public static void playVoice(Item it) {
		if (it.voice == null) {
			return;
		}
		if (it.id.equals(playing) && AeroExtras.voiceProgress() >= 0) {
			stopVoice();
			return;
		}
		AeroExtras.voicePlay(it.voice, it.mime.isEmpty() ? "audio/webm" : it.mime);
		playing = it.id;
	}

	public static void stopVoice() {
		AeroExtras.voiceStop();
		playing = null;
	}

	/** How far the voice message is (0..1), or -1 if it isn't the one playing. */
	public static float voiceProgress(Item it) {
		if (!it.id.equals(playing)) {
			return -1;
		}
		double p = AeroExtras.voiceProgress();
		if (p < 0) {
			playing = null;
		}
		return (float) p;
	}

	// ---------------- sending ----------------

	/** What happened to a send: ok, or what went wrong. */
	public interface Sent {
		void done(boolean ok, String message);
	}

	private static String pickingFor = null;

	/** Opens the file picker for a picture or GIF to send to a chat. */
	public static void pickPicture(String chatKey) {
		pickingFor = chatKey;
		EagRuntime.clearFileChooserResult();
		EagRuntime.displayFileChooser("image/png,image/jpeg,image/gif,image/webp", "png");
	}

	/** Call every frame: sends the picture once it's picked. */
	public static void pollPicker(Sent sent) {
		if (pickingFor == null || !EagRuntime.fileChooserHasResult()) {
			return;
		}
		FileChooserResult r = EagRuntime.getFileChooserResult();
		EagRuntime.clearFileChooserResult();
		String chat = pickingFor;
		pickingFor = null;
		if (r == null || r.fileData == null) {
			return;
		}
		byte[] b = r.fileData;
		String mime = sniff(b);
		if (mime == null) {
			sent.done(false, "That isn't a picture. Pick a PNG, JPG, GIF or WebP.");
			return;
		}
		if (b.length > 1536 * 1024) {
			sent.done(false, "That picture is too big. Pick one under 1.5 MB.");
			return;
		}
		int w = 0, h = 0;
		try {
			if ("image/gif".equals(mime)) {
				GifDecoder.Gif g = GifDecoder.decode(b, 4096);
				if (g != null) {
					w = g.width;
					h = g.height;
				}
			} else {
				ImageData img = ImageData.loadImageFile(b, mime);
				if (img != null) {
					w = img.width;
					h = img.height;
				}
			}
		} catch (Throwable t) {
			// the server checks it anyway
		}
		send(chat, "image/gif".equals(mime) ? "gif" : "image", mime, b, w, h, 0, sent);
	}

	private static String sniff(byte[] b) {
		if (b.length > 12) {
			if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
				return "image/png";
			}
			if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) {
				return "image/jpeg";
			}
			if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F') {
				return "image/gif";
			}
			if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B') {
				return "image/webp";
			}
		}
		return null;
	}

	/** Uploads a file, then sends a message pointing to it. */
	public static void send(String chat, String kind, String mime, byte[] data, int w, int h, int durMs, Sent sent) {
		JSONObject up = new JSONObject().put("kind", kind).put("mime", mime)
				.put("data", new String(Base64.encodeBase64(data), StandardCharsets.UTF_8)).put("w", w).put("h", h)
				.put("dur", durMs);
		Social.Chat c = Social.chat(chat);
		Social.Message pending = new Social.Message(-1L, AeroAccount.getUsername(),
				kind.equals("voice") ? "" : "", System.currentTimeMillis());
		pending.pending = true;
		pending.mediaKind = kind;
		c.messages.add(pending);
		Social.changed();
		AeroHttp.request("/api/media/upload", up, AeroAccount.getToken(), (status, json) -> {
			if (status != 200) {
				pending.pending = false;
				pending.failed = true;
				Social.changed();
				sent.done(false, json.optString("error", status == 0 ? "Couldn't connect. Check your internet." : "That didn't upload."));
				return;
			}
			c.messages.remove(pending);
			Social.sendMedia(chat, json.optString("id"), kind, w, h, durMs, sent);
		});
	}

	// ---------------- voice messages: recording ----------------

	public static boolean canRecord() {
		return AeroExtras.voiceSupported();
	}

	public static void startRecording() {
		AeroExtras.voiceRecStart();
	}

	/** Stops recording; {@code send} = send it, otherwise throw it away. */
	public static void stopRecording(boolean send) {
		AeroExtras.voiceRecStop(!send);
	}

	public static boolean recording() {
		return AeroExtras.voiceRecState() == 1;
	}

	public static long recordingMillis() {
		return AeroExtras.voiceRecMillis();
	}

	private static long recordStartedAt;

	/** Call every frame while recording: when the recording is done, it's sent to the chat. */
	public static void pollRecording(String chat, Sent sent) {
		int st = AeroExtras.voiceRecState();
		if (st == 1) {
			recordStartedAt = AeroExtras.voiceRecMillis();
		} else if (st == 2) {
			byte[] b = AeroExtras.voiceRecBytes();
			if (b != null && b.length > 0) {
				if (b.length > 1536 * 1024) {
					sent.done(false, "That voice message is too long.");
					return;
				}
				send(chat, "voice", AeroExtras.voiceRecMime().split(";")[0], b, 0, 0, (int) recordStartedAt, sent);
			}
		} else if (st == 3) {
			AeroExtras.voiceRecStop(true);
			sent.done(false, "Aero Client can't use your microphone. Check the browser's permission.");
		}
	}
}
