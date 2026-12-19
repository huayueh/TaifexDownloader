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

        int failures = runDownloadsWithStatus(storage, theYear, theMonth, today);
        if (failures > 0) {
            logger.error("TaifexRunner finished with {} failed downloader(s)", failures);
            System.exit(2);
        }
    }

    // Method to allow setting a custom factory for testing
    public static void setDownloaderFactory(DownloaderFactory factory) {
        downloaderFactory = factory;
    }

    public static void runDownloads(Storage storage, int theYear, int theMonth, int today) {
        runDownloadsWithStatus(storage, theYear, theMonth, today);
    }

    public static int runDownloadsWithStatus(Storage storage, int theYear, int theMonth, int today) {
        int failures = 0;
        try {
            failures += runMonthly(downloaderFactory.createOptionDwner(new URL("https://www.taifex.com.tw/cht/3/optDataDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createFutureDwner(new URL("https://www.taifex.com.tw/cht/3/futDataDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createFutureInsDwner(new URL("https://www.taifex.com.tw/cht/3/futContractsDateDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createOpInsDwner(new URL("https://www.taifex.com.tw/cht/3/callsAndPutsDateDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createFutureBigTraderOiDwner(new URL("https://www.taifex.com.tw/cht/3/largeTraderFutDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createOpBigTraderOiDwner(new URL("https://www.taifex.com.tw/cht/3/largeTraderOptDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createPutCallRatioDwner(new URL("https://www.taifex.com.tw/cht/3/pcRatioDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createDailyFxRateDwner(new URL("https://www.taifex.com.tw/cht/3/dailyFXRateDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createFutureInsAhDwner(new URL("https://www.taifex.com.tw/cht/3/futContractsDateAhDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createOpInsAhDwner(new URL("https://www.taifex.com.tw/cht/3/callsAndPutsDateAhDown"), storage), theYear, theMonth, today);
            failures += runMonthly(downloaderFactory.createOpDeltaDwner(new URL("https://www.taifex.com.tw/file/taifex/Dailydownload/delta/chinese"), storage), theYear, theMonth, today);
        } catch (MalformedURLException ex) {
            logger.error("{}", ex);
            failures++;
        }
        return failures;
    }

    private static int runMonthly(Downloader downloader, int year, int month, int day) {
        try {
            downloader.setStart(year, month, 1);
            downloader.setEnd(year, month, day);
            downloader.download();
            if (downloader instanceof AbstractDownloader ad && ad.hasHardFailure()) {
                logger.error("{} reported hard failure(s)", downloader.getName());
                return 1;
            }
            return 0;
        } catch (RuntimeException ex) {
            logger.error("{} threw unexpected exception", downloader.getName(), ex);
            return 1;
        }
    }
}
