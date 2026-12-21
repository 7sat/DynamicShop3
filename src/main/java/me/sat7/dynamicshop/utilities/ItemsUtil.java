package me.sat7.dynamicshop.utilities;

import java.util.ArrayList;

import me.sat7.dynamicshop.files.CustomConfig;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import static me.sat7.dynamicshop.utilities.LangUtil.t;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;

public final class ItemsUtil
{
    private ItemsUtil()
    {

    }

    // 지정된 이름,lore,수량의 아이탬 스택 생성및 반환
    public static ItemStack createItemStack(Material material, ItemMeta _meta, String name, ArrayList<String> lore, int amount)
    {
        ItemStack istack = new ItemStack(material, amount);

        ItemMeta meta = _meta;
        if (_meta == null) meta = istack.getItemMeta();
        if (name != null && !name.equals("")) meta.setDisplayName(name);
        meta.setLore(lore);
        istack.setItemMeta(meta);
        return istack;
    }

    // 아이탬 이름 정돈
    public static String getBeautifiedName(Material mat)
    {
        return getBeautifiedName(mat.toString());
    }

    public static String getBeautifiedName(String matName)
    {
        String temp = matName.replace("_", " ").toLowerCase();
        String[] temparr = temp.split(" ");

        StringBuilder finalStr = new StringBuilder();
        for (String s : temparr)
        {
            s = (String.valueOf(s.charAt(0))).toUpperCase() + s.substring(1);
            finalStr.append(s).append(" ");
        }
        finalStr = new StringBuilder(finalStr.substring(0, finalStr.length() - 1));

        return finalStr.toString();
    }

    // 아이탬 정보 출력
    public static void sendItemInfo(CommandSender sender, String shopName, int idx, String msgType)
    {
        if(sender instanceof Player)
            sendItemInfo((Player) sender, shopName, idx, msgType);
    }

    public static void sendItemInfo(Player player, String shopName, int idx, String msgType)
    {
        CustomConfig data = ShopUtil.shopConfigFiles.get(shopName);

        String info = " value:" + data.get().getDouble(idx + ".value");

        double valueMin = data.get().getDouble(idx + ".valueMin");
        if (valueMin > 0.0001) info += " min:" + valueMin;
        double valueMax = data.get().getDouble(idx + ".valueMax");
        if (valueMax > 0) info += " max:" + valueMax;

        info += " median:" + data.get().getInt(idx + ".median");
        info += " stock:" + data.get().getInt(idx + ".stock");

        player.sendMessage(" - " + t(player, msgType).
                replace("{item}", data.get().getString(idx + ".mat")).
                replace("{info}", info)
        );
    }

    /**
     * Converts the item name to a material.
     *
     * @param shortname Short name of item.
     * @return material item
     */
    public static Material GetMaterialFromShortname(String shortname) {
        Material[] materials = Material.values();
        if (shortname == null || shortname.isEmpty())
            return null;
        for (Material material : materials) {
            if (material.isLegacy() || !material.isItem())
                continue;
            String materialShortname = StringUtil.getShortenedNameSign(material.name());
            if(materialShortname.equals(shortname)) {
                return material;
            }
        }
        return null;
    }

    /** 安全地以名稱取得 Material；名稱為 null、已移除或為舊版名稱時回傳 fallback（避免 NPE）。 */
    public static Material MaterialOr(String name, Material fallback)
    {
        if (name == null || name.isEmpty())
            return fallback;
        Material mat = Material.getMaterial(name.toUpperCase(java.util.Locale.ROOT));
        if (mat == null)
            mat = Material.matchMaterial(name);
        if (mat == null || mat.isLegacy() || !mat.isItem())
            return fallback;
        return mat;
    }

    /**
     * 比較兩個物品是否為相同商品（修正 1.20.1+ / 1.21+ 藥水在 YAML 反序列化後
     * CraftMetaPotion 的 isSimilar / toString 與玩家背包藥水不一致導致無法販售的問題）。
     */
    public static boolean isSimilarItem(ItemStack a, ItemStack b)
    {
        if (a == null || b == null)
            return false;
        if (a.getType() != b.getType())
            return false;
        if (a.isSimilar(b))
            return true;

        ItemMeta metaA = a.getItemMeta();
        ItemMeta metaB = b.getItemMeta();
        if (metaA == null && metaB == null)
            return true;

        if (metaA instanceof PotionMeta && metaB instanceof PotionMeta)
        {
            return isSamePotionMeta((PotionMeta) metaA, (PotionMeta) metaB);
        }

        return false;
    }

    private static boolean isSamePotionMeta(PotionMeta a, PotionMeta b)
    {
        if (!Objects.equals(a.getBasePotionType(), b.getBasePotionType()))
            return false;

        List<?> effA = a.hasCustomEffects() ? a.getCustomEffects() : java.util.Collections.emptyList();
        List<?> effB = b.hasCustomEffects() ? b.getCustomEffects() : java.util.Collections.emptyList();
        if (!effA.equals(effB))
            return false;

        if (!Objects.equals(a.getColor(), b.getColor()))
            return false;

        String nameA = a.hasDisplayName() ? a.getDisplayName() : null;
        String nameB = b.hasDisplayName() ? b.getDisplayName() : null;
        if (!Objects.equals(nameA, nameB))
            return false;

        List<String> loreA = a.hasLore() ? a.getLore() : java.util.Collections.emptyList();
        List<String> loreB = b.hasLore() ? b.getLore() : java.util.Collections.emptyList();
        if (!Objects.equals(loreA, loreB))
            return false;

        if (a.hasCustomModelData() != b.hasCustomModelData())
            return false;
        if (a.hasCustomModelData() && a.getCustomModelData() != b.getCustomModelData())
            return false;

        if (!Objects.equals(a.getEnchants(), b.getEnchants()))
            return false;

        return true;
    }

    /**
     * 套用玩家頭顱（玩家名稱、UUID 或 Base64/URL 材質）與 CustomModelData 到按鈕 ItemMeta。
     * 使用 Paper/Folia 原生 PlayerProfile API，不依賴 NMS。
     */
    public static void applyStartPageIconMeta(ItemMeta meta, String iconSpec, String skullOwner, String skullTexture, Integer customModelData)
    {
        if (meta == null)
            return;

        if (customModelData != null && customModelData > 0)
        {
            meta.setCustomModelData(customModelData);
        }

        if (meta instanceof SkullMeta)
        {
            SkullMeta skullMeta = (SkullMeta) meta;
            String texture = skullTexture;
            String owner = skullOwner;

            // 支援 icon 簡寫：head:<playerName|base64|url>
            if (iconSpec != null && iconSpec.toLowerCase(java.util.Locale.ROOT).startsWith("head:"))
            {
                String val = iconSpec.substring(5).trim();
                if (val.startsWith("http://") || val.startsWith("https://") || val.length() > 32)
                {
                    if (texture == null || texture.isEmpty())
                        texture = val;
                }
                else if (!val.isEmpty())
                {
                    if (owner == null || owner.isEmpty())
                        owner = val;
                }
            }

            if (texture != null && !texture.isEmpty())
            {
                String base64 = texture;
                if (texture.startsWith("http://") || texture.startsWith("https://"))
                {
                    String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + texture + "\"}}}";
                    base64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
                }
                PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
                profile.setProperty(new ProfileProperty("textures", base64));
                skullMeta.setPlayerProfile(profile);
            }
            else if (owner != null && !owner.isEmpty())
            {
                try
                {
                    UUID parsedUuid = UUID.fromString(owner);
                    skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(parsedUuid));
                }
                catch (IllegalArgumentException ignored)
                {
                    skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
                }
            }
        }
    }
}
