package pl.foxmc.lobby;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModeSelectorGUI {

    public static class MenuHolder implements InventoryHolder {
        private final Map<Integer, ModeAction> actions = new HashMap<>();
        private Inventory inventory;

        void setInventory(Inventory inv) { this.inventory = inv; }
        void putAction(int slot, ModeAction action) { actions.put(slot, action); }
        ModeAction getAction(int slot) { return actions.get(slot); }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    public record ModeAction(String type, String value, String displayName) {}

    private final FoxMCLobbyPlugin plugin;

    public ModeSelectorGUI(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        int size = Math.max(27, Math.min(54, plugin.getConfig().getInt("gui.size", 54)));
        if (size % 9 != 0) size = 54;

        String rawTitle = plugin.getConfig().getString(
                "gui.title",
                "<bold><gradient:#FFD27D:#FF7A00:#E65100>TRYBY</gradient></bold> <dark_gray>•</dark_gray> <gradient:#FFC966:#FF8C00>FOXMC</gradient>"
        );
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, size, ColorUtil.mm(rawTitle));
        holder.setInventory(inv);

        ItemStack orangeGlass = makePane(Material.ORANGE_STAINED_GLASS_PANE, " ");
        ItemStack yellowGlass = makePane(Material.YELLOW_STAINED_GLASS_PANE, " ");
        ItemStack darkGlass = makePane(Material.GRAY_STAINED_GLASS_PANE, " ");

        for (int i = 0; i < size; i++) {
            int row = i / 9;
            int col = i % 9;
            if (row == 0 || row == (size / 9) - 1 || col == 0 || col == 8) {
                inv.setItem(i, ((row + col) % 2 == 0) ? orangeGlass : yellowGlass);
            } else {
                inv.setItem(i, darkGlass);
            }
        }

        ItemStack infoItem = new ItemStack(Material.NETHER_STAR);
        ItemMeta infoMeta = infoItem.getItemMeta();
        if (infoMeta != null) {
            infoMeta.displayName(ColorUtil.item("<bold><gradient:#FFD27D:#FF7A00:#E65100>FOXMC • MENU TRYBÓW</gradient></bold>"));
            infoMeta.lore(List.of(
                    ColorUtil.item(""),
                    ColorUtil.item("<gold>★</gold> <gradient:#FFE0A3:#FF941A>Graczy online:</gradient> <white>" + Bukkit.getOnlinePlayers().size() + "</white>"),
                    ColorUtil.item("<gold>★</gold> <gradient:#FFE0A3:#FF941A>Strona:</gradient> <white>" + plugin.getConfig().getString("scoreboard.website", "foxmc.pl") + "</white>"),
                    ColorUtil.item("<gold>★</gold> <gradient:#FFE0A3:#FF941A>Discord:</gradient> <white>" + plugin.getConfig().getString("scoreboard.discord", "dc.foxmc.pl") + "</white>"),
                    ColorUtil.item("")
            ));
            infoItem.setItemMeta(infoMeta);
        }
        inv.setItem(4, infoItem);

        int closeSlot = size - 5;
        ItemStack closeBtn = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = closeBtn.getItemMeta();
        if (closeMeta != null) {
            closeMeta.displayName(ColorUtil.item("<bold><gradient:#FF9E66:#E65100>Zamknij menu</gradient></bold>"));
            closeBtn.setItemMeta(closeMeta);
        }
        inv.setItem(closeSlot, closeBtn);
        holder.putAction(closeSlot, new ModeAction("close", "", ""));

        ConfigurationSection modesSec = plugin.getConfig().getConfigurationSection("gui.modes");
        if (modesSec != null) {
            for (String key : modesSec.getKeys(false)) {
                ConfigurationSection m = modesSec.getConfigurationSection(key);
                if (m == null) continue;
                int slot = m.getInt("slot", 22);
                if (slot < 0 || slot >= size) continue;

                String matName = m.getString("material", "ELYTRA");
                Material mat = Material.matchMaterial(matName);
                if (mat == null) mat = Material.ELYTRA;

                String nameStr = m.getString("name", "<bold><gradient:#FFD27D:#FF7A00:#E65100>" + key.toUpperCase() + "</gradient></bold>");
                String version = m.getString("version", "1.18.2-1.21.4");
                String recommended = m.getString("recommended-version", "1.21.4");
                String actionType = m.getString("action-type", "none");
                String actionValue = m.getString("action-value", key);
                String worldCountName = m.getString("world-count-name", "");

                int count = countPlayers(worldCountName);
                ItemStack icon = new ItemStack(mat);
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    meta.displayName(ColorUtil.item(nameStr));
                    List<Component> lore = new ArrayList<>();
                    for (String line : m.getStringList("lore")) {
                        String parsed = line
                                .replace("{version}", version)
                                .replace("{recommended}", recommended)
                                .replace("{players}", String.valueOf(count));
                        lore.add(ColorUtil.item(parsed));
                    }
                    meta.lore(lore);
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
                    icon.setItemMeta(meta);
                }
                inv.setItem(slot, icon);
                holder.putAction(slot, new ModeAction(actionType, actionValue, nameStr));
            }
        }

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.3f);
    }

    public void handleClick(Player player, MenuHolder holder, int slot) {
        ModeAction action = holder.getAction(slot);
        if (action == null) return;

        switch (action.type().toLowerCase()) {
            case "close" -> {
                player.closeInventory();
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.9f);
            }
            case "info" -> player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.2f);
            case "command" -> {
                player.closeInventory();
                String cmd = action.value().startsWith("/") ? action.value().substring(1) : action.value();
                player.performCommand(cmd);
            }
            case "world" -> {
                World target = Bukkit.getWorld(action.value());
                player.closeInventory();
                if (target == null) {
                    String msg = plugin.getConfig().getString("messages.world-missing", "<red>Nie znaleziono świata: {world}</red>")
                            .replace("{world}", action.value());
                    player.sendMessage(ColorUtil.mm(plugin.prefix() + msg));
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                } else {
                    player.teleport(target.getSpawnLocation());
                    player.sendMessage(ColorUtil.mm(plugin.prefix() + "<gradient:#FFE0A3:#FF941A>Przeniesiono na tryb</gradient> " + action.displayName() + "<gradient:#FF941A:#E65100>!</gradient>"));
                    player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.15f);
                }
            }
            case "bungee" -> {
                player.closeInventory();
                sendToProxyServer(player, action.value());
            }
            default -> {
                player.closeInventory();
                player.sendMessage(ColorUtil.mm(plugin.prefix() + plugin.getConfig().getString(
                        "messages.mode-not-configured",
                        "<gradient:#FFE0A3:#FF941A>Ten tryb nie jest jeszcze podpięty w config.yml!</gradient>"
                )));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 1.0f);
            }
        }
    }

    private void sendToProxyServer(Player player, String serverName) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(b);
            out.writeUTF("Connect");
            out.writeUTF(serverName);
            player.sendPluginMessage(plugin, "BungeeCord", b.toByteArray());
        } catch (Exception ex) {
            player.sendMessage(ColorUtil.mm(plugin.prefix() + "<red>Błąd połączenia z serwerem proxy: " + serverName + "</red>"));
        }
    }

    private int countPlayers(String worldName) {
        if (worldName != null && !worldName.isBlank()) {
            World w = Bukkit.getWorld(worldName);
            return (w != null) ? w.getPlayers().size() : 0;
        }
        return Bukkit.getOnlinePlayers().size();
    }

    private ItemStack makePane(Material mat, String name) {
        ItemStack pane = new ItemStack(mat);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(ColorUtil.item(name));
            pane.setItemMeta(meta);
        }
        return pane;
    }
}
