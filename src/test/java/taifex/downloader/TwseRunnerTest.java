package taifex.downloader;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import taifex.storage.Storage;

import java.net.MalformedURLException;
import java.net.URL;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@RunWith(MockitoJUnitRunner.class)
public class TwseRunnerTest {

    @Mock
    private Storage mockStorage;

    @Mock
    private DownloaderFactory mockDownloaderFactory;

    @Mock
    private Downloader mockTwseInsDwner;
    @Mock
    private Downloader mockCreditTransDwner;
    @Mock
    private Downloader mockBorrowSellDwner;
    @Mock
    private Downloader mockTwseDwner;
    @Mock
    private Downloader mockTwseVolDwner;
    @Mock
    private Downloader mockTwseDayTradeDwner;
    @Mock
    private Downloader mockTwseTotalReturnDwner;
    @Mock
    private Downloader mockTwseSectorVolDwner;
    @Mock
    private Downloader mockTwseMarketBreadthDwner;
    @Mock
    private Downloader mockTwseIndicesDwner;
    @Mock
    private Downloader mockTwseQfiisDwner;
    @Mock
    private Downloader mockTwseValuationDwner;

    @Before
    public void setUp() throws MalformedURLException {
        // Configure the mock factory to return mock downloaders
        when(mockDownloaderFactory.createTwseInsDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseInsDwner);
        when(mockDownloaderFactory.createCreditTransDwner(any(URL.class), eq(mockStorage))).thenReturn(mockCreditTransDwner);
        when(mockDownloaderFactory.createBorrowSellDwner(any(URL.class), eq(mockStorage))).thenReturn(mockBorrowSellDwner);
        when(mockDownloaderFactory.createTwseDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseDwner);
        when(mockDownloaderFactory.createTwseVolDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseVolDwner);
        when(mockDownloaderFactory.createTwseDayTradeDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseDayTradeDwner);
        when(mockDownloaderFactory.createTwseTotalReturnDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseTotalReturnDwner);
        when(mockDownloaderFactory.createTwseSectorVolDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseSectorVolDwner);
        when(mockDownloaderFactory.createTwseMarketBreadthDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseMarketBreadthDwner);
        when(mockDownloaderFactory.createTwseIndicesDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseIndicesDwner);
        when(mockDownloaderFactory.createTwseQfiisDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseQfiisDwner);
        when(mockDownloaderFactory.createTwseValuationDwner(any(URL.class), eq(mockStorage))).thenReturn(mockTwseValuationDwner);

        // Set the mock factory in TwseRunner
        TwseRunner.setDownloaderFactory(mockDownloaderFactory);
    }

    @Test
    public void testRunDownloads() {
        int year = 2023;
        int month = 10;
        int day = 26;

        TwseRunner.runDownloads(mockStorage, year, month, day);

        // Verify interactions for TwseInsDwner
        verify(mockTwseInsDwner).setStart(year, month, 1);
        verify(mockTwseInsDwner).setEnd(year, month, day);
        verify(mockTwseInsDwner).download();

        // Verify interactions for CreditTransDwner
        verify(mockCreditTransDwner).setStart(year, month, 1);
        verify(mockCreditTransDwner).setEnd(year, month, day);
        verify(mockCreditTransDwner).download();

        // Verify interactions for BorrowSellDwner
        verify(mockBorrowSellDwner).setStart(year, month, 1);
        verify(mockBorrowSellDwner).setEnd(year, month, day);
        verify(mockBorrowSellDwner).download();

        // Verify interactions for TwseDwner
        verify(mockTwseDwner).setStart(year, month, 1);
        verify(mockTwseDwner).setEnd(year, month, day);
        verify(mockTwseDwner).download();

        // Verify interactions for TwseVolDwner
        verify(mockTwseVolDwner).setStart(year, month, 1);
        verify(mockTwseVolDwner).setEnd(year, month, day);
        verify(mockTwseVolDwner).download();

        for (Downloader d : new Downloader[]{
                mockTwseDayTradeDwner, mockTwseTotalReturnDwner, mockTwseSectorVolDwner,
                mockTwseMarketBreadthDwner, mockTwseIndicesDwner, mockTwseQfiisDwner, mockTwseValuationDwner}) {
            verify(d).setStart(year, month, 1);
            verify(d).setEnd(year, month, day);
            verify(d).download();
        }
    }

    @Test
    public void testRunDownloadsWithStatus_CountsHardFailure() throws MalformedURLException {
        AbstractDownloader failing = new AbstractDownloader(new URL("https://www.twse.com.tw/exchangeReport/MI_MARGN"), mockStorage) {
            @Override
            public void download() {
                markHardFailure();
            }

            @Override
            protected String getParams() {
                return url.toExternalForm();
            }
        };
        when(mockDownloaderFactory.createCreditTransDwner(any(URL.class), eq(mockStorage))).thenReturn(failing);
        int failures = TwseRunner.runDownloadsWithStatus(mockStorage, 2023, 10, 26);
        org.junit.Assert.assertEquals(1, failures);
        verify(mockBorrowSellDwner).download();
        verify(mockTwseValuationDwner).download();
    }
}
