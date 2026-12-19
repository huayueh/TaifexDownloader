package taifex.downloader;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import taifex.storage.Storage;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class CreditTransDwnerTest {

    private Storage mockStorage;
    private CreditTransDwner downloader;

    @Before
    public void setUp() throws MalformedURLException {
        mockStorage = mock(Storage.class);
        downloader = new CreditTransDwner(new URL("https://www.twse.com.tw/exchangeReport/MI_MARGN"), mockStorage);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testProcessResponse_TablesSchema() {
        String json = "{"
                + "\"stat\":\"OK\","
                + "\"date\":\"20261217\","
                + "\"tables\":[{"
                + "\"title\":\"115年12月17日 信用交易統計\","
                + "\"fields\":[\"項目\",\"買進\",\"賣出\",\"現金(券)償還\",\"前日餘額\",\"今日餘額\"],"
                + "\"data\":["
                + "[\"融資(交易單位)\",\"335,689\",\"294,903\",\"5,746\",\"8,496,830\",\"8,531,870\"],"
                + "[\"融券(交易單位)\",\"20,294\",\"38,281\",\"851\",\"169,445\",\"186,581\"],"
                + "[\"融資金額(仟元)\",\"22,048,291\",\"16,905,768\",\"263,240\",\"419,647,247\",\"424,526,530\"]"
                + "]"
                + "},{}]}";

        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));

        ArgumentCaptor<List<String>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(mockStorage).save(linesCaptor.capture(), any(Downloader.class));

        List<String> lines = linesCaptor.getValue();
        assertEquals(3, lines.size());
        assertEquals("20261217,融資(交易單位),335689,294903,5746,8496830,8531870", lines.get(0));
        assertEquals("20261217,融券(交易單位),20294,38281,851,169445,186581", lines.get(1));
        assertEquals("20261217,融資金額(仟元),22048291,16905768,263240,419647247,424526530", lines.get(2));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testProcessResponse_LegacyCreditListFallback() {
        String json = "{"
                + "\"stat\":\"OK\","
                + "\"date\":\"20230828\","
                + "\"creditList\":["
                + "[\"融資(交易單位)\",\"1,000\",\"900\",\"10\",\"2,000\",\"2,090\"]"
                + "]}";

        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));

        ArgumentCaptor<List<String>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(mockStorage).save(linesCaptor.capture(), any(Downloader.class));
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals("20230828,融資(交易單位),1000,900,10,2000,2090", linesCaptor.getValue().get(0));
    }

    @Test
    public void testProcessResponse_MissingSchemaDoesNotSaveHeaderOnlyFile() {
        String json = "{\"stat\":\"OK\",\"date\":\"20261217\"}";
        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));
        verify(mockStorage, never()).save(any(List.class), any(Downloader.class));
    }

    @Test
    public void testProcessResponse_NonOkStatDoesNotSave() {
        String json = "{\"stat\":\"很抱歉，沒有符合條件的資料!\"}";
        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));
        verify(mockStorage, never()).save(any(List.class), any(Downloader.class));
    }
}
