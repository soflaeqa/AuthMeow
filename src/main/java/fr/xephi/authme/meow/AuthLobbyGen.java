package fr.xephi.authme.meow;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.WorldCreator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public class AuthLobbyGen {

    private static final String LobbyWorldName = "void_world";

    private final JavaPlugin plugin;

    private World voidWorld;
    private AuthLobbyEndCleaner endCleaner;
    private AuthLobbyAnchor lobbyAnchor;

    public AuthLobbyGen(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        createVoidWorld();

        if (voidWorld == null) {
            return;
        }

        endCleaner = new AuthLobbyEndCleaner(plugin, voidWorld);
        endCleaner.enable();

        lobbyAnchor = new AuthLobbyAnchor(plugin, voidWorld);
        lobbyAnchor.enable();
    }

    public void shutdown() {
        if (endCleaner != null) {
            endCleaner.shutdown();
            endCleaner = null;
        }

        if (lobbyAnchor != null) {
            lobbyAnchor.shutdown();
            lobbyAnchor = null;
        }
    }

    private void createVoidWorld() {
        voidWorld = Bukkit.getWorld(LobbyWorldName);

        if (voidWorld != null) {
            plugin.getLogger().info("empty world '" + LobbyWorldName + "' loaded.");
            return;
        }

        plugin.getLogger().info("cant find world '" + LobbyWorldName + "' - creating a new one...");

        voidWorld = new WorldCreator(LobbyWorldName)
            .environment(Environment.THE_END)
            .generator(new EmptyChunkGenerator())
            .createWorld();

        if (voidWorld == null) {
            plugin.getLogger().warning("could not create lobby world '" + LobbyWorldName + "'.");
            return;
        }

        plugin.getLogger().info("empty world '" + LobbyWorldName + "' created!!");
    }

    public World getVoidWorld() {
        return voidWorld;
    }

    public static String getLobbyWorldName() {
        return LobbyWorldName;
    }

    private static class EmptyChunkGenerator extends ChunkGenerator {

        @Override
        public ChunkData generateChunkData(World world, Random random, int chunkX, int chunkZ, BiomeGrid biomes) {
            return createChunkData(world);
        }
    }
}
