package taifex.downloader;

import taifex.storage.Storage;
import java.net.URL;

public interface DownloaderFactory {
    Downloader createOptionDwner(URL url, Storage storage);
    Downloader createFutureDwner(URL url, Storage storage);
    Downloader createFutureInsDwner(URL url, Storage storage);
    Downloader createOpInsDwner(URL url, Storage storage);
    Downloader createFutureBigTraderOiDwner(URL url, Storage storage);
    Downloader createOpBigTraderOiDwner(URL url, Storage storage);
    Downloader createPutCallRatioDwner(URL url, Storage storage);
    Downloader createDailyFxRateDwner(URL url, Storage storage);
    Downloader createFutureInsAhDwner(URL url, Storage storage);
    Downloader createOpInsAhDwner(URL url, Storage storage);
    Downloader createOpDeltaDwner(URL url, Storage storage);

    // Methods for TWSE downloaders
    Downloader createTwseInsDwner(URL url, Storage storage);
    Downloader createCreditTransDwner(URL url, Storage storage);
    Downloader createBorrowSellDwner(URL url, Storage storage);
    Downloader createTwseDwner(URL url, Storage storage);
    Downloader createTwseVolDwner(URL url, Storage storage);
    Downloader createTwseDayTradeDwner(URL url, Storage storage);
    Downloader createTwseTotalReturnDwner(URL url, Storage storage);
    Downloader createTwseSectorVolDwner(URL url, Storage storage);
    Downloader createTwseMarketBreadthDwner(URL url, Storage storage);
    Downloader createTwseIndicesDwner(URL url, Storage storage);
    Downloader createTwseQfiisDwner(URL url, Storage storage);
    Downloader createTwseValuationDwner(URL url, Storage storage);
}
