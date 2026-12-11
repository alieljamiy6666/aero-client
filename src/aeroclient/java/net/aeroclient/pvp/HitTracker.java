package net.aeroclient.pvp;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/**
 * Works out, on your own screen, when one of your attacks landed (the target
 * flashed red right after you hit it) and when something you hit died soon
 * after. Hit Sounds, Hit Particles, Kill Effects and the Kill Counter use it.
 * It only watches what the server already shows you.
 */
public final class HitTracker {

	/** Told about your hits and kills. */
	public interface Listener {
		default void onHit(EntityLivingBase target) {
		}

		default void onKill(EntityLivingBase target) {
		}
	}

	private static final long CONFIRM_MS = 600L, KILL_MS = 3000L;

	private static final class Pending {
		final EntityLivingBase entity;
		final int hurtBefore;
		final long at;

		Pending(EntityLivingBase entity, long at) {
			this.entity = entity;
			this.hurtBefore = entity.hurtTime;
			this.at = at;
		}
	}

	private static final class Recent {
		final EntityLivingBase entity;
		long at;

		Recent(EntityLivingBase entity, long at) {
			this.entity = entity;
			this.at = at;
		}
	}

	private static final List<Listener> listeners = new ArrayList<>();
	private static final List<Pending> pending = new ArrayList<>();
	private static final List<Recent> recent = new ArrayList<>();

	private HitTracker() {
	}

	public static void addListener(Listener l) {
		listeners.add(l);
	}

	/** You attacked an entity (called by the game). */
	public static void attacked(Entity target) {
		if (target instanceof EntityLivingBase && pending.size() < 16) {
			pending.add(new Pending((EntityLivingBase) target, Minecraft.getSystemTime()));
		}
	}

	/** Called every tick. */
	public static void tick() {
		long now = Minecraft.getSystemTime();
		for (Iterator<Pending> it = pending.iterator(); it.hasNext();) {
			Pending p = it.next();
			if (p.entity.hurtTime > p.hurtBefore) {
				it.remove();
				remember(p.entity, now);
				for (int i = 0; i < listeners.size(); i++) {
					listeners.get(i).onHit(p.entity);
				}
			} else if (now - p.at > CONFIRM_MS) {
				it.remove();
			}
		}
		for (Iterator<Recent> it = recent.iterator(); it.hasNext();) {
			Recent r = it.next();
			if (r.entity.getHealth() <= 0.0F || r.entity.deathTime > 0) {
				it.remove();
				for (int i = 0; i < listeners.size(); i++) {
					listeners.get(i).onKill(r.entity);
				}
			} else if (now - r.at > KILL_MS || r.entity.isDead) {
				it.remove(); // it got away (or just unloaded)
			}
		}
	}

	private static void remember(EntityLivingBase e, long now) {
		for (Recent r : recent) {
			if (r.entity == e) {
				r.at = now;
				return;
			}
		}
		if (recent.size() < 16) {
			recent.add(new Recent(e, now));
		}
	}

	/** Forgets everything (you changed worlds). */
	public static void clear() {
		pending.clear();
		recent.clear();
	}
}
