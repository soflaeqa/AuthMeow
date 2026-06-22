package fr.xephi.authme.meow;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.World.Environment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class AuthLobbyGen implements Listener {

    private static final String LobbyWorldName = "void_world";

    private static final boolean BlockLivingEntityPackets = false;

    private static final String LobbyAnchor = "authme-lobby-anchor";
    private static final String LobbyFreeze = "authme-lobby-frozen";

    private final JavaPlugin plugin;

    private World voidWorld;
    private ProtocolManager protocolManager;
    private BukkitTask entityCleanerThing;
    private BukkitTask anchorThing;

    private final Map<UUID, ArmorStand> lobbyAnchors = new HashMap<UUID, ArmorStand>();

    public AuthLobbyGen(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        createVoidWorld();
        antiBossBarAKAProtocolLibFixes();
        startAnchorTask();

        //plugin.getLogger().info("Lobby world: " + VOID_WORLD_NAME);
    }

    public void shutdown() {
        if (protocolManager != null) {
            protocolManager.removePacketListeners(plugin);
        }

        if (entityCleanerThing != null) {
            entityCleanerThing.cancel();
            entityCleanerThing = null;
        }

        if (anchorThing != null) {
            anchorThing.cancel();
            anchorThing = null;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            removeLobbyAnchor(player);
        }

        lobbyAnchors.clear();
    }

    public void createVoidWorld() {
        voidWorld = Bukkit.getWorld(LobbyWorldName);

        if (voidWorld == null) {
            plugin.getLogger().info("Cant find world '" + LobbyWorldName + "' - creating a new one...");

            voidWorld = new WorldCreator(LobbyWorldName)
                .environment(Environment.THE_END)
                .generator(new ChunkGenerator() {
                    @Override
                    public ChunkData generateChunkData(World world, Random random, int cx, int cz, BiomeGrid biomes) {
                        return createChunkData(world);
                    }
                })
                .createWorld();

            plugin.getLogger().info("Empty world '" + LobbyWorldName + "' created!!!");
        } else {
            plugin.getLogger().info("Empty world '" + LobbyWorldName + "' loaded already.");
        }

        if (voidWorld == null) {
            plugin.getLogger().warning("I cant create lobby world somewhy ;c");
            return;
        }

        voidWorld.setSpawnFlags(false, false);
        voidWorld.setDifficulty(Difficulty.PEACEFUL);
        voidWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);

        cleanEntityThingy();
    }

    private void cleanEntityThingy() {
        if (entityCleanerThing != null) {
            entityCleanerThing.cancel();
        }

        entityCleanerThing = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                World world = Bukkit.getWorld(LobbyWorldName);

                if (world == null) {
                    return;
                }

                for (Entity entity : world.getEntities()) {
                    if (entity instanceof Monster
                        || entity instanceof Slime
                        || entity instanceof EnderDragon
                        || entity instanceof Enderman) {
                        entity.remove();
                    }
                }
            }
        }, 0L, 20L);
    }

    private void antiBossBarAKAProtocolLibFixes() {
        if (Bukkit.getPluginManager().getPlugin("ProtocolLib") == null) {
            plugin.getLogger().warning("Nyo protocolib ;с");
            return;
        }

        protocolManager = ProtocolLibrary.getProtocolManager();

        protocolManager.addPacketListener(new PacketAdapter(
            plugin,
            ListenerPriority.NORMAL,
            PacketType.Play.Server.BOSS
        ) {
            @Override
            public void onPacketSending(PacketEvent event) {
                Player player = event.getPlayer();

                if (player != null && isVoidWorld(player.getWorld())) {
                    event.setCancelled(true);
                }
            }
        });

        if (BlockLivingEntityPackets) {
            protocolManager.addPacketListener(new PacketAdapter(
                plugin,
                ListenerPriority.NORMAL,
                PacketType.Play.Server.SPAWN_ENTITY_LIVING
            ) {
                @Override
                public void onPacketSending(PacketEvent event) {
                    Player player = event.getPlayer();

                    if (player != null && isVoidWorld(player.getWorld())) {
                        event.setCancelled(true);
                    }
                }
            });
        }
    }

    private void startAnchorTask() {
        if (anchorThing != null) {
            anchorThing.cancel();
        }

        anchorThing = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (isVoidWorld(player.getWorld())) {
                        ensureLobbyAnchor(player);
                    } else {
                        removeLobbyAnchor(player);
                    }
                }
            }
        }, 1L, 1L);
    }

    private void ensureLobbyAnchor(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }

        if (!isVoidWorld(player.getWorld())) {
            removeLobbyAnchor(player);
            return;
        }

        ArmorStand anchor = lobbyAnchors.get(player.getUniqueId());

        if (anchor == null || anchor.isDead() || !anchor.isValid() || !anchor.getWorld().equals(player.getWorld())) {
            anchor = createLobbyAnchor(player);
            lobbyAnchors.put(player.getUniqueId(), anchor);
        }

        player.setMetadata(LobbyFreeze, new FixedMetadataValue(plugin, true));

        if (player.getVehicle() == null || !player.getVehicle().equals(anchor)) {
            if (player.isInsideVehicle()) {
                player.leaveVehicle();
            }

            anchor.addPassenger(player);
        }
    }

    private ArmorStand createLobbyAnchor(Player player) {
        Location location = player.getLocation().clone().subtract(0.0, 1.0, 0.0);

        ArmorStand armorStand = player.getWorld().spawn(location, ArmorStand.class);
        armorStand.setVisible(false);
        armorStand.setGravity(false);
        armorStand.setMetadata(LobbyAnchor, new FixedMetadataValue(plugin, true));

        return armorStand;
    }

    private void removeLobbyAnchor(Player player) {
        if (player == null) {
            return;
        }

        player.removeMetadata(LobbyFreeze, plugin);

        ArmorStand anchor = lobbyAnchors.remove(player.getUniqueId());

        if (anchor == null) {
            return;
        }

        if (player.isInsideVehicle() && player.getVehicle() != null && player.getVehicle().equals(anchor)) {
            player.leaveVehicle();
        }

        anchor.eject();

        if (!anchor.isDead()) {
            anchor.remove();
        }
    }

    private boolean isLobbyAnchor(Entity entity) {
        return entity instanceof ArmorStand && entity.hasMetadata(LobbyAnchor);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        if (!isVoidWorld(player.getWorld())) {
            return;
        }

        ensureLobbyAnchor(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Bukkit.getScheduler().runTaskLater(plugin, new Runnable() {
            @Override
            public void run() {
                if (player.isOnline() && isVoidWorld(player.getWorld())) {
                    ensureLobbyAnchor(player);
                }
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }

        if (isVoidWorld(event.getFrom().getWorld()) && !isVoidWorld(event.getTo().getWorld())) {
            removeLobbyAnchor(player);
            return;
        }

        if (isVoidWorld(event.getTo().getWorld())) {
            Bukkit.getScheduler().runTaskLater(plugin, new Runnable() {
                @Override
                public void run() {
                    if (player.isOnline() && isVoidWorld(player.getWorld())) {
                        ensureLobbyAnchor(player);
                    }
                }
            }, 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        removeLobbyAnchor(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleExit(VehicleExitEvent event) {
        if (!(event.getExited() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getExited();

        if (!isVoidWorld(player.getWorld())) {
            return;
        }

        if (!isLobbyAnchor(event.getVehicle())) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        if (isLobbyAnchor(event.getEntity())) {
            event.setCancelled(true);
            return;
        }

        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getEntity();

        if (!isVoidWorld(player.getWorld())) {
            return;
        }

        event.setCancelled(true);
    }

    public World getVoidWorld() {
        return voidWorld;
    }

    public static String getLobbyWorldName() {
        return LobbyWorldName;
    }

    private boolean isVoidWorld(World world) {
        return world != null && world.getName().equalsIgnoreCase(LobbyWorldName);
    }
}
