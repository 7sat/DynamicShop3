package me.sat7.dynamicshop.guis;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.utilities.DSScheduler;
import me.sat7.dynamicshop.utilities.DataLock;
import me.sat7.dynamicshop.utilities.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class UIManager implements Listener
{
    /**
     * 目前開啟中的插件 GUI。以 UUID 為 key（不保留 Player 物件，避免玩家重連後殘留舊實例）。
     * Folia 下多個區域執行緒會同時讀寫，因此使用 ConcurrentHashMap。
     */
    private static final Map<UUID, InGameUI> currentUI = new ConcurrentHashMap<>();
    /** 每位玩家開啟中的 GUI 背包，用來確認關閉事件屬於哪一個 GUI。 */
    private static final Map<UUID, Inventory> currentInventory = new ConcurrentHashMap<>();

    public static void DebugLog()
    {
        DynamicShop.console.sendMessage("currentUI: size" + currentUI.size());
        for (Map.Entry<UUID, InGameUI> entry : currentUI.entrySet())
            DynamicShop.console.sendMessage(entry.getKey() + ": " + entry.getValue().uiType);
    }

    public static int GetOpenUICount()
    {
        return currentUI.size();
    }

    @EventHandler
    public void OnClose(InventoryCloseEvent e)
    {
        if (!(e.getPlayer() instanceof Player))
            return;

        UUID uuid = e.getPlayer().getUniqueId();
        Inventory open = currentInventory.get(uuid);
        // 只有在關閉的是插件 GUI 時才移除（避免切換 GUI 時誤刪新 GUI 的狀態）。
        if (open == null || open.equals(e.getInventory()))
        {
            currentUI.remove(uuid);
            currentInventory.remove(uuid);
        }
    }

    public static void OnPlayerQuit(Player p)
    {
        if (p == null)
            return;
        currentUI.remove(p.getUniqueId());
        currentInventory.remove(p.getUniqueId());
    }

    public static void Open(Player player, Inventory inventory, InGameUI inGameUI)
    {
        if (player == null || inventory == null || inGameUI == null)
            return;

        // 延後一個 tick，並在玩家所屬的區域執行緒上開啟（Folia 規定）。
        DSScheduler.runForPlayer(player, "open gui", () -> DataLock.run(() ->
        {
            player.openInventory(inventory); // 가장 먼저 불려야함. (버킷에서 새 인벤이 열릴때 기존의 것이 닫힘처리됨)

            currentUI.put(player.getUniqueId(), inGameUI);
            currentInventory.put(player.getUniqueId(), inventory);
        }));
    }

    public static boolean IsPlayerUsingPluginGUI(Player player)
    {
        if (player == null)
            return false;

        return currentUI.get(player.getUniqueId()) != null;
    }

    public static InGameUI.UI_TYPE GetPlayerCurrentUIType(Player player)
    {
        if (player == null)
            return null;

        InGameUI ui = currentUI.get(player.getUniqueId());
        return ui == null ? null : ui.uiType;
    }

    public static void OnClickUpperInventory(InventoryClickEvent e)
    {
        Player player = (Player) e.getWhoClicked();
        InGameUI inGameUI = currentUI.get(player.getUniqueId());
        if (inGameUI == null)
            return;

        SoundUtil.playerSoundEffect(player, "click");
        inGameUI.OnClickUpperInventory(e);
    }

    public static void OnClickLowerInventory(InventoryClickEvent e)
    {
        Player player = (Player) e.getWhoClicked();
        InGameUI inGameUI = currentUI.get(player.getUniqueId());
        if (inGameUI == null)
            return;

        SoundUtil.playerSoundEffect(player, "click");
        inGameUI.OnClickLowerInventory(e);
    }

    /** 由全域排程每秒呼叫：把刷新工作分派到每位玩家自己的區域執行緒。 */
    public static void RefreshUI()
    {
        for (Map.Entry<UUID, InGameUI> entry : currentUI.entrySet())
        {
            UUID uuid = entry.getKey();
            InGameUI ui = entry.getValue();

            if (ui == null)
                continue;

            if (ui.uiType != InGameUI.UI_TYPE.ItemTrade
                    && ui.uiType != InGameUI.UI_TYPE.Shop
                    && ui.uiType != InGameUI.UI_TYPE.RotationEditor)
                continue;

            Player p = Bukkit.getPlayer(uuid);
            if (p == null)
            {
                currentUI.remove(uuid);
                currentInventory.remove(uuid);
                continue;
            }

            p.getScheduler().run(DynamicShop.plugin, task -> DataLock.run(() ->
            {
                // 排程期間玩家可能已經換了 GUI 或關閉，只刷新仍然開著的同一個 GUI。
                if (currentUI.get(uuid) != ui)
                    return;
                try
                {
                    ui.RefreshUI();
                }
                catch (Throwable t)
                {
                    DynamicShop.plugin.getLogger().log(java.util.logging.Level.WARNING, "Failed to refresh GUI " + ui.uiType, t);
                }
            }), null);
        }
    }
}
