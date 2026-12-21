package me.sat7.dynamicshop.events;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.DynaShopAPI;
import me.sat7.dynamicshop.files.CustomConfig;
import me.sat7.dynamicshop.guis.StartPage;
import me.sat7.dynamicshop.utilities.ShopUtil;

import me.sat7.dynamicshop.utilities.UserUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncChatEvent;
import me.sat7.dynamicshop.utilities.DSScheduler;
import me.sat7.dynamicshop.utilities.DataLock;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventPriority;
import java.util.concurrent.ConcurrentHashMap;

import java.util.Map;
import java.util.UUID;

import static me.sat7.dynamicshop.utilities.LangUtil.t;
import static me.sat7.dynamicshop.utilities.MathUtil.Clamp;

public class OnChat implements Listener
{
    private static final Map<UUID, DSScheduler.Task> runnableMap = new ConcurrentHashMap<>();

    private static boolean isWaitingState(String userData)
    {
        return userData != null && (userData.contains("waitforPalette")
                || userData.contains("waitforInput")
                || userData.contains("waitForTradeUI")
                || userData.contains("waitforPageDelete")
                || userData.equals("sellCmd")
                || userData.equals("buyCmd"));
    }

    /** 取得 userInteractItem 的 "shop/idx" 資料，格式不正確時回傳 null。 */
    private static String[] interactData(UUID uuid)
    {
        String raw = UserUtil.userInteractItem.get(uuid);
        if (raw == null)
            return null;
        String[] temp = raw.split("/");
        return temp.length >= 2 ? temp : null;
    }

    public static void WaitForInput(Player player)
    {
        cancelRunnable(player);

        UUID uuid = player.getUniqueId();
        DSScheduler.Task task = DSScheduler.runGlobalLater("chat input timeout", () -> DataLock.run(() ->
        {
            runnableMap.remove(uuid);
            String userData = UserUtil.userTempData.get(uuid);
            if (userData == null)
                return;

            if (userData.contains("waitforPalette"))
            {
                UserUtil.userTempData.put(uuid, "");
                player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "MESSAGE.SEARCH_CANCELED"));
            } else if (userData.contains("waitforInput")
                    || userData.equals("waitforPageDelete") || userData.equals("sellCmd") || userData.equals("buyCmd")
                    || userData.contains("waitForTradeUI"))
            {
                UserUtil.userTempData.put(uuid, "");
                player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "MESSAGE.INPUT_CANCELED"));
            }
        }), 600);
        runnableMap.put(uuid, task);
    }

    private static void cancelRunnable(Player player)
    {
        DSScheduler.Task task = runnableMap.remove(player.getUniqueId());
        if (task != null)
            task.cancel();
    }

    /**
     * Paper 的 AsyncChatEvent 在非同步執行緒觸發。這裡只判斷是否要攔截訊息，
     * 實際處理（改資料、開 GUI）排到該玩家的區域執行緒並在資料鎖內執行。
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerChat(AsyncChatEvent e)
    {
        Player p = e.getPlayer();
        UUID uuid = p.getUniqueId();

        String userData = UserUtil.userTempData.get(uuid);
        if (!isWaitingState(userData))
            return;

        e.setCancelled(true);
        String message = PlainTextComponentSerializer.plainText().serialize(e.message());

        DSScheduler.runForPlayer(p, "chat input", () -> DataLock.run(() -> HandleInput(p, uuid, message)));
    }

    private static void HandleInput(Player p, UUID uuid, String message)
    {
        try
        {
            HandleInputInternal(p, uuid, message);
        }
        catch (NumberFormatException | ArrayIndexOutOfBoundsException ex)
        {
            UserUtil.userTempData.put(uuid, "");
            cancelRunnable(p);
            p.sendMessage(DynamicShop.dsPrefix(p) + t(p, "ERR.WRONG_DATATYPE"));
        }
    }

    private static void HandleInputInternal(Player p, UUID uuid, String message)
    {
        String userData = UserUtil.userTempData.get(uuid);
        if (userData == null || userData.isEmpty())
            return;

        if (userData.contains("waitforPalette"))
        {

            String s = userData.replace("waitforPalette", "");
            int subType = Integer.parseInt(s);

            String[] userInteractData = interactData(uuid);
            UserUtil.userTempData.put(uuid, "");
            if (userInteractData == null) { cancelRunnable(p); return; }
            DynaShopAPI.openItemPalette(p, subType, userInteractData[0], Integer.parseInt(userInteractData[1]), 1, message);
            cancelRunnable(p);
        } else if (userData.contains("waitforInput"))
        {

            String s = userData.replace("waitforInput", "");
            String[] temp = interactData(uuid);
            if (temp == null) { UserUtil.userTempData.put(uuid, ""); cancelRunnable(p); return; }

            switch (s)
            {
                case "btnName":
                    StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".displayName", "§3" + message);
                    break;
                case "btnLore":
                    StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".lore", "§f" + message);
                    break;
                case "btnAction":
                    StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".action", ChatColor.stripColor(message));
                    break;
                case "btnIconMeta":
                    String trimmed = ChatColor.stripColor(message).trim();
                    if (trimmed.toLowerCase(java.util.Locale.ROOT).startsWith("head:"))
                    {
                        String val = trimmed.substring(5).trim();
                        StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".icon", "PLAYER_HEAD");
                        StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".itemStack", null);
                        if (val.startsWith("http://") || val.startsWith("https://") || val.length() > 32)
                        {
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".skullTexture", val);
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".skullOwner", null);
                        }
                        else
                        {
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".skullOwner", val);
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".skullTexture", null);
                        }
                    }
                    else
                    {
                        int cmdVal = Integer.parseInt(trimmed);
                        if (cmdVal <= 0)
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".customModelData", null);
                        else
                            StartPage.ccStartPage.get().set("Buttons." + temp[1] + ".customModelData", cmdVal);
                    }
                    break;
            }

            StartPage.ccStartPage.save();

            UserUtil.userTempData.put(uuid, "");
            DynaShopAPI.openStartPage(p);
            cancelRunnable(p);
        } else if (userData.contains("waitForTradeUI"))
        {

            String[] temp = interactData(uuid);
            CustomConfig shopData = temp == null ? null : ShopUtil.shopConfigFiles.get(temp[0]);
            if (shopData == null) { UserUtil.userTempData.put(uuid, ""); cancelRunnable(p); return; }
            String shopName = temp[0];
            String tradeIdx = temp[1];

            if (tradeIdx.equals("-1"))
            {
                shopData.get().set("Options.tradeUI", message);
                shopData.save();

                DynaShopAPI.openShopSettingGui(p, shopName);
            }
            else
            {
                shopData.get().set(tradeIdx + ".tradeUI", message);
                shopData.save();

                DynaShopAPI.openItemTradeGui(p, shopName, tradeIdx);
            }

            UserUtil.userTempData.put(uuid, "");
            cancelRunnable(p);
        } else if (userData.contains("waitforPageDelete"))
        {

            if (message.equals("delete"))
            {
                String[] temp = interactData(uuid);
                if (temp == null) { UserUtil.userTempData.put(uuid, ""); cancelRunnable(p); return; }
                int targetPage = Integer.parseInt(temp[1]);
                ShopUtil.deleteShopPage(temp[0], targetPage);

                int openPage = Clamp(targetPage, 1, ShopUtil.GetShopMaxPage(temp[0]));
                UserUtil.userInteractItem.put(uuid, temp[0] + "/" + openPage);

                DynaShopAPI.openPageEditor(p, temp[0], openPage);
            } else
            {
                p.sendMessage(DynamicShop.dsPrefix(p) + t(p, "MESSAGE.INPUT_CANCELED"));
            }

            UserUtil.userTempData.put(uuid, "");
            cancelRunnable(p);
        } else if (userData.equals("sellCmd") || userData.equals("buyCmd"))
        {

            String[] userInteractData = interactData(uuid);
            UserUtil.userTempData.put(uuid, "");
            if (userInteractData == null) { cancelRunnable(p); return; }
            String shopName = userInteractData[0];
            UserUtil.userTempData.put(uuid, "");

            String[] input = message.split("/");
            if(input.length == 2)
            {
                int idx;
                try
                {
                    idx = Integer.parseInt(input[0]);
                }catch (Exception ignore)
                {
                    p.sendMessage(t(p,"ERR.WRONG_DATATYPE"));
                    DynaShopAPI.openShopSettingGui(p, shopName);
                    cancelRunnable(p);
                    return;
                }

                if (userData.equals("sellCmd"))
                {
                    ShopUtil.SetShopSellCommand(shopName, idx, input[1]);
                }
                else
                {
                    ShopUtil.SetShopBuyCommand(shopName, idx, input[1]);
                }
            }
            else
            {
                p.sendMessage(t(p,"ERR.WRONG_USAGE"));
            }

            DynaShopAPI.openShopSettingGui(p, shopName);

            cancelRunnable(p);
        }
    }
}
