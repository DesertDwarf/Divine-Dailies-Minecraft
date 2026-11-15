package dev.xpchurch.divinedailies;

import dev.xpchurch.divinedailies.command.DailiesCommand;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.service.ActivityTracker;
import dev.xpchurch.divinedailies.service.ChecklistService;
import dev.xpchurch.divinedailies.service.PlayerDataManager;
import dev.xpchurch.divinedailies.service.ReminderService;
import dev.xpchurch.divinedailies.service.VerseService;
import dev.xpchurch.divinedailies.store.YamlPlayerStore;
import dev.xpchurch.divinedailies.ui.Checklist;
import dev.xpchurch.divinedailies.ui.Menu;
import dev.xpchurch.divinedailies.ui.Menus;
import dev.xpchurch.divinedailies.ui.VerseView;
import dev.xpchurch.divinedailies.ui.bedrock.BedrockSupport;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Objects;

/** Divine Dailies for Paper: the XP Church WoW addon's checklist, verses and reminders. */
// Not final: MockBukkit subclasses the plugin class in tests.
public class DivineDailiesPlugin extends JavaPlugin implements Listener {
    private PluginConfig config;
    private PlayerDataManager data;
    private ChecklistService checklist;
    private ReminderService reminders;
    private ActivityTracker activity;
    private final VerseService verseData = new VerseService();
    private VerseView verses;
    private BedrockSupport bedrock = BedrockSupport.None.INSTANCE;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        config = PluginConfig.load(getConfig(), getLogger());
        loadVerses();

        data = new PlayerDataManager(this, new YamlPlayerStore(getDataFolder().toPath().resolve("players"), getLogger()));
        checklist = new ChecklistService(this);
        reminders = new ReminderService(this);
        activity = new ActivityTracker(this);
        verses = new VerseView(this);
        bedrock = BedrockSupport.create(this);

        var plugins = getServer().getPluginManager();
        plugins.registerEvents(this, this);
        plugins.registerEvents(activity, this);
        plugins.registerEvents(new Menus(this), this);

        DailiesCommand command = new DailiesCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(command.node(), "Divine Dailies: your daily and weekly checklist", List.of()));

        Bukkit.getScheduler().runTaskTimer(this, reminders::tick, 20, 20);

        // A reload (or a late enable) with players already online: load them now.
        for (Player player : Bukkit.getOnlinePlayers()) data.attach(player, record -> ready(player, record, false));

        getLogger().info("Timezone " + config.zone() + (bedrock == BedrockSupport.None.INSTANCE
                ? "; no Floodgate, so Bedrock players get chest menus." : "; Floodgate forms for Bedrock players."));
    }

    @Override
    public void onDisable() {
        // Open menus belong to this plugin's classes; close them before they go away.
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Menus.topHolder(player) instanceof Menu) player.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
        }
        if (data != null) data.saveAllAndClose();
    }

    /** /dailies reload: config and verses. Player records and timers are left alone. */
    public String reload() {
        reloadConfig();
        config = PluginConfig.load(getConfig(), getLogger());
        String verseSource = loadVerses();
        return "Reloaded the config and verses (" + verseData.dayCount() + " days from " + verseSource
                + "). Timezone: " + config.zone() + ".";
    }

    /** Re-reads the in-memory config without loading config.yml from disk. Tests only. */
    public void reloadAfterConfigEdit() {
        config = PluginConfig.load(getConfig(), getLogger());
    }

    private String loadVerses() {
        String used = verseData.load(getDataFolder().toPath().resolve("verses.json"),
                () -> Objects.requireNonNull(getResource("verses.json"), "verses.json missing from the jar"), getLogger());
        getLogger().info("Loaded " + verseData.dayCount() + " verses from " + used + ".");
        return used;
    }

    // Join and quit ------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) data.preload(event.getUniqueId());
        else data.discardPreload(event.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        data.attach(player, record -> ready(player, record, true));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        data.detach(event.getPlayer().getUniqueId());
    }

    /** The player's record is loaded: start a new period if one began, restart timers, greet. */
    private void ready(Player player, PlayerData record, boolean joined) {
        checklist.ensurePeriods(player, record);
        reminders.restartAll(player, record);
        if (!joined) return;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline() || data.get(player) == null) return;
            if (record.settings.openOnLogin) {
                // Skipped (not queued) if anything else is open or they're in danger.
                if (Menus.canOpenNow(player) && !activity.session(player).anyWindowOpen()) Checklist.open(this, player);
            } else if (!config.joinHint().isBlank()) {
                Chat.send(player, config.joinHint());
            }
        }, config.joinOpenDelayTicks());
    }

    // Accessors ----------------------------------------------------------------------------------

    public PluginConfig config() {
        return config;
    }

    public PlayerDataManager data() {
        return data;
    }

    public ChecklistService checklist() {
        return checklist;
    }

    public ReminderService reminders() {
        return reminders;
    }

    public ActivityTracker activity() {
        return activity;
    }

    public VerseService verseData() {
        return verseData;
    }

    public VerseView verses() {
        return verses;
    }

    public BedrockSupport bedrock() {
        return bedrock;
    }
}
