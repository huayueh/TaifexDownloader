package taifex.downloader;

import org.apache.commons.io.IOUtils;
import org.apache.http.NameValuePair;
import org.apache.http.client.methods.HttpGet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.Storage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.Charset;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Downloads daily TXO option Delta values from TAIFEX, filtered to TXO and
 * active strikes (0.05 <= |Delta| <= 0.95) for storage efficiency.
 */
class OpDeltaDwner extends AbstractDownloader {
    private static final Logger logger = LoggerFactory.getLogger(OpDeltaDwner.class);
    private static final Charset BIG5_HKSCS = Charset.forName("Big5-HKSCS");
    private static final DateTimeFormatter URL_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ROW_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public OpDeltaDwner(URL url, Storage storage) {
        super(url, storage);
        this.name = "TB_OP_DELTA";
        this.firstLine = "日期,商品,買賣權,到期月份(週別),履約價格,Delta值,契約到期日" + IOUtils.LINE_SEPARATOR;
        this.requestMethod = HttpGet.METHOD_NAME;
        this.append = true;
    }

    @Override
    protected boolean isReadyToday() {
        return isWeekdayAtOrAfter(LocalTime.of(16, 45));
    }

    @Override
    protected boolean skipWeekends() {
        return true;
    }

    @Override
    protected String getParams() {
        String base = url.toExternalForm();
        if (!base.endsWith("/")) {
            base = base + "/";
        }
        return base + "Delta_" + fetchStart.format(URL_DATE_FMT) + ".csv";
    }

    @Override
    protected List<NameValuePair> postPayload() {
        return Collections.emptyList();
    }

    @Override
    protected void setFetched() {
        fetchStart = fetchEnd.plusDays(1);
        fetchEnd = fetchStart;
    }

    @Override
    public boolean processResponse(InputStream is) {
        List<String> lines = new ArrayList<>();
        String dateStr = fetchStart.format(ROW_DATE_FMT);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, BIG5_HKSCS))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().startsWith("<")) {
                    logger.debug("{} {} returned HTML (not available)", name, fetchStart);
                    return true;
                }
                String[] cols = line.split(",", -1);
                if (cols.length < 6) {
                    continue;
                }
                String product = cols[0].trim();
                if (!"TXO".equals(product)) {
                    continue;
                }
                String deltaStr = cols[4].trim();
                double absDelta;
                try {
                    absDelta = Math.abs(Double.parseDouble(deltaStr));
                } catch (NumberFormatException e) {
                    continue;
                }
                if (absDelta < 0.05 || absDelta > 0.95) {
                    continue;
                }
                lines.add(String.format("%s,%s,%s,%s,%s,%s,%s",
                        dateStr,
                        product,
                        cols[1].trim(),
                        cols[2].trim(),
                        cols[3].trim(),
                        deltaStr,
                        cols[5].trim()));
            }
        } catch (IOException e) {
            logger.error("Failed reading Delta CSV for {}", fetchStart, e);
            return false;
        }
        if (!lines.isEmpty()) {
            storage.save(lines, this);
        }
        return true;
    }
}
