package taifex.downloader;

import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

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
public class TwseVolDwner extends AbstractDownloader {
    private static final Logger logger = LoggerFactory.getLogger(TwseVolDwner.class);

    public TwseVolDwner(URL url, Storage storage) {
        super(url, storage);
        name = "TWSE_VOL";
        firstLine = "日期,成交股數,成交金額,成交筆數,發行量加權股價指數,漲跌點數" + IOUtils.LINE_SEPARATOR;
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
                addParameter("date", sDate);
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
        fetchStart = fetchEnd.plusMonths(1);
        fetchEnd = fetchStart;
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            logger.error("{}", e);
        }
    }

    @Override
    public boolean processResponse(InputStream is) {
        JSONObject rep;
        List<String> lines = new ArrayList<>();

        try {
            rep = new JSONObject(new JSONTokener(is));
        }finally {
            IOUtils.closeQuietly(is);
        }

        if (!"OK".equals(rep.optString("stat"))){
            logger.debug("{} don't have data", fetchStart);
            return true;
        }

        try {
            JSONArray data = rep.getJSONArray("data");
            IntStream.range(0, data.length()).forEach(idx -> {
                JSONArray e = data.getJSONArray(idx);
                String date = e.getString(0);
                String shares = e.getString(1);
                String amount = e.getString(2);
                String transactions = e.getString(3);
                String index = e.getString(4);
                String points = e.getString(5);

                String[] d = StringUtils.split(date, "/");
                date = String.format("%04d%s%s", Integer.parseInt(d[0]) + 1911, d[1], d[2]);
                shares = StringUtils.remove(shares, ",");
                amount = StringUtils.remove(amount, ",");
                transactions = StringUtils.remove(transactions, ",");
                index = StringUtils.remove(index, ",");
                points = StringUtils.remove(points, ",");

                logger.debug("{},{},{},{},{},{}", date, shares, amount, transactions, index, points);
                lines.add(String.format("%s,%s,%s,%s,%s,%s", date, shares, amount, transactions, index, points));
            });
        } catch (JSONException e) {
            if (!e.getMessage().contains("not found")){
                throw e;
            }
        }
        if (!lines.isEmpty()) {
            storage.save(lines, this);
        }

        return true;
    }

}
