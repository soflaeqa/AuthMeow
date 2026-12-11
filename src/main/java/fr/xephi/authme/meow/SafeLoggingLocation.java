package fr.xephi.authme.meow;

import fr.xephi.authme.events.LoginEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class SafeLoggingLocation implements Listener {

    private static final String SafeLocationsFileName = "safe-locations.yml";

    private final JavaPlugin plugin;
    private final World voidWorld;
    private final File safeLocationsFile;
    private final YamlConfiguration safeLocations;

    public SafeLoggingLocation(JavaPlugin plugin, World voidWorld) {
        this.plugin = plugin;
        this.voidWorld = voidWorld;

        safeLocationsFile = new File(plugin.getDataFolder(), SafeLocationsFileName);
        safeLocations = YamlConfiguration.loadConfiguration(safeLocationsFile);
    }

    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            // save players location when stopping server
            saveLocation(player.getUniqueId(), player.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        saveLocation(event.getPlayer().getUniqueId(), event.getPlayer().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();

        if (to == null || to.getWorld() == null || !to.getWorld().equals(voidWorld)) {
            return;
        }

        saveLocation(event.getPlayer().getUniqueId(), event.getFrom());
    }

    @EventHandler
    public void onAuthMeLogin(LoginEvent event) {
        Player player = event.getPlayer();
        Location location = safeLocations.getLocation(player.getUniqueId().toString());

        if (!isSafeLocation(location)) {
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.teleport(location);
            }
        });
    }

    private void saveLocation(UUID uuid, Location location) {
        if (!isSafeLocation(location)) {
            return;
        }

        safeLocations.set(uuid.toString(), location);

        try {
            safeLocations.save(safeLocationsFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save " + SafeLocationsFileName + ": " + exception.getMessage());
        }
    }

    private boolean isSafeLocation(Location location) {
        return location != null
            && location.getWorld() != null
            && !location.getWorld().equals(voidWorld);
    }
}
