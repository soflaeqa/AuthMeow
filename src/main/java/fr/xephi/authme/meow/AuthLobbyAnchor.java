package fr.xephi.authme.meow;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AuthLobbyAnchor implements Listener {

    private final JavaPlugin plugin;
    private final World voidWorld;

    private final Map<UUID, ArmorStand> anchors = new HashMap<UUID, ArmorStand>();

    public AuthLobbyAnchor(JavaPlugin plugin, World voidWorld) {
        this.plugin = plugin;
        this.voidWorld = voidWorld;
    }

    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void shutdown() {
        for (ArmorStand anchor : anchors.values()) {
            anchor.remove();
        }

        anchors.clear();
    }

    private void updateAnchor(Player player) {
        UUID uuid = player.getUniqueId();
        ArmorStand anchor = anchors.get(uuid);

        if (!player.getWorld().equals(voidWorld)) {
            if (anchor != null) {
                anchor.remove();
                anchors.remove(uuid);
            }

            return;
        }

        if (anchor == null || !anchor.isValid()) {
            //Location location = player.getLocation().clone();
            Location location = player.getLocation().subtract(0.0, 1.0, 0.0);

            anchor = voidWorld.spawn(location, ArmorStand.class);
            anchor.setVisible(false);
            anchor.setGravity(false);

            anchors.put(uuid, anchor);
        }

        if (player.getVehicle() != anchor) {
            anchor.addPassenger(player);
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        if (!player.getWorld().equals(voidWorld) && !anchors.containsKey(player.getUniqueId())) {
            return;
        }

        updateAnchor(player);
    }

    @EventHandler
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        updateAnchor(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        ArmorStand anchor = anchors.remove(event.getPlayer().getUniqueId());

        if (anchor != null) {
            anchor.remove();
        }
    }
}
