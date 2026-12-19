package taifex.downloader;

import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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

/**
 * @author Harvey
 */
public class CreditTransDwner extends AbstractDownloader {
    private static final Logger logger = LoggerFactory.getLogger(CreditTransDwner.class);

    public CreditTransDwner(URL url, Storage storage) {
        super(url, storage);
        name = "CREDIT_TRANS";
        firstLine = "日期,單位,買進,賣出,現金(券)償還,前日餘額,今日餘額" + IOUtils.LINE_SEPARATOR;
        requestMethod = HttpGet.METHOD_NAME;
        append = true;
    }

    @Override
    protected String getParams() {
        String ret = url.toExternalForm();

        String sDate = fetchStart.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        URIBuilder builder = new URIBuilder().setScheme(url.getProtocol()).
                setHost(url.getHost()).
                setPath(url.getPath()).
                addParameter("response", "json").
                addParameter("date", sDate).
                addParameter("selectType", "MS");
        try {
            ret = builder.build().toString();
        } catch (URISyntaxException e) {

        }

        return ret;
    }

    protected List<NameValuePair> postPayload() {
        return Collections.EMPTY_LIST;
    }

    protected void setFetched() {
        logger.info("{} fetched", fetchStart);
        fetchStart = fetchEnd.plusDays(1);
        fetchEnd = fetchStart;
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            logger.error("{}", e);
        }
    }

    @Override
    protected boolean skipWeekends() {
        return true;
    }

    @Override
    protected boolean isReadyToday() {
        return isWeekdayAtOrAfter(LocalTime.of(21, 0));
    }

    @Override
    public boolean processResponse(InputStream is) {
        JSONObject rep;
        List<String> lines = new ArrayList<>();

        try {
            rep = new JSONObject(new JSONTokener(is));
        } finally {
            IOUtils.closeQuietly(is);
        }

        if (!"OK".equals(rep.optString("stat"))) {
            logger.debug("{} don't have data", fetchStart);
            return true;
        }

        String date = rep.optString("date");
        try {
            JSONArray data = extractMarginData(rep);
            if (data == null) {
                logger.warn("{} unexpected MI_MARGN schema (no tables[].data or creditList)", date);
                return true;
            }
            for (int idx = 0; idx < data.length(); idx++) {
                JSONArray e = data.getJSONArray(idx);
                String unit = e.getString(0);
                String buy = e.getString(1);
                String sell = e.getString(2);
                String reimburse = e.getString(3);
                String yesterday = e.getString(4);
                String today = e.getString(5);

                buy = StringUtils.remove(buy, ",");
                sell = StringUtils.remove(sell, ",");
                reimburse = StringUtils.remove(reimburse, ",");
                yesterday = StringUtils.remove(yesterday, ",");
                today = StringUtils.remove(today, ",");

                logger.debug("{},{},{},{},{},{},{}", date, unit, buy, sell, reimburse, yesterday, today);
                lines.add(String.format("%s,%s,%s,%s,%s,%s,%s", date, unit, buy, sell, reimburse, yesterday, today));
            }
        } catch (JSONException e) {
            if (!e.getMessage().contains("not found")) {
                throw e;
            }
        }
        if (!lines.isEmpty()) {
            storage.save(lines, this);
        }

        return true;
    }

    private static JSONArray extractMarginData(JSONObject rep) {
        if (rep.has("tables")) {
            JSONArray tables = rep.getJSONArray("tables");
            for (int i = 0; i < tables.length(); i++) {
                JSONObject table = tables.optJSONObject(i);
                if (table != null && table.has("data")) {
                    return table.getJSONArray("data");
                }
            }
            return null;
        }
        if (rep.has("creditList")) {
            return rep.getJSONArray("creditList");
        }
        return null;
    }

}
