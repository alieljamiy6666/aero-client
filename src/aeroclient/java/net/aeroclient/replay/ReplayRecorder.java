package net.aeroclient.replay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.aeroclient.replay.Replay.Actor;
import net.aeroclient.replay.Replay.BlockChange;
import net.aeroclient.replay.Replay.State;
import net.aeroclient.world.HostWorld;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Records what happens around you: always the last 30 seconds (Instant Replay), and longer recordings when you
 * start one (up to 5 minutes). Only you, other players and mobs within 32 blocks, and block changes; never chat,
 * never anything far away.
 */
public final class ReplayRecorder {

	public static final int INSTANT_TICKS = 600, MAX_TICKS = 6000, RANGE = 32, MAX_ACTORS = 40;

	private static final Deque<State[]> instant = new ArrayDeque<>();
	private static final Deque<int[]> instantBlocks = new ArrayDeque<>(); // {tick, x, y, z, before, after}
	private static final Map<Integer, Actor> actors = new HashMap<>();
	private static final List<Actor> actorList = new ArrayList<>();
	private static int nextActor = 1, tick;
	private static World world;
	private static boolean instantOn = true;
	private static Replay recording;
	private static int recordingStart;

	private ReplayRecorder() {
	}

	public static void setInstant(boolean on) {
		instantOn = on;
		if (!on) {
			instant.clear();
			instantBlocks.clear();
		}
	}

	public static boolean recording() {
		return recording != null;
	}

	/** Seconds recorded so far (the long recording). */
	public static int recordingSeconds() {
		return recording == null ? 0 : recording.length() / 20;
	}

	/** Seconds in the Instant Replay buffer. */
	public static int instantSeconds() {
		return instant.size() / 20;
	}

	private static void reset(World w) {
		world = w;
		instant.clear();
		instantBlocks.clear();
		actors.clear();
		actorList.clear();
		nextActor = 1;
		tick = 0;
		if (recording != null) {
			stop(); // the world changed: keep what was recorded
		}
	}

	/** Every tick, after the world moved (called by the Replay module). */
	public static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			if (world != null) {
				reset(null);
			}
			return;
		}
		if (mc.world != world) {
			reset(mc.world);
		}
		if (ReplayViewer.active() || (!instantOn && recording == null)) {
			return;
		}
		if (mc.player.ticksExisted < 40) {
			return; // just joined: the world hasn't said where you are yet (you'd be at the spawn for a moment)
		}
		State[] states = snapshot(mc);
		tick++;
		if (instantOn) {
			instant.addLast(states);
			while (instant.size() > INSTANT_TICKS) {
				instant.removeFirst();
			}
			int oldest = tick - instant.size();
			while (!instantBlocks.isEmpty() && instantBlocks.peekFirst()[0] < oldest) {
				instantBlocks.removeFirst();
			}
		}
		if (recording != null) {
			recording.ticks.add(states);
			if (recording.length() >= MAX_TICKS) {
				Replays.saveRecording(stop());
			}
		}
	}

	private static Actor actorFor(Entity e, boolean self) {
		Actor a = actors.get(e.getEntityId());
		if (a == null) {
			String name;
			byte kind;
			if (e instanceof EntityPlayer) {
				kind = 0;
				name = e.getName();
			} else {
				kind = 1;
				ResourceLocation key = EntityList.func_191301_a(e);
				if (key == null) {
					return null;
				}
				name = key.toString();
			}
			a = new Actor(nextActor++, kind, name, self);
			actors.put(e.getEntityId(), a);
			actorList.add(a);
			if (recording != null && recording.actor(a.id) == null) {
				recording.actors.add(a);
			}
		}
		return a;
	}

	private static State[] snapshot(Minecraft mc) {
		List<State> out = new ArrayList<>();
		add(out, mc.player, true);
		for (Entity e : mc.world.loadedEntityList) {
			if (out.size() >= MAX_ACTORS) {
				break;
			}
			if (e == mc.player || e.isDead || !(e instanceof EntityPlayer || e instanceof EntityLiving)
					|| e.getDistanceSqToEntity(mc.player) > RANGE * RANGE || e.isInvisible()) {
				continue;
			}
			add(out, e, false);
		}
		return out.toArray(new State[0]);
	}

	private static void add(List<State> out, Entity e, boolean self) {
		Actor a = actorFor(e, self);
		if (a == null) {
			return;
		}
		State s = new State();
		s.actor = a.id;
		s.x = e.posX;
		s.y = e.posY;
		s.z = e.posZ;
		s.yaw = e.rotationYaw;
		s.pitch = e.rotationPitch;
		s.headYaw = e.getRotationYawHead();
		int f = 0;
		if (e.isSneaking()) {
			f |= 1;
		}
		if (e instanceof EntityLivingBase) {
			EntityLivingBase l = (EntityLivingBase) e;
			if (l.isSwingInProgress && l.swingProgressInt == 0) {
				f |= 2;
			}
			if (l.hurtTime > 0) {
				f |= 4;
			}
			ItemStack held = l.getHeldItemMainhand();
			if (!held.func_190926_b()) {
				s.item = (short) Item.getIdFromItem(held.getItem());
				s.itemMeta = (short) held.getMetadata();
			}
			ItemStack off = l.getHeldItemOffhand();
			if (!off.func_190926_b()) {
				s.offItem = (short) Item.getIdFromItem(off.getItem());
				s.offMeta = (short) off.getMetadata();
			}
			// the armor they wear (everyone can see it anyway)
			short[] armor = null;
			for (int k = 0; k < 4; k++) {
				ItemStack worn = l.getItemStackFromSlot(ARMOR_SLOTS[k]);
				if (!worn.func_190926_b()) {
					if (armor == null) {
						armor = new short[4];
					}
					armor[k] = (short) Item.getIdFromItem(worn.getItem());
				}
			}
			s.armor = armor;
		}
		int emote = net.aeroclient.emote.Emotes.emoteOf(e);
		if (emote > 0) {
			s.emote = (byte) emote;
			s.emoteAge = (short) Math.min(Short.MAX_VALUE, net.aeroclient.emote.Emotes.ageTicks(e));
		}
		if (self && e instanceof EntityPlayer) {
			s.hud = hudOf((EntityPlayer) e);
		}
		if (e.onGround) {
			f |= 8;
		}
		if (e.isSprinting()) {
			f |= 16;
		}
		if (e.isBurning()) {
			f |= 32;
		}
		s.flags = f;
		out.add(s);
	}

	private static final net.minecraft.inventory.EntityEquipmentSlot[] ARMOR_SLOTS = { net.minecraft.inventory.EntityEquipmentSlot.HEAD,
			net.minecraft.inventory.EntityEquipmentSlot.CHEST, net.minecraft.inventory.EntityEquipmentSlot.LEGS,
			net.minecraft.inventory.EntityEquipmentSlot.FEET };
	private static Replay.Hud lastHud;

	/** Your hotbar and bars this tick (the same object as last tick if nothing changed, to save memory). */
	private static Replay.Hud hudOf(EntityPlayer p) {
		Replay.Hud h = new Replay.Hud();
		for (int i = 0; i < 9; i++) {
			ItemStack st = p.inventory.getStackInSlot(i);
			if (!st.func_190926_b()) {
				h.items[i] = (short) Item.getIdFromItem(st.getItem());
				h.metas[i] = (short) st.getMetadata();
				h.counts[i] = (byte) Math.min(127, st.func_190916_E());
				if (st.hasEffect()) {
					h.glint |= 1 << i;
				}
			}
		}
		h.slot = (byte) p.inventory.currentItem;
		h.health = p.getHealth();
		h.maxHealth = p.getMaxHealth();
		h.absorption = p.getAbsorptionAmount();
		h.food = (byte) p.getFoodStats().getFoodLevel();
		h.armor = (byte) p.getTotalArmorValue();
		h.level = (short) p.experienceLevel;
		h.xp = p.experience;
		h.creative = p.capabilities.isCreativeMode || p.isSpectator();
		if (h.same(lastHud)) {
			return lastHud;
		}
		lastHud = h;
		return h;
	}

	/** Called by the game when a block changes in the world you see. */
	public static void blockChanged(BlockPos pos, IBlockState before, IBlockState after) {
		if (ReplayViewer.active()) {
			ReplayViewer.liveChanged(pos, after);
			return;
		}
		if (world == null || before == after) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player != null && mc.player.getDistanceSq(pos) > 64 * 64) {
			return;
		}
		int b = Block.getStateId(before), a = Block.getStateId(after);
		if (instantOn) {
			instantBlocks.addLast(new int[] { tick, pos.getX(), pos.getY(), pos.getZ(), b, a });
			while (instantBlocks.size() > 20000) {
				instantBlocks.removeFirst();
			}
		}
		if (recording != null && recording.blocks.size() < 100000) {
			recording.blocks.add(new BlockChange(tick - recordingStart, pos.getX(), pos.getY(), pos.getZ(), b, a));
		}
	}

	private static void describe(Replay r) {
		Minecraft mc = Minecraft.getMinecraft();
		r.recordedAt = System.currentTimeMillis();
		r.dimension = mc.player.dimension;
		if (HostWorld.inFriendsWorld()) {
			r.place = "A friend's world";
			r.placeKey = "friend";
		} else if (mc.isIntegratedServerRunning()) {
			String n = HostWorld.loadedWorldName;
			r.place = n == null || n.isEmpty() ? "Singleplayer" : n;
			r.placeKey = "sp:" + r.place;
		} else {
			String name = mc.getCurrentServerData() != null ? mc.getCurrentServerData().serverName : null;
			r.place = name == null || name.isEmpty() ? "A server" : name; // its name in your list, never its address
			String ip = mc.getCurrentServerData() != null ? mc.getCurrentServerData().serverIP : "";
			r.placeKey = "mp:" + Integer.toHexString((ip == null ? "" : ip.toLowerCase()).hashCode());
		}
	}

	/** Where you are now, as a recording's placeKey (to find replays you can watch here). */
	public static String placeKeyNow() {
		Replay r = new Replay();
		if (Minecraft.getMinecraft().player == null) {
			return "";
		}
		describe(r);
		return r.placeKey + "/" + r.dimension;
	}

	/** The last 30 seconds as a recording, or null if there's nothing yet. */
	public static Replay instantReplay() {
		if (instant.isEmpty()) {
			return null;
		}
		Replay r = new Replay();
		describe(r);
		int start = tick - instant.size();
		r.ticks.addAll(instant);
		java.util.Set<Integer> used = new java.util.HashSet<>();
		for (State[] t : instant) {
			for (State s : t) {
				used.add(s.actor);
			}
		}
		for (Actor a : actorList) {
			if (used.contains(a.id)) {
				r.actors.add(a);
			}
		}
		for (int[] b : instantBlocks) {
			if (b[0] >= start) {
				r.blocks.add(new BlockChange(b[0] - start, b[1], b[2], b[3], b[4], b[5]));
			}
		}
		return r;
	}

	public static void start() {
		Minecraft mc = Minecraft.getMinecraft();
		if (recording != null || mc.player == null) {
			return;
		}
		recording = new Replay();
		describe(recording);
		recordingStart = tick;
		recording.actors.addAll(actorList);
	}

	/** Stops the long recording and gives it back (or null). */
	public static Replay stop() {
		Replay r = recording;
		recording = null;
		if (r != null) {
			java.util.Set<Integer> used = new java.util.HashSet<>();
			for (State[] t : r.ticks) {
				for (State s : t) {
					used.add(s.actor);
				}
			}
			r.actors.removeIf(a -> !used.contains(a.id));
		}
		return r;
	}
}
