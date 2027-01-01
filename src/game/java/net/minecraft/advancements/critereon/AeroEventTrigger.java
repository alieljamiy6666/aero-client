package net.minecraft.advancements.critereon;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 16): one trigger for the criteria of
 * 1.20's advancements that 1.12's triggers and predicates can't express
 * (1.20's item_used_on_block, target_hit, fall_from_height, using_item,
 * killed_by_crossbow and so on). The game fires a named event where 1.20
 * fires its trigger, after checking 1.20's conditions; a criterion
 * {"trigger": "aero:event", "conditions": {"event": "name"}} is met by it.
 */
public class AeroEventTrigger implements ICriterionTrigger<AeroEventTrigger.Instance> {
	public static final ResourceLocation ID = new ResourceLocation("aero", "event");
	private final Map<PlayerAdvancements, Set<ICriterionTrigger.Listener<Instance>>> listeners = Maps.newHashMap();

	/** Fires {@code event} for {@code player} (server side; anything else is ignored). */
	public static void fire(EntityPlayer player, String event) {
		if (player instanceof EntityPlayerMP && !player.world.isRemote) {
			CriteriaTriggers.AERO_EVENT.trigger((EntityPlayerMP) player, event);
		}
	}

	public ResourceLocation func_192163_a() {
		return ID;
	}

	public void func_192165_a(PlayerAdvancements adv, ICriterionTrigger.Listener<Instance> l) {
		Set<ICriterionTrigger.Listener<Instance>> s = this.listeners.get(adv);

		if (s == null) {
			s = Sets.newHashSet();
			this.listeners.put(adv, s);
		}

		s.add(l);
	}

	public void func_192164_b(PlayerAdvancements adv, ICriterionTrigger.Listener<Instance> l) {
		Set<ICriterionTrigger.Listener<Instance>> s = this.listeners.get(adv);

		if (s != null) {
			s.remove(l);

			if (s.isEmpty()) {
				this.listeners.remove(adv);
			}
		}
	}

	public void func_192167_a(PlayerAdvancements adv) {
		this.listeners.remove(adv);
	}

	public Instance func_192166_a(JSONObject json) {
		return new Instance(json.optString("event", ""));
	}

	public void trigger(EntityPlayerMP player, String event) {
		PlayerAdvancements adv = player.func_192039_O();
		Set<ICriterionTrigger.Listener<Instance>> s = this.listeners.get(adv);

		if (s == null) {
			return;
		}

		List<ICriterionTrigger.Listener<Instance>> met = null;

		for (ICriterionTrigger.Listener<Instance> l : s) {
			if (((Instance) l.func_192158_a()).event.equals(event)) {
				if (met == null) {
					met = Lists.newArrayList();
				}

				met.add(l);
			}
		}

		if (met != null) {
			for (ICriterionTrigger.Listener<Instance> l : met) {
				l.func_192159_a(adv);
			}
		}
	}

	public static class Instance extends AbstractCriterionInstance {
		final String event;

		public Instance(String event) {
			super(AeroEventTrigger.ID);
			this.event = event;
		}
	}
}
