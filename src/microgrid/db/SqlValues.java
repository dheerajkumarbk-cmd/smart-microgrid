package microgrid.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/** Small conversions between Java values and SQL column values, shared by the repositories. */
final class SqlValues {

    private SqlValues() { }

    /** A double rounded to 2 decimal places, for DECIMAL(..,2) columns. */
    static BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    static LocalDateTime toLocal(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
