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
public class TaifexRunnerTest {

    @Mock
    private Storage mockStorage;

    @Mock
    private DownloaderFactory mockDownloaderFactory;

    @Mock
    private Downloader mockOptionDwner;
    @Mock
    private Downloader mockFutureDwner;
    @Mock
    private Downloader mockFutureInsDwner;
    @Mock
    private Downloader mockOpInsDwner;
    @Mock
    private Downloader mockFutureBigTraderOiDwner;
    @Mock
    private Downloader mockOpBigTraderOiDwner;
    @Mock
    private Downloader mockPutCallRatioDwner;
    @Mock
    private Downloader mockDailyFxRateDwner;
    @Mock
    private Downloader mockFutureInsAhDwner;
    @Mock
    private Downloader mockOpInsAhDwner;
    @Mock
    private Downloader mockOpDeltaDwner;

    @Before
    public void setUp() throws MalformedURLException {
        // Configure the mock factory to return mock downloaders
        when(mockDownloaderFactory.createOptionDwner(any(URL.class), eq(mockStorage))).thenReturn(mockOptionDwner);
        when(mockDownloaderFactory.createFutureDwner(any(URL.class), eq(mockStorage))).thenReturn(mockFutureDwner);
        when(mockDownloaderFactory.createFutureInsDwner(any(URL.class), eq(mockStorage))).thenReturn(mockFutureInsDwner);
        when(mockDownloaderFactory.createOpInsDwner(any(URL.class), eq(mockStorage))).thenReturn(mockOpInsDwner);
        when(mockDownloaderFactory.createFutureBigTraderOiDwner(any(URL.class), eq(mockStorage))).thenReturn(mockFutureBigTraderOiDwner);
        when(mockDownloaderFactory.createOpBigTraderOiDwner(any(URL.class), eq(mockStorage))).thenReturn(mockOpBigTraderOiDwner);
        when(mockDownloaderFactory.createPutCallRatioDwner(any(URL.class), eq(mockStorage))).thenReturn(mockPutCallRatioDwner);
        when(mockDownloaderFactory.createDailyFxRateDwner(any(URL.class), eq(mockStorage))).thenReturn(mockDailyFxRateDwner);
        when(mockDownloaderFactory.createFutureInsAhDwner(any(URL.class), eq(mockStorage))).thenReturn(mockFutureInsAhDwner);
        when(mockDownloaderFactory.createOpInsAhDwner(any(URL.class), eq(mockStorage))).thenReturn(mockOpInsAhDwner);
        when(mockDownloaderFactory.createOpDeltaDwner(any(URL.class), eq(mockStorage))).thenReturn(mockOpDeltaDwner);

        // Set the mock factory in TaifexRunner
        TaifexRunner.setDownloaderFactory(mockDownloaderFactory);
    }

    @Test
    public void testRunDownloads() {
        int year = 2023;
        int month = 10;
        int day = 26;

        TaifexRunner.runDownloads(mockStorage, year, month, day);

        // Verify interactions for OptionDwner
        verify(mockOptionDwner).setStart(year, month, 1);
        verify(mockOptionDwner).setEnd(year, month, day);
        verify(mockOptionDwner).download();

        // Verify interactions for FutureDwner
        verify(mockFutureDwner).setStart(year, month, 1);
        verify(mockFutureDwner).setEnd(year, month, day);
        verify(mockFutureDwner).download();

        // Verify interactions for FutureInsDwner
        verify(mockFutureInsDwner).setStart(year, month, 1);
        verify(mockFutureInsDwner).setEnd(year, month, day);
        verify(mockFutureInsDwner).download();

        // Verify interactions for OpInsDwner
        verify(mockOpInsDwner).setStart(year, month, 1);
        verify(mockOpInsDwner).setEnd(year, month, day);
        verify(mockOpInsDwner).download();

        // Verify interactions for FutureBigTraderOiDwner
        verify(mockFutureBigTraderOiDwner).setStart(year, month, 1);
        verify(mockFutureBigTraderOiDwner).setEnd(year, month, day);
        verify(mockFutureBigTraderOiDwner).download();

        // Verify interactions for OpBigTraderOiDwner
        verify(mockOpBigTraderOiDwner).setStart(year, month, 1);
        verify(mockOpBigTraderOiDwner).setEnd(year, month, day);
        verify(mockOpBigTraderOiDwner).download();

        for (Downloader d : new Downloader[]{mockPutCallRatioDwner, mockDailyFxRateDwner, mockFutureInsAhDwner, mockOpInsAhDwner, mockOpDeltaDwner}) {
            verify(d).setStart(year, month, 1);
            verify(d).setEnd(year, month, day);
            verify(d).download();
        }
    }

    @Test
    public void testRunDownloadsWithStatus_CountsFailuresAndContinues() {
        doThrow(new RuntimeException("boom")).when(mockOptionDwner).download();
        int failures = TaifexRunner.runDownloadsWithStatus(mockStorage, 2023, 10, 26);
        org.junit.Assert.assertEquals(1, failures);
        verify(mockFutureDwner).download();
        verify(mockOpDeltaDwner).download();
    }
}
