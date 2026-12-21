package me.sat7.dynamicshop.commands;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.utilities.UserUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static me.sat7.dynamicshop.constants.Constants.P_ADMIN_SHOP_EDIT;
import static me.sat7.dynamicshop.utilities.LangUtil.t;

/**
 * 重設全域販售金額上限紀錄（#87）。
 * 用法：/ds resetSalesLimit [player]
 */
public final class ResetSalesLimit extends DSCMD
{
    public ResetSalesLimit()
    {
        inGameUseOnly = false;
        permission = P_ADMIN_SHOP_EDIT;
        validArgCount.add(1);
        validArgCount.add(2);
    }

    @Override
    public void SendHelpMessage(Player player)
    {
        player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "HELP.TITLE").replace("{command}", "resetSalesLimit"));
        player.sendMessage(" - " + t(player, "HELP.USAGE") + ": /ds resetSalesLimit [<player>]");
        player.sendMessage("");
    }

    @Override
    public void RunCMD(String[] args, CommandSender sender)
    {
        if (!CheckValid(args, sender))
            return;

        if (args.length == 1)
        {
            UserUtil.ClearGlobalSalesLimitData();
        }
        else
        {
            OfflinePlayer op = Bukkit.getOfflinePlayer(args[1]);
            UserUtil.ClearGlobalSalesLimitData(op.getUniqueId());
        }
        sender.sendMessage(DynamicShop.dsPrefix(sender) + t(sender, "MESSAGE.CHANGES_APPLIED_2"));
    }
}
