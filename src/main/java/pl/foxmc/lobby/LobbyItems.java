package pl.foxmc.lobby;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class LobbyItems {

    public static final String TAG_COMPASS = "compass";
    public static final String TAG_VISIBILITY = "visibility";

    private final FoxMCLobbyPlugin plugin;
    private final NamespacedKey itemKey;

    public LobbyItems(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "foxlobby_item");
    }

    public String getTag(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    public boolean isLobbyItem(ItemStack stack) {
        return getTag(stack) != null;
    }

    public ItemStack createCompass() {
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta meta = compass.getItemMeta();
        if (meta != null) {
            meta.displayName(ColorUtil.item(plugin.getConfig().getString(
                    "compass.name",
                    "<bold><gradient:#FFD27D:#FF8C00:#E65100>Wybierz tryb</gradient></bold>"
            )));
            List<Component> lore = new ArrayList<>();
            for (String line : plugin.getConfig().getStringList("compass.lore")) {
                lore.add(ColorUtil.item(line));
            }
            meta.lore(lore);
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, TAG_COMPASS);
            compass.setItemMeta(meta);
        }
        return compass;
    }

    public ItemStack createVisibilityDye(boolean playersVisible) {
        Material mat = playersVisible ? Material.LIME_DYE : Material.GRAY_DYE;
        ItemStack dye = new ItemStack(mat);
        ItemMeta meta = dye.getItemMeta();
        if (meta != null) {
            String path = playersVisible ? "visibility-toggle.shown-name" : "visibility-toggle.hidden-name";
            String def = playersVisible
                    ? "<bold><gradient:#FFD27D:#FF8C00>Gracze:</gradient></bold> <green>Widoczni</green>"
                    : "<bold><gradient:#FFD27D:#FF8C00>Gracze:</gradient></bold> <gray>Ukryci</gray>";
            meta.displayName(ColorUtil.item(plugin.getConfig().getString(path, def)));
            meta.lore(List.of(
                    ColorUtil.item("<gradient:#FFE0A3:#FF941A>Kliknij prawym przyciskiem,</gradient>"),
                    ColorUtil.item(playersVisible ? "<gray>aby ukryć innych graczy.</gray>" : "<gray>aby pokazać innych graczy.</gray>")
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, TAG_VISIBILITY);
            dye.setItemMeta(meta);
        }
        return dye;
    }
}
