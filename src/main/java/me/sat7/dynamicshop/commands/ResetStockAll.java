package me.sat7.dynamicshop.commands;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.utilities.ShopUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static me.sat7.dynamicshop.constants.Constants.P_ADMIN_EDIT_ALL;
import static me.sat7.dynamicshop.utilities.LangUtil.t;

/**
 * 將所有商店（或指定商店）所有動態商品的庫存重設為中位數（#94）。
 * 用法：/ds resetStockAll [shopName]
 */
public final class ResetStockAll extends DSCMD
{
    public ResetStockAll()
    {
        inGameUseOnly = false;
        permission = P_ADMIN_EDIT_ALL;
        validArgCount.add(1);
        validArgCount.add(2);
    }

    @Override
    public void SendHelpMessage(Player player)
    {
        player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "HELP.TITLE").replace("{command}", "resetStockAll"));
        player.sendMessage(" - " + t(player, "HELP.USAGE") + ": /ds resetStockAll [<shopname>]");
        player.sendMessage(" - " + t(player, "HELP.RESET_STOCK_ALL"));
        player.sendMessage("");
    }

    @Override
    public void RunCMD(String[] args, CommandSender sender)
    {
        if (!CheckValid(args, sender))
            return;

        if (args.length == 2)
        {
            String shopName = args[1];
            if (!ShopUtil.shopConfigFiles.containsKey(shopName))
            {
                sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "ERR.SHOP_NOT_FOUND"));
                return;
            }
            int itemCount = ShopUtil.resetStockToMedian(shopName);
            sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "MESSAGE.RESET_STOCK_SHOP_DONE")
                    .replace("{shop}", shopName)
                    .replace("{items}", String.valueOf(itemCount)));
        }
        else
        {
            int[] result = ShopUtil.resetAllStockToMedian();
            sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "MESSAGE.RESET_STOCK_ALL_DONE")
                    .replace("{shops}", String.valueOf(result[0]))
                    .replace("{items}", String.valueOf(result[1])));
        }
    }
}
