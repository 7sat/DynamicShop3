package me.sat7.dynamicshop.utilities;

import org.bukkit.Sound;
import org.bukkit.entity.Player;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.constants.Constants;
import me.sat7.dynamicshop.files.CustomConfig;

public final class SoundUtil
{
    public static CustomConfig ccSound = new CustomConfig();

    private SoundUtil()
    {

    }

    // 소리 재생
    public static void playerSoundEffect(Player player, String key)
    {
        if (player == null || ccSound.get() == null)
            return;
        String name = ccSound.get().getString(key);
        try
        {
            if (name == null || name.length() <= 1)
                throw new IllegalArgumentException("muted");
            if (name.contains(".") || name.contains(":"))
                player.playSound(player.getLocation(), name.toLowerCase(java.util.Locale.ROOT), 1, 1); // 直接使用音效 key
            else
                player.playSound(player.getLocation(), resolve(name), 1, 1);
        } catch (Exception e)
        {
            if (ccSound.get().contains(key))
            {
                if (ccSound.get().getString(key).length() > 1)
                {
                    DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Sound play failed: " + key + "/" + ccSound.get().getString(key));
                }
            } else
            {
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Sound play failed. Path is missing: " + key);
            }
        }
    }

    private static final java.util.Map<String, Sound> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 以舊版列舉名稱（例如 ENTITY_EXPERIENCE_ORB_PICKUP）取得音效，結果會快取。 */
    @SuppressWarnings({"deprecation", "removal"})
    public static Sound resolve(String name)
    {
        String upper = name.toUpperCase(java.util.Locale.ROOT);
        Sound cached = CACHE.get(upper);
        if (cached != null)
            return cached;
        Sound sound = Sound.valueOf(upper);
        CACHE.put(upper, sound);
        return sound;
    }

    public static void setupSoundFile()
    {
        ccSound.setup("Sound", null);
        ccSound.get().options().header("Enter 0 to mute.\nhttps://hub.spigotmc.org/javadocs/bukkit/org/bukkit/Sound.html");
        ccSound.get().addDefault("sell", "ENTITY_EXPERIENCE_ORB_PICKUP");
        ccSound.get().addDefault("buy", "ENTITY_EXPERIENCE_ORB_PICKUP");
        ccSound.get().addDefault("editItem", "ENTITY_PAINTING_PLACE");
        ccSound.get().addDefault("deleteItem", "BLOCK_GRAVEL_BREAK");
        ccSound.get().addDefault("addItem", "BLOCK_GRAVEL_PLACE");
        ccSound.get().addDefault("click", "BLOCK_METAL_STEP");
        ccSound.get().addDefault("tradeview", "ENTITY_CHICKEN_EGG");
        ccSound.get().options().copyDefaults(true);
        ccSound.save();
    }
}
