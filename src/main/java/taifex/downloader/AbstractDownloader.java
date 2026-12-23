package taifex.downloader;

import static java.time.temporal.TemporalAdjusters.lastDayOfMonth;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.net.ssl.SSLContext;

import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.HttpClient;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.client.LaxRedirectStrategy;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.ssl.SSLContexts;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.Storage;

public abstract class AbstractDownloader implements Downloader {
    private static final Logger logger = LoggerFactory.getLogger(AbstractDownloader.class);
    private static final String commodity = "all";
    static final int CONNECT_TIMEOUT_MS = 15_000;
    static final int CONNECTION_REQUEST_TIMEOUT_MS = 15_000;
    static final int SOCKET_TIMEOUT_MS = 60_000;
    private static final int MAX_HTTP_RETRIES = 2;
    private static final long RETRY_BACKOFF_MS = 2_000L;
    private HttpClient httpClient;
    private Downloader dwner = this;
    private boolean hardFailure = false;

    protected final Storage storage;
    protected String requestMethod = HttpPost.METHOD_NAME;
    protected String datePattern = "yyyy/MM/dd";
    protected String name;
    protected String firstLine;
    protected Calendar calStart;
    protected Calendar calEnd;
    protected LocalDate startDate;
    protected LocalDate endDate;
    protected LocalDate fetchStart;
    protected LocalDate fetchEnd;
    protected URL url;
    protected boolean append = false;

    public AbstractDownloader(URL url, Storage storage) {
        this.storage = storage;
        this.url = url;
        this.calStart = Calendar.getInstance();
        this.calEnd = Calendar.getInstance();
        this.httpClient = createClient();
    }

    static RequestConfig buildRequestConfig() {
        return RequestConfig.custom()
                .setConnectTimeout(CONNECT_TIMEOUT_MS)
                .setConnectionRequestTimeout(CONNECTION_REQUEST_TIMEOUT_MS)
                .setSocketTimeout(SOCKET_TIMEOUT_MS)
                .build();
    }

    private HttpClient createClient() {
        try {
            SSLContext sslContext = SSLContexts.custom()
                    .loadTrustMaterial((chain, authType) -> true).build();

            SSLConnectionSocketFactory sslConnectionSocketFactory =
                    new SSLConnectionSocketFactory(sslContext, new String[]
                            {"SSLv2Hello", "SSLv3", "TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3"}, null,
                            NoopHostnameVerifier.INSTANCE);
            CloseableHttpClient client = HttpClients.custom()
                    .setDefaultRequestConfig(buildRequestConfig())
                    .setSSLSocketFactory(sslConnectionSocketFactory)
                    .setRedirectStrategy(new LaxRedirectStrategy())
                    .build();
            return client;
        } catch (Exception e) {
            return null;
        }
    }

    public boolean hasHardFailure() {
        return hardFailure;
    }

    protected void markHardFailure() {
        this.hardFailure = true;
    }

    protected HttpResponse executeWithRetry(HttpUriRequest request) throws IOException {
        if (httpClient == null) {
            throw new IllegalStateException("Null HttpClient");
        }
        IOException lastEx = null;
        for (int attempt = 0; attempt <= MAX_HTTP_RETRIES; attempt++) {
            try {
                HttpResponse response = httpClient.execute(request);
                int status = response.getStatusLine() != null ? response.getStatusLine().getStatusCode() : 200;
                if (status >= 500 && attempt < MAX_HTTP_RETRIES) {
                    logger.warn("{} HTTP {} for {} (attempt {}/{}); retrying", getName(), status, request.getURI(), attempt + 1, MAX_HTTP_RETRIES + 1);
                    EntityUtils.consumeQuietly(response.getEntity());
                    sleepBackoff(attempt);
                    continue;
                }
                return response;
            } catch (IOException ex) {
                lastEx = ex;
                if (attempt < MAX_HTTP_RETRIES) {
                    logger.warn("{} I/O error for {} (attempt {}/{}): {}; retrying", getName(), request.getURI(), attempt + 1, MAX_HTTP_RETRIES + 1, ex.getMessage());
                    sleepBackoff(attempt);
                }
            }
        }
        throw lastEx;
    }

    private HttpUriRequest buildRequest() throws IOException {
        if (HttpGet.METHOD_NAME.equals(requestMethod)) {
            return new HttpGet(getParams());
        }
        HttpPost httpMsg = new HttpPost(getParams());
        httpMsg.setEntity(new UrlEncodedFormEntity(postPayload()));
        return httpMsg;
    }

    private boolean retryProcessResponse() throws IOException {
        for (int attempt = 0; attempt < MAX_HTTP_RETRIES; attempt++) {
            logger.warn("{} retrying full download for {} (attempt {}/{})", getName(), fetchStart, attempt + 2, MAX_HTTP_RETRIES + 1);
            sleepBackoff(attempt);
            HttpResponse response = executeWithRetry(buildRequest());
            int status = response.getStatusLine() != null ? response.getStatusLine().getStatusCode() : 200;
            HttpEntity entity = response.getEntity();
            if (status >= 500 || entity == null) {
                EntityUtils.consumeQuietly(entity);
                continue;
            }
            if (processResponse(entity.getContent())) {
                return true;
            }
            EntityUtils.consumeQuietly(entity);
        }
        return false;
    }

    private static void sleepBackoff(int attempt) {
        try {
            Thread.sleep(RETRY_BACKOFF_MS * (attempt + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean append() {
        return append;
    }

    @Override
    public final void setStart(int sY, int sM, int sD) {
        this.startDate = LocalDate.of(sY, sM, sD);
        this.fetchStart = this.startDate;
        this.fetchEnd = this.startDate;
        this.calStart.set(sY, sM, sD);
    }

    @Override
    public final void setEnd(int eY, int eM, int eD) {
        this.endDate = LocalDate.of(eY, eM, eD);
        this.calEnd.set(eY, eM, eD);
    }

    @Override
    public void download() {
        logger.debug("{} starting", this.getName());
        this.hardFailure = false;
        if (httpClient == null)
            throw new IllegalStateException("Null HttpClient");

        LocalDate runToday = LocalDate.now();
        while (!fetchEnd.isAfter(endDate)) {
            InputStream is = null;
            HttpResponse response;

            try {
                if (HttpGet.METHOD_NAME.equals(requestMethod)) {
                    if (skipWeekends() && isWeekend(fetchStart)) {
                        fetchStart = fetchEnd.plusDays(1);
                        fetchEnd = fetchStart;
                        continue;
                    }
                    if (fetchStart.equals(runToday) && !isReadyToday()) {
                        logger.info("{} today's data not ready yet, skipping {}", getName(), fetchStart);
                        fetchStart = fetchEnd.plusDays(1);
                        fetchEnd = fetchStart;
                        continue;
                    }
                    HttpGet httpMsg = new HttpGet(getParams());
                    response = executeWithRetry(httpMsg);
                } else {
                    LocalDate effectiveEnd = resolveMaxEndDate(endDate, runToday, isReadyToday());
                    if (fetchStart.isAfter(effectiveEnd)) {
                        break;
                    }
                    HttpPost httpMsg = new HttpPost(getParams());
                    httpMsg.setEntity(new UrlEncodedFormEntity(postPayload()));
                    response = executeWithRetry(httpMsg);
                }
                int status = response.getStatusLine() != null ? response.getStatusLine().getStatusCode() : 200;
                HttpEntity entity = response.getEntity();
                if (status >= 500) {
                    logger.error("{} HTTP {} for {} after retries", getName(), status, fetchStart);
                    EntityUtils.consumeQuietly(entity);
                    hardFailure = true;
                    setFetched();
                    continue;
                }

                if (entity != null) {
                    is = entity.getContent();
                }

                if (is != null && processResponse(is)) {
                    setFetched();
                } else {
                    EntityUtils.consumeQuietly(entity);
                    if (!append() && retryProcessResponse()) {
                        setFetched();
                    } else {
                        logger.error("{} failed processing response for {}", getName(), fetchStart);
                        hardFailure = true;
                        setFetched();
                    }
                }
            } catch (IOException ex) {
                logger.error("{} failed fetching {}: {}", getName(), fetchStart, ex.getMessage(), ex);
                hardFailure = true;
                setFetched();
            }
        }
        logger.info(getName() + " update finish!");
    }

    protected HttpResponse executeHttpGet(String requestUrl) throws IOException {
        return executeWithRetry(new HttpGet(requestUrl));
    }

    @Override
    public boolean processResponse(InputStream is) {
        BufferedInputStream bis = is instanceof BufferedInputStream ? (BufferedInputStream) is : new BufferedInputStream(is);
        bis.mark(64);
        try {
            byte[] buf = new byte[64];
            int read = bis.read(buf);
            if (read > 0) {
                String head = new String(buf, 0, read).trim();
                if (head.startsWith("<")) {
                    logger.warn("{} received HTML instead of CSV around {}; skipping save", getName(), fetchStart);
                    return true;
                }
            }
            bis.reset();
        } catch (IOException e) {
            logger.error("Failed inspecting response stream for {}", getName(), e);
            return false;
        }
        return storage.save(bis, this);
    }

    @Override
    public void update() {
        Date date = storage.getLastDate(this.dwner);
        if (date == null) {
            logger.error(this.getName() + "is empty to update!!!");
            return;
        }
        calStart.setTime(date);
        calStart.add(Calendar.DATE, 1);
        download();
    }

    protected String getFetchStart() {
        return fetchStart.format(DateTimeFormatter.ofPattern(datePattern));
    }

    protected String getFetchEnd() {
        LocalDate monthEnd = fetchStart.with(lastDayOfMonth());
        LocalDate maxEnd = resolveMaxEndDate(endDate, LocalDate.now(), isReadyToday());
        this.fetchEnd = monthEnd.isBefore(maxEnd) ? monthEnd : maxEnd;
        return fetchEnd.format(DateTimeFormatter.ofPattern(datePattern));
    }

    static LocalDate resolveMaxEndDate(LocalDate endDate, LocalDate today, boolean readyToday) {
        if (!endDate.isBefore(today)) {
            DayOfWeek day = today.getDayOfWeek();
            LocalDate cap;
            if (day == DayOfWeek.SUNDAY) {
                cap = today.minusDays(2);
            } else if (day == DayOfWeek.SATURDAY || !readyToday) {
                cap = today.minusDays(1);
            } else {
                cap = today;
            }
            return endDate.isAfter(cap) ? cap : endDate;
        }
        return endDate;
    }

    @Override
    public LocalDateTime getCurrentTime() {
        return fetchEnd.atTime(LocalTime.MAX);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getCsvHeader() {
        return firstLine;
    }

    protected abstract String getParams();

    protected boolean isReadyToday() {
        return true;
    }

    protected boolean skipWeekends() {
        return false;
    }

    private static boolean isWeekend(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
    }

    protected boolean isWeekdayAtOrAfter(LocalTime cutoff) {
        return isWeekdayAtOrAfter(LocalDate.now(), LocalTime.now(), cutoff);
    }

    static boolean isWeekdayAtOrAfter(LocalDate date, LocalTime now, LocalTime cutoff) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY
                && day != DayOfWeek.SUNDAY
                && !now.isBefore(cutoff);
    }

    protected List<NameValuePair> postPayload() {
        String sDate = getFetchStart();
        String eDate = getFetchEnd();

        List<NameValuePair> params = new ArrayList<>();
        params.add(new BasicNameValuePair("down_type", "1"));
        params.add(new BasicNameValuePair("commodity_id2", ""));
        params.add(new BasicNameValuePair("queryStartDate", sDate));
        params.add(new BasicNameValuePair("queryEndDate", eDate));
        params.add(new BasicNameValuePair("commodity_id", commodity));

        return params;
    }

    protected void setFetched() {
        fetchStart = fetchEnd.plusDays(1);
        fetchEnd = fetchStart;
    }

}
