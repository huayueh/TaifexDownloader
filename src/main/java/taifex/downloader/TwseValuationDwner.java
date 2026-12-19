package taifex.downloader;

import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads month-end stock valuation snapshots (BWIBBU_d: close, yield, P/E, P/B) from TWSE.
 */
class TwseValuationDwner extends AbstractTwseJsonDownloader {

    public TwseValuationDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_VALUATION", "日期,證券代號,證券名稱,收盤價,殖利率,本益比,股價淨值比");
        this.monthEndSnapshotOnly = true;
    }

    @Override
    protected void addExtraParams(URIBuilder builder) {
        builder.addParameter("selectType", "ALL");
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        String date = rep.optString("date");
        JSONArray data = rep.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            lines.add(String.format("%s,%s,%s,%s,%s,%s,%s",
                    date,
                    cellText(e, 0),
                    cellText(e, 1),
                    cellNum(e, 2),
                    cellNum(e, 3),
                    cellNum(e, 5),
                    cellNum(e, 6)));
        }
    }
}
