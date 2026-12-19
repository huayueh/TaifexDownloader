package taifex.downloader;

import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads TWSE core price and total-return sector indices (MI_INDEX type=IND tables[0] and tables[3]).
 */
class TwseIndicesDwner extends AbstractTwseJsonDownloader {

    public TwseIndicesDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_INDICES", "日期,類別,指數名稱,收盤指數,漲跌符號,漲跌點數,漲跌百分比");
    }

    @Override
    protected void addExtraParams(URIBuilder builder) {
        builder.addParameter("type", "IND");
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        String date = rep.optString("date");
        JSONArray tables = rep.getJSONArray("tables");
        appendIndices(date, "價格指數", tables.optJSONObject(0), lines);
        appendIndices(date, "報酬指數", tables.optJSONObject(3), lines);
    }

    private static void appendIndices(String date, String category, JSONObject table, List<String> lines) {
        if (table == null || !table.has("data")) {
            return;
        }
        JSONArray data = table.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            lines.add(String.format("%s,%s,%s,%s,%s,%s,%s",
                    date,
                    category,
                    cellText(e, 0),
                    cellNum(e, 1),
                    cellText(e, 2),
                    cellNum(e, 3),
                    cellNum(e, 4)));
        }
    }
}
