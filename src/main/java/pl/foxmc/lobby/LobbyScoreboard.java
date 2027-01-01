package pl.foxmc.lobby;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.List;

/**
 * Lekki pomaranczowy scoreboard boczny FoxMC (bez migotania dzieki Team prefixom).
 * Mozna go wylaczyc w config.yml (scoreboard.enabled: false), jesli uzywasz TAB.
 */
public class LobbyScoreboard {

    private static final String OBJ_NAME = "foxmc_lobby";
    private static final String[] ENTRIES = {
            "§0", "§1", "§2", "§3", "§4", "§5",
            "§6", "§7", "§8", "§9", "§a", "§b", "§c"
    };

    private final FoxMCLobbyPlugin plugin;

    public LobbyScoreboard(FoxMCLobbyPlugin plugin) {
        this.plugin = plugin;
    }

    public void update(Player player) {
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true)) {
            return;
        }
        Scoreboard board = player.getScoreboard();
        if (board == Bukkit.getScoreboardManager().getMainScoreboard() || board.getObjective(OBJ_NAME) == null) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = board.registerNewObjective(
                    OBJ_NAME,
                    Criteria.DUMMY,
                    ColorUtil.mm(plugin.getConfig().getString("scoreboard.title", "<bold><gradient:#FFD27D:#FF7A00:#E65100>  FOXMC  </gradient></bold>"))
            );
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            player.setScoreboard(board);
        }

        Objective obj = board.getObjective(OBJ_NAME);
        if (obj == null) return;
        obj.displayName(ColorUtil.mm(plugin.getConfig().getString("scoreboard.title", "<bold><gradient:#FFD27D:#FF7A00:#E65100>  FOXMC  </gradient></bold>")));

        String rank = player.isOp()
                ? plugin.getConfig().getString("scoreboard.op-rank", "<bold><gradient:#FFD27D:#FF6A00:#E65100>Właściciel</gradient></bold>")
                : plugin.getConfig().getString("scoreboard.default-rank", "<gradient:#FFCC80:#FF8C00>Gracz</gradient>");
        String sector = plugin.getConfig().getString("scoreboard.sector", "LOBBY_1");
        String website = plugin.getConfig().getString("scoreboard.website", "foxmc.pl");
        String discord = plugin.getConfig().getString("scoreboard.discord", "dc.foxmc.pl");
        int totalOnline = Bukkit.getOnlinePlayers().size();
        int ping = Math.max(0, player.getPing());

        List<Component> lines = List.of(
                ColorUtil.mm("<gradient:#FFD27D:#FF7A00>━━━━━━━━━━━━━━</gradient>"),
                ColorUtil.mm("<gold>●</gold> <gradient:#FFE0A3:#FF941A>Nick:</gradient> <white>" + player.getName() + "</white> <gray>" + ping + "ms</gray>"),
                ColorUtil.mm("<gold>★</gold> <gradient:#FFE0A3:#FF941A>Ranga:</gradient> " + rank),
                Component.empty(),
                ColorUtil.mm("<bold><gradient:#FFD27D:#FF8C00>LISTA TRYBÓW:</gradient></bold>"),
                ColorUtil.mm("<gold>»</gold> <gradient:#FFD27D:#FF7A00:#E65100>SKYPRAC</gradient> <dark_gray>‖</dark_gray> <white>" + totalOnline + "os.</white>"),
                ColorUtil.mm("<gold>»</gold> <gradient:#FFD27D:#FF7A00:#E65100>BOXPVP</gradient> <dark_gray>‖</dark_gray> <white>0os.</white>"),
                Component.empty(),
                ColorUtil.mm("<gradient:#FFE0A3:#FF941A>Na sieci:</gradient> <white>" + totalOnline + "os.</white>"),
                ColorUtil.mm("<gradient:#FFE0A3:#FF941A>Sektor:</gradient> <white>" + sector + "</white>"),
                ColorUtil.mm("<gradient:#FFD27D:#FF7A00>━━━━━━━━━━━━━━</gradient>"),
                ColorUtil.mm("<gradient:#FFCC80:#FF7A00>" + website + "</gradient> <dark_gray>|</dark_gray> <gradient:#FFCC80:#FF7A00>" + discord + "</gradient>")
        );

        int max = Math.min(lines.size(), ENTRIES.length);
        for (int i = 0; i < max; i++) {
            String entry = ENTRIES[i];
            String teamName = "fx_l_" + i;
            Team team = board.getTeam(teamName);
            if (team == null) {
                team = board.registerNewTeam(teamName);
                team.addEntry(entry);
            }
            team.prefix(lines.get(i));
            obj.getScore(entry).setScore(max - i);
        }
    }

    public void clear(Player player) {
        if (player.getScoreboard().getObjective(OBJ_NAME) != null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }
}
