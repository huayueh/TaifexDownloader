package taifex.downloader;

import org.apache.http.NameValuePair;
import org.apache.http.message.BasicNameValuePair;
import taifex.storage.Storage;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Downloads after-hours (night session) institutional futures trading data from TAIFEX.
 */
class FutureInsAhDwner extends AbstractDownloader {

    public FutureInsAhDwner(URL url, Storage storage) {
        super(url, storage);
        this.name = "TB_FUTURE_INS_AH";
        this.firstLine = "日期";
    }

    @Override
    protected String getParams() {
        return url.toExternalForm();
    }

    @Override
    protected List<NameValuePair> postPayload() {
        String sDate = getFetchStart();
        String eDate = getFetchEnd();

        List<NameValuePair> params = new ArrayList<>();
        params.add(new BasicNameValuePair("queryStartDate", sDate));
        params.add(new BasicNameValuePair("queryEndDate", eDate));
        params.add(new BasicNameValuePair("commodity_id", ""));
        return params;
    }
}
