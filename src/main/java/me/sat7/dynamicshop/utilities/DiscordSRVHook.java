package me.sat7.dynamicshop.utilities;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.constants.Constants;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;

import java.lang.reflect.Method;

/**
 * DiscordSRV 連動工具（使用反射呼叫，不需額外編譯期依賴，並透過 Folia AsyncScheduler 非同步送出）。
 */
public final class DiscordSRVHook
{
    public static boolean isDiscordSRVActive = false;

    private static Class<?> discordSrvClass;
    private static Method getPluginMethod;
    private static Method getChannelByNameMethod;
    private static Method getMainChannelMethod;

    private DiscordSRVHook()
    {
    }

    public static void init()
    {
        isDiscordSRVActive = false;
        if (Bukkit.getPluginManager().getPlugin("DiscordSRV") == null)
        {
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'DiscordSRV' Not Found");
            return;
        }

        try
        {
            discordSrvClass = Class.forName("github.scarsz.discordsrv.DiscordSRV");
            getPluginMethod = discordSrvClass.getMethod("getPlugin");
            getChannelByNameMethod = discordSrvClass.getMethod("getDestinationTextChannelForGameChannelName", String.class);
            getMainChannelMethod = discordSrvClass.getMethod("getMainTextChannel");
            isDiscordSRVActive = true;
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'DiscordSRV' Found");
        }
        catch (Throwable t)
        {
            isDiscordSRVActive = false;
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " 'DiscordSRV' hook failed: " + t.getMessage());
        }
    }

    /**
     * 將商店交易紀錄透過 DiscordSRV 非同步發送到指定的 Discord 頻道。
     */
    public static void sendTransactionLog(String shopName, String itemName, int amount, double value, String currency, String playerName)
    {
        if (!isDiscordSRVActive || !ConfigUtil.GetDiscordSRVEnable())
            return;

        boolean isBuy = amount > 0;
        if (isBuy && !ConfigUtil.GetDiscordSRVLogBuy())
            return;
        if (!isBuy && !ConfigUtil.GetDiscordSRVLogSell())
            return;

        String format = isBuy ? ConfigUtil.GetDiscordSRVBuyFormat() : ConfigUtil.GetDiscordSRVSellFormat();
        if (format == null || format.isEmpty())
            return;

        String priceStr = LangUtil.n(Math.round(value * 10000) / 10000.0);
        String msg = format
                .replace("{player}", playerName == null ? "" : playerName)
                .replace("{shop}", shopName == null ? "" : shopName)
                .replace("{item}", ItemsUtil.getBeautifiedName(itemName == null ? "" : itemName))
                .replace("{amount}", String.valueOf(Math.abs(amount)))
                .replace("{price}", priceStr)
                .replace("{currency}", currency == null ? "" : currency);

        final String finalMsg = ChatColor.stripColor(msg);
        final String channelName = ConfigUtil.GetDiscordSRVChannel();

        DSScheduler.runAsync("discordsrv send", () -> sendToChannel(channelName, finalMsg));
    }

    private static void sendToChannel(String channelName, String message)
    {
        try
        {
            Object dsrv = getPluginMethod.invoke(null);
            if (dsrv == null)
                return;

            Object textChannel = null;
            if (channelName != null && !channelName.isEmpty())
            {
                textChannel = getChannelByNameMethod.invoke(dsrv, channelName);
            }
            if (textChannel == null)
            {
                textChannel = getMainChannelMethod.invoke(dsrv);
            }
            if (textChannel == null)
                return;

            Method sendMessageMethod = textChannel.getClass().getMethod("sendMessage", CharSequence.class);
            Object restAction = sendMessageMethod.invoke(textChannel, message);
            if (restAction != null)
            {
                Method queueMethod = restAction.getClass().getMethod("queue");
                queueMethod.invoke(restAction);
            }
        }
        catch (Throwable t)
        {
            DynamicShop.PrintConsoleDbgLog("DiscordSRV sendMessage failed: " + t.getMessage());
        }
    }
}
