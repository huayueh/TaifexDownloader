package taifex.downloader;

import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads daily market-level day-trading summary (TWTB4U tables[0] only) from TWSE.
 */
class TwseDayTradeDwner extends AbstractTwseJsonDownloader {

    public TwseDayTradeDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_DAY_TRADE",
                "日期,當日沖銷交易總成交股數,當日沖銷交易總成交股數占市場比重%,當日沖銷交易總買進成交金額,當日沖銷交易總買進成交金額占市場比重%,當日沖銷交易總賣出成交金額,當日沖銷交易總賣出成交金額占市場比重%");
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        String date = rep.optString("date");
        JSONArray tables = rep.getJSONArray("tables");
        if (tables.length() == 0) {
            return;
        }
        JSONObject summary = tables.optJSONObject(0);
        if (summary == null || !summary.has("data")) {
            return;
        }
        JSONArray data = summary.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            lines.add(String.format("%s,%s,%s,%s,%s,%s,%s",
                    date,
                    cellNum(e, 0),
                    cellNum(e, 1),
                    cellNum(e, 2),
                    cellNum(e, 3),
                    cellNum(e, 4),
                    cellNum(e, 5)));
        }
    }
}
