package taifex.downloader;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.NameValuePair;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.Storage;

import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared base for TWSE JSON HttpGet downloaders.
 */
abstract class AbstractTwseJsonDownloader extends AbstractDownloader {
    private static final Logger logger = LoggerFactory.getLogger(AbstractTwseJsonDownloader.class);
    private static final DateTimeFormatter TWSE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    protected boolean monthlyBatch = false;
    protected boolean monthEndSnapshotOnly = false;

    protected AbstractTwseJsonDownloader(URL url, Storage storage, String name, String csvHeader) {
        super(url, storage);
        this.name = name;
        this.firstLine = csvHeader + IOUtils.LINE_SEPARATOR;
        this.requestMethod = HttpGet.METHOD_NAME;
        this.append = true;
    }

    @Override
    protected String getParams() {
        String sDate = fetchStart.format(TWSE_DATE_FMT);
        URIBuilder builder = new URIBuilder()
                .setScheme(url.getProtocol())
                .setHost(url.getHost())
                .setPath(url.getPath())
                .addParameter("response", "json")
                .addParameter("date", sDate);
        addExtraParams(builder);
        try {
            return builder.build().toString();
        } catch (URISyntaxException e) {
            logger.error("Invalid URI for {}", name, e);
            return url.toExternalForm();
        }
    }

    protected void addExtraParams(URIBuilder builder) {
    }

    @Override
    protected boolean skipWeekends() {
        return !monthlyBatch && !monthEndSnapshotOnly;
    }

    @Override
    protected List<NameValuePair> postPayload() {
        return Collections.emptyList();
    }

    @Override
    public void download() {
        if (monthEndSnapshotOnly) {
            downloadMonthEndSnapshot();
            return;
        }
        super.download();
    }

    private void downloadMonthEndSnapshot() {
        LocalDate cap = endDate.isAfter(LocalDate.now()) ? LocalDate.now() : endDate;
        if (YearMonth.from(cap).equals(YearMonth.now()) && !isLastWeekdayOfMonth(cap)) {
            logger.info("{} skipping non-month-end date {}", getName(), cap);
            return;
        }
        boolean sawError = false;
        for (LocalDate day = cap; !day.isBefore(startDate); day = day.minusDays(1)) {
            DayOfWeek dow = day.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                continue;
            }
            this.fetchStart = day;
            this.fetchEnd = day;
            String snapshotUrl = getParams();
            try {
                org.apache.http.HttpResponse response = executeHttpGet(snapshotUrl);
                int status = response.getStatusLine() != null ? response.getStatusLine().getStatusCode() : 200;
                org.apache.http.HttpEntity entity = response.getEntity();
                if (status >= 500) {
                    logger.error("{} HTTP {} for {}", getName(), status, day);
                    org.apache.http.util.EntityUtils.consumeQuietly(entity);
                    sawError = true;
                    sleepPolite();
                    continue;
                }
                if (entity != null && parseAndSave(entity.getContent(), true)) {
                    logger.info("{} month-end snapshot fetched for {}", getName(), day);
                    sleepPolite();
                    return;
                }
            } catch (Exception ex) {
                logger.error("Failed fetching {} for {}", getName(), day, ex);
                sawError = true;
            }
            sleepPolite();
        }
        if (sawError) {
            markHardFailure();
        }
    }

    static boolean isLastWeekdayOfMonth(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            return false;
        }
        LocalDate next = date.plusDays(1);
        while (next.getDayOfWeek() == DayOfWeek.SATURDAY || next.getDayOfWeek() == DayOfWeek.SUNDAY) {
            next = next.plusDays(1);
        }
        return next.getMonthValue() != date.getMonthValue();
    }

    @Override
    protected void setFetched() {
        logger.info("{} {} fetched", name, fetchStart);
        fetchStart = monthlyBatch ? fetchEnd.plusMonths(1) : fetchEnd.plusDays(1);
        fetchEnd = fetchStart;
        sleepPolite();
    }

    private void sleepPolite() {
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("Sleep interrupted", e);
        }
    }

    @Override
    public boolean processResponse(InputStream is) {
        parseAndSave(is, false);
        return true;
    }

    private boolean parseAndSave(InputStream is, boolean requireData) {
        JSONObject rep;
        try {
            rep = new JSONObject(new JSONTokener(is));
        } finally {
            IOUtils.closeQuietly(is);
        }

        if (!"OK".equals(rep.optString("stat"))) {
            logger.debug("{} {} has no data", name, fetchStart);
            return false;
        }

        List<String> lines = new ArrayList<>();
        try {
            parseLines(rep, lines);
        } catch (JSONException e) {
            if (!e.getMessage().contains("not found")) {
                throw e;
            }
            logger.warn("{} {} missing expected JSON fields: {}", name, fetchStart, e.getMessage());
        }

        if (!lines.isEmpty()) {
            storage.save(lines, this);
            return true;
        }
        return !requireData;
    }

    protected abstract void parseLines(JSONObject rep, List<String> lines);

    protected static String cellNum(JSONArray row, int idx) {
        Object val = row.opt(idx);
        if (val == null || val == JSONObject.NULL) {
            return "";
        }
        return StringUtils.remove(String.valueOf(val).trim(), ",");
    }

    protected static String cellText(JSONArray row, int idx) {
        Object val = row.opt(idx);
        if (val == null || val == JSONObject.NULL) {
            return "";
        }
        return StringUtils.remove(String.valueOf(val).replaceAll("<[^>]*>", "").trim(), ",");
    }

    protected static String rocDateToYyyyMmDd(String rocDate) {
        String[] parts = StringUtils.split(rocDate.trim(), "/");
        if (parts == null || parts.length != 3) {
            return rocDate;
        }
        int year = Integer.parseInt(parts[0]) + 1911;
        return String.format("%04d%s%s", year, parts[1], parts[2]);
    }
}
