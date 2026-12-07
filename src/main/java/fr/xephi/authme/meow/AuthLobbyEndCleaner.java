package fr.xephi.authme.meow;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;

public class AuthLobbyEndCleaner implements Listener {

    private final JavaPlugin plugin;
    private final World voidworld;

    public AuthLobbyEndCleaner(JavaPlugin plugin, World voidworld) {
        this.plugin = plugin;
        this.voidworld = voidworld;
    }

    public void enable() {
        voidworld.setSpawnFlags(false, false);
        voidworld.setDifficulty(Difficulty.PEACEFUL);
        voidworld.setGameRule(GameRule.DO_MOB_SPAWNING, false);

        disableDragonBattle();

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void shutdown() {
        HandlerList.unregisterAll(this);
    }

    // remove dragon battle from the world entirely (no dragon = no boss bar, portal and gates)
    private void disableDragonBattle() {
        try {
            Object worldServer = voidworld.getClass().getMethod("getHandle").invoke(voidworld);
            Object battle = worldServer.getClass().getMethod("getDragonBattle").invoke(worldServer);

            if (battle == null) {
                return;
            }

            // searching field with battle based on type, not a name
            // that way it doesnt depend on obfuscation
            for (Field field : worldServer.getClass().getDeclaredFields()) {
                if (field.getType() == battle.getClass()) {
                    field.setAccessible(true);
                    field.set(worldServer, null);
                    plugin.getLogger().info("End dragon battle disabled in auth lobby.");
                    return;
                }
            }

            plugin.getLogger().warning("Could not find dragon battle field in the world.");
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("Could not disable End dragon battle: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && event.getEntity().getWorld().equals(voidworld)) {
            event.setCancelled(true);
        }
    }

    // prevent player fall damage in case if anchor doesnt work due of lags and etc
    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        // skip if its not a void world
        if (!event.getFrom().getWorld().equals(voidworld)) {
            return;
        }

        if (event.getTo() == null || event.getTo().getWorld() == null || event.getTo().getWorld().equals(voidworld)) {
            return;
        }
        event.getPlayer().setFallDistance(0.0F);
    }
}
