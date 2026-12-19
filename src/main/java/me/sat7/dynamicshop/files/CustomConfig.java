package me.sat7.dynamicshop.files;

import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.constants.Constants;
import me.sat7.dynamicshop.utilities.DSScheduler;
import me.sat7.dynamicshop.utilities.DataLock;

import org.apache.commons.io.FilenameUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class CustomConfig
{
    private File file;
    protected FileConfiguration customFile; // 버킷의 데이터 타입

    //Finds or generates the custom config file
    public void setup(String name, String folder)
    {
        String path = name + ".yml";
        if (folder != null)
        {
            path = folder + "/" + path;

            File directory = new File(DynamicShop.plugin.getDataFolder() + "/" + folder);
            if (!directory.exists())
            {
                directory.mkdir();
            }
        }

        file = new File(DynamicShop.plugin.getDataFolder(), path);

        if (!file.exists())
        {
            try
            {
                file.createNewFile();
            } catch (IOException e)
            {
                DynamicShop.console.sendMessage("Fatal error! Config Setup Fail. File name: " + name);
                //DynamicShop.console.sendMessage(e.toString());
            }
        }

        customFile = YamlConfiguration.loadConfiguration(file);
    }

    public boolean open(String name, String folder)
    {
        file = new File(DynamicShop.plugin.getDataFolder(), folder + "/" + name + ".yml");

        if (!file.exists())
        {
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + name + " not found");
            return false;
        }

        customFile = YamlConfiguration.loadConfiguration(file);
        return true;
    }

    public FileConfiguration get()
    {
        return customFile;
    }

    /** 同步存檔：在資料鎖內產生 YAML 字串，再以原子方式寫入檔案。 */
    public void save()
    {
        if (customFile == null || file == null)
            return;
        String data = DataLock.call(() -> customFile.saveToString());
        long version = nextVersion(file);
        writeIfLatest(file, data, version);
    }

    /** 非同步存檔：在呼叫執行緒（鎖內）擷取快照，再丟到 async 執行緒寫檔，避免卡住區域執行緒。 */
    public void saveAsync()
    {
        if (customFile == null || file == null)
            return;
        final File target = file;
        final String data = DataLock.call(() -> customFile.saveToString());
        final long version = nextVersion(target);
        if (DynamicShop.plugin == null || !DynamicShop.plugin.isEnabled())
        {
            writeIfLatest(target, data, version);
            return;
        }
        DSScheduler.runAsync("save " + target.getName(), () -> writeIfLatest(target, data, version));
    }

    private static final Object IO_LOCK = new Object();
    private static final java.util.concurrent.atomic.AtomicLong VERSION_COUNTER = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> LATEST_VERSION = new java.util.concurrent.ConcurrentHashMap<>();

    private static long nextVersion(File target)
    {
        long v = VERSION_COUNTER.incrementAndGet();
        LATEST_VERSION.put(target.getAbsolutePath(), v);
        return v;
    }

    /** 只寫入最新的快照，避免較舊的非同步存檔覆蓋較新的資料。 */
    private static void writeIfLatest(File target, String data, long version)
    {
        synchronized (IO_LOCK)
        {
            Long latest = LATEST_VERSION.get(target.getAbsolutePath());
            if (latest != null && latest != version)
                return;
            writeAtomic(target, data);
        }
    }

    public static void writeAtomic(File target, String data)
    {
        synchronized (IO_LOCK)
        {
            try
            {
                File parent = target.getParentFile();
                if (parent != null && !parent.exists())
                    parent.mkdirs();
                Path tmp = target.toPath().resolveSibling(target.getName() + ".tmp");
                Files.write(tmp, data.getBytes(StandardCharsets.UTF_8));
                try
                {
                    Files.move(tmp, target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                }
                catch (AtomicMoveNotSupportedException e)
                {
                    Files.move(tmp, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            catch (IOException e)
            {
                DynamicShop.plugin.getLogger().warning("Couldn't save file " + target.getName() + ": " + e);
            }
        }
    }

    public void rename(String newName)
    {
        if (!file.exists())
            return;

        try
        {
            File newFile = new File(file.toPath().resolveSibling(newName) + ".yml");
            Files.copy(file.toPath(), newFile.toPath());
            file.delete();
            file = newFile;
        }
        catch (Exception e)
        {
            DynamicShop.plugin.getLogger().warning("rename fail: " + e);
        }
    }

    public void copy(String newName)
    {
        if (!file.exists())
            return;

        try
        {
            File newFile = new File(file.toPath().resolveSibling(newName) + ".yml");
            Files.copy(file.toPath(), newFile.toPath());
        }
        catch (Exception e)
        {
            DynamicShop.plugin.getLogger().warning("copy fail: " + e);
        }
    }

    public void delete()
    {
        if (file.exists())
        {
            if (!file.delete())
                DynamicShop.plugin.getLogger().warning("file delete fail: " + file.getName());
        }
    }

    public void reload()
    {
        customFile = YamlConfiguration.loadConfiguration(file);
    }

    public static FileConfiguration GetFileFromPath(String name, String folder)
    {
        File tempFile = new File(DynamicShop.plugin.getDataFolder(), folder + "/" + name + ".yml");

        if (!tempFile.exists())
        {
            DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + name + " not found");
            return null;
        }

        return YamlConfiguration.loadConfiguration(tempFile);
    }

    public String GetFileName()
    {
        return file.getName();
    }

    public String GetFileNameWithoutExtension()
    {
        return FilenameUtils.getBaseName(file.getName());
    }
}
