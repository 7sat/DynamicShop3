package me.sat7.dynamicshop.guis;

import java.util.UUID;

import me.sat7.dynamicshop.DynaShopAPI;
import me.sat7.dynamicshop.events.OnChat;
import me.sat7.dynamicshop.utilities.ShopUtil;
import me.sat7.dynamicshop.utilities.UserUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import me.sat7.dynamicshop.DynamicShop;

import static me.sat7.dynamicshop.utilities.LangUtil.t;

public final class StartPageSettings extends InGameUI
{
    public StartPageSettings()
    {
        uiType = UI_TYPE.StartPageSettings;
    }

    private final int CLOSE = 0;
    private final int NAME = 2;
    private final int LORE = 3;
    private final int ICON = 4;
    private final int CMD = 5;
    private final int SHOP_SHORTCUT = 6;
    private final int DECO = 7;
    private final int DELETE = 8;

    private int slotIndex;

    public Inventory getGui(Player player, int slotIndex)
    {
        this.slotIndex = slotIndex;
        UserUtil.userInteractItem.put(player.getUniqueId(), "startPage/" + slotIndex);

        inventory = Bukkit.createInventory(player, 9, t(player, "START_PAGE.EDITOR_TITLE"));

        CreateCloseButton(player, CLOSE); // 닫기 버튼

        CreateButton(NAME, Material.BOOK, t(player, "START_PAGE.EDIT_NAME"), ""); // 이름 버튼
        CreateButton(LORE, Material.BOOK, t(player, "START_PAGE.EDIT_LORE"), ""); // 설명 버튼

        // 아이콘 버튼（支援玩家頭顱與 CustomModelData）
        String iconSpec = StartPage.ccStartPage.get().getString("Buttons." + slotIndex + ".icon");
        Material iconMat = (iconSpec != null && iconSpec.toLowerCase(java.util.Locale.ROOT).startsWith("head:"))
                ? Material.PLAYER_HEAD
                : me.sat7.dynamicshop.utilities.ItemsUtil.MaterialOr(iconSpec, Material.BARRIER);
        org.bukkit.inventory.ItemStack iconBtn = CreateButton(ICON, iconMat, t(player, "START_PAGE.EDIT_ICON"), t(player, "START_PAGE.EDIT_ICON_LORE"));
        if (iconBtn != null && iconBtn.getItemMeta() != null)
        {
            org.bukkit.inventory.meta.ItemMeta iconMeta = iconBtn.getItemMeta();
            String skullOwner = StartPage.ccStartPage.get().getString("Buttons." + slotIndex + ".skullOwner");
            String skullTexture = StartPage.ccStartPage.get().getString("Buttons." + slotIndex + ".skullTexture");
            Integer cmdVal = StartPage.ccStartPage.get().contains("Buttons." + slotIndex + ".customModelData")
                    ? StartPage.ccStartPage.get().getInt("Buttons." + slotIndex + ".customModelData") : null;
            me.sat7.dynamicshop.utilities.ItemsUtil.applyStartPageIconMeta(iconMeta, iconSpec, skullOwner, skullTexture, cmdVal);
            iconBtn.setItemMeta(iconMeta);
            inventory.setItem(ICON, iconBtn);
        }

        String cmdString = StartPage.ccStartPage.get().getString("Buttons." + slotIndex + ".action");
        CreateButton(CMD, Material.REDSTONE_TORCH, t(player, "START_PAGE.EDIT_ACTION"), cmdString == null || cmdString.isEmpty() ? null : "§7/" + cmdString); // 액션 버튼
        CreateButton(SHOP_SHORTCUT, Material.EMERALD, t(player, "START_PAGE.SHOP_SHORTCUT"), ""); // 상점 바로가기 생성 버튼
        CreateButton(DECO, Material.BLUE_STAINED_GLASS_PANE, t(player, "START_PAGE.CREATE_DECO"), ""); // 장식 버튼
        CreateButton(DELETE, Material.BONE, t(player, "START_PAGE.REMOVE"), t(player, "START_PAGE.REMOVE_LORE")); // 삭제 버튼

        return inventory;
    }

    @Override
    public void OnClickUpperInventory(InventoryClickEvent e)
    {
        Player player = (Player) e.getWhoClicked();
        UUID uuid = player.getUniqueId();

        // 돌아가기
        if (e.getSlot() == CLOSE)
        {
            DynaShopAPI.openStartPage(player);
        }
        // 버튼 삭제
        else if (e.getSlot() == DELETE)
        {
            StartPage.ccStartPage.get().set("Buttons." + slotIndex, null);
            StartPage.ccStartPage.save();

            DynaShopAPI.openStartPage(player);
        }
        //이름
        else if (e.getSlot() == NAME)
        {
            player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "START_PAGE.ENTER_NAME"));
            ShopUtil.closeInventoryWithDelay(player);
            UserUtil.userTempData.put(uuid,"waitforInput" + "btnName");
            OnChat.WaitForInput(player);
        }
        //설명
        else if (e.getSlot() == LORE)
        {
            player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "START_PAGE.ENTER_LORE"));
            ShopUtil.closeInventoryWithDelay(player);
            UserUtil.userTempData.put(uuid,"waitforInput" + "btnLore");
            OnChat.WaitForInput(player);
        }
        //아이콘（左鍵開物品清單，右鍵輸入玩家頭顱或 CustomModelData）
        else if (e.getSlot() == ICON)
        {
            UserUtil.userInteractItem.put(player.getUniqueId(), "startPage/" + slotIndex);
            if (e.isRightClick())
            {
                player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "START_PAGE.ENTER_ICON_META"));
                ShopUtil.closeInventoryWithDelay(player);
                UserUtil.userTempData.put(uuid, "waitforInput" + "btnIconMeta");
                OnChat.WaitForInput(player);
            }
            else
            {
                DynaShopAPI.openItemPalette(player, 1, "", slotIndex, 1, "");
            }
        }
        //액션
        else if (e.getSlot() == CMD)
        {
            player.sendMessage(DynamicShop.dsPrefix(player) + t(player, "START_PAGE.ENTER_ACTION"));
            ShopUtil.closeInventoryWithDelay(player);
            UserUtil.userTempData.put(uuid,"waitforInput" + "btnAction");
            OnChat.WaitForInput(player);
        }
        // 상점 숏컷
        else if (e.getSlot() == SHOP_SHORTCUT)
        {
            DynaShopAPI.openShopListUI(player, 1, slotIndex);
        }
        // 장식
        else if (e.getSlot() == DECO)
        {
            DynaShopAPI.openColorPicker(player, slotIndex);
        }
    }
}
