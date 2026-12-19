package taifex.downloader;

import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads month-end foreign shareholding snapshots (MI_QFIIS) from TWSE.
 */
class TwseQfiisDwner extends AbstractTwseJsonDownloader {

    public TwseQfiisDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_QFIIS", "日期,證券代號,證券名稱,發行股數,全體外資及陸資持有股數,全體外資及陸資持股比率");
        this.monthEndSnapshotOnly = true;
    }

    @Override
    protected void addExtraParams(URIBuilder builder) {
        builder.addParameter("selectType", "ALLBUT0999");
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        String date = rep.optString("date");
        JSONArray data = rep.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            lines.add(String.format("%s,%s,%s,%s,%s,%s",
                    date,
                    cellText(e, 0),
                    cellText(e, 1),
                    cellNum(e, 3),
                    cellNum(e, 5),
                    cellNum(e, 7)));
        }
    }
}
