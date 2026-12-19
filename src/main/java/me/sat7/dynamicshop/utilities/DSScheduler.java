package me.sat7.dynamicshop.utilities;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.sat7.dynamicshop.DynamicShop;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Folia 相容的排程工具。
 * <p>
 * Folia 不支援 {@code Bukkit.getScheduler()}（呼叫會直接拋出 UnsupportedOperationException），
 * 這裡統一改用 Paper/Folia 的 GlobalRegionScheduler、AsyncScheduler 與 EntityScheduler。
 * <ul>
 *     <li>global：不屬於任何區域的全域邏輯（商店價格波動、輪替、控制台指令）。</li>
 *     <li>async：檔案 I/O（存檔、備份、記錄檔）。</li>
 *     <li>player：任何碰到玩家背包 / 開關 GUI 的動作，必須在該玩家所屬的區域執行緒上執行。</li>
 * </ul>
 * 所有工作都包了一層例外處理，避免單一錯誤讓排程中斷或洗版。
 */
public final class DSScheduler
{
    private DSScheduler()
    {
    }

    /** 可取消的排程工作。 */
    public static final class Task
    {
        private final ScheduledTask handle;

        private Task(ScheduledTask handle)
        {
            this.handle = handle;
        }

        public void cancel()
        {
            if (handle != null && !handle.isCancelled())
                handle.cancel();
        }

        public boolean isCancelled()
        {
            return handle == null || handle.isCancelled();
        }
    }

    private static Plugin plugin()
    {
        return DynamicShop.plugin;
    }

    private static boolean pluginEnabled()
    {
        return DynamicShop.plugin != null && DynamicShop.plugin.isEnabled();
    }

    private static Runnable safe(String name, Runnable runnable)
    {
        return () ->
        {
            try
            {
                runnable.run();
            }
            catch (Throwable t)
            {
                if (DynamicShop.plugin != null)
                    DynamicShop.plugin.getLogger().log(Level.SEVERE, "Error while running task '" + name + "'", t);
            }
        };
    }

    private static long ticks(long ticks)
    {
        return Math.max(1L, ticks);
    }

    // ------------------------------------------------------------------ global

    public static Task runGlobal(String name, Runnable runnable)
    {
        if (!pluginEnabled())
            return new Task(null);
        Runnable r = safe(name, runnable);
        return new Task(Bukkit.getGlobalRegionScheduler().run(plugin(), t -> r.run()));
    }

    public static Task runGlobalLater(String name, Runnable runnable, long delayTicks)
    {
        if (!pluginEnabled())
            return new Task(null);
        Runnable r = safe(name, runnable);
        return new Task(Bukkit.getGlobalRegionScheduler().runDelayed(plugin(), t -> r.run(), ticks(delayTicks)));
    }

    public static Task runGlobalTimer(String name, Runnable runnable, long delayTicks, long periodTicks)
    {
        if (!pluginEnabled())
            return new Task(null);
        Runnable r = safe(name, runnable);
        return new Task(Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin(), t -> r.run(), ticks(delayTicks), ticks(periodTicks)));
    }

    // ------------------------------------------------------------------ async

    public static Task runAsync(String name, Runnable runnable)
    {
        if (!pluginEnabled())
            return new Task(null);
        Runnable r = safe(name, runnable);
        return new Task(Bukkit.getAsyncScheduler().runNow(plugin(), t -> r.run()));
    }

    public static Task runAsyncTimer(String name, Runnable runnable, long delayTicks, long periodTicks)
    {
        if (!pluginEnabled())
            return new Task(null);
        Runnable r = safe(name, runnable);
        return new Task(Bukkit.getAsyncScheduler().runAtFixedRate(plugin(), t -> r.run(),
                ticks(delayTicks) * 50L, ticks(periodTicks) * 50L, TimeUnit.MILLISECONDS));
    }

    // ------------------------------------------------------------------ player (entity)

    /**
     * 在玩家所屬的區域執行緒上「下一個 tick」執行（玩家離線時不執行）。
     * 與舊版 runTask 一樣延後一個 tick，避免在 InventoryClickEvent 中直接開關背包。
     */
    public static void runForPlayer(Player player, String name, Runnable runnable)
    {
        runForPlayerLater(player, name, runnable, 1L);
    }

    public static void runForPlayerLater(Player player, String name, Runnable runnable, long delayTicks)
    {
        if (player == null || !pluginEnabled())
            return;
        Runnable r = safe(name, runnable);
        player.getScheduler().runDelayed(plugin(), t ->
        {
            if (player.isOnline())
                r.run();
        }, null, ticks(delayTicks));
    }

    /** 已在玩家所屬執行緒上就立即執行，否則排到玩家的執行緒。 */
    public static void runForPlayerNow(Player player, String name, Runnable runnable)
    {
        if (player == null)
            return;
        if (Bukkit.isOwnedByCurrentRegion(player))
            safe(name, runnable).run();
        else
            runForPlayer(player, name, runnable);
    }

    // ------------------------------------------------------------------ commands

    /** 以控制台身分執行指令。Folia 規定控制台指令必須在全域區域執行緒上派發。 */
    public static void dispatchConsoleCommand(String command)
    {
        if (command == null || command.isEmpty())
            return;
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        if (Bukkit.isGlobalTickThread())
            safe("console command", () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)).run();
        else
            runGlobal("console command", () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
    }

    /** 以玩家身分執行指令（在玩家的區域執行緒上）。 */
    public static void dispatchPlayerCommand(Player player, String command)
    {
        if (player == null || command == null || command.isEmpty())
            return;
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        runForPlayerNow(player, "player command", () -> player.performCommand(cmd));
    }

    // ------------------------------------------------------------------ lifecycle

    public static void cancelAll()
    {
        if (DynamicShop.plugin == null)
            return;
        try
        {
            Bukkit.getGlobalRegionScheduler().cancelTasks(plugin());
        }
        catch (Throwable ignored)
        {
        }
        try
        {
            Bukkit.getAsyncScheduler().cancelTasks(plugin());
        }
        catch (Throwable ignored)
        {
        }
    }
}
