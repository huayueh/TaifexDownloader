package taifex.downloader;

import org.apache.http.client.config.RequestConfig;
import org.junit.Test;
import taifex.storage.Storage;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class AbstractDownloaderTest {

    @Test
    public void testIsWeekdayAtOrAfter() {
        LocalTime cutoff = LocalTime.of(21, 0);
        LocalDate friday = LocalDate.of(2026, 12, 18);
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        LocalDate sunday = LocalDate.of(2026, 12, 20);

        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(20, 59), cutoff));
        assertTrue(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(21, 0), cutoff));
        assertTrue(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(22, 30), cutoff));

        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(saturday, LocalTime.of(22, 30), cutoff));
        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(sunday, LocalTime.of(22, 30), cutoff));
    }

    @Test
    public void testResolveMaxEndDate_CapsWeekendsAndNotReady() {
        LocalDate friday = LocalDate.of(2026, 12, 18);
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        LocalDate sunday = LocalDate.of(2026, 12, 20);

        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(saturday, saturday, true));
        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(sunday, sunday, true));
        assertEquals(LocalDate.of(2026, 12, 17), AbstractDownloader.resolveMaxEndDate(friday, friday, false));
        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(friday, friday, true));
        assertEquals(LocalDate.of(2026, 12, 10), AbstractDownloader.resolveMaxEndDate(LocalDate.of(2026, 12, 10), saturday, true));
    }

    @Test
    public void testProcessResponse_SkipsHtmlPayload() throws Exception {
        Storage storage = mock(Storage.class);
        DailyFxRateDwner d = new DailyFxRateDwner(new URL("https://www.taifex.com.tw/cht/3/dailyFXRateDown"), storage);
        assertTrue(d.processResponse(new ByteArrayInputStream("<!DOCTYPE html><html>Just a moment...</html>".getBytes(StandardCharsets.UTF_8))));
        verify(storage, never()).save(any(InputStream.class), any(Downloader.class));
    }

    @Test
    public void testBuildRequestConfigHasTimeouts() {
        RequestConfig cfg = AbstractDownloader.buildRequestConfig();
        assertEquals(AbstractDownloader.CONNECT_TIMEOUT_MS, cfg.getConnectTimeout());
        assertEquals(AbstractDownloader.CONNECTION_REQUEST_TIMEOUT_MS, cfg.getConnectionRequestTimeout());
        assertEquals(AbstractDownloader.SOCKET_TIMEOUT_MS, cfg.getSocketTimeout());
    }

    @Test
    public void testTwseInsDwnerHandlesEmptyOkDataAndSkipsWeekends() throws Exception {
        Storage storage = mock(Storage.class);
        TwseInsDwner d = new TwseInsDwner(new URL("https://www.twse.com.tw/fund/BFI82U"), storage);
        assertTrue(d.skipWeekends());
        String emptyJson = "{\"stat\":\"OK\",\"date\":\"20261218\",\"data\":[]}";
        assertTrue(d.processResponse(new ByteArrayInputStream(emptyJson.getBytes(StandardCharsets.UTF_8))));
        verify(storage, never()).save(anyList(), any(Downloader.class));
    }

    @Test
    public void testCreditAndBorrowSkipWeekends() throws Exception {
        Storage storage = mock(Storage.class);
        assertTrue(new CreditTransDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_MARGN"), storage).skipWeekends());
        assertTrue(new BorrowSellDwner(new URL("https://www.twse.com.tw/exchangeReport/TWT93U"), storage).skipWeekends());
    }

    @Test
    public void testDownloadRetriesProcessResponseFailureWhenNotAppend() throws Exception {
        Storage storage = mock(Storage.class);
        org.mockito.Mockito.when(storage.save(any(InputStream.class), any(Downloader.class)))
                .thenReturn(false)
                .thenReturn(true);

        org.apache.http.HttpResponse resp = mock(org.apache.http.HttpResponse.class);
        org.apache.http.StatusLine status = mock(org.apache.http.StatusLine.class);
        org.apache.http.HttpEntity entity = mock(org.apache.http.HttpEntity.class);
        org.mockito.Mockito.when(status.getStatusCode()).thenReturn(200);
        org.mockito.Mockito.when(resp.getStatusLine()).thenReturn(status);
        org.mockito.Mockito.when(resp.getEntity()).thenReturn(entity);
        org.mockito.Mockito.when(entity.getContent()).thenAnswer(
                inv -> new ByteArrayInputStream("2026/12/21,TX,1\n".getBytes(StandardCharsets.UTF_8)));

        OptionDwner d = new OptionDwner(new URL("https://www.taifex.com.tw/cht/3/optDataDown"), storage) {
            @Override
            protected org.apache.http.HttpResponse executeWithRetry(org.apache.http.client.methods.HttpUriRequest request) {
                return resp;
            }
        };
        d.setStart(2026, 12, 1);
        d.setEnd(2026, 12, 21);
        d.download();

        assertFalse(d.hasHardFailure());
        verify(storage, org.mockito.Mockito.times(2)).save(any(InputStream.class), any(Downloader.class));
    }
}
