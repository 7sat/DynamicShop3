package me.sat7.dynamicshop.commands.shop;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.commands.DSCMD;
import me.sat7.dynamicshop.commands.Shop;
import me.sat7.dynamicshop.utilities.ShopUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static me.sat7.dynamicshop.constants.Constants.P_ADMIN_SHOP_EDIT;
import static me.sat7.dynamicshop.utilities.LangUtil.t;

/**
 * 設定單一商店的販售金額上限（#87）。
 * 用法：/ds shop <shopname> salesLimit <amount> [intervalHours]
 * amount <= 0 代表停用；intervalHours == 0 或省略代表終身限制。
 */
public final class SalesLimit extends DSCMD
{
    public SalesLimit()
    {
        inGameUseOnly = false;
        permission = P_ADMIN_SHOP_EDIT;
        validArgCount.add(4);
        validArgCount.add(5);
    }

    @Override
    public void SendHelpMessage(Player player)
    {
        player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "HELP.TITLE").replace("{command}", "salesLimit"));
        player.sendMessage(" - " + t(player, "HELP.USAGE") + ": /ds shop <shopname> salesLimit <amount> [<intervalHours>]");
        player.sendMessage(" - " + t(player, "HELP.SALES_LIMIT"));
        player.sendMessage("");
    }

    @Override
    public void RunCMD(String[] args, CommandSender sender)
    {
        if (!CheckValid(args, sender))
            return;

        String shopName = Shop.GetShopName(args);
        double amount;
        int intervalHours = 0;

        try
        {
            amount = Double.parseDouble(args[3]);
            if (args.length == 5)
            {
                intervalHours = Integer.parseInt(args[4]);
            }
        }
        catch (NumberFormatException e)
        {
            sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "ERR.WRONG_DATATYPE"));
            return;
        }

        if (intervalHours < 0)
            intervalHours = 0;

        ShopUtil.SetShopSalesLimit(shopName, amount, intervalHours);
        sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "MESSAGE.CHANGES_APPLIED_2"));
    }
}
