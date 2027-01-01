package pl.foxmc.lobby;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * Wczytuje wbudowana strukture 3D lobby FoxMC (lobby.fxs) i bezpiecznie
 * buduje ja partiami (tick po ticku), bez zawieszania serwera.
 */
public class LobbyBuilder {

    private final FoxMCLobbyPlugin plugin;
    private boolean building = false;

    private record BlockEntry(int x, int y, int z, Material material) {}

    public LobbyBuilder(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isBuilding() {
        return building;
    }

    public void buildLobby(World targetWorld, int originX, int originY, int originZ, boolean clearAreaFirst, CommandSender notify) {
        if (building) {
            if (notify != null) {
                notify.sendMessage(ColorUtil.mm(plugin.prefix() + "<gradient:#FFD27D:#FF8C00>Budowanie lobby już trwa — poczekaj chwilę!</gradient>"));
            }
            return;
        }
        building = true;

        if (notify != null) {
            notify.sendMessage(ColorUtil.mm(plugin.prefix() + "<gradient:#FFD27D:#FF8C00>Wczytywanie projektu wyspy FoxMC (FOXMC, Twój skin, stojący lis, zamek i sterowiec)...</gradient>"));
        }
        plugin.getLogger().info("[FoxMCLobby] Wczytywanie schematu lobby.fxs...");

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<BlockEntry> entries;
            try (InputStream rawIn = plugin.getResource("lobby.fxs")) {
                if (rawIn == null) {
                    throw new IllegalStateException("Brak pliku zasobów lobby.fxs w paczce pluginu!");
                }
                try (DataInputStream in = new DataInputStream(new GZIPInputStream(new BufferedInputStream(rawIn)))) {
                    byte[] magic = new byte[4];
                    in.readFully(magic);
                    String header = new String(magic, StandardCharsets.US_ASCII);
                    if (!"FXS1".equals(header)) {
                        throw new IllegalStateException("Nieprawidłowy nagłówek lobby.fxs: " + header);
                    }
                    int palSize = in.readInt();
                    Material[] palette = new Material[palSize];
                    for (int i = 0; i < palSize; i++) {
                        int len = in.readUnsignedShort();
                        byte[] strBytes = new byte[len];
                        in.readFully(strBytes);
                        String matName = new String(strBytes, StandardCharsets.UTF_8);
                        Material mat = Material.matchMaterial(matName);
                        if (mat == null) {
                            plugin.getLogger().warning("Nieznany materiał w lobby.fxs: " + matName + " -> STONE");
                            mat = Material.STONE;
                        }
                        palette[i] = mat;
                    }
                    int count = in.readInt();
                    entries = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        int x = in.readShort();
                        int y = in.readShort();
                        int z = in.readShort();
                        int pid = in.readUnsignedShort();
                        entries.add(new BlockEntry(x + originX, y + originY, z + originZ, palette[pid]));
                    }
                }
            } catch (Exception ex) {
                building = false;
                plugin.getLogger().severe("Błąd podczas wczytywania lobby.fxs: " + ex.getMessage());
                ex.printStackTrace();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (notify != null) {
                        notify.sendMessage(ColorUtil.mm(plugin.prefix() + "<red>Nie udało się wczytać lobby.fxs: " + ex.getMessage() + "</red>"));
                    }
                });
                return;
            }

            final List<BlockEntry> finalEntries = entries;
            final int batchSize = Math.max(500, plugin.getConfig().getInt("build-blocks-per-tick", 3500));

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (clearAreaFirst) {
                    clearRegion(targetWorld, originX - 62, Math.max(targetWorld.getMinHeight(), originY + 20), originZ - 64,
                            originX + 62, Math.min(targetWorld.getMaxHeight() - 1, originY + 130), originZ + 54);
                }
                startPlacementTask(targetWorld, finalEntries, batchSize, originX, originY, originZ, notify);
            });
        });
    }

    private void clearRegion(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (b.getType() != Material.AIR) {
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private void startPlacementTask(World world, List<BlockEntry> entries, int batchSize,
                                    int originX, int originY, int originZ, CommandSender notify) {
        final int total = entries.size();
        plugin.getLogger().info("[FoxMCLobby] Start budowania " + total + " bloków na świecie " + world.getName() + "...");

        new BukkitRunnable() {
            int index = 0;
            int lastPercent = -20;

            @Override
            public void run() {
                int end = Math.min(total, index + batchSize);
                for (int i = index; i < end; i++) {
                    BlockEntry e = entries.get(i);
                    Block block = world.getBlockAt(e.x(), e.y(), e.z());
                    if (block.getType() != e.material()) {
                        block.setType(e.material(), false);
                        if (block.getBlockData() instanceof Leaves leaves) {
                            leaves.setPersistent(true);
                            block.setBlockData(leaves, false);
                        }
                    }
                }
                index = end;

                int percent = (int) ((index * 100L) / Math.max(1, total));
                if (percent >= lastPercent + 20 && percent < 100) {
                    lastPercent = (percent / 20) * 20;
                    String msg = "<gradient:#FFD27D:#FF8C00>Budowanie lobby FoxMC:</gradient> <white>" + percent + "%</white>";
                    plugin.getLogger().info("[FoxMCLobby] Budowanie lobby: " + percent + "%");
                    if (notify != null) {
                        notify.sendMessage(ColorUtil.mm(plugin.prefix() + msg));
                    }
                }

                if (index >= total) {
                    cancel();
                    building = false;
                    plugin.applyLobbyWorldRules(world);

                    Location spawn = new Location(world, originX + 0.5, originY + 65.0, originZ + 38.5, 180.0f, -4.0f);
                    world.setSpawnLocation(spawn);
                    plugin.saveSpawnConfig(spawn);
                    plugin.getConfig().set("lobby-built", true);
                    plugin.saveConfig();

                    plugin.getLogger().info("[FoxMCLobby] Gotowe! Zbudowano całe lobby FoxMC (" + total + " bloków).");
                    if (notify != null) {
                        notify.sendMessage(ColorUtil.mm(plugin.prefix() + "<bold><gradient:#FFD27D:#FF7A00:#E65100>GOTOWE!</gradient></bold> <gradient:#FFE0A3:#FF941A>Zbudowano całe lobby FoxMC (" + total + " bloków)! Teleportuję na spawn...</gradient>"));
                        if (notify instanceof Player player && player.isOnline()) {
                            player.teleport(spawn);
                            plugin.prepareLobbyPlayer(player, true);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
