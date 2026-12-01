package net.TheDgtl.Stargate;

import com.legacyminecraft.poseidon.event.profile.PlayerProfileNameChangedEvent;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.HashSet;

/**
 * Transfers gate ownership to a player's new name when it changes. The
 * player's personal network (named after the player, cut to 11 characters)
 * is renamed as well, if the player owns a gate in it. Changed worlds are
 * saved once on the next tick.
 */
public class ProfileMigrationListener implements Listener {

	private static final int MAX_NETWORK_LENGTH = 11;

	private final Stargate plugin;

	private final HashSet<World> changedWorlds = new HashSet<World>();
	private boolean flushScheduled;
	private int renamed;
	private int networks;
	private int skipped;

	public ProfileMigrationListener(Stargate plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onProfileNameChanged(PlayerProfileNameChangedEvent event) {
		String oldName = event.getOldName();
		String newName = event.getNewName();
		if (newName == null || oldName.equals(newName) || !Portal.ownsGate(oldName, null)) return;

		String oldNetwork = personalNetwork(oldName);
		String newNetwork = personalNetwork(newName);
		boolean renameNetwork = !oldNetwork.equals(newNetwork) && Portal.ownsGate(oldName, oldNetwork);

		if (renameNetwork && !oldNetwork.equalsIgnoreCase(newNetwork) && Portal.networkExists(newNetwork)) {
			Stargate.log.warning("[Stargate] Not migrating gates of " + oldName + " to " + newName
					+ ": the network " + newNetwork + " already exists");
			skipped++;
			scheduleFlush();
			return;
		}

		changedWorlds.addAll(Portal.renameOwner(oldName, newName));
		if (renameNetwork) {
			changedWorlds.addAll(Portal.renameNetwork(oldNetwork, newNetwork));
			networks++;
		}
		renamed++;
		scheduleFlush();
	}

	private static String personalNetwork(String name) {
		return name.length() > MAX_NETWORK_LENGTH ? name.substring(0, MAX_NETWORK_LENGTH) : name;
	}

	private void scheduleFlush() {
		if (flushScheduled) return;
		flushScheduled = true;
		plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, this::flush, 1L);
	}

	private void flush() {
		flushScheduled = false;
		for (World world : changedWorlds) {
			Portal.saveAllGates(world);
		}
		Stargate.log.info("[Stargate] Profile migration: " + renamed + " owners renamed, " + networks
				+ " personal networks renamed, " + skipped + " skipped");
		changedWorlds.clear();
		renamed = 0;
		networks = 0;
		skipped = 0;
	}
}
