package net.aeroclient.emote;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Emotes: short animations your player does (wave, clap, dance...). You see yours in F5, Photo Mode and replays
 * (they're recorded). People in your Aero party on the same server see them too: they go to the party chat as a
 * short line ("[Emote] wave Steve") that Aero Client plays and keeps out of the chat. Nobody else sees them.
 * Our own animations, made for Aero Client.
 */
public final class Emotes {

	public static final String[] NAMES = { "Wave", "Clap", "Dance", "Cheer", "Bow", "Point", "Facepalm", "Shrug" };
	/** How long each one lasts, in seconds. */
	private static final float[] LENGTH = { 2.2F, 2.4F, 4.0F, 2.2F, 2.0F, 2.0F, 2.2F, 1.6F };
	private static final String TAG = "[Emote] ";
	private static final Pattern FORMAT = Pattern.compile("^\\[Emote\\] ([a-z]{2,10}) ([A-Za-z0-9_]{1,16})$");

	/** Who's playing one: entity id to {emote (1 to 8), when it started (ms)}. */
	private static final Map<Integer, long[]> playing = new HashMap<>();
	/** The emote wheel's preview of you (drawn in the middle of the wheel). */
	private static int preview;
	private static long previewStart;
	private static boolean drawingPreview;
	/** The parts each model had before an emote moved them (they aren't all set again every frame). */
	private static final Map<ModelBiped, float[]> bases = new HashMap<>();
	private static final Set<ModelBiped> moved = new HashSet<>();
	private static long lastShared;
	/** True while the game draws just your arm in first person (no emote poses there). */
	public static boolean armOnly;

	private Emotes() {
	}

	public static float length(int emote) {
		return emote >= 1 && emote <= LENGTH.length ? LENGTH[emote - 1] : 0;
	}

	/** Starts an emote on this player (0 stops it). */
	public static void play(Entity e, int emote) {
		if (e == null) {
			return;
		}
		if (emote < 1 || emote > NAMES.length) {
			playing.remove(e.getEntityId());
		} else {
			playing.put(e.getEntityId(), new long[] { emote, System.currentTimeMillis() });
		}
	}

	/** A new world: nobody's playing one (the same entity numbers get used again for others). */
	public static void clear() {
		playing.clear();
	}

	/** The emote this entity is playing (1 to 8), or 0. */
	public static int emoteOf(Entity e) {
		long[] p = e == null ? null : playing.get(e.getEntityId());
		if (p == null) {
			return 0;
		}
		if (System.currentTimeMillis() - p[1] > (long) (LENGTH[(int) p[0] - 1] * 1000.0F)) {
			playing.remove(e.getEntityId());
			return 0;
		}
		return (int) p[0];
	}

	/** How long its emote has been playing, in ticks. */
	public static int ageTicks(Entity e) {
		long[] p = e == null ? null : playing.get(e.getEntityId());
		return p == null ? 0 : (int) ((System.currentTimeMillis() - p[1]) / 50L);
	}

	/** Replays: a ghost plays the emote it was recorded playing, this far in (ticks); 0 stops it. */
	public static void replayed(Entity e, int emote, float ageTicks) {
		if (emote <= 0 || emote > NAMES.length) {
			playing.remove(e.getEntityId());
			return;
		}
		long start = System.currentTimeMillis() - (long) (ageTicks * 50.0F);
		long[] p = playing.get(e.getEntityId());
		if (p != null && p[0] == emote) {
			p[1] = start;
		} else {
			playing.put(e.getEntityId(), new long[] { emote, start });
		}
	}

	/** The emote wheel: show this emote on you in its preview (0 for none). */
	public static void setPreview(int emote) {
		if (emote != preview) {
			preview = emote;
			previewStart = System.currentTimeMillis();
		}
	}

	public static void drawingPreview(boolean on) {
		drawingPreview = on;
	}

	// ---------------- the party ----------------

	/** Tells your party (if anyone else is around you) which emote you played. At most one every 1.5 seconds. */
	public static void share(int emote) {
		Minecraft mc = Minecraft.getMinecraft();
		long now = System.currentTimeMillis();
		if (mc.player == null || mc.world == null || !net.aeroclient.social.Party.inParty() || now - lastShared < 1500L
				|| mc.world.playerEntities.size() < 2 || emote < 1 || emote > NAMES.length) {
			return;
		}
		lastShared = now;
		net.aeroclient.social.Party.say(TAG + NAMES[emote - 1].toLowerCase() + " " + mc.player.getName(), null);
	}

	/** True if a party chat line is an emote (it's played on that player, and kept out of the chat). */
	public static boolean handle(String from, String text) {
		if (text == null || !text.startsWith(TAG)) {
			return false;
		}
		Matcher m = FORMAT.matcher(text.trim());
		if (!m.matches()) {
			return true; // (a broken one: still not for the chat)
		}
		Minecraft mc = Minecraft.getMinecraft();
		EmotesModule module = EmotesModule.get();
		if (mc.world == null || module == null || !module.showParty()) {
			return true;
		}
		int emote = 0;
		for (int i = 0; i < NAMES.length; i++) {
			if (NAMES[i].equalsIgnoreCase(m.group(1))) {
				emote = i + 1;
			}
		}
		if (emote == 0) {
			return true;
		}
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player && p.getName().equalsIgnoreCase(m.group(2))) {
				play(p, emote); // only someone in your world, near enough to see
				break;
			}
		}
		return true;
	}

	// ---------------- the animations ----------------

	private static float lerp(float from, float to, float a) {
		return from + (to - from) * a;
	}

	private static float smooth(float x) {
		x = Math.max(0.0F, Math.min(1.0F, x));
		return x * x * (3.0F - 2.0F * x);
	}

	/**
	 * Called by the player model after it posed itself for this frame (arms swinging as you walk, and so on): if this
	 * player is playing an emote, moves the arms, head and body for it.
	 */
	public static void pose(ModelBiped m, Entity e) {
		if (m == null) {
			return;
		}
		if (moved.remove(m)) { // put back what the last emote moved
			float[] b = bases.get(m);
			m.bipedRightArm.rotationPointY = b[0];
			m.bipedLeftArm.rotationPointY = b[1];
			m.bipedBody.rotationPointY = b[2];
			m.bipedBody.rotationPointZ = b[3];
			m.bipedHead.rotationPointZ = b[4];
			m.bipedBody.rotateAngleZ = b[5];
			m.bipedHead.rotateAngleZ = b[6];
		}
		if (e == null || armOnly || playing.isEmpty() && !drawingPreview) {
			return;
		}
		int emote;
		float t;
		long now = System.currentTimeMillis();
		if (drawingPreview && e == Minecraft.getMinecraft().player) {
			emote = preview;
			if (emote <= 0) {
				return;
			}
			t = ((now - previewStart) / 1000.0F) % (LENGTH[emote - 1] + 0.4F);
		} else {
			long[] p = playing.get(e.getEntityId());
			if (p == null) {
				return;
			}
			emote = (int) p[0];
			t = (now - p[1]) / 1000.0F;
			if (t > LENGTH[emote - 1] || t < 0) {
				return;
			}
		}
		float len = LENGTH[emote - 1];
		float a = smooth(t / 0.25F) * smooth((len - t) / 0.3F);
		if (a <= 0.0F) {
			return;
		}
		if (!bases.containsKey(m)) {
			bases.put(m, new float[] { m.bipedRightArm.rotationPointY, m.bipedLeftArm.rotationPointY, m.bipedBody.rotationPointY,
					m.bipedBody.rotationPointZ, m.bipedHead.rotationPointZ, m.bipedBody.rotateAngleZ, m.bipedHead.rotateAngleZ });
		}
		moved.add(m);
		float[] base = bases.get(m);
		ModelRenderer ra = m.bipedRightArm, la = m.bipedLeftArm, head = m.bipedHead, body = m.bipedBody;
		float pi = (float) Math.PI;
		switch (emote) {
		case 1: { // Wave: right arm up, waving side to side
			ra.rotateAngleX = lerp(ra.rotateAngleX, -0.2F, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, 0.0F, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 2.55F + (float) Math.sin(t * 11.0F) * 0.35F, a);
			head.rotateAngleZ = lerp(head.rotateAngleZ, -0.08F, a);
			break;
		}
		case 2: { // Clap: hands meet in front
			float c = 0.5F + 0.5F * (float) Math.sin(t * 14.0F);
			ra.rotateAngleX = lerp(ra.rotateAngleX, -1.35F, a);
			la.rotateAngleX = lerp(la.rotateAngleX, -1.35F, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, -(0.22F + 0.33F * c), a);
			la.rotateAngleY = lerp(la.rotateAngleY, 0.22F + 0.33F * c, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.0F, a);
			la.rotateAngleZ = lerp(la.rotateAngleZ, 0.0F, a);
			break;
		}
		case 3: { // Dance: sway, arms up one after the other, legs stepping
			float beat = (float) Math.sin(t * pi * 2.0F);
			body.rotateAngleY = lerp(body.rotateAngleY, beat * 0.35F, a);
			ra.rotationPointZ = (float) Math.sin(body.rotateAngleY) * 5.0F;
			ra.rotationPointX = -(float) Math.cos(body.rotateAngleY) * 5.0F;
			la.rotationPointZ = -(float) Math.sin(body.rotateAngleY) * 5.0F;
			la.rotationPointX = (float) Math.cos(body.rotateAngleY) * 5.0F;
			ra.rotateAngleX = lerp(ra.rotateAngleX, 0.0F, a);
			la.rotateAngleX = lerp(la.rotateAngleX, 0.0F, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, body.rotateAngleY, a);
			la.rotateAngleY = lerp(la.rotateAngleY, body.rotateAngleY, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.3F + 1.9F * Math.max(0.0F, beat), a);
			la.rotateAngleZ = lerp(la.rotateAngleZ, -(0.3F + 1.9F * Math.max(0.0F, -beat)), a);
			m.bipedRightLeg.rotateAngleX = lerp(m.bipedRightLeg.rotateAngleX, Math.max(0.0F, beat) * -0.5F, a);
			m.bipedLeftLeg.rotateAngleX = lerp(m.bipedLeftLeg.rotateAngleX, Math.max(0.0F, -beat) * -0.5F, a);
			head.rotateAngleX = lerp(head.rotateAngleX, (float) Math.sin(t * pi * 4.0F) * 0.15F, a);
			head.rotateAngleZ = lerp(head.rotateAngleZ, beat * 0.12F, a);
			break;
		}
		case 4: { // Cheer: both arms up, shaking
			float shake = (float) Math.sin(t * 18.0F) * 0.12F;
			ra.rotateAngleX = lerp(ra.rotateAngleX, -2.9F + shake, a);
			la.rotateAngleX = lerp(la.rotateAngleX, -2.9F - shake, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, 0.0F, a);
			la.rotateAngleY = lerp(la.rotateAngleY, 0.0F, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.3F, a);
			la.rotateAngleZ = lerp(la.rotateAngleZ, -0.3F, a);
			head.rotateAngleX = lerp(head.rotateAngleX, -0.35F, a);
			break;
		}
		case 5: { // Bow: bend forward from the hips, head down
			float bend = 0.62F * a;
			float drop = 12.0F * (1.0F - (float) Math.cos(bend)); // the neck goes down as you bend
			body.rotateAngleX = bend;
			body.rotationPointY = base[2] + drop;
			head.rotationPointY = drop;
			head.rotateAngleX = lerp(head.rotateAngleX, bend + 0.3F, a);
			head.rotateAngleY = lerp(head.rotateAngleY, 0.0F, a);
			ra.rotationPointY = base[0] * (float) Math.cos(bend) + drop;
			la.rotationPointY = base[1] * (float) Math.cos(bend) + drop;
			ra.rotationPointZ = base[0] * (float) Math.sin(bend);
			la.rotationPointZ = base[1] * (float) Math.sin(bend);
			ra.rotateAngleX = lerp(ra.rotateAngleX, bend * 0.8F, a);
			la.rotateAngleX = lerp(la.rotateAngleX, bend * 0.8F, a);
			m.bipedRightLeg.rotationPointZ = 12.0F * (float) Math.sin(bend);
			m.bipedLeftLeg.rotationPointZ = 12.0F * (float) Math.sin(bend);
			m.bipedRightLeg.rotationPointY = 12.0F;
			m.bipedLeftLeg.rotationPointY = 12.0F;
			break;
		}
		case 6: { // Point: right arm out where they're looking
			float jab = t < 0.35F ? (float) Math.sin(t / 0.35F * pi) * 0.15F : 0.0F;
			ra.rotateAngleX = lerp(ra.rotateAngleX, -pi / 2.0F + head.rotateAngleX - jab, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, head.rotateAngleY - 0.1F, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.0F, a);
			break;
		}
		case 7: { // Facepalm: hand to the face, head down, shaking
			ra.rotateAngleX = lerp(ra.rotateAngleX, -2.1F, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, -0.7F, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.0F, a);
			head.rotateAngleX = lerp(head.rotateAngleX, 0.35F, a);
			head.rotateAngleY = lerp(head.rotateAngleY, 0.0F, a) + (float) Math.sin(t * 9.0F) * 0.12F * a;
			break;
		}
		case 8: { // Shrug: shoulders up, arms out
			float up = (float) Math.sin(Math.min(1.0F, t / (len * 0.8F)) * pi) * a;
			ra.rotationPointY = base[0] - 1.6F * up;
			la.rotationPointY = base[1] - 1.6F * up;
			ra.rotateAngleX = lerp(ra.rotateAngleX, -0.35F, a);
			la.rotateAngleX = lerp(la.rotateAngleX, -0.35F, a);
			ra.rotateAngleY = lerp(ra.rotateAngleY, 0.35F, a);
			la.rotateAngleY = lerp(la.rotateAngleY, -0.35F, a);
			ra.rotateAngleZ = lerp(ra.rotateAngleZ, 0.6F, a);
			la.rotateAngleZ = lerp(la.rotateAngleZ, -0.6F, a);
			head.rotateAngleZ = lerp(head.rotateAngleZ, 0.18F, a);
			break;
		}
		default:
			break;
		}
	}
}
