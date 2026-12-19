package me.sat7.dynamicshop.utilities;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * DynamicShop 的資料全域鎖。
 * <p>
 * 原版插件假設所有邏輯都在單一主執行緒上執行，商店資料（YamlConfiguration）、使用者暫存資料、
 * 交易量等都是非執行緒安全的 HashMap。Folia 會讓不同區域的玩家同時在不同執行緒上觸發事件與指令，
 * 因此所有進入點（事件、指令、排程）都必須在這把鎖內存取資料，才能避免
 * ConcurrentModificationException、庫存/餘額競爭與存檔損毀。
 * <p>
 * 鎖是可重入的：GUI 內再派發 /ds 指令、或開啟背包觸發 InventoryCloseEvent 都不會死鎖。
 * 只在鎖內做記憶體操作，檔案 I/O 請在鎖外進行（見 CustomConfig#saveAsync）。
 */
public final class DataLock
{
    private static final ReentrantLock LOCK = new ReentrantLock();

    private DataLock()
    {
    }

    public static void run(Runnable runnable)
    {
        LOCK.lock();
        try
        {
            runnable.run();
        }
        finally
        {
            LOCK.unlock();
        }
    }

    public static <T> T call(Supplier<T> supplier)
    {
        LOCK.lock();
        try
        {
            return supplier.get();
        }
        finally
        {
            LOCK.unlock();
        }
    }
}
