package taifex.downloader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.FileStorage;
import taifex.storage.Storage;

import java.net.MalformedURLException;
import java.net.URL;

/**
 *
 * @author Harvey
 */
public class TaifexRunner {
    private static final Logger logger = LoggerFactory.getLogger(TaifexRunner.class);
    private static DownloaderFactory downloaderFactory = new DefaultDownloaderFactory();

    public static void main(String arg[]){
        Storage storage = new FileStorage("target/Taifex");
        int theYear = Integer.valueOf(arg[0]);
        int theMonth = Integer.valueOf(arg[1]);
        int today = Integer.valueOf(arg[2]);

        logger.info("year:{} month:{} day:{}", theYear, theMonth, today);

        runDownloads(storage, theYear, theMonth, today);
    }

    // Method to allow setting a custom factory for testing
    public static void setDownloaderFactory(DownloaderFactory factory) {
        downloaderFactory = factory;
    }

    public static void runDownloads(Storage storage, int theYear, int theMonth, int today) {
        try {
            runMonthly(downloaderFactory.createOptionDwner(new URL("https://www.taifex.com.tw/cht/3/optDataDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createFutureDwner(new URL("https://www.taifex.com.tw/cht/3/futDataDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createFutureInsDwner(new URL("https://www.taifex.com.tw/cht/3/futContractsDateDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createOpInsDwner(new URL("https://www.taifex.com.tw/cht/3/callsAndPutsDateDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createFutureBigTraderOiDwner(new URL("https://www.taifex.com.tw/cht/3/largeTraderFutDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createOpBigTraderOiDwner(new URL("https://www.taifex.com.tw/cht/3/largeTraderOptDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createPutCallRatioDwner(new URL("https://www.taifex.com.tw/cht/3/pcRatioDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createDailyFxRateDwner(new URL("https://www.taifex.com.tw/cht/3/dailyFXRateDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createFutureInsAhDwner(new URL("https://www.taifex.com.tw/cht/3/futContractsDateAhDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createOpInsAhDwner(new URL("https://www.taifex.com.tw/cht/3/callsAndPutsDateAhDown"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createOpDeltaDwner(new URL("https://www.taifex.com.tw/file/taifex/Dailydownload/delta/chinese"), storage), theYear, theMonth, today);
        } catch (MalformedURLException ex) {
            logger.error("{}", ex);
        }
    }

    private static void runMonthly(Downloader downloader, int year, int month, int day) {
        downloader.setStart(year, month, 1);
        downloader.setEnd(year, month, day);
        downloader.download();
    }
}
