package pl.foxmc.lobby;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;

public class FoxMCLobbyPlugin extends JavaPlugin {

    private LobbyBuilder lobbyBuilder;
    private LobbyItems lobbyItems;
    private ModeSelectorGUI modeSelectorGUI;
    private LobbyScoreboard scoreboard;
    private LobbyListener listener;

    private BossBar bossBar;
    private int bossBarIndex = 0;
    private BukkitTask bossBarTask;
    private BukkitTask scoreboardTask;
    private BukkitTask particleTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        this.lobbyBuilder = new LobbyBuilder(this);
        this.lobbyItems = new LobbyItems(this);
        this.modeSelectorGUI = new ModeSelectorGUI(this);
        this.scoreboard = new LobbyScoreboard(this);
        this.listener = new LobbyListener(this);

        getServer().getPluginManager().registerEvents(listener, this);

        FoxLobbyCommand cmd = new FoxLobbyCommand(this);
        if (getCommand("lobby") != null) {
            getCommand("lobby").setExecutor(cmd);
        }
        if (getCommand("foxlobby") != null) {
            getCommand("foxlobby").setExecutor(cmd);
            getCommand("foxlobby").setTabCompleter(cmd);
        }

        World lobbyWorld = getOrCreateLobbyWorld();
        applyLobbyWorldRules(lobbyWorld);

        reloadBossBar();
        startScoreboardTask();
        startAmbientParticlesTask();

        if (getConfig().getBoolean("auto-build-on-first-start", true)
                && !getConfig().getBoolean("lobby-built", false)) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                getLogger().info("[FoxMCLobby] Pierwszy start — automatycznie buduję całe lobby FoxMC...");
                lobbyBuilder.buildLobby(lobbyWorld, 0, 0, 0, false, null);
            }, 40L);
        }

        getLogger().info("FoxMCLobby 1.0.0 uruchomiony! Świat lobby: " + lobbyWorld.getName());
    }

    @Override
    public void onDisable() {
        if (bossBarTask != null) bossBarTask.cancel();
        if (scoreboardTask != null) scoreboardTask.cancel();
        if (particleTask != null) particleTask.cancel();
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(bossBar);
            }
        }
    }

    public World getOrCreateLobbyWorld() {
        String worldName = getConfig().getString("world-name", "lobby");
        World existing = Bukkit.getWorld(worldName);
        if (existing != null) {
            return existing;
        }
        WorldCreator creator = new WorldCreator(worldName);
        creator.generator(new VoidChunkGenerator());
        World created = creator.createWorld();
        if (created == null) {
            getLogger().warning("Nie udało się utworzyć świata " + worldName + ", używam głównego świata.");
            return Bukkit.getWorlds().get(0);
        }
        applyLobbyWorldRules(created);
        return created;
    }

    public void applyLobbyWorldRules(World world) {
        if (world == null) return;
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.MOB_GRIEFING, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        world.setTime(getConfig().getLong("lobby-time", 12750L));
        world.setStorm(false);
        world.setThundering(false);
        world.setPVP(false);
        world.setDifficulty(Difficulty.PEACEFUL);
    }

    public boolean isLobbyWorld(World world) {
        if (world == null) return false;
        String lobbyName = getConfig().getString("world-name", "lobby");
        return world.getName().equalsIgnoreCase(lobbyName);
    }

    public Location getLobbySpawn() {
        World world = getOrCreateLobbyWorld();
        if (world == null) return null;
        double x = getConfig().getDouble("spawn.x", 0.5);
        double y = getConfig().getDouble("spawn.y", 65.0);
        double z = getConfig().getDouble("spawn.z", 38.5);
        float yaw = (float) getConfig().getDouble("spawn.yaw", 180.0);
        float pitch = (float) getConfig().getDouble("spawn.pitch", -4.0);
        return new Location(world, x, y, z, yaw, pitch);
    }

    public void saveSpawnConfig(Location loc) {
        if (loc == null) return;
        if (loc.getWorld() != null) {
            getConfig().set("world-name", loc.getWorld().getName());
        }
        getConfig().set("spawn.x", loc.getX());
        getConfig().set("spawn.y", loc.getY());
        getConfig().set("spawn.z", loc.getZ());
        getConfig().set("spawn.yaw", loc.getYaw());
        getConfig().set("spawn.pitch", loc.getPitch());
        saveConfig();
    }

    public void prepareLobbyPlayer(Player player, boolean showWelcome) {
        player.setHealth(Math.min(20.0, player.getMaxHealth()));
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setFireTicks(0);

        if (!player.hasPermission("foxlobby.admin")) {
            player.setGameMode(GameMode.ADVENTURE);
        }

        PlayerInventory inv = player.getInventory();
        int compassSlot = Math.max(0, Math.min(8, getConfig().getInt("compass.slot", 4)));
        inv.setItem(compassSlot, lobbyItems.createCompass());
        inv.setHeldItemSlot(compassSlot);

        if (getConfig().getBoolean("visibility-toggle.enabled", true)) {
            int visSlot = Math.max(0, Math.min(8, getConfig().getInt("visibility-toggle.slot", 6)));
            inv.setItem(visSlot, lobbyItems.createVisibilityDye(!listener.hasPlayersHidden(player)));
        }

        if (bossBar != null && getConfig().getBoolean("bossbar.enabled", true)) {
            player.showBossBar(bossBar);
        }
        scoreboard.update(player);

        if (showWelcome) {
            Title title = Title.title(
                    ColorUtil.mm(getConfig().getString("welcome.title", "<bold><gradient:#FFD27D:#FF7A00:#E65100>Witamy na FoxMC</gradient></bold>")),
                    ColorUtil.mm(getConfig().getString("welcome.subtitle", "<gradient:#FFE0A3:#FF941A>Wybierz tryb kompasem!</gradient>")),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(3200), Duration.ofMillis(800))
            );
            player.showTitle(title);
            player.sendActionBar(ColorUtil.mm(getConfig().getString("welcome.actionbar", "")));
            for (String line : getConfig().getStringList("welcome.chat-lines")) {
                player.sendMessage(ColorUtil.mm(line));
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.25f);
        }
    }

    public void cleanupLobbyState(Player player) {
        hideBossBar(player);
        scoreboard.clear(player);
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (lobbyItems.isLobbyItem(item)) {
                inv.setItem(i, null);
            }
        }
    }

    public void hideBossBar(Player player) {
        if (bossBar != null) {
            player.hideBossBar(bossBar);
        }
    }

    public void reloadBossBar() {
        if (bossBarTask != null) {
            bossBarTask.cancel();
            bossBarTask = null;
        }
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(bossBar);
            }
        }
        if (!getConfig().getBoolean("bossbar.enabled", true)) {
            bossBar = null;
            return;
        }
        List<String> msgs = getConfig().getStringList("bossbar.messages");
        if (msgs.isEmpty()) {
            msgs = List.of("<bold><gradient:#FFD27D:#FF7A00:#E65100>Witamy na FoxMC!</gradient></bold>");
        }
        final List<String> messages = msgs;
        bossBarIndex = 0;
        bossBar = BossBar.bossBar(
                ColorUtil.mm(messages.get(0)),
                1.0f,
                BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS
        );
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isLobbyWorld(p.getWorld())) {
                p.showBossBar(bossBar);
            }
        }
        long periodTicks = Math.max(40L, getConfig().getLong("bossbar.interval-seconds", 6L) * 20L);
        bossBarTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (bossBar == null || messages.isEmpty()) return;
            bossBarIndex = (bossBarIndex + 1) % messages.size();
            bossBar.name(ColorUtil.mm(messages.get(bossBarIndex)));
        }, periodTicks, periodTicks);
    }

    private void startScoreboardTask() {
        scoreboardTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!getConfig().getBoolean("scoreboard.enabled", true)) return;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (isLobbyWorld(p.getWorld())) {
                    scoreboard.update(p);
                }
            }
        }, 20L, 20L);
    }

    private void startAmbientParticlesTask() {
        particleTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            String worldName = getConfig().getString("world-name", "lobby");
            World w = Bukkit.getWorld(worldName);
            if (w == null || w.getPlayers().isEmpty()) return;
            w.spawnParticle(Particle.WAX_ON, 0.5, 65.8, 38.5, 4, 3.0, 0.5, 3.0, 0.01);
            w.spawnParticle(Particle.END_ROD, 0.5, 72.5, -0.5, 3, 0.6, 0.4, 0.6, 0.01);
            w.spawnParticle(Particle.FLAME, -30.0, 66.8, 0.5, 2, 4.0, 0.4, 3.0, 0.01);
            w.spawnParticle(Particle.FLAME, 30.0, 66.8, 0.5, 2, 4.0, 0.4, 3.0, 0.01);
        }, 25L, 25L);
    }

    public String prefix() {
        return getConfig().getString("messages.prefix", "<bold><gradient:#FFD27D:#FF7A00:#E65100>FoxMC</gradient></bold> <dark_gray>»</dark_gray> ");
    }

    public LobbyBuilder getLobbyBuilder() { return lobbyBuilder; }
    public LobbyItems getLobbyItems() { return lobbyItems; }
    public ModeSelectorGUI getModeSelectorGUI() { return modeSelectorGUI; }
}
