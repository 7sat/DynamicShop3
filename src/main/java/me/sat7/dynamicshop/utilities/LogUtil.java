package me.sat7.dynamicshop.utilities;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import me.sat7.dynamicshop.DynamicShop;
import me.sat7.dynamicshop.constants.Constants;
import me.sat7.dynamicshop.files.CustomConfig;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.bukkit.Bukkit;

import static me.sat7.dynamicshop.utilities.LangUtil.t;

public final class LogUtil
{
    private LogUtil()
    {

    }

    // <로그파일 경로 + 이름, 로그데이타>
    public static final ConcurrentHashMap<String, ArrayList<String>> log = new ConcurrentHashMap<>(); // 아직 파일에 저장되지 않은 로그들 // todo 서버가 꺼질때 저장해야함.

    // 거래 로그 기록
    public static void addLog(String shopName, String itemName, int amount, double value, String curr, String player)
    {
        DiscordSRVHook.sendTransactionLog(shopName, itemName, amount, value, curr, player);

        if (ConfigUtil.GetSaveLogs())
        {
            CustomConfig data = ShopUtil.shopConfigFiles.get(shopName);
            if (data == null || data.get() == null)
                return;

            if (data.get().contains("Options.log") && data.get().getBoolean("Options.log")) // 옛날엔 이렇게 저장했음.
            {
                data.get().set("Options.log.active", true);
            }

            if (data.get().contains("Options.log.active") && data.get().getBoolean("Options.log.active"))
            {
                SimpleDateFormat sdf = new SimpleDateFormat("MM.dd.yyyy,HH.mm.ss");
                String time = sdf.format(System.currentTimeMillis());

                String keyString = CreatePath(shopName);
                String valueString = time + "," + shopName + "," + itemName + "," + amount + "," + (Math.round(value * 10000) / 10000.0) + "," + curr + "," + player;

                log.compute(keyString, (k, list) ->
                {
                    ArrayList<String> l = list == null ? new ArrayList<>() : list;
                    l.add(valueString);
                    return l;
                });

                String message = DynamicShop.dsPrefix(null) + t(null, amount > 0 ? "LOG.BUY" : "LOG.SELL")
                        .replace("{player}", player)
                        .replace("{shop}", shopName)
                        .replace("{item}", ItemsUtil.getBeautifiedName( itemName))
                        .replace("{amount}", String.valueOf(Math.abs(amount)));

                if(data.get().contains("Options.log.printToConsole") && data.get().getBoolean("Options.log.printToConsole"))
                {
                    DynamicShop.console.sendMessage(message);
                }
                if(data.get().contains("Options.log.printToAdmin") && data.get().getBoolean("Options.log.printToAdmin"))
                {
                    Bukkit.getServer().broadcast(message, Constants.P_ADMIN_SHOP_EDIT);
                }
            }
        }
    }

    public static void SaveLogToCSV()
    {
        if (log.keySet().size() == 0)
            return;

        File LogFolder = new File(DynamicShop.plugin.getDataFolder(), "Log");
        LogFolder.mkdir();

        for (String key : new ArrayList<>(log.keySet()))
        {
            // 先原子地取出待寫入的資料，寫入期間新增的紀錄會進入新的 list，不會遺失。
            ArrayList<String> lines = log.remove(key);
            if (lines == null || lines.isEmpty())
                continue;

            try
            {
                File myFile = new File(key);
                File directory = myFile.getParentFile();
                if (directory != null && !directory.exists())
                {
                    directory.mkdirs();
                }

                try (CSVWriter csvWriter = new CSVWriter(new java.io.OutputStreamWriter(new java.io.FileOutputStream(key, true), java.nio.charset.StandardCharsets.UTF_8)))
                {
                    for (String data : lines)
                    {
                        csvWriter.writeNext(data.split(","));
                    }
                }
            } catch (IOException e)
            {
                log.merge(key, lines, (newer, older) -> { older.addAll(newer); return older; });
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Failed to save CSV file. Is the file open? Unsaved data is kept internally until the plugin is closed.");
            }
        }
    }

    public static ArrayList<String> LoadDataFromCSV(String shopName, String selectedFileName)
    {
        ArrayList<String> resultArray = new ArrayList<>();

        try
        {
            CSVReader reader = new CSVReader(new FileReader(DynamicShop.plugin.getDataFolder() + "/Log/" + shopName + "/" + selectedFileName));
            List<String[]> data = reader.readAll();

            for (int i = data.size() - 1; i >= 0; i--)
            {
                String[] line = data.get(i);
                // User,Item,Amount,Date,Time,Currency,Price
                resultArray.add(i + "," + line[7] + "," + line[3] + "," + line[4] + "," + line[0] + "," + line[1] + "," + line[6] + "," + line[5]);
            }
        } catch (Exception e)
        {
            //DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Failed to read CSV file.");
        }

        return resultArray;
    }

    private static String CreatePath(String shopName)
    {
        SimpleDateFormat sdf = new SimpleDateFormat(ConfigUtil.GetLogFileNameFormat());
        String timeForFileName = sdf.format(System.currentTimeMillis());
        return DynamicShop.plugin.getDataFolder() + "/Log/" + shopName + "/" + timeForFileName + ".csv";
    }

    public static ArrayList<String> GetLogFileList(String shopName)
    {
        ArrayList<String> resultArray = new ArrayList<>();

        try
        {
            File f = new File(DynamicShop.plugin.getDataFolder() + "/Log/" + shopName);
            File[] fList = f.listFiles();
            if (fList != null)
            {
                Arrays.sort(fList, Comparator.comparingLong(File::lastModified).reversed());

                for (File temp: fList)
                {
                    if (temp.isHidden() || !FilenameUtils.getExtension(temp.getName()).equals("csv"))
                        continue;

                    resultArray.add(temp.getName());
                }
            }
        } catch (Exception e)
        {
            //DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Failed to create log file list.");
        }

        return resultArray;
    }

    public static void cullLogs()
    {
        File[] logFolders = new File(DynamicShop.plugin.getDataFolder() + "/Log").listFiles();
        if(logFolders == null)
            return;

        if (logFolders.length > 0)
        {
            int deleted = 0;
            for (File folder : logFolders)
            {
                File[] logfiles = new File(folder.getPath()).listFiles();
                if (logfiles == null)
                    continue;

                if (logfiles.length == 0)
                {
                    folder.delete();
                    continue;
                }

                for (File log : logfiles)
                {
                    if (log.isDirectory())
                        continue;

                    int ageMins = (int) (System.currentTimeMillis() - log.lastModified()) / 60000;
                    if (ageMins > ConfigUtil.GetLogCullAgeMinutes())
                    {
                        if (log.delete())
                            deleted++;
                    }
                }
            }

            if (deleted > 0)
            {
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX +
                        " Found and deleted " + deleted + " log file(s) older than " + ConfigUtil.GetLogCullAgeMinutes() +
                        " minutes. Checking again in " + ConfigUtil.GetLogCullTimeMinutes() + " minutes.");
            }
        }
    }

    public static void DeleteShopLog(String shopName)
    {
        File directory = new File(DynamicShop.plugin.getDataFolder() + "/Log/" + shopName + "/");
        if (directory.exists())
        {
            try
            {
                FileUtils.deleteDirectory(directory);
            } catch (IOException e)
            {
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Failed to delete csv.");
            }
        }
    }

    public static void DeleteLogFile(String shopName, String file)
    {
        File targetFile = new File(DynamicShop.plugin.getDataFolder() + "/Log/" + shopName + "/" + file);
        if (targetFile.exists())
        {
            try
            {
                FileUtils.delete(targetFile);
            } catch (IOException e)
            {
                DynamicShop.console.sendMessage(Constants.DYNAMIC_SHOP_PREFIX + " Failed to delete csv.");
            }
        }
    }
}
