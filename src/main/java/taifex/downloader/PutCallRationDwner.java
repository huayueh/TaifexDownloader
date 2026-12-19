package taifex.downloader;

import org.apache.commons.io.IOUtils;
import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.message.BasicNameValuePair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import taifex.storage.Storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author Harvey
 */
class PutCallRationDwner extends AbstractDownloader {
    private static final Logger logger = LoggerFactory.getLogger(PutCallRationDwner.class);
    private static final Charset BIG5_HKSCS = Charset.forName("Big5-HKSCS");

    public PutCallRationDwner(URL url, Storage storage) {
        super(url, storage);
        this.name = "TB_PUT_CALL_RATIO";
        this.firstLine = "日期";
    }

    @Override
    protected String getParams() {
        String ret = url.toExternalForm();

        String sDate = getFetchStart();
        String eDate = getFetchEnd();

        URIBuilder builder = new URIBuilder().setScheme(url.getProtocol()).
                setHost(url.getHost()).
                setPath(url.getPath()).
                addParameter("download", "1").
                addParameter("datestart", sDate).
                addParameter("dateend", eDate);
        try {
            ret = builder.build().toString();
        } catch (URISyntaxException e) {

        }

        return ret;
    }

    @Override
    protected List<NameValuePair> postPayload() {
        String sDate = getFetchStart();
        String eDate = getFetchEnd();

        List<NameValuePair> params = new ArrayList<>();
        params.add(new BasicNameValuePair("down_type", ""));
        params.add(new BasicNameValuePair("queryStartDate", sDate));
        params.add(new BasicNameValuePair("queryEndDate", eDate));

        return params;
    }

    @Override
    public boolean processResponse(InputStream is) {
        // pcRatioDown returns rows newest-first; sort/reverse data rows ascending so
        // monthly CSVs remain append-only compatible with sync-stream.sh.
        try {
            String raw = IOUtils.toString(is, BIG5_HKSCS);
            String[] allLines = raw.split("\\r?\\n");
            if (allLines.length <= 1) {
                return true;
            }
            List<String> dataLines = new ArrayList<>();
            for (int i = 1; i < allLines.length; i++) {
                if (!allLines[i].trim().isEmpty()) {
                    dataLines.add(allLines[i]);
                }
            }
            Collections.reverse(dataLines);
            StringBuilder normalized = new StringBuilder(allLines[0]).append("\r\n");
            for (String row : dataLines) {
                normalized.append(row).append("\r\n");
            }
            return storage.save(new ByteArrayInputStream(normalized.toString().getBytes(BIG5_HKSCS)), this);
        } catch (IOException e) {
            logger.error("Failed processing pcRatioDown response", e);
            return false;
        } finally {
            IOUtils.closeQuietly(is);
        }
    }
}
