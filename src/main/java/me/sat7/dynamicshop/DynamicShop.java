package me.sat7.dynamicshop;

import me.clip.placeholderapi.PlaceholderAPI;
import me.sat7.dynamicshop.commands.CMDManager;
import me.sat7.dynamicshop.commands.Optional;
import me.sat7.dynamicshop.commands.Root;
import me.sat7.dynamicshop.commands.Sell;
import me.sat7.dynamicshop.constants.Constants;
import me.sat7.dynamicshop.economyhook.JobsHook;
import me.sat7.dynamicshop.economyhook.PlayerpointHook;
import me.sat7.dynamicshop.events.JoinQuit;
import me.sat7.dynamicshop.events.OnChat;
import me.sat7.dynamicshop.events.OnClick;
import me.sat7.dynamicshop.events.OnSignClick;
import me.sat7.dynamicshop.files.CustomConfig;
import me.sat7.dynamicshop.guis.QuickSell;
import me.sat7.dynamicshop.guis.StartPage;
import me.sat7.dynamicshop.guis.UIManager;
import me.sat7.dynamicshop.utilities.*;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.milkbowl.vault.economy.Economy;
import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;

public final class DynamicShop extends JavaPlugin implements Listener
{
    private static Economy econ = null; // 볼트에 물려있는 이코노미
    public static Economy getEconomy()
    {
        return econ;
    }

    public static PlayerPointsAPI ppAPI;

    public static DynamicShop plugin;
    public static ConsoleCommandSender console;

    public static String dsPrefix(CommandSender commandSender)
    {
        Player player = null;
        if(commandSender instanceof Player)
            player = (Player) commandSender;

        return dsPrefix(player);
    }

    public static String dsPrefix(Player player)
    {
        String temp = dsPrefix_;

        if(ConfigUtil.GetUseHexColorCode())
            temp = LangUtil.TranslateHexColor(temp);

        if(isPapiExist && player != null && ConfigUtil.GetUsePlaceholderAPI())
            return PlaceholderAPI.setPlaceholders(player, temp);

        return temp;
    }

    public static String dsPrefix_ = "§3DShop3 §7| §f";

    public static CustomConfig ccSign = new CustomConfig();

    private DSScheduler.Task periodicRepetitiveTask;
    private DSScheduler.Task saveLogsTask;
    private DSScheduler.Task cullLogsTask;
    private DSScheduler.Task backupTask;
    private DSScheduler.Task shopSaveTask;
    private DSScheduler.Task userDataRepetitiveTask;

    public static boolean updateAvailable = false;
    public static String lastVersion = "";
    public static String yourVersion = "";

    public static UIManager uiManager;

    public static boolean isPapiExist;

    public static boolean DEBUG_LOG_ENABLED = false;
    public static void PrintConsoleDbgLog(String msg)
    {
        if (DEBUG_LOG_ENABLED)
            console.sendMessage(DynamicShop.dsPrefix_ + msg);
    }

    public static boolean DEBUG_MODE = false;
    public static void DebugLog()
    {
        if(!DEBUG_MODE)
            return;

        console.sendMessage("========== DEBUG LOG ==========");

        console.sendMessage("userTempData: size: " + UserUtil.userTempData.size());
        int idx = 0;
        for(Map.Entry<UUID, String> entry : UserUtil.userTempData.entrySet())
        {
            console.sendMessage(entry.getKey() + ": " + entry.getValue());
            idx++;
            if (idx > 9)
                break;
        }

        console.sendMessage("---------------------");

        console.sendMessage("userInteractItem: size: " + UserUtil.userInteractItem.size());
        idx = 0;
        for(Map.Entry<UUID, String> entry : UserUtil.userInteractItem.entrySet())
        {
            console.sendMessage(entry.getKey() + ": " + entry.getValue());
            idx++;
            if (idx > 9)
                break;
        }

        console.sendMessage("---------------------");

        console.sendMessage("ShopUtil.shopConfigFiles: size: " + ShopUtil.shopConfigFiles.size());
        for(Map.Entry<String, CustomConfig> entry : ShopUtil.shopConfigFiles.entrySet())
            console.sendMessage(entry.getKey() + ": " + entry.getValue());

        console.sendMessage("---------------------");

        console.sendMessage("ShopUtil.ShopUtil.shopDirty: size: " + ShopUtil.shopDirty.size());
        for(Map.Entry<String, Boolean> entry : ShopUtil.shopDirty.entrySet())
            console.sendMessage(entry.getKey() + ": " + entry.getValue());

        console.sendMessage("---------------------");

        UIManager.DebugLog();

        console.sendMessage("---------------------");

        console.sendMessage("RotationTaskMap: size: " + RotationUtil.RotationTaskMap.size());
        for(Map.Entry<String, DSScheduler.Task> entry : RotationUtil.RotationTaskMap.entrySet())
            console.sendMessage(entry.getKey() + ": " + entry.getValue());

        console.sendMessage("---------------------");

        for (Map.Entry<String, HashMap<String, HashMap<UUID, Integer>>> entry : UserUtil.tradingVolume.entrySet())
        {
            console.sendMessage(entry.getKey());
            for (Map.Entry<String, HashMap<UUID, Integer>> entry1 : UserUtil.tradingVolume.get(entry.getKey()).entrySet())
            {
                console.sendMessage(" - " + entry1.getKey());
                for (Map.Entry<UUID, Integer> entry2 : UserUtil.tradingVolume.get(entry.getKey()).get(entry1.getKey()).entrySet())
                {
                    console.sendMessage(" --- " + entry2.getKey() + " : " + entry2.getValue());
                }
            }
        }

        console.sendMessage("========== DEBUG LOG END ==========");
    }

    @Override
    public void onEnable()
    {
        plugin = this;
        console = plugin.getServer().getConsoleSender();

        if (!isFoliaOrPaperSchedulerAvailable())
        {
            getLogger().severe("This build of DynamicShop requires Folia/Paper 26.3+ (region schedulers not found). Disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        SetupVault();
    }

    private static boolean isFoliaOrPaperSchedulerAvailable()
    {
        try
        {
            Class.forName("io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler");
            return true;
        }
        catch (ClassNotFoundException e)
        {
            return false;
        }
    }

    private boolean initialized = false;

    private void Init()
    {
        if (initialized)
            return;
        initialized = true;

        DataLock.run(this::InitLocked);
    }

    private void InitLocked()
    {
        CMDManager.Init();

        registerEvents();
        initCommands();

        makeFolders();
        InitConfig();

        PeriodicRepetitiveTask();
        startSaveLogsTask();
        startCullLogsTask();
        StartBackupTask();
        StartShopSaveTask();
        StartUserDataTask();
        hookIntoJobs();
        hookIntoPlayerPoints();
        DiscordSRVHook.init();
        InitPapi();
        
        RotationUtil.RestartAllRotationTask();

        // 완료
        console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Enabled! :)");

        CheckUpdate();
        InitBstats();
    }

    // 볼트 이코노미 초기화
    private void SetupVault()
    {
        if (getServer().getPluginManager().getPlugin("Vault") == null)
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Disabled due to no Vault dependency found!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        else
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'Vault' Found");
        }

        SetupRSP();
    }

    private int setupRspRetryCount = 0;
    private void SetupRSP()
    {
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null)
        {
            econ = rsp.getProvider();

            Init();
        }
        else
        {
            if(setupRspRetryCount >= 3)
            {
                console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Disabled due to no Vault dependency found!");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }

            setupRspRetryCount++;
            //console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Economy provider not found. Retry... " + setupRspRetryCount + "/3");

            DSScheduler.runGlobalLater("vault setup", this::SetupRSP, 40L);
        }
    }

    private int ConvertVersionStringToNumber(String string)
    {
        String[] temp = string.replace("-snapshot","").split("\\.");
        if(temp.length != 3)
            return 1;

        try
        {
            int ret = Integer.parseInt(temp[0]) * 10000;
            ret += Integer.parseInt(temp[1]) * 100;
            ret += Integer.parseInt(temp[2]);

            return ret;
        }
        catch (Exception e)
        {
            return 1;
        }
    }

    private void CheckUpdate()
    {
        yourVersion = getDescription().getVersion();
        // Folia 分支版本與 SpigotMC 上的原版版本號不相容，預設不檢查更新（也不會對管理員顯示更新提示）。
        if (!getConfig().getBoolean("Folia.CheckUpdate", false))
            return;

        new UpdateChecker(this, UpdateChecker.PROJECT_ID).getVersion(version ->
        {
            try
            {
                lastVersion = version;
                yourVersion = getDescription().getVersion();

                int you = ConvertVersionStringToNumber(yourVersion);
                int last = ConvertVersionStringToNumber(lastVersion);

                if (last <= you)
                {
                    DynamicShop.updateAvailable = false;
                    DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Plugin is up to date!");
                } else
                {
                    DynamicShop.updateAvailable = true;
                    DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + "Plugin outdated!");
                    DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + UpdateChecker.getResourceUrl());
                }
            } catch (Exception e)
            {
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + "Failed to check update. Try again later.");
            }
        });
    }

    public static TextComponent CreateLink(final String text, boolean bold, ChatColor color, final String link) {
        final TextComponent component = new TextComponent(text);
        component.setBold(bold);
        component.setUnderlined(true);
        component.setColor(color);
        component.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, link));
        component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ComponentBuilder(link).create()));
        return component;
    }

    private void InitBstats()
    {
        try
        {
            int pluginId = 4258;
            Metrics metrics = new Metrics(this, pluginId);
        } catch (Exception e)
        {
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + "Failed to Init bstats : " + e);
        }
    }

    private void InitPapi()
    {
        isPapiExist = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
        if(isPapiExist)
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'PlaceholderAPI' Found");
        }
        else
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'PlaceholderAPI' Not Found");
        }
    }

    public void startSaveLogsTask()
    {
        if (ConfigUtil.GetSaveLogs())
        {
            if (saveLogsTask != null)
            {
                saveLogsTask.cancel();
            }
            saveLogsTask = DSScheduler.runAsyncTimer("save logs", LogUtil::SaveLogToCSV, 20L * 10L, 20L * 10L);
        }
    }

    public void startCullLogsTask()
    {
        if (ConfigUtil.GetCullLogs())
        {
            if (cullLogsTask != null)
            {
                cullLogsTask.cancel();
            }
            long period = Math.max(20L * 60L, 20L * 60L * (long) ConfigUtil.GetLogCullTimeMinutes());
            cullLogsTask = DSScheduler.runAsyncTimer("cull logs", LogUtil::cullLogs, 20L * 30L, period);
        }
    }

    public void StartUserDataTask()
    {
        if (userDataRepetitiveTask != null)
            userDataRepetitiveTask.cancel();

        userDataRepetitiveTask = DSScheduler.runGlobalTimer(
                "user data", () -> DataLock.run(UserUtil::RepetitiveTask), 20L * 5L, 20L * 60L * 60L
        );
    }

    public void PeriodicRepetitiveTask()
    {
        if (periodicRepetitiveTask != null)
        {
            periodicRepetitiveTask.cancel();
        }

        // 1000틱 = 50초 = 마인크래프트 1시간
        // 20틱 = 현실시간 1초
        periodicRepetitiveTask = DSScheduler.runGlobalTimer("periodic", () -> DataLock.run(this::RepeatAction), 20L, 20L);
    }

    private int repeatTaskCount = 0;
    private void RepeatAction()
    {
        repeatTaskCount++;

        //SimpleDateFormat sdf = new SimpleDateFormat("MM.dd.yyyy,HH.mm.ss");
        //String time = sdf.format(System.currentTimeMillis());
        //console.sendMessage(time + " / " + repeatTaskCount);

        if (repeatTaskCount == 25) // 25초 = 500틱 = 마인크래프트 30분
        {
            ShopUtil.randomChange(new Random());
            repeatTaskCount = 0;
        }
        UIManager.RefreshUI();
    }

    public void StartBackupTask()
    {
        if (backupTask != null)
        {
            backupTask.cancel();
            backupTask = null;
        }

        if (!ConfigUtil.GetShopYmlBackup_Enable())
            return;

        long interval = Math.max(20L * 60L, 20L * 60L * (long) ConfigUtil.GetShopYmlBackup_IntervalMinutes());
        backupTask = DSScheduler.runAsyncTimer("shop backup", ShopUtil::ShopYMLBackup, interval, interval);
    }

    public void StartShopSaveTask()
    {
        if (shopSaveTask != null)
        {
            shopSaveTask.cancel();
        }

        long interval = (20L * 10L);
        shopSaveTask = DSScheduler.runGlobalTimer("save shops", () -> DataLock.run(ShopUtil::SaveDirtyShop), interval, interval);
    }

    private void hookIntoJobs()
    {
        // Jobs
        if (getServer().getPluginManager().getPlugin("Jobs") == null)
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'Jobs Reborn' Not Found");
            JobsHook.jobsRebornActive = false;
        } else
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'Jobs Reborn' Found");
            JobsHook.jobsRebornActive = true;
        }
    }

    private void hookIntoPlayerPoints()
    {
        if (Bukkit.getPluginManager().isPluginEnabled("PlayerPoints"))
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'PlayerPoints' Found");
            ppAPI = PlayerPoints.getInstance().getAPI();
            PlayerpointHook.isPPActive = true;

        }
        else
        {
            console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'PlayerPoints' Not Found");
            PlayerpointHook.isPPActive = false;
        }
    }

    private void initCommands()
    {
        // 명령어 등록 (개별 클레스로 되어있는것들)
        // Folia：玩家指令在玩家的區域執行緒、控制台指令在全域執行緒上執行，
        // 兩者可能同時發生，因此所有指令都在資料鎖內執行。
        setLockedExecutor("DynamicShop", rootExecutor);
        setLockedExecutor("shop", shopExecutor);
        setLockedExecutor("sell", sellExecutor);

        // 內部診斷指令（權限 dshop.debug 預設 false）
        org.bukkit.command.PluginCommand debug = getCommand("dsdebug");
        if (debug != null)
        {
            me.sat7.dynamicshop.commands.DebugCommand debugCommand = new me.sat7.dynamicshop.commands.DebugCommand();
            debug.setExecutor(debugCommand);
            debug.setTabCompleter(debugCommand);
            getServer().getPluginManager().registerEvents(debugCommand, this);
        }

        // 자동완성
        getCommand("DynamicShop").setTabCompleter(this);
        getCommand("shop").setTabCompleter(this);
        getCommand("sell").setTabCompleter(this);
    }

    private static final Root rootExecutor = new Root();
    private static final Optional shopExecutor = new Optional();
    private static final Sell sellExecutor = new Sell();

    /**
     * 以玩家身分執行一行指令。
     * DynamicShop 自己的指令（/ds、/dynamicshop、/shop、/sell）直接呼叫處理器：
     * Folia 上在指令或 GUI 事件中再派發指令（performCommand / dispatchCommand）會被忽略。
     * 其他插件的指令延後一個 tick 在玩家的區域執行緒上執行。
     */
    public static void RunCommandAs(Player player, String line)
    {
        if (player == null || line == null)
            return;
        String cmd = line.trim();
        while (cmd.startsWith("/"))
            cmd = cmd.substring(1);
        if (cmd.isEmpty())
            return;

        String[] parts = cmd.split(" +");
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (label.startsWith("dynamicshop:"))
            label = label.substring("dynamicshop:".length());
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        org.bukkit.command.CommandExecutor executor;
        String commandName;
        switch (label)
        {
            case "dynamicshop":
            case "ds":
                executor = rootExecutor;
                commandName = "DynamicShop";
                break;
            case "shop":
                executor = shopExecutor;
                commandName = "shop";
                break;
            case "sell":
                executor = sellExecutor;
                commandName = "sell";
                break;
            default:
                executor = null;
                commandName = null;
        }

        if (executor == null)
        {
            DSScheduler.dispatchPlayerCommand(player, cmd);
            return;
        }

        org.bukkit.command.PluginCommand pluginCommand = plugin.getCommand(commandName);
        final String finalLabel = label;
        DataLock.run(() ->
        {
            try
            {
                executor.onCommand(player, pluginCommand, finalLabel, args);
            }
            catch (Exception e)
            {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Error while executing /" + finalLabel + " " + String.join(" ", args), e);
            }
        });
    }

    private void setLockedExecutor(String name, org.bukkit.command.CommandExecutor executor)
    {
        org.bukkit.command.PluginCommand command = getCommand(name);
        if (command == null)
        {
            getLogger().warning("Command '" + name + "' is missing from plugin.yml");
            return;
        }
        command.setExecutor((sender, cmd, label, args) -> DataLock.call(() ->
        {
            try
            {
                return executor.onCommand(sender, cmd, label, args);
            }
            catch (Exception e)
            {
                getLogger().log(java.util.logging.Level.SEVERE, "Error while executing /" + label + " " + String.join(" ", args), e);
                sender.sendMessage(dsPrefix(sender) + "§cAn internal error occurred. See console for details.");
                return true;
            }
        }));
    }

    private void registerEvents()
    {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new JoinQuit(), this);
        getServer().getPluginManager().registerEvents(new OnClick(), this);
        getServer().getPluginManager().registerEvents(new OnSignClick(), this);
        getServer().getPluginManager().registerEvents(new OnChat(), this);

        uiManager = new UIManager();
        getServer().getPluginManager().registerEvents(uiManager, this);
    }

    private void makeFolders()
    {
        File shopFolder = new File(getDataFolder(), "Shop");
        shopFolder.mkdir(); // new 하고 같은줄에서 바로 하면 폴더 안만들어짐.

        File rotationFolder = new File(getDataFolder(), "Rotation");
        rotationFolder.mkdir();

        File LogFolder = new File(getDataFolder(), "Log");
        LogFolder.mkdir();
    }

    private void InitConfig()
    {
        UserUtil.Init();
        ShopUtil.Reload();
        ConfigUtil.Load();

        LangUtil.setupLangFile(ConfigUtil.GetLanguage());  // ConfigUtil.Load() 보다 밑에 있어야함.
        LayoutUtil.Setup();

        StartPage.setupStartPageFile();
        setupSignFile();
        WorthUtil.setupWorthFile();
        SoundUtil.setupSoundFile();

        QuickSell.quickSellGui = new CustomConfig();
        QuickSell.SetupQuickSellGUIFile();
    }

    private void setupSignFile()
    {
        ccSign.setup("Sign", null);
        ccSign.get().options().copyDefaults(true);
        ccSign.save();
    }

    // 명령어 자동완성
    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String commandLabel, String[] args)
    {
        try
        {
            return DataLock.call(() -> TabCompleteUtil.onTabCompleteBody(this, sender, cmd, args));
        }
        catch (Exception e)
        {
            return java.util.Collections.emptyList();
        }
    }

    @Override
    public void onDisable()
    {
        DSScheduler.cancelAll();
        RotationUtil.RotationTaskMap.clear();

        if (econ != null && initialized)
        {
            try
            {
                DataLock.run(() ->
                {
                    LogUtil.SaveLogToCSV();
                    UserUtil.OnPluginDisable();
                    ShopUtil.ForceSaveAllShop();
                });
            }
            catch (Throwable t)
            {
                getLogger().log(java.util.logging.Level.SEVERE, "Failed to save data on disable", t);
            }
        }

        console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Disabled");
    }
}
