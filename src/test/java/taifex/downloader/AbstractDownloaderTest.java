package taifex.downloader;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AbstractDownloaderTest {

    @Test
    public void testIsWeekdayAtOrAfter() {
        LocalTime cutoff = LocalTime.of(21, 0);
        LocalDate friday = LocalDate.of(2026, 12, 18);
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        LocalDate sunday = LocalDate.of(2026, 12, 20);

        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(20, 59), cutoff));
        assertTrue(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(21, 0), cutoff));
        assertTrue(AbstractDownloader.isWeekdayAtOrAfter(friday, LocalTime.of(22, 30), cutoff));

        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(saturday, LocalTime.of(22, 30), cutoff));
        assertFalse(AbstractDownloader.isWeekdayAtOrAfter(sunday, LocalTime.of(22, 30), cutoff));
    }

    @Test
    public void testResolveMaxEndDate_CapsWeekendsAndNotReady() {
        LocalDate friday = LocalDate.of(2026, 12, 18);
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        LocalDate sunday = LocalDate.of(2026, 12, 20);

        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(saturday, saturday, true));
        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(sunday, sunday, true));
        assertEquals(LocalDate.of(2026, 12, 17), AbstractDownloader.resolveMaxEndDate(friday, friday, false));
        assertEquals(friday, AbstractDownloader.resolveMaxEndDate(friday, friday, true));
        assertEquals(LocalDate.of(2026, 12, 10), AbstractDownloader.resolveMaxEndDate(LocalDate.of(2026, 12, 10), saturday, true));
    }
}
