package taifex.downloader;

import org.json.JSONArray;
import org.json.JSONObject;
import taifex.storage.Storage;

import java.net.URL;
import java.util.List;

/**
 * Downloads monthly TAIEX Total Return Index (MFI94U) from TWSE.
 */
class TwseTotalReturnDwner extends AbstractTwseJsonDownloader {

    public TwseTotalReturnDwner(URL url, Storage storage) {
        super(url, storage, "TWSE_TR_HIS", "日期,發行量加權股價報酬指數");
        this.monthlyBatch = true;
    }

    @Override
    protected void parseLines(JSONObject rep, List<String> lines) {
        JSONArray data = rep.getJSONArray("data");
        for (int i = 0; i < data.length(); i++) {
            JSONArray e = data.getJSONArray(i);
            String date = rocDateToYyyyMmDd(cellText(e, 0));
            lines.add(String.format("%s,%s", date, cellNum(e, 1)));
        }
    }
}
