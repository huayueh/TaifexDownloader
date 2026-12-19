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

public class TwseVolDwnerTest {

    private Storage mockStorage;
    private TwseVolDwner downloader;

    @Before
    public void setUp() throws MalformedURLException {
        mockStorage = mock(Storage.class);
        downloader = new TwseVolDwner(new URL("https://www.twse.com.tw/exchangeReport/FMTQIK"), mockStorage);
        downloader.setStart(2026, 12, 1);
        downloader.setEnd(2026, 12, 17);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testProcessResponse_AllSixColumnsMappedCorrectly() {
        String json = "{"
                + "\"stat\":\"OK\","
                + "\"date\":\"20261217\","
                + "\"fields\":[\"日期\",\"成交股數\",\"成交金額\",\"成交筆數\",\"發行量加權股價指數\",\"漲跌點數\"],"
                + "\"data\":["
                + "[\"115/12/01\",\"12,604,360,605\",\"1,042,833,122,430\",\"4,524,685\",\"41,540.04\",\"420.49\"],"
                + "[\"115/12/02\",\"12,388,029,881\",\"1,022,452,984,539\",\"4,783,403\",\"41,252.01\",\"-288.03\"]"
                + "]}";

        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));

        ArgumentCaptor<List<String>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(mockStorage).save(linesCaptor.capture(), any(Downloader.class));

        List<String> lines = linesCaptor.getValue();
        assertEquals(2, lines.size());
        assertEquals("20261201,12604360605,1042833122430,4524685,41540.04,420.49", lines.get(0));
        assertEquals("20261202,12388029881,1022452984539,4783403,41252.01,-288.03", lines.get(1));
    }

    @Test
    public void testProcessResponse_NonOkStatDoesNotSave() {
        String json = "{\"stat\":\"很抱歉，沒有符合條件的資料!\"}";
        InputStream is = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        assertTrue(downloader.processResponse(is));
        verify(mockStorage, never()).save(any(List.class), any(Downloader.class));
    }
}
