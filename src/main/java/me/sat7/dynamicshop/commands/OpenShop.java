package me.sat7.dynamicshop.commands;

import me.sat7.dynamicshop.DynaShopAPI;
import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.utilities.ShopUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static me.sat7.dynamicshop.constants.Constants.P_ADMIN_OPEN_SHOP;
import static me.sat7.dynamicshop.utilities.LangUtil.t;

public class OpenShop extends DSCMD
{
    public OpenShop()
    {
        inGameUseOnly = false;
        permission = P_ADMIN_OPEN_SHOP;
        validArgCount.add(2);
        validArgCount.add(3);
    }

    @Override
    public void SendHelpMessage(Player player)
    {
        player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "HELP.TITLE").replace("{command}", "openshop"));
        player.sendMessage(" - " + t(player, "HELP.USAGE") + ": /ds openshop [shopname] <playername>");
        player.sendMessage("");
    }

    @Override
    public void RunCMD(String[] args, CommandSender sender)
    {
        if(!CheckValid(args, sender))
            return;

        Player player = null;
        if (sender instanceof Player)
            player = (Player) sender;

        String shopName;
        if (ShopUtil.shopConfigFiles.containsKey(args[1]))
        {
            shopName = args[1];
        } else
        {
            sender.sendMessage(DynamicShop.dsPrefix(player) + t(player, "ERR.SHOP_NOT_FOUND"));
            return;
        }

        Player target = null;
        if (args.length == 2)
        {
            target = player;
        }
        if (args.length > 2)
        {
            target = Bukkit.getPlayer(args[2]);
        }

        if (target != null)
        {
            final Player finalTarget = target;
            // 目標玩家可能在其他區域（或由控制台執行），必須切到目標玩家的執行緒開啟 GUI。
            me.sat7.dynamicshop.utilities.DSScheduler.runForPlayerNow(finalTarget, "open shop",
                    () -> me.sat7.dynamicshop.utilities.DataLock.run(() -> DynaShopAPI.openShopGui(finalTarget, shopName, 1)));
        }
        else
        {
            sender.sendMessage(DynamicShop.dsPrefix(player) + t(player, "ERR.PLAYER_NOT_EXIST"));
        }
    }
}
