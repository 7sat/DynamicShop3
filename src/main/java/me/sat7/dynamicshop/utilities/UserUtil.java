package me.sat7.dynamicshop.utilities;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.files.CustomConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class UserUtil
{
    public static CustomConfig ccUser = new CustomConfig(); // 가급적 save 호출 피할 것. onDisable 에서 처리함.
    // Folia：聊天事件在非同步執行緒讀取，改用執行緒安全且容忍 null 的 Map。
    public static final Map<UUID, String> userTempData = new NullSafeConcurrentMap<>();
    public static final Map<UUID, String> userInteractItem = new NullSafeConcurrentMap<>();

    /** put(key, null) 視為 remove、get(null) 回傳 null，維持原本 HashMap 的寬鬆行為。 */
    public static final class NullSafeConcurrentMap<K, V> extends java.util.concurrent.ConcurrentHashMap<K, V>
    {
        @Override
        public V put(K key, V value)
        {
            if (key == null)
                return null;
            if (value == null)
                return remove(key);
            return super.put(key, value);
        }

        @Override
        public V get(Object key)
        {
            return key == null ? null : super.get(key);
        }

        @Override
        public boolean containsKey(Object key)
        {
            return key != null && super.containsKey(key);
        }

        @Override
        public V remove(Object key)
        {
            return key == null ? null : super.remove(key);
        }
    }

    public static void Init()
    {
        ccUser.setup("User", null);
        ccUser.get().options().copyDefaults(true);
        BackwardCompatibility();
        ccUser.save();

        LoadTradeLimitDataFromYML();
    }

    private static void BackwardCompatibility()
    {
        int userVersion = ConfigUtil.GetConfigVersion();
        if (userVersion < 3)
        {
            for (String s : ccUser.get().getKeys(false))
            {
                ConfigurationSection cs = ccUser.get().getConfigurationSection(s);
                if (cs != null)
                {
                    // 구버전에 있던 데이터를 삭제함.
                    cs.set("tmpString", null);
                    cs.set("interactItem", null);
                }
            }
        }
    }

    public static void CreateNewPlayerData(Player player)
    {
        UUID uuid = player.getUniqueId();
        userTempData.put(uuid, "");
        userInteractItem.put(uuid, "");
        ccUser.get().set(uuid + ".lastJoin", System.currentTimeMillis());
        ccUser.get().set(uuid + ".cmdHelp", true);
    }

    public static void CreateDummyPlayerData(Player sender, int count)
    {
        if (!DynamicShop.DEBUG_MODE)
            return;

        sender.sendMessage(DynamicShop.dsPrefix(sender) + "Start creating dummy data...");

        Random generator = new Random();
        Object tradingVolumeData = ccUser.get().get(sender.getUniqueId() + ".tradingVolume");

        for (int i = 0; i < count; i++)
        {
            UUID uuid = UUID.randomUUID();
            userTempData.put(uuid, "");
            userInteractItem.put(uuid, "");

            int old = (generator.nextInt() % 100) + 3;
            ccUser.get().set(uuid + ".lastJoin", System.currentTimeMillis() - ((long) old * 1000 * 60 * 60 * 24));

            ccUser.get().set(uuid + ".cmdHelp", true);

            if (i % 5 == 0)
            {
                ccUser.get().set(uuid + ".tradingVolume", tradingVolumeData);
            }
        }

        ccUser.save();

        sender.sendMessage(DynamicShop.dsPrefix(sender) + "Dummy Player Data Created x " + count);
    }

    public static boolean RecreateUserData(Player player)
    {
        if (ccUser.get().contains(player.getUniqueId().toString()))
            return true;

        CreateNewPlayerData(player);
        ccUser.save();

        return ccUser.get().contains(player.getUniqueId().toString());
    }

    public static void OnPluginDisable()
    {
        SaveTradeLimitDataToYML();
        ccUser.saveAsync();
    }

    // ----------------------------------------------------------------------

    // 구매 & 판매 수량 제한
    // - 상점의 데이터는 [상점+idx] 로 관리.
    // - 유저의 데이터는 [상점+hash] 로 관리.
    public static final HashMap<String, HashMap<String, HashMap<UUID, Integer>>> tradingVolume = new HashMap<>();

    // 全域與單商店販售金額上限追蹤（#87）
    public static final Map<UUID, Double> globalSalesEarned = new java.util.concurrent.ConcurrentHashMap<>();
    public static final Map<String, Map<UUID, Double>> shopSalesEarned = new java.util.concurrent.ConcurrentHashMap<>();
    public static long globalSalesNextReset = 0L;

    public static void LoadTradeLimitDataFromYML()
    {
        globalSalesEarned.clear();
        shopSalesEarned.clear();
        globalSalesNextReset = ccUser.get().getLong("GlobalSalesLimit.nextReset", 0L);

        for (String uuid : ccUser.get().getKeys(false))
        {
            UUID parsedUuid;
            try
            {
                parsedUuid = UUID.fromString(uuid);
            }
            catch (IllegalArgumentException ignored)
            {
                continue;
            }

            double globalEarned = ccUser.get().getDouble(uuid + ".globalSalesEarned", 0.0);
            if (globalEarned > 0.0)
            {
                globalSalesEarned.put(parsedUuid, globalEarned);
            }

            ConfigurationSection shopSalesSec = ccUser.get().getConfigurationSection(uuid + ".shopSalesEarned");
            if (shopSalesSec != null)
            {
                for (String shopName : shopSalesSec.getKeys(false))
                {
                    double val = shopSalesSec.getDouble(shopName, 0.0);
                    if (val > 0.0)
                    {
                        shopSalesEarned.computeIfAbsent(shopName, k -> new java.util.concurrent.ConcurrentHashMap<>()).put(parsedUuid, val);
                    }
                }
            }

            ConfigurationSection userDataSection = ccUser.get().getConfigurationSection(uuid + ".tradingVolume");
            if (userDataSection == null)
                continue;

            for (String shopName : userDataSection.getKeys(false))
            {
                ConfigurationSection shopDataSection = userDataSection.getConfigurationSection(shopName);
                if (shopDataSection == null)
                    continue;

                for (String itemHash : shopDataSection.getKeys(false))
                {
                    if (!tradingVolume.containsKey(shopName))
                        tradingVolume.put(shopName, new HashMap<>());

                    if (!tradingVolume.get(shopName).containsKey(itemHash))
                        tradingVolume.get(shopName).put(itemHash, new HashMap<>());

                    tradingVolume.get(shopName).get(itemHash).put(parsedUuid, shopDataSection.getInt(itemHash));
                }
            }
        }
    }
    public static void SaveTradeLimitDataToYML()
    {
        ccUser.get().set("GlobalSalesLimit.nextReset", globalSalesNextReset);

        for (String uuid : ccUser.get().getKeys(false))
        {
            if (uuid.equals("GlobalSalesLimit"))
                continue;

            if (ccUser.get().contains(uuid + ".tradingVolume"))
                ccUser.get().set(uuid + ".tradingVolume", null);
            if (ccUser.get().contains(uuid + ".globalSalesEarned"))
                ccUser.get().set(uuid + ".globalSalesEarned", null);
            if (ccUser.get().contains(uuid + ".shopSalesEarned"))
                ccUser.get().set(uuid + ".shopSalesEarned", null);
        }

        for (Map.Entry<UUID, Double> entry : globalSalesEarned.entrySet())
        {
            if (entry.getValue() != null && entry.getValue() > 0.0)
            {
                ccUser.get().set(entry.getKey() + ".globalSalesEarned", entry.getValue());
            }
        }

        for (Map.Entry<String, Map<UUID, Double>> shopEntry : shopSalesEarned.entrySet())
        {
            if (!ShopUtil.shopConfigFiles.containsKey(shopEntry.getKey()))
                continue;
            for (Map.Entry<UUID, Double> uuidEntry : shopEntry.getValue().entrySet())
            {
                if (uuidEntry.getValue() != null && uuidEntry.getValue() > 0.0)
                {
                    ccUser.get().set(uuidEntry.getKey() + ".shopSalesEarned." + shopEntry.getKey(), uuidEntry.getValue());
                }
            }
        }

        for (Map.Entry<String, HashMap<String, HashMap<UUID, Integer>>> shopMap : tradingVolume.entrySet())
        {
            CustomConfig data = ShopUtil.shopConfigFiles.get(shopMap.getKey());
            if (data == null)
                continue;

            for (Map.Entry<String, HashMap<UUID, Integer>> itemMap : tradingVolume.get(shopMap.getKey()).entrySet())
            {
                String hash = itemMap.getKey();
                if (!ShopUtil.hashExist(shopMap.getKey(), hash))
                    continue;

                for (Map.Entry<UUID, Integer> uuidMap : tradingVolume.get(shopMap.getKey()).get(itemMap.getKey()).entrySet())
                {
                    ccUser.get().set(uuidMap.getKey() + ".tradingVolume." + shopMap.getKey() + "." + itemMap.getKey(), uuidMap.getValue());
                }
            }
        }
    }
    public static void RepetitiveTask()
    {
        CheckSalesLimitTimers();
        SaveTradeLimitDataToYML();
        ccUser.saveAsync();
    }

    /** 檢查全域與各商店販售上限計時器，到期則歸零並推進下次重設時間。 */
    public static void CheckSalesLimitTimers()
    {
        long now = System.currentTimeMillis();
        if (ConfigUtil.GetGlobalSalesLimitEnable() && ConfigUtil.GetGlobalSalesLimitAmount() > 0)
        {
            int intervalHours = ConfigUtil.GetGlobalSalesLimitIntervalHours();
            if (intervalHours > 0)
            {
                long intervalMs = (long) intervalHours * 3600L * 1000L;
                if (globalSalesNextReset <= 0L)
                {
                    globalSalesNextReset = now + intervalMs;
                }
                else if (now >= globalSalesNextReset)
                {
                    globalSalesEarned.clear();
                    globalSalesNextReset = now + intervalMs;
                }
            }
        }

        for (String shopName : ShopUtil.shopConfigFiles.keySet())
        {
            double shopLimit = ShopUtil.GetShopSalesLimitAmount(shopName);
            if (shopLimit <= 0)
                continue;
            long intervalMs = ShopUtil.GetShopSalesLimitInterval(shopName);
            if (intervalMs <= 0)
                continue;
            long nextTimer = ShopUtil.GetShopSalesLimitNextTimer(shopName);
            if (nextTimer <= 0L)
            {
                ShopUtil.SetShopSalesLimitNextTimer(shopName, now + intervalMs);
            }
            else if (now >= nextTimer)
            {
                shopSalesEarned.remove(shopName);
                ShopUtil.SetShopSalesLimitNextTimer(shopName, now + intervalMs);
            }
        }
    }

    /** 回傳玩家目前在指定商店（同時考量全域與單商店上限）剩餘可販售金額；Double.POSITIVE_INFINITY 表示無限制。 */
    public static double GetRemainingSalesLimit(Player player, String shopName)
    {
        if (player == null)
            return Double.POSITIVE_INFINITY;

        CheckSalesLimitTimers();
        UUID uuid = player.getUniqueId();
        double remaining = Double.POSITIVE_INFINITY;

        if (ConfigUtil.GetGlobalSalesLimitEnable())
        {
            double globalLimit = ConfigUtil.GetGlobalSalesLimitAmount();
            if (globalLimit > 0)
            {
                double earned = globalSalesEarned.getOrDefault(uuid, 0.0);
                remaining = Math.min(remaining, Math.max(0.0, globalLimit - earned));
            }
        }

        double shopLimit = ShopUtil.GetShopSalesLimitAmount(shopName);
        if (shopLimit > 0)
        {
            Map<UUID, Double> map = shopSalesEarned.get(shopName);
            double earned = map == null ? 0.0 : map.getOrDefault(uuid, 0.0);
            remaining = Math.min(remaining, Math.max(0.0, shopLimit - earned));
        }

        return remaining;
    }

    /** 記錄玩家於販售成功後獲得的金額（同時累加到全域與單商店計數）。 */
    public static void AddPlayerSalesEarned(Player player, String shopName, double amount)
    {
        if (player == null || amount <= 0)
            return;

        UUID uuid = player.getUniqueId();
        if (ConfigUtil.GetGlobalSalesLimitEnable() && ConfigUtil.GetGlobalSalesLimitAmount() > 0)
        {
            globalSalesEarned.merge(uuid, amount, Double::sum);
        }
        if (ShopUtil.GetShopSalesLimitAmount(shopName) > 0)
        {
            shopSalesEarned.computeIfAbsent(shopName, k -> new java.util.concurrent.ConcurrentHashMap<>())
                    .merge(uuid, amount, Double::sum);
        }
    }

    public static void ClearGlobalSalesLimitData()
    {
        globalSalesEarned.clear();
    }

    public static void ClearGlobalSalesLimitData(UUID player)
    {
        globalSalesEarned.remove(player);
    }

    public static int GetPlayerTradingVolume(Player player, String shopName, String hash)
    {
        UUID uuid = player.getUniqueId();
        if (!tradingVolume.containsKey(shopName) || tradingVolume.get(shopName) == null ||
            !tradingVolume.get(shopName).containsKey(hash) || tradingVolume.get(shopName).get(hash) == null ||
            !tradingVolume.get(shopName).get(hash).containsKey(uuid))
        {
            return 0;
        }

        return tradingVolume.get(shopName).get(hash).get(uuid);
    }

    public static void OnPlayerTradeLimitedItem(Player player, String shopName, String hash, int amount, boolean isSell)
    {
        UUID uuid = player.getUniqueId();
        if (!tradingVolume.containsKey(shopName))
            tradingVolume.put(shopName, new HashMap<>());

        if (!tradingVolume.get(shopName).containsKey(hash))
            tradingVolume.get(shopName).put(hash, new HashMap<>());

        if (isSell)
            amount *= -1;

        if (!tradingVolume.get(shopName).get(hash).containsKey(uuid))
        {
            tradingVolume.get(shopName).get(hash).put(uuid, amount);
        }
        else
        {
            tradingVolume.get(shopName).get(hash).put(uuid, tradingVolume.get(shopName).get(hash).get(uuid) + amount);
        }
    }

    public static int CheckTradeLimitPerPlayer(Player player, String shopName, int tradeIdx, String hash, int tradeAmount, boolean isSell)
    {
        int limit = isSell ? ShopUtil.GetSellLimitPerPlayer(shopName, tradeIdx) : ShopUtil.GetBuyLimitPerPlayer(shopName, tradeIdx);
        if (limit == 0)
            return tradeAmount;

        int left = GetTradingLimitLeft(player, shopName, tradeIdx, hash, isSell);
        return Math.min(left, tradeAmount);
    }

    public static int GetTradingLimitLeft(Player player, String shopName, int itemIdx, String hash, boolean isSell)
    {
        int playerCurrent = GetPlayerTradingVolume(player, shopName, hash);
        int limit = isSell ? ShopUtil.GetSellLimitPerPlayer(shopName, itemIdx) : ShopUtil.GetBuyLimitPerPlayer(shopName, itemIdx);
        if (limit == 0)
            return Integer.MAX_VALUE;

        if (isSell)
        {
            int temp = limit + playerCurrent;
            return Math.max(0, temp);
        }
        else
        {
            int temp = limit - playerCurrent;
            return Math.max(0, temp);
        }
    }

    public static void ClearTradeLimitData(String shopName)
    {
        shopSalesEarned.remove(shopName);
        if (!tradingVolume.containsKey(shopName))
            return;

        tradingVolume.remove(shopName);
    }
    public static void ClearTradeLimitData(UUID player, String shopName)
    {
        Map<UUID, Double> shopSales = shopSalesEarned.get(shopName);
        if (shopSales != null)
            shopSales.remove(player);

        for (Map.Entry<String, HashMap<String, HashMap<UUID, Integer>>> shopMap : tradingVolume.entrySet())
        {
            if (!shopMap.getKey().equals(shopName))
                continue;

            for (Map.Entry<String, HashMap<UUID, Integer>> itemMap : tradingVolume.get(shopMap.getKey()).entrySet())
            {
                tradingVolume.get(shopMap.getKey()).get(itemMap.getKey()).remove(player);
            }
        }
    }
    public static void ClearTradeLimitData(String shopName, int idx)
    {
        CustomConfig data = ShopUtil.shopConfigFiles.get(shopName);
        if (data == null)
            return;

        String hash = HashUtil.CreateHashString(data.get().getString(idx + ".mat"), data.get().getString(idx + ".itemStack"));

        ClearTradeLimitData(shopName, hash);
    }
    public static void ClearTradeLimitData(String shopName, String hash)
    {
        if (!tradingVolume.containsKey(shopName) || tradingVolume.get(shopName) == null ||
            !tradingVolume.get(shopName).containsKey(hash))
            return;

        tradingVolume.get(shopName).remove(hash);
    }

    public static void OnRenameShop(String shopName, String newName)
    {
        Map<UUID, Double> sales = shopSalesEarned.remove(shopName);
        if (sales != null)
            shopSalesEarned.put(newName, sales);

        if (!tradingVolume.containsKey(shopName) || tradingVolume.get(shopName) == null)
            return;

        tradingVolume.put(newName, tradingVolume.get(shopName));
        tradingVolume.remove(shopName);
    }
    public static void OnMergeShop(String shopA, String shopB)
    {
        Map<UUID, Double> salesB = shopSalesEarned.remove(shopB);
        if (salesB != null)
        {
            Map<UUID, Double> salesA = shopSalesEarned.computeIfAbsent(shopA, k -> new java.util.concurrent.ConcurrentHashMap<>());
            for (Map.Entry<UUID, Double> e : salesB.entrySet())
            {
                salesA.merge(e.getKey(), e.getValue(), Double::sum);
            }
        }

        if (!tradingVolume.containsKey(shopB) || tradingVolume.get(shopB) == null)
            return;

        if (!tradingVolume.containsKey(shopA))
            tradingVolume.put(shopA, new HashMap<>());

        HashMap<String, HashMap<UUID, Integer>> clone = (HashMap<String, HashMap<UUID, Integer>>) tradingVolume.get(shopB).clone();
        for (Map.Entry<String, HashMap<UUID, Integer>> shopBData : clone.entrySet())
        {
            tradingVolume.get(shopA).put(shopBData.getKey(), shopBData.getValue());
        }

        tradingVolume.remove(shopB);
    }
}
