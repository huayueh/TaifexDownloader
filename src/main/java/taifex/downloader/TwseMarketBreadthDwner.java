package taifex.downloader;

import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads daily market segment turnover and advance/decline breadth (MI_INDEX type=MS) from TWSE.
 */
class TwseMarketBreadthDwner extends AbstractTwseJsonDownloader {

    public TwseMarketBreadthDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_BREADTH", "日期,類別,項目,數值1,數值2,數值3");
    }

    @Override
    protected void addExtraParams(URIBuilder builder) {
        builder.addParameter("type", "MS");
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        String date = rep.optString("date");
        JSONArray tables = rep.getJSONArray("tables");
        appendTable(date, "大盤統計", tables.optJSONObject(6), 3, lines);
        appendTable(date, "漲跌家數", tables.optJSONObject(7), 2, lines);
    }

    private static void appendTable(String date, String category, JSONObject table, int valueCols, List<String> lines) {
        if (table == null || !table.has("data")) {
            return;
        }
        JSONArray data = table.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            String v1 = cellNum(e, 1);
            String v2 = cellNum(e, 2);
            String v3 = valueCols >= 3 ? cellNum(e, 3) : "";
            lines.add(String.format("%s,%s,%s,%s,%s,%s", date, category, cellText(e, 0), v1, v2, v3));
        }
    }
}
