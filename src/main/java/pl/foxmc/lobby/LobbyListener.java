package pl.foxmc.lobby;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class LobbyListener implements Listener {

    private final FoxMCLobbyPlugin plugin;
    private final Set<UUID> hiddenPlayers = new HashSet<>();

    public LobbyListener(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean canBypass(Player player) {
        return player.hasPermission("foxlobby.admin") && player.getGameMode() == GameMode.CREATIVE;
    }

    public boolean hasPlayersHidden(Player player) {
        return hiddenPlayers.contains(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        event.joinMessage(ColorUtil.mm(
                "<gold>+</gold> <gradient:#FFD27D:#FF8C00>" + player.getName() + "</gradient> <gray>dołączył na</gray> <bold><gradient:#FFD27D:#FF7A00:#E65100>FoxMC</gradient></bold><gray>!</gray>"
        ));

        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player) && hiddenPlayers.contains(other.getUniqueId())) {
                other.hidePlayer(plugin, player);
            }
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            if (plugin.getConfig().getBoolean("teleport-on-join", true)) {
                Location spawn = plugin.getLobbySpawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
            }
            if (plugin.isLobbyWorld(player.getWorld())) {
                plugin.prepareLobbyPlayer(player, true);
            }
        }, 2L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        hiddenPlayers.remove(player.getUniqueId());
        plugin.hideBossBar(player);
        event.quitMessage(ColorUtil.mm(
                "<gray>-</gray> <gradient:#FFAA66:#E65100>" + player.getName() + "</gradient> <gray>opuścił FoxMC.</gray>"
        ));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        if (plugin.isLobbyWorld(event.getPlayer().getWorld())) {
            Location spawn = plugin.getLobbySpawn();
            if (spawn != null) {
                event.setRespawnLocation(spawn);
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (event.getPlayer().isOnline() && plugin.isLobbyWorld(event.getPlayer().getWorld())) {
                    plugin.prepareLobbyPlayer(event.getPlayer(), false);
                }
            }, 2L);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (plugin.isLobbyWorld(player.getWorld())) {
            plugin.prepareLobbyPlayer(player, true);
        } else if (plugin.isLobbyWorld(event.getFrom())) {
            plugin.cleanupLobbyState(player);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        String tag = plugin.getLobbyItems().getTag(hand);
        if (tag == null) return;

        event.setCancelled(true);
        if (LobbyItems.TAG_COMPASS.equals(tag)) {
            plugin.getModeSelectorGUI().open(player);
        } else if (LobbyItems.TAG_VISIBILITY.equals(tag)) {
            toggleVisibility(player);
        }
    }

    private void toggleVisibility(Player player) {
        UUID id = player.getUniqueId();
        boolean nowHidden;
        if (hiddenPlayers.contains(id)) {
            hiddenPlayers.remove(id);
            nowHidden = false;
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(player)) player.showPlayer(plugin, other);
            }
            player.sendMessage(ColorUtil.mm(plugin.prefix() + "<gradient:#FFE0A3:#FF941A>Inni gracze są teraz</gradient> <green><bold>widoczni</bold></green><gradient:#FF941A:#E65100>!</gradient>"));
        } else {
            hiddenPlayers.add(id);
            nowHidden = true;
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(player)) player.hidePlayer(plugin, other);
            }
            player.sendMessage(ColorUtil.mm(plugin.prefix() + "<gradient:#FFE0A3:#FF941A>Inni gracze są teraz</gradient> <gray><bold>ukryci</bold></gray><gradient:#FF941A:#E65100>.</gradient>"));
        }
        int slot = plugin.getConfig().getInt("visibility-toggle.slot", 6);
        player.getInventory().setItem(Math.max(0, Math.min(8, slot)), plugin.getLobbyItems().createVisibilityDye(!nowHidden));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, nowHidden ? 0.85f : 1.25f);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (event.getInventory().getHolder() instanceof ModeSelectorGUI.MenuHolder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() == event.getInventory()) {
                plugin.getModeSelectorGUI().handleClick(player, holder, event.getRawSlot());
            }
            return;
        }

        if (plugin.isLobbyWorld(player.getWorld()) && !canBypass(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (plugin.isLobbyWorld(event.getPlayer().getWorld()) && !canBypass(event.getPlayer())) {
            event.setCancelled(true);
        } else if (plugin.getLobbyItems().isLobbyItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (plugin.isLobbyWorld(event.getPlayer().getWorld()) && !canBypass(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (plugin.isLobbyWorld(event.getPlayer().getWorld()) && !canBypass(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.isLobbyWorld(event.getPlayer().getWorld()) && !canBypass(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && plugin.isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && plugin.isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
            player.setFoodLevel(20);
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;
        if (event.getFrom().getBlockY() == event.getTo().getBlockY()) return;
        Player player = event.getPlayer();
        if (!plugin.isLobbyWorld(event.getTo().getWorld())) return;

        int minY = plugin.getConfig().getInt("void-y-threshold", 40);
        if (event.getTo().getY() < minY) {
            Location spawn = plugin.getLobbySpawn();
            if (spawn != null) {
                player.teleport(spawn);
                player.sendActionBar(ColorUtil.mm(plugin.getConfig().getString(
                        "messages.void-rescue",
                        "<gradient:#FFD27D:#FF8C00>Spadłeś poza wyspę — wróciłeś na spawn FoxMC!</gradient>"
                )));
                player.playSound(spawn, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.2f);
            }
        }
    }
}
