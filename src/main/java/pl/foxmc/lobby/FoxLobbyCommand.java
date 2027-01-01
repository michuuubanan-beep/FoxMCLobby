package pl.foxmc.lobby;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class FoxLobbyCommand implements CommandExecutor, TabCompleter {

    private final FoxMCLobbyPlugin plugin;

    public FoxLobbyCommand(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("lobby")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Ta komenda jest tylko dla graczy.");
                return true;
            }
            Location spawn = plugin.getLobbySpawn();
            if (spawn == null) {
                player.sendMessage(ColorUtil.mm(plugin.prefix() + "<red>Świat lobby nie jest jeszcze gotowy! Użyj /foxlobby build</red>"));
                return true;
            }
            player.teleport(spawn);
            plugin.prepareLobbyPlayer(player, false);
            player.sendMessage(ColorUtil.mm(plugin.prefix() + plugin.getConfig().getString(
                    "messages.teleported",
                    "<gradient:#FFE0A3:#FF941A>Przeteleportowano na lobby FoxMC!</gradient>"
            )));
            player.playSound(spawn, Sound.ENTITY_ENDERMAN_TELEPORT, 0.75f, 1.2f);
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        if (sub.equals("menu")) {
            if (sender instanceof Player player) {
                plugin.getModeSelectorGUI().open(player);
            } else {
                sender.sendMessage("Ta komenda jest tylko dla graczy.");
            }
            return true;
        }

        if (!sender.hasPermission("foxlobby.admin")) {
            sender.sendMessage(ColorUtil.mm(plugin.prefix() + plugin.getConfig().getString("messages.no-permission", "<red>Brak uprawnień.</red>")));
            return true;
        }

        switch (sub) {
            case "build" -> {
                World world = plugin.getOrCreateLobbyWorld();
                plugin.getLobbyBuilder().buildLobby(world, 0, 0, 0, false, sender);
            }
            case "rebuild" -> {
                World world = plugin.getOrCreateLobbyWorld();
                plugin.getLobbyBuilder().buildLobby(world, 0, 0, 0, true, sender);
            }
            case "setspawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Ta komenda jest tylko dla graczy.");
                    return true;
                }
                Location loc = player.getLocation();
                plugin.saveSpawnConfig(loc);
                if (loc.getWorld() != null) {
                    loc.getWorld().setSpawnLocation(loc);
                }
                player.sendMessage(ColorUtil.mm(plugin.prefix() + plugin.getConfig().getString("messages.spawn-set", "<gradient:#FFE0A3:#FF941A>Ustawiono spawn!</gradient>")));
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.reloadBossBar();
                sender.sendMessage(ColorUtil.mm(plugin.prefix() + plugin.getConfig().getString("messages.reloaded", "<gradient:#FFE0A3:#FF941A>Przeładowano config!</gradient>")));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ColorUtil.mm("<gradient:#FFD27D:#FF7A00:#E65100>━━━ FoxMCLobby Komendy ━━━</gradient>"));
        sender.sendMessage(ColorUtil.mm("<gold>/lobby</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>teleport na lobby FoxMC</gradient>"));
        sender.sendMessage(ColorUtil.mm("<gold>/foxlobby menu</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>otwiera menu wyboru trybów</gradient>"));
        if (sender.hasPermission("foxlobby.admin")) {
            sender.sendMessage(ColorUtil.mm("<gold>/foxlobby build</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>buduje całe lobby FoxMC</gradient>"));
            sender.sendMessage(ColorUtil.mm("<gold>/foxlobby rebuild</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>czyści i buduje lobby od nowa</gradient>"));
            sender.sendMessage(ColorUtil.mm("<gold>/foxlobby setspawn</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>ustawia nowy punkt spawnu</gradient>"));
            sender.sendMessage(ColorUtil.mm("<gold>/foxlobby reload</gold> <dark_gray>-</dark_gray> <gradient:#FFE0A3:#FF941A>przeładowuje config.yml</gradient>"));
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("foxlobby")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            if (sender.hasPermission("foxlobby.admin")) {
                return Arrays.asList("menu", "build", "rebuild", "setspawn", "reload").stream()
                        .filter(s -> s.startsWith(args[0].toLowerCase()))
                        .toList();
            }
            return List.of("menu");
        }
        return Collections.emptyList();
    }
}
