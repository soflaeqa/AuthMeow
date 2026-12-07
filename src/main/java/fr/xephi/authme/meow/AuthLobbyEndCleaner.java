package fr.xephi.authme.meow;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import java.lang.reflect.Method;

public class AuthLobbyEndCleaner implements Listener {

    private final JavaPlugin plugin;
    private final World voidworld;

    private ProtocolManager protocolManager;
    private PacketAdapter bossBarListener;
    private BukkitTask entityCleanerTask;
    private BukkitTask blockCleanerTask;

    public AuthLobbyEndCleaner(JavaPlugin plugin, World voidworld) {
        this.plugin = plugin;
        this.voidworld = voidworld;
    }

    public void enable() {
        voidworld.setSpawnFlags(false, false);
        voidworld.setDifficulty(Difficulty.PEACEFUL);
        voidworld.setGameRule(GameRule.DO_MOB_SPAWNING, false);

        Bukkit.getPluginManager().registerEvents(this, plugin);

        registerBossBarFix();
        startEntityCleaner();

        blockCleanerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanBlocks, 20L, 20L);
    }

    public void shutdown() {
        if (entityCleanerTask != null) {
            entityCleanerTask.cancel();
            entityCleanerTask = null;
        }

        if (protocolManager != null && bossBarListener != null) {
            protocolManager.removePacketListener(bossBarListener);
            bossBarListener = null;
        }

        if (blockCleanerTask != null) {
            blockCleanerTask.cancel();
            blockCleanerTask = null;
        }

        HandlerList.unregisterAll(this);
    }

    private void startEntityCleaner() {
        cleanEntities();

        entityCleanerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanEntities, 20L, 20L);
    }

    private void cleanEntities() {
        for (Entity entity : voidworld.getEntities()) {
            if (entity instanceof Monster
                || entity instanceof Slime
                || entity instanceof EnderDragon
                || entity instanceof Enderman) {
                entity.remove();
            }
        }
    }

    private void cleanBlocks() {
        for (Chunk chunk : voidworld.getLoadedChunks()) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < voidworld.getMaxHeight(); y++) {
                        Block block = chunk.getBlock(x, y, z);

                        if (block.getType() != Material.AIR) {
                            block.setType(Material.AIR, false);
                        }
                    }
                }
            }
        }
    }

    private void finishDragonBattle() {
        try {
            Object worldServer = voidworld.getClass().getMethod("getHandle").invoke(voidworld);
            Object dragonBattle = worldServer.getClass().getMethod("getDragonBattle").invoke(worldServer);
            // o() in 1.16.5 mappings is createNewDragon(), not findOrCreateDragon()
            Method createNewDragon = dragonBattle.getClass().getDeclaredMethod("o");
            createNewDragon.setAccessible(true);

            Object nmsDragon = createNewDragon.invoke(dragonBattle);

            dragonBattle.getClass()
                .getMethod("a", nmsDragon.getClass())
                .invoke(dragonBattle, nmsDragon);

            Object bukkitDragon = nmsDragon.getClass().getMethod("getBukkitEntity").invoke(nmsDragon);

            if (bukkitDragon instanceof EnderDragon) {
                ((EnderDragon) bukkitDragon).remove();
            }

            plugin.getLogger().info("End dragon battle finished in auth lobby.");
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("Could not finish End dragon battle: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!event.getPlayer().getWorld().equals(voidworld)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, this::finishDragonBattle, 2L);
    }

    private void registerBossBarFix() {
        if (Bukkit.getPluginManager().getPlugin("ProtocolLib") == null) {
            plugin.getLogger().warning("ProtocolLib not found, boss bar cannot be hidden.");
            return;
        }

        protocolManager = ProtocolLibrary.getProtocolManager();

        bossBarListener = new PacketAdapter(
            plugin,
            ListenerPriority.NORMAL,
            PacketType.Play.Server.BOSS
        ) {
            @Override
            public void onPacketSending(PacketEvent event) {
                Player player = event.getPlayer();

                if (player != null && player.getWorld().equals(voidworld)) {
                    event.setCancelled(true);
                }
            }
        };

        protocolManager.addPacketListener(bossBarListener);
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

        Player player = event.getPlayer();
        player.setFallDistance(0.0F);
    }
}
