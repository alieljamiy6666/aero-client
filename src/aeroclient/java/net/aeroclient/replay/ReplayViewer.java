package net.aeroclient.replay;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.aeroclient.photo.PhotoMode;
import net.aeroclient.replay.Replay.Actor;
import net.aeroclient.replay.Replay.BlockChange;
import net.aeroclient.replay.Replay.State;
import net.aeroclient.world.HostWorld;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * Plays a recording in the world it was recorded in: copies ("ghosts") of you, other players and mobs move the way
 * they did, and changed blocks go back to how they were, then change again as it plays. While watching, the real
 * players and mobs are hidden. The camera can follow you (first person), circle around you, or (only in your own
 * worlds) fly freely; it's never free on servers, so it can't be used to look around them. Everything goes back
 * the way it is when you stop watching.
 */
public final class ReplayViewer {

	public static final int CAM_YOU = 0, CAM_AROUND = 1, CAM_FREE = 2;
	public static final String[] CAM_NAMES = { "You", "Around You", "Free" };
	private static final int GHOST_IDS = -1000000;

	private static Replay replay;
	private static double time;
	private static boolean playing;
	private static float speed = 1.0F;
	private static int camMode;
	private static long lastFrame;
	private static final Map<Integer, Entity> ghosts = new HashMap<>();
	private static final Set<Entity> shown = new HashSet<>();
	private static final Map<Integer, float[]> limbs = new HashMap<>(); // actor -> walked distance per tick, summed
	private static final Map<BlockPos, IBlockState> live = new HashMap<>();
	private static int applied; // how many block changes are on now
	private static EntityOtherPlayerMP camera;
	private static double camX, camY, camZ;
	private static float camYaw, camPitch;
	private static int oldView;
	private static boolean oldHideGui;
	private static int lastTickSeen = -1;
	/** Replay Editor: true while the camera follows its keyframes. */
	private static boolean pathDriving;
	/** Who the camera follows (You and Around You): an actor's id, or -1 for you. Others only in your own worlds. */
	private static int follow = -1;

	private ReplayViewer() {
	}

	public static boolean active() {
		return replay != null;
	}

	public static Replay replay() {
		return replay;
	}

	/** True if the free camera may be used here (your own worlds only). */
	public static boolean freeAllowed() {
		return HostWorld.inOwnWorld();
	}

	/** Why a recording can't be watched here right now, or null. */
	public static String whyNot(Replay r) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return "Join the world it was recorded in.";
		}
		if (r == null || r.length() < 2) {
			return "Nothing was recorded yet.";
		}
		if (!(r.placeKey + "/" + r.dimension).equals(ReplayRecorder.placeKeyNow())) {
			return "It was recorded in " + r.place + (r.dimension == -1 ? " (the Nether)" : r.dimension == 1 ? " (the End)" : "")
					+ ". Watch it there.";
		}
		State first = r.self() == null ? null : r.stateOf(0, r.self().id);
		if (first != null && !mc.world.isBlockLoaded(new BlockPos(first.x, 64, first.z))) {
			return "Go back near where it was recorded (" + (int) first.x + ", " + (int) first.z + ") to watch it.";
		}
		return null;
	}

	public static void start(Replay r) {
		Minecraft mc = Minecraft.getMinecraft();
		if (replay != null || whyNot(r) != null) {
			return;
		}
		replay = r;
		time = 0;
		playing = true;
		pathDriving = false;
		follow = -1;
		speed = 1.0F;
		applied = 0;
		lastTickSeen = -1;
		oldView = mc.gameSettings.thirdPersonView;
		oldHideGui = mc.gameSettings.hideGUI;
		// the world as it is now, to put back when watching ends
		live.clear();
		for (BlockChange b : r.blocks) {
			BlockPos p = new BlockPos(b.x, b.y, b.z);
			if (!live.containsKey(p)) {
				live.put(p, mc.world.getBlockState(p));
			}
		}
		// blocks back to how they were when the recording began (newest change first)
		for (int i = r.blocks.size() - 1; i >= 0; i--) {
			BlockChange b = r.blocks.get(i);
			setBlock(b.x, b.y, b.z, b.before);
		}
		// the ghosts
		ghosts.clear();
		limbs.clear();
		for (Actor a : r.actors) {
			Entity e = makeGhost(mc, a);
			State first = null;
			for (int t = 0; t < r.length() && first == null; t++) {
				first = r.stateOf(t, a.id);
			}
			if (e != null && first != null) {
				// where it first shows up, so it lands in a loaded part of the world
				e.setPositionAndRotation(first.x, first.y, first.z, first.yaw, first.pitch);
				e.prevPosX = e.lastTickPosX = first.x;
				e.prevPosY = e.lastTickPosY = first.y;
				e.prevPosZ = e.lastTickPosZ = first.z;
				ghosts.put(a.id, e);
				mc.world.addEntityToWorld(GHOST_IDS - a.id, e);
				limbs.put(a.id, walked(r, a.id));
			}
		}
		camera = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
		camX = mc.player.posX;
		camY = mc.player.posY + 1.6;
		camZ = mc.player.posZ;
		camYaw = mc.player.rotationYaw;
		camPitch = mc.player.rotationPitch;
		setCamera(CAM_YOU);
		net.aeroclient.replay.editor.ReplayEditor.begin(r);
		net.aeroclient.AeroClient.LOGGER.info("Replay: watching " + r.length() / 20 + " s, " + r.actors.size() + " in it, "
				+ r.blocks.size() + " block changes");
	}

	private static Entity makeGhost(Minecraft mc, Actor a) {
		try {
			if (a.kind == 0) {
				GameProfile profile = a.self ? mc.player.getGameProfile() : null;
				if (profile == null && mc.getConnection() != null) {
					NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(a.name);
					if (info != null) {
						profile = info.getGameProfile();
					}
				}
				if (profile == null) {
					profile = new GameProfile(net.lax1dude.eaglercraft.EaglercraftUUID.nameUUIDFromBytes(
							("OfflinePlayer:" + a.name).getBytes(java.nio.charset.StandardCharsets.UTF_8)), a.name);
				}
				return new EntityOtherPlayerMP(mc.world, profile);
			}
			return EntityList.createEntityByIDFromName(new ResourceLocation(a.name), mc.world);
		} catch (Throwable t) {
			return null;
		}
	}

	/** For each tick, how far the actor has walked so far (for the walking animation). */
	private static float[] walked(Replay r, int actor) {
		float[] out = new float[r.length()];
		float sum = 0;
		State prev = null;
		for (int t = 0; t < r.length(); t++) {
			State s = r.stateOf(t, actor);
			if (s != null && prev != null) {
				double dx = s.x - prev.x, dz = s.z - prev.z;
				sum += Math.min(1.0F, (float) Math.sqrt(dx * dx + dz * dz) * 4.0F);
			}
			out[t] = sum;
			prev = s;
		}
		return out;
	}

	private static boolean ownChange;

	private static void setBlock(int x, int y, int z, int state) {
		Minecraft mc = Minecraft.getMinecraft();
		ownChange = true;
		try {
			mc.world.setBlockState(new BlockPos(x, y, z), Block.getStateById(state), 2);
		} finally {
			ownChange = false;
		}
	}

	/** A block the world itself changed while watching (a server, say): that's what to put back at the end. */
	static void liveChanged(BlockPos pos, IBlockState after) {
		if (replay != null && !ownChange) {
			live.put(pos, after);
		}
	}

	public static void setCamera(int mode) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mode == CAM_FREE && !freeAllowed()) {
			mode = CAM_AROUND;
		}
		if (camMode == CAM_AROUND && mode != CAM_AROUND) {
			PhotoMode.stop();
		}
		camMode = mode;
		pathDriving = false;
		Entity self = followed();
		mc.gameSettings.hideGUI = true;
		switch (mode) {
		case CAM_AROUND:
			mc.setRenderViewEntity(self != null ? self : mc.player);
			PhotoMode.start();
			break;
		case CAM_FREE:
			mc.gameSettings.thirdPersonView = 0;
			mc.setRenderViewEntity(camera);
			break;
		default:
			mc.gameSettings.thirdPersonView = 0;
			mc.setRenderViewEntity(self != null ? self : mc.player);
			break;
		}
	}

	public static int camera() {
		return camMode;
	}

	/** The ghost the camera follows (you, unless another was picked in your own world), or your player. */
	private static Entity followed() {
		Minecraft mc = Minecraft.getMinecraft();
		Entity e = null;
		if (replay != null) {
			if (follow >= 0 && freeAllowed()) {
				e = ghosts.get(follow);
			}
			if (e == null && replay.self() != null) {
				e = ghosts.get(replay.self().id);
			}
		}
		return e != null ? e : mc.player;
	}

	/** Replay Editor, Player List: follow this actor (your own worlds only; -1 = you). */
	public static void setFollow(int actor) {
		follow = actor >= 0 && freeAllowed() ? actor : -1;
		if (replay != null && camMode != CAM_FREE) {
			setCamera(camMode);
		}
	}

	public static int follow() {
		return follow;
	}

	public static boolean pathDriving() {
		return pathDriving;
	}

	/**
	 * Replay Editor: puts the camera where its keyframes say (x, y, z, yaw, pitch), or gives it back to the normal
	 * camera (null). On servers the camera can't go more than 8 blocks from you or through walls, like Photo Mode.
	 */
	public static void drivePath(double[] pose) {
		Minecraft mc = Minecraft.getMinecraft();
		if (replay == null) {
			return;
		}
		if (pose == null) {
			if (pathDriving) {
				setCamera(camMode); // back to the camera you picked
			}
			return;
		}
		if (!pathDriving) {
			if (camMode == CAM_AROUND) {
				PhotoMode.stop();
			}
			pathDriving = true;
			mc.gameSettings.hideGUI = true;
			mc.gameSettings.thirdPersonView = 0;
			mc.setRenderViewEntity(camera);
		}
		double x = pose[0], y = pose[1], z = pose[2];
		if (!freeAllowed()) {
			Entity self = followed();
			net.minecraft.util.math.Vec3d eye = new net.minecraft.util.math.Vec3d(self.posX, self.posY + self.getEyeHeight(), self.posZ);
			net.minecraft.util.math.Vec3d p = new net.minecraft.util.math.Vec3d(x, y, z);
			net.minecraft.util.math.Vec3d d = p.subtract(eye);
			double len = d.lengthVector();
			if (len > PhotoMode.MAX_DISTANCE) {
				p = eye.add(d.scale(PhotoMode.MAX_DISTANCE / len));
			}
			net.minecraft.util.math.RayTraceResult hit = mc.world.rayTraceBlocks(eye, p);
			if (hit != null && hit.hitVec != null) {
				net.minecraft.util.math.Vec3d back = hit.hitVec.subtract(eye);
				double l2 = back.lengthVector();
				p = l2 > 0.3D ? eye.add(back.scale((l2 - 0.3D) / l2)) : eye;
			}
			x = p.xCoord;
			y = p.yCoord;
			z = p.zCoord;
		}
		camX = x;
		camY = y;
		camZ = z;
		camYaw = (float) pose[3];
		camPitch = MathHelper.clamp((float) pose[4], -90.0F, 90.0F);
	}

	/** What the camera shows right now, as x, y, z (the eye), yaw, pitch, roll: for a new camera keyframe. */
	public static double[] currentPose() {
		Minecraft mc = Minecraft.getMinecraft();
		if (camMode == CAM_FREE || pathDriving) {
			return new double[] { camX, camY, camZ, camYaw, camPitch, 0 };
		}
		Entity e = followed();
		double ex = e.posX, ey = e.posY + e.getEyeHeight(), ez = e.posZ;
		if (camMode == CAM_AROUND) {
			float yaw = PhotoMode.yaw(), pitch = PhotoMode.pitch();
			double lx = -MathHelper.sin(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
			double ly = -MathHelper.sin(pitch * 0.017453292F);
			double lz = MathHelper.cos(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
			double d = PhotoMode.distance();
			net.minecraft.util.math.RayTraceResult hit = mc.world.rayTraceBlocks(new net.minecraft.util.math.Vec3d(ex, ey, ez),
					new net.minecraft.util.math.Vec3d(ex - lx * d, ey - ly * d, ez - lz * d));
			if (hit != null && hit.hitVec != null) {
				d = Math.max(0.3D, hit.hitVec.distanceTo(new net.minecraft.util.math.Vec3d(ex, ey, ez)) - 0.2D);
			}
			return new double[] { ex - lx * d, ey - ly * d, ez - lz * d, yaw, pitch, 0 };
		}
		return new double[] { ex, ey, ez, e.rotationYaw, e.rotationPitch, 0 };
	}

	/** The free camera jumps to this pose (your own worlds only). */
	public static void setFreePose(double[] pose) {
		if (!freeAllowed()) {
			return;
		}
		camX = pose[0];
		camY = pose[1];
		camZ = pose[2];
		camYaw = (float) pose[3];
		camPitch = (float) pose[4];
	}

	/** Every actor in the replay that has a ghost: id, name, and whether it's a player. */
	public static java.util.List<Replay.Actor> actors() {
		java.util.List<Replay.Actor> out = new java.util.ArrayList<>();
		if (replay != null) {
			for (Replay.Actor a : replay.actors) {
				if (ghosts.containsKey(a.id)) {
					out.add(a);
				}
			}
		}
		return out;
	}

	public static void stop() {
		Minecraft mc = Minecraft.getMinecraft();
		if (replay == null) {
			return;
		}
		net.aeroclient.replay.editor.ReplayEditor.end(); // (puts the time and weather back)
		if (camMode == CAM_AROUND && !pathDriving) {
			PhotoMode.stop();
		}
		pathDriving = false;
		for (Map.Entry<Integer, Entity> g : ghosts.entrySet()) {
			mc.world.removeEntityFromWorld(GHOST_IDS - g.getKey());
		}
		ghosts.clear();
		shown.clear();
		ownChange = true;
		for (Map.Entry<BlockPos, IBlockState> e : live.entrySet()) { // the world as it is (before watching, or newer)
			mc.world.setBlockState(e.getKey(), e.getValue(), 2);
		}
		ownChange = false;
		live.clear();
		mc.setRenderViewEntity(mc.player);
		mc.gameSettings.thirdPersonView = oldView;
		mc.gameSettings.hideGUI = oldHideGui;
		replay = null;
		camera = null;
	}

	// ---------------- playing ----------------

	public static boolean playing() {
		return playing;
	}

	public static void setPlaying(boolean p) {
		playing = p;
		if (p && time >= replay.length() - 1) {
			seek(0);
		}
	}

	public static float speed() {
		return speed;
	}

	public static void setSpeed(float s) {
		speed = s;
	}

	/** The time in ticks (20 a second). */
	public static double time() {
		return time;
	}

	public static void seek(double t) {
		time = Math.max(0, Math.min(replay.length() - 1, t));
		lastTickSeen = (int) time - 1;
		applyBlocks();
	}

	private static void applyBlocks() {
		List<BlockChange> bl = replay.blocks;
		int t = (int) time;
		while (applied < bl.size() && bl.get(applied).tick <= t) {
			BlockChange b = bl.get(applied++);
			setBlock(b.x, b.y, b.z, b.after);
		}
		while (applied > 0 && bl.get(applied - 1).tick > t) {
			BlockChange b = bl.get(--applied);
			setBlock(b.x, b.y, b.z, b.before);
		}
	}

	/** For the self-test: where the camera's entity is. */
	public static String debug() {
		Minecraft mc = Minecraft.getMinecraft();
		Entity v = mc.getRenderViewEntity();
		return v == null ? "none" : v.getClass().getSimpleName() + " at " + (int) v.posX + ", " + v.posY + ", " + (int) v.posZ
				+ " last " + v.lastTickPosY + " prev " + v.prevPosY + " player " + mc.player.posY + " in world " + mc.world.loadedEntityList.contains(v);
	}

	/** True for a replay ghost (they don't push or get pushed). */
	public static boolean isGhost(Entity e) {
		return replay != null && ghosts.containsValue(e);
	}

	/** True for entities hidden while watching: the real ones, and ghosts not in the recording at this moment. */
	public static boolean hidden(Entity e) {
		return replay != null && !shown.contains(e);
	}

	/** Every frame: moves time on and puts every ghost where it was. */
	public static void frame() {
		if (replay == null) {
			lastFrame = 0;
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) { // left the world while watching: just put the view back
			net.aeroclient.replay.editor.ReplayEditor.forget();
			pathDriving = false;
			replay = null;
			ghosts.clear();
			shown.clear();
			live.clear();
			if (camMode == CAM_AROUND) {
				PhotoMode.stop();
			}
			mc.gameSettings.thirdPersonView = oldView;
			mc.gameSettings.hideGUI = oldHideGui;
			camera = null;
			return;
		}
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0 : Math.min(0.1F, (now - lastFrame) / 1000.0F);
		lastFrame = now;
		if (playing) {
			time += dt * 20.0F * speed;
			if (time >= replay.length() - 1) {
				time = replay.length() - 1;
				playing = false;
			}
			applyBlocks();
		}
		net.aeroclient.replay.editor.ReplayEditor.frame(); // keyframes: speed, time of day, the camera path
		int t0 = (int) time, t1 = Math.min(replay.length() - 1, t0 + 1);
		float f = (float) (time - t0);
		shown.clear();
		for (Map.Entry<Integer, Entity> g : ghosts.entrySet()) {
			State a = replay.stateOf(t0, g.getKey()), b = replay.stateOf(t1, g.getKey());
			Entity e = g.getValue();
			if (a == null || net.aeroclient.replay.editor.ReplayEditor.actorHidden(g.getKey())) {
				continue; // not around at this moment, or hidden in the Player List
			}
			if (b == null) {
				b = a;
			}
			place(e, a, b, f, g.getKey(), t0, t1);
			rechunk(mc, e);
			shown.add(e);
		}
		lastTickSeen = t0;
		if ((camMode == CAM_FREE || pathDriving) && camera != null) {
			camera.prevPosX = camera.posX = camX;
			camera.prevPosY = camera.posY = camY - camera.getEyeHeight();
			camera.prevPosZ = camera.posZ = camZ;
			camera.prevRotationYaw = camera.rotationYaw = camYaw;
			camera.prevRotationPitch = camera.rotationPitch = camPitch;
			camera.prevRotationYawHead = camera.rotationYawHead = camYaw;
			camera.lastTickPosX = camX;
			camera.lastTickPosY = camera.posY;
			camera.lastTickPosZ = camZ;
		}
	}

	/**
	 * The world draws entities by the part of the world (chunk) they're listed in, and only moves them to another
	 * when they tick (which a paused world doesn't do), so a ghost that walked into another chunk is moved here.
	 */
	private static void rechunk(Minecraft mc, Entity e) {
		int cx = MathHelper.floor(e.posX / 16.0D), cy = MathHelper.floor(e.posY / 16.0D), cz = MathHelper.floor(e.posZ / 16.0D);
		if (e.addedToChunk && e.chunkCoordX == cx && e.chunkCoordY == cy && e.chunkCoordZ == cz) {
			return;
		}
		if (e.addedToChunk) {
			net.minecraft.world.chunk.Chunk old = mc.world.getChunkFromChunkCoordsIfLoaded(e.chunkCoordX, e.chunkCoordZ);
			if (old != null) {
				old.removeEntityAtIndex(e, e.chunkCoordY);
			}
			e.addedToChunk = false;
		}
		net.minecraft.world.chunk.Chunk now = mc.world.getChunkFromChunkCoordsIfLoaded(cx, cz);
		if (now != null) {
			now.addEntity(e);
			e.addedToChunk = true;
		}
	}

	/** The latest tick (up to {@code within} ticks back) where this actor's flag started, or -1. */
	private static int lastFlag(int actor, int t, int flag, int within) {
		for (int k = t; k >= 0 && k > t - within; k--) {
			State s = replay.stateOf(k, actor), prev = k > 0 ? replay.stateOf(k - 1, actor) : null;
			if (s != null && (s.flags & flag) != 0 && (flag == 2 || prev == null || (prev.flags & flag) == 0)) {
				return k;
			}
		}
		return -1;
	}

	private static float lerpAngle(float a, float b, float f) {
		return a + MathHelper.wrapDegrees(b - a) * f;
	}

	private static void place(Entity e, State a, State b, float f, int actor, int t0, int t1) {
		double x = a.x + (b.x - a.x) * f, y = a.y + (b.y - a.y) * f, z = a.z + (b.z - a.z) * f;
		e.prevPosX = e.posX = e.lastTickPosX = x;
		e.prevPosY = e.posY = e.lastTickPosY = y;
		e.prevPosZ = e.posZ = e.lastTickPosZ = z;
		e.setPosition(x, y, z);
		float yaw = lerpAngle(a.yaw, b.yaw, f), pitch = a.pitch + (b.pitch - a.pitch) * f;
		e.prevRotationYaw = e.rotationYaw = yaw;
		e.prevRotationPitch = e.rotationPitch = pitch;
		e.setSneaking((a.flags & 1) != 0);
		e.setSprinting((a.flags & 16) != 0);
		if (e instanceof EntityLivingBase) {
			EntityLivingBase l = (EntityLivingBase) e;
			float head = lerpAngle(a.headYaw, b.headYaw, f);
			l.prevRotationYawHead = l.rotationYawHead = head;
			// the body turns toward where you walk or look, like in game
			l.prevRenderYawOffset = l.renderYawOffset = (e instanceof EntityOtherPlayerMP) ? lerpAngle(a.yaw, b.yaw, f) : yaw;
			float[] w = limbs.get(actor);
			if (w != null && t0 < w.length) {
				float s0 = w[t0], s1 = w[Math.min(w.length - 1, t1)];
				l.limbSwing = s0 + (s1 - s0) * f;
				float amount = Math.min(1.0F, (s1 - s0));
				l.prevLimbSwingAmount = l.limbSwingAmount = amount;
			}
			// arm swings and the red hurt flash, worked out from the recording (so they look right paused or seeking)
			int swingAt = lastFlag(actor, t0, 2, 6), hurtAt = lastFlag(actor, t0, 4, 10);
			if (swingAt >= 0) {
				float p = Math.min(1.0F, (t0 - swingAt + f) / 6.0F);
				l.prevSwingProgress = l.swingProgress = p;
				l.isSwingInProgress = p < 1.0F;
			} else {
				l.prevSwingProgress = l.swingProgress = 0.0F;
				l.isSwingInProgress = false;
			}
			l.maxHurtTime = 10;
			l.hurtTime = hurtAt >= 0 ? Math.max(0, 10 - (t0 - hurtAt)) : 0;
			if (t0 != lastTickSeen) { // things that change once, when this tick is reached
				Item item = a.item == 0 ? null : Item.getItemById(a.item);
				ItemStack now = l.getHeldItemMainhand();
				if (item == null && !now.func_190926_b()) {
					l.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
				} else if (item != null && (now.func_190926_b() || now.getItem() != item || now.getMetadata() != a.itemMeta)) {
					l.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(item, 1, a.itemMeta));
				}
			}
		}
	}

	// ---------------- the free camera ----------------

	/** Moves the free camera: forward/back, left/right, up/down, in blocks. */
	public static void moveCamera(float forward, float strafe, float up) {
		double rad = Math.toRadians(camYaw);
		double sin = Math.sin(rad), cos = Math.cos(rad);
		double nx = camX + (-sin * forward + cos * strafe), nz = camZ + (cos * forward + sin * strafe), ny = camY + up;
		Minecraft mc = Minecraft.getMinecraft();
		// it stays where the world is loaded, near where things happened
		if (mc.world.isBlockLoaded(new BlockPos(nx, 64, nz))) {
			camX = nx;
			camZ = nz;
		}
		camY = Math.max(-10, Math.min(300, ny));
	}

	public static void turnCamera(float dYaw, float dPitch) {
		camYaw = MathHelper.wrapDegrees(camYaw + dYaw);
		camPitch = MathHelper.clamp(camPitch + dPitch, -90.0F, 90.0F);
	}
}
