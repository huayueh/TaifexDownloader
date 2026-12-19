package taifex.downloader;

import java.net.MalformedURLException;
import java.net.URL;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.FileStorage;
import taifex.storage.Storage;

/**
 *
 * @author Harvey
 */
public class TwseRunner {
    private static final Logger logger = LoggerFactory.getLogger(TwseRunner.class);

    public static void main(String arg[]){
        Storage twseStorage = new FileStorage("target/Twse");
        Downloader downloader;

        int theYear = Integer.valueOf(arg[0]);
        int theMonth = Integer.valueOf(arg[1]);
        int today = Integer.valueOf(arg[2]);

        logger.info("year:{} month:{} day:{}", theYear, theMonth, today);

        runDownloads(twseStorage, theYear, theMonth, today);
    }

    // Method to allow setting a custom factory for testing
    public static void setDownloaderFactory(DownloaderFactory factory) {
        TwseRunner.downloaderFactory = factory;
    }

    private static DownloaderFactory downloaderFactory = new DefaultDownloaderFactory();

    public static void runDownloads(Storage storage, int theYear, int theMonth, int today) {
        try {
            runMonthly(downloaderFactory.createTwseInsDwner(new URL("https://www.twse.com.tw/fund/BFI82U"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createCreditTransDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_MARGN"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createBorrowSellDwner(new URL("https://www.twse.com.tw/exchangeReport/TWT93U"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseDwner(new URL("https://www.twse.com.tw/indicesReport/MI_5MINS_HIST"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseVolDwner(new URL("https://www.twse.com.tw/exchangeReport/FMTQIK"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseDayTradeDwner(new URL("https://www.twse.com.tw/exchangeReport/TWTB4U"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseTotalReturnDwner(new URL("https://www.twse.com.tw/indicesReport/MFI94U"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseSectorVolDwner(new URL("https://www.twse.com.tw/exchangeReport/BFIAMU"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseMarketBreadthDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_INDEX"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseIndicesDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_INDEX"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseQfiisDwner(new URL("https://www.twse.com.tw/fund/MI_QFIIS"), storage), theYear, theMonth, today);
            runMonthly(downloaderFactory.createTwseValuationDwner(new URL("https://www.twse.com.tw/exchangeReport/BWIBBU_d"), storage), theYear, theMonth, today);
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
