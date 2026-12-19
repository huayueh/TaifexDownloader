package taifex.downloader;

import org.apache.commons.io.IOUtils;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import taifex.storage.Storage;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class NewDownloadersTest {

    private static final Charset BIG5_HKSCS = Charset.forName("Big5-HKSCS");

    @Test
    public void testPutCallRatioReversesDescendingRows() throws Exception {
        Storage storage = mock(Storage.class);
        when(storage.save(any(InputStream.class), any(Downloader.class))).thenReturn(true);

        PutCallRationDwner d = new PutCallRationDwner(new URL("https://www.taifex.com.tw/cht/3/pcRatioDown"), storage);
        String csv = "日期,賣權成交量,買權成交量,買賣權成交量比率%,賣權未平倉量,買權未平倉量,買賣權未平倉量比率%\r\n"
                + "2026/12/18,406742,456156,89.17,30645,80626,38.01,\r\n"
                + "2026/12/16,406585,436346,93.18,23937,71116,33.66,\r\n";
        assertTrue(d.processResponse(new ByteArrayInputStream(csv.getBytes(BIG5_HKSCS))));

        ArgumentCaptor<InputStream> cap = ArgumentCaptor.forClass(InputStream.class);
        verify(storage).save(cap.capture(), eq(d));
        String saved = IOUtils.toString(cap.getValue(), BIG5_HKSCS);
        String[] lines = saved.split("\\r?\\n");
        assertEquals(3, lines.length);
        assertTrue(lines[1].startsWith("2026/12/16"));
        assertTrue(lines[2].startsWith("2026/12/18"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testOpDeltaFiltersTxoAndActiveDeltaBand() throws Exception {
        Storage storage = mock(Storage.class);
        OpDeltaDwner d = new OpDeltaDwner(new URL("https://www.taifex.com.tw/file/taifex/Dailydownload/delta/chinese"), storage);
        d.setStart(2026, 12, 18);
        d.setEnd(2026, 12, 18);

        String csv = ",,,公布日期時間,2026/12/18 04:35:27 PM\r\n"
                + "商品, 買賣權, 到期月份(週別), 履約價格, Delta值, 契約到期日\r\n"
                + "CAO       ,買權,202612W4, 155.0 ,0.5000,20261223\r\n"
                + "TXO       ,買權,202612W4,32400  ,0.9961,20261223\r\n"
                + "TXO       ,買權,202612W4,38000  ,0.5210,20261223\r\n"
                + "TXO       ,賣權,202612W4,38000  ,-0.4790,20261223\r\n"
                + "TXO       ,賣權,202612W4,20000  ,-0.0010,20261223\r\n";
        assertTrue(d.processResponse(new ByteArrayInputStream(csv.getBytes(BIG5_HKSCS))));

        ArgumentCaptor<List<String>> cap = ArgumentCaptor.forClass(List.class);
        verify(storage).save(cap.capture(), eq(d));
        assertEquals(2, cap.getValue().size());
        assertEquals("2026-12-18,TXO,買權,202612W4,38000,0.5210,20261223", cap.getValue().get(0));
        assertEquals("2026-12-18,TXO,賣權,202612W4,38000,-0.4790,20261223", cap.getValue().get(1));
    }

    @Test
    public void testOpDeltaIgnoresHtml404() throws Exception {
        Storage storage = mock(Storage.class);
        OpDeltaDwner d = new OpDeltaDwner(new URL("https://www.taifex.com.tw/file/taifex/Dailydownload/delta/chinese"), storage);
        d.setStart(2026, 12, 19);
        assertTrue(d.processResponse(new ByteArrayInputStream("<!DOCTYPE html><html>404</html>".getBytes(StandardCharsets.UTF_8))));
        verify(storage, never()).save(any(List.class), any(Downloader.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testTwseDayTradeReadsOnlySummaryTable() throws Exception {
        Storage storage = mock(Storage.class);
        TwseDayTradeDwner d = new TwseDayTradeDwner(new URL("https://www.twse.com.tw/exchangeReport/TWTB4U"), storage);
        String json = "{\"stat\":\"OK\",\"date\":\"20261218\",\"tables\":["
                + "{\"data\":[[\"4,006,236,000\",\"31.03\",\"454,486,116,250\",\"42.88\",\"455,221,491,190\",\"42.95\"]]},"
                + "{\"data\":[[\"2330\",\"台積電\",\"\",\"1,000\",\"2,000\",\"3,000\"]]}"
                + "]}";
        assertTrue(d.processResponse(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
        ArgumentCaptor<List<String>> cap = ArgumentCaptor.forClass(List.class);
        verify(storage).save(cap.capture(), eq(d));
        assertEquals(1, cap.getValue().size());
        assertEquals("20261218,4006236000,31.03,454486116250,42.88,455221491190,42.95", cap.getValue().get(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testTwseTotalReturnSectorBreadthIndices() throws Exception {
        Storage storage = mock(Storage.class);

        TwseTotalReturnDwner tr = new TwseTotalReturnDwner(new URL("https://www.twse.com.tw/indicesReport/MFI94U"), storage);
        assertTrue(tr.processResponse(new ByteArrayInputStream("{\"stat\":\"OK\",\"data\":[[\"115/12/18\",\"96,064.46\"]]}".getBytes(StandardCharsets.UTF_8))));

        TwseSectorVolDwner sec = new TwseSectorVolDwner(new URL("https://www.twse.com.tw/exchangeReport/BFIAMU"), storage);
        assertTrue(sec.processResponse(new ByteArrayInputStream("{\"stat\":\"OK\",\"date\":\"20261218\",\"data\":[[\"電子類指數   \",\"100,000\",\"200,000\",\"500\",\"-12.5\"]]}".getBytes(StandardCharsets.UTF_8))));

        TwseMarketBreadthDwner br = new TwseMarketBreadthDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_INDEX"), storage);
        String msJson = "{\"stat\":\"OK\",\"date\":\"20261218\",\"tables\":[{},{},{},{},{},{},"
                + "{\"data\":[[\"1.一般股票\",\"975,293\",\"5,825\",\"3,534\"]]},"
                + "{\"data\":[[\"上漲(漲停)\",\"7,216(90)\",\"600(28)\"]]}]}";
        assertTrue(br.processResponse(new ByteArrayInputStream(msJson.getBytes(StandardCharsets.UTF_8))));

        TwseIndicesDwner ind = new TwseIndicesDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_INDEX"), storage);
        String indJson = "{\"stat\":\"OK\",\"date\":\"20261218\",\"tables\":["
                + "{\"data\":[[\"電子類指數\",\"1,500.25\",\"<p style ='color:green'>-</p>\",\"10.50\",\"-0.70\"]]},"
                + "{},{},"
                + "{\"data\":[[\"電子類報酬指數\",\"2,100.00\",\"<p style ='color:red'>+</p>\",\"15.00\",\"0.72\"]]}]}";
        assertTrue(ind.processResponse(new ByteArrayInputStream(indJson.getBytes(StandardCharsets.UTF_8))));

        ArgumentCaptor<List<String>> cap = ArgumentCaptor.forClass(List.class);
        verify(storage, times(4)).save(cap.capture(), any(Downloader.class));
        assertEquals("20261218,96064.46", cap.getAllValues().get(0).get(0));
        assertEquals("20261218,電子類指數,100000,200000,500,-12.5", cap.getAllValues().get(1).get(0));
        assertEquals("20261218,大盤統計,1.一般股票,975293,5825,3534", cap.getAllValues().get(2).get(0));
        assertEquals("20261218,漲跌家數,上漲(漲停),7216(90),600(28),", cap.getAllValues().get(2).get(1));
        assertEquals("20261218,價格指數,電子類指數,1500.25,-,10.50,-0.70", cap.getAllValues().get(3).get(0));
        assertEquals("20261218,報酬指數,電子類報酬指數,2100.00,+,15.00,0.72", cap.getAllValues().get(3).get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testTwseQfiisAndValuationNumericJsonCells() throws Exception {
        Storage storage = mock(Storage.class);
        TwseQfiisDwner qf = new TwseQfiisDwner(new URL("https://www.twse.com.tw/fund/MI_QFIIS"), storage);
        String qfJson = "{\"stat\":\"OK\",\"date\":\"20261218\",\"data\":[[\"2330\",\"台積電\",\"TW0002330008\",\"25,932,000,000\",\"0\",\"19,000,000,000\",26.73,73.27,\"100.00\",\"100.00\",\"\",\"115/12/18\"]]}";
        assertTrue(qf.processResponse(new ByteArrayInputStream(qfJson.getBytes(StandardCharsets.UTF_8))));

        TwseValuationDwner val = new TwseValuationDwner(new URL("https://www.twse.com.tw/exchangeReport/BWIBBU_d"), storage);
        String valJson = "{\"stat\":\"OK\",\"date\":\"20261218\",\"data\":[[\"2330\",\"台積電\",\"1,430.00\",\"1.25\",114,\"25.10\",\"6.80\",\"115/3\"]]}";
        assertTrue(val.processResponse(new ByteArrayInputStream(valJson.getBytes(StandardCharsets.UTF_8))));

        ArgumentCaptor<List<String>> cap = ArgumentCaptor.forClass(List.class);
        verify(storage, times(2)).save(cap.capture(), any(Downloader.class));
        assertEquals("20261218,2330,台積電,25932000000,19000000000,73.27", cap.getAllValues().get(0).get(0));
        assertEquals("20261218,2330,台積電,1430.00,1.25,25.10,6.80", cap.getAllValues().get(1).get(0));
    }

    @Test
    public void testIsLastWeekdayOfMonth() {
        assertFalse(AbstractTwseJsonDownloader.isLastWeekdayOfMonth(LocalDate.of(2026, 12, 19))); // Saturday
        assertFalse(AbstractTwseJsonDownloader.isLastWeekdayOfMonth(LocalDate.of(2026, 12, 30)));
        assertTrue(AbstractTwseJsonDownloader.isLastWeekdayOfMonth(LocalDate.of(2026, 12, 31)));  // Thursday
        assertTrue(AbstractTwseJsonDownloader.isLastWeekdayOfMonth(LocalDate.of(2026, 10, 30)));  // Friday before Sat Oct 31
    }
}
