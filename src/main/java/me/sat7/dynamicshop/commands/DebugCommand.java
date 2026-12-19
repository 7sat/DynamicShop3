package me.sat7.dynamicshop.commands;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.files.CustomConfig;
import me.sat7.dynamicshop.guis.UIManager;
import me.sat7.dynamicshop.transactions.Calc;
import me.sat7.dynamicshop.utilities.*;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * /dsdebug — Folia 分支用的內部診斷指令。
 * 權限 dshop.debug 預設為 false（OP 也沒有），只給控制台或明確授權的管理員使用。
 */
public final class DebugCommand implements TabExecutor, org.bukkit.event.Listener
{
    /** 沒有權限的玩家看不到這個指令（不出現在 Tab 補全與指令清單）。 */
    @org.bukkit.event.EventHandler
    public void onCommandSend(org.bukkit.event.player.PlayerCommandSendEvent e)
    {
        if (!e.getPlayer().hasPermission(PERMISSION))
            e.getCommands().removeIf(c -> c.equalsIgnoreCase("dsdebug") || c.equalsIgnoreCase("dynamicshop:dsdebug"));
    }

    public static final String PERMISSION = "dshop.debug";
    private static final List<String> SUBS = Arrays.asList("status", "selftest", "scheduler", "stress", "save", "dump", "reloadshops");

    private static boolean allowed(CommandSender sender)
    {
        return !(sender instanceof Player) || sender.hasPermission(PERMISSION);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args)
    {
        if (!allowed(sender))
        {
            sender.sendMessage("§cUnknown command.");
            return true;
        }

        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (sub)
        {
            case "status":
                DataLock.run(() -> status(sender));
                break;
            case "selftest":
                DataLock.run(() -> selfTest(sender));
                break;
            case "scheduler":
                schedulerTest(sender);
                break;
            case "stress":
                stressTest(sender);
                break;
            case "save":
                DataLock.run(() ->
                {
                    LogUtil.SaveLogToCSV();
                    UserUtil.SaveTradeLimitDataToYML();
                    UserUtil.ccUser.save();
                    ShopUtil.ForceSaveAllShop();
                });
                msg(sender, "§a已強制儲存所有商店、使用者資料與交易紀錄。");
                break;
            case "dump":
                DataLock.run(() ->
                {
                    boolean old = DynamicShop.DEBUG_MODE;
                    DynamicShop.DEBUG_MODE = true;
                    DynamicShop.DebugLog();
                    DynamicShop.DEBUG_MODE = old;
                });
                msg(sender, "§a內部狀態已輸出到控制台。");
                break;
            case "reloadshops":
                DataLock.run(() ->
                {
                    ShopUtil.ReloadAllShop();
                    RotationUtil.Reload();
                });
                msg(sender, "§a已重新載入所有商店與輪替排程。商店數：" + ShopUtil.shopConfigFiles.size());
                break;
            default:
                msg(sender, "§e/dsdebug <" + String.join("|", SUBS) + ">");
        }
        return true;
    }

    private static void msg(CommandSender sender, String text)
    {
        sender.sendMessage("§3[DS-Debug] §f" + text);
        // RCON 連線會在非同步結果回來前關閉，非玩家的結果同時寫入伺服器記錄檔。
        if (!(sender instanceof Player) && !(sender instanceof org.bukkit.command.ConsoleCommandSender))
            DynamicShop.plugin.getLogger().info("[DS-Debug] " + text.replaceAll("§.", ""));
    }

    private static void status(CommandSender sender)
    {
        msg(sender, "版本：" + DynamicShop.plugin.getPluginMeta().getVersion()
                + " / 伺服器：" + Bukkit.getName() + " " + Bukkit.getMinecraftVersion());
        msg(sender, "目前執行緒：" + Thread.currentThread().getName()
                + " / global tick thread=" + Bukkit.isGlobalTickThread());
        msg(sender, "經濟：" + (DynamicShop.getEconomy() == null ? "§c未連接" : DynamicShop.getEconomy().getName()));
        msg(sender, "PlaceholderAPI：" + DynamicShop.isPapiExist);
        msg(sender, "商店數：" + ShopUtil.shopConfigFiles.size()
                + " / 待存檔：" + ShopUtil.shopDirty.values().stream().filter(Boolean::booleanValue).count()
                + " / 輪替排程：" + RotationUtil.RotationTaskMap.size());
        msg(sender, "開啟中 GUI：" + UIManager.GetOpenUICount()
                + " / 等待輸入：" + UserUtil.userTempData.values().stream().filter(s -> s != null && !s.isEmpty()).count()
                + " / 未寫入紀錄檔：" + LogUtil.log.size());
    }

    /** 逐一檢查每個商店、每個商品：材質能否解析、能否建立物品、價格計算是否正常。 */
    private static void selfTest(CommandSender sender)
    {
        int shops = 0, items = 0, problems = 0;
        List<String> report = new ArrayList<>();

        for (Map.Entry<String, CustomConfig> entry : new TreeMap<>(ShopUtil.shopConfigFiles).entrySet())
        {
            shops++;
            String shopName = entry.getKey();
            CustomConfig cc = entry.getValue();
            FileConfiguration data = cc == null ? null : cc.get();
            if (data == null)
            {
                problems++;
                report.add(shopName + "：設定檔為 null");
                continue;
            }
            if (!data.contains("Options"))
            {
                problems++;
                report.add(shopName + "：缺少 Options 區段");
            }

            for (String key : data.getKeys(false))
            {
                int idx;
                try
                {
                    idx = Integer.parseInt(key);
                }
                catch (NumberFormatException e)
                {
                    continue;
                }
                String matName = data.getString(key + ".mat");
                if (matName == null)
                    continue;
                items++;

                Material mat = ItemsUtil.MaterialOr(matName, null);
                if (mat == null)
                {
                    problems++;
                    report.add(shopName + "#" + idx + "：無效材質 " + matName);
                    continue;
                }

                try
                {
                    ItemStack is = new ItemStack(mat);
                    Object meta = data.get(key + ".itemStack");
                    if (meta != null && !(meta instanceof ItemMeta))
                    {
                        problems++;
                        report.add(shopName + "#" + idx + "：itemStack 不是 ItemMeta（" + meta.getClass().getSimpleName() + "）");
                    }
                    else if (meta != null)
                        is.setItemMeta((ItemMeta) meta);

                    if (data.contains(key + ".value"))
                    {
                        Calc.calcTotalCost(shopName, key, 64);
                        Calc.calcTotalCost(shopName, key, -64);
                        double buy = Calc.getCurrentPrice(shopName, key, true);
                        double sell = Calc.getCurrentPrice(shopName, key, false);
                        if (Double.isNaN(buy) || Double.isInfinite(buy) || Double.isNaN(sell) || Double.isInfinite(sell) || buy < 0 || sell < 0)
                        {
                            problems++;
                            report.add(shopName + "#" + idx + "：價格異常 buy=" + buy + " sell=" + sell);
                        }
                    }
                }
                catch (Throwable t)
                {
                    problems++;
                    report.add(shopName + "#" + idx + "：" + t.getClass().getSimpleName() + " " + t.getMessage());
                }
            }
        }

        msg(sender, "自我檢查完成：商店 " + shops + "、商品 " + items + "、問題 " + (problems == 0 ? "§a0" : "§c" + problems));
        int shown = 0;
        for (String line : report)
        {
            if (shown++ >= 20)
            {
                msg(sender, "§7…其餘 " + (report.size() - 20) + " 筆請看控制台");
                break;
            }
            msg(sender, "§c- " + line);
        }
        for (String line : report)
            DynamicShop.plugin.getLogger().warning("[selftest] " + line);

        // 存檔測試：原子寫入暫存檔再刪除
        try
        {
            File test = new File(DynamicShop.plugin.getDataFolder(), ".dsdebug-write-test.yml");
            CustomConfig.writeAtomic(test, "ok: true\n");
            String read = new String(Files.readAllBytes(test.toPath()), StandardCharsets.UTF_8);
            Files.deleteIfExists(test.toPath());
            msg(sender, "存檔測試：" + (read.contains("ok: true") ? "§a正常" : "§c內容不符"));
        }
        catch (Exception e)
        {
            msg(sender, "存檔測試：§c失敗 " + e);
        }
    }

    /** 確認 global / async / player 三種排程都能正常執行並回報執行緒。 */
    private static void schedulerTest(CommandSender sender)
    {
        AtomicInteger done = new AtomicInteger();
        int expected = sender instanceof Player ? 3 : 2;
        Runnable finish = () ->
        {
            if (done.incrementAndGet() == expected)
                msg(sender, "§a排程測試全部完成（" + expected + "/" + expected + "）");
        };

        DSScheduler.runGlobal("debug global", () ->
        {
            msg(sender, "global → " + Thread.currentThread().getName() + " (global=" + Bukkit.isGlobalTickThread() + ")");
            finish.run();
        });
        DSScheduler.runAsync("debug async", () ->
        {
            msg(sender, "async → " + Thread.currentThread().getName());
            finish.run();
        });
        if (sender instanceof Player)
        {
            Player p = (Player) sender;
            DSScheduler.runForPlayer(p, "debug player", () ->
            {
                msg(sender, "player → " + Thread.currentThread().getName() + " (owns player=" + Bukkit.isOwnedByCurrentRegion(p) + ")");
                finish.run();
            });
        }
    }

    /** 多執行緒壓力測試：8 條 async 執行緒同時在資料鎖內讀取所有商店價格，確認沒有例外或死鎖。 */
    private static void stressTest(CommandSender sender)
    {
        final int threads = 8, rounds = 200;
        AtomicInteger finished = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        long start = System.nanoTime();
        msg(sender, "壓力測試開始：" + threads + " 執行緒 × " + rounds + " 回合");
        for (int t = 0; t < threads; t++)
        {
            DSScheduler.runAsync("debug stress", () ->
            {
                for (int r = 0; r < rounds; r++)
                {
                    try
                    {
                        DataLock.run(() ->
                        {
                            for (Map.Entry<String, CustomConfig> e : ShopUtil.shopConfigFiles.entrySet())
                            {
                                FileConfiguration d = e.getValue().get();
                                for (String key : d.getKeys(false))
                                    if (d.contains(key + ".value"))
                                        Calc.getCurrentPrice(e.getKey(), key, true);
                            }
                            UserUtil.userTempData.get(UUID.randomUUID());
                        });
                    }
                    catch (Throwable ex)
                    {
                        if (errors.incrementAndGet() == 1)
                            DynamicShop.plugin.getLogger().log(java.util.logging.Level.WARNING, "[stress] error", ex);
                    }
                }
                if (finished.incrementAndGet() == threads)
                    msg(sender, (errors.get() == 0 ? "§a" : "§c") + "壓力測試完成：錯誤 " + errors.get()
                            + "，耗時 " + (System.nanoTime() - start) / 1_000_000 + " ms");
            });
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args)
    {
        if (!allowed(sender) || args.length != 1)
            return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (String s : SUBS)
            if (s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                out.add(s);
        return out;
    }
}
