package taifex.downloader;

import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads daily sector index turnover and change (BFIAMU) from TWSE.
 */
class TwseSectorVolDwner extends AbstractTwseJsonDownloader {

    public TwseSectorVolDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_SECTOR_VOL", "日期,分類指數名稱,成交股數,成交金額,成交筆數,漲跌指數");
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
                    cellNum(e, 1),
                    cellNum(e, 2),
                    cellNum(e, 3),
                    cellNum(e, 4)));
        }
    }
}
