package b43;

import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public final class StockService {
    private final Db db;

    public StockService(Db db) {
        this.db = db;
    }

    public void requireExists(String symbol) throws SQLException {
        if (!db.exists("SELECT 1 FROM Stock WHERE Symbol = ?", symbol)) {
            throw new AppException("Unknown stock symbol: " + symbol);
        }
    }

    public Double latestClose(String symbol) throws SQLException {
        Object price = db.scalar("SELECT Close FROM LatestPrice WHERE Symbol = ?", symbol);
        if (price == null) {
            return null;
        }
        return ((Number) price).doubleValue();
    }

    public Date lastDate(String symbol) throws SQLException {
        return (Date) db.scalar("SELECT MAX(Timestamp) FROM StockRecord WHERE Symbol = ?", symbol);
    }

    public Date lastDate() throws SQLException {
        return (Date) db.scalar("SELECT MAX(Timestamp) FROM StockRecord");
    }

    public Db.Result history(String symbol, Date startDate, Date endDate) throws SQLException {
        return db.query(
                "SELECT Timestamp, Open, High, Low, Close, Volume " +
                        "FROM StockRecord " +
                        "WHERE Symbol = ? AND Timestamp >= ? AND Timestamp <= ? " +
                        "ORDER BY Timestamp",
                symbol, startDate, endDate);
    }

    public void addDaily(String symbol, Date date, Double open, Double high, Double low,
            double close, Long volume) throws SQLException {
        if (close <= 0) {
            throw new AppException("Close must be positive.");
        }

        db.tx(() -> {
            if (!db.exists("SELECT 1 FROM Stock WHERE Symbol = ?", symbol)) {
                db.update("INSERT INTO Stock(Symbol) VALUES (?)", symbol);
            }

            if (db.exists("SELECT 1 FROM StockHistory WHERE Symbol = ? AND Timestamp = ?", symbol, date)) {
                throw new AppException("The historic data already has " + symbol + " on " + date
                        + " (historic data is read-only).");
            }

            int updated = db.update(
                    "UPDATE StockDaily SET Open = ?, High = ?, Low = ?, Close = ?, Volume = ? " +
                            "WHERE Symbol = ? AND Timestamp = ?",
                    open, high, low, close, volume, symbol, date);

            if (updated == 0) {
                db.update(
                        "INSERT INTO StockDaily(Symbol, Timestamp, Open, High, Low, Close, Volume) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        symbol, date, open, high, low, close, volume);
            }

            return null;
        });
    }

    public static final class Prediction {
        public final List<String> dates = new ArrayList<>();
        public final List<Double> past = new ArrayList<>();
        public final List<Double> predicted = new ArrayList<>();
        public double slopePerDay;
    }



    public Prediction predict(String symbol, int numDays) throws SQLException{
        Date latestDate = lastDate(symbol);
        if (latestDate == null) {
            throw new AppException("No data for " + symbol + ".");
        }

        LocalDate oneYearAgo = latestDate.toLocalDate().minusYears(1);
        Db.Result rows = db.query(
                "SELECT Timestamp, Close FROM StockRecord " +
                        "WHERE Symbol = ? AND Close IS NOT NULL AND Timestamp >= ? " +
                        "ORDER BY Timestamp",
                symbol, Date.valueOf(oneYearAgo));

        if (rows.size() < 2) {
            throw new AppException("Not enough data for " + symbol + " to make a prediction.");
        }

        Object[] firstRow = rows.rows.get(0);
        LocalDate firstDate = ((Date) firstRow[0]).toLocalDate();
        double firstClose = ((Number) firstRow[1]).doubleValue();

        Object[] lastRow = rows.rows.get(rows.size() - 1);
        LocalDate endDate = ((Date) lastRow[0]).toLocalDate();
        double endClose = ((Number) lastRow[1]).doubleValue();

        long totalDays = endDate.toEpochDay() - firstDate.toEpochDay();
        double dailyChange = 0;

        if (totalDays > 0) {
            dailyChange = (endClose - firstClose) / totalDays;
        }

        Prediction pred = new Prediction();
        pred.slopePerDay = dailyChange;

        LocalDate ninetyDaysAgo = latestDate.toLocalDate().minusDays(90);
        HashMap<Long, Double> dta = new HashMap<>();

        for (Object[] row : rows.rows) {
            LocalDate rowDate = ((Date) row[0]).toLocalDate();

            if (!rowDate.isBefore(ninetyDaysAgo)) {
                pred.dates.add(row[0].toString());
                pred.past.add(((Number) row[1]).doubleValue());
                pred.predicted.add(null);
            }
            dta.put(rowDate.toEpochDay(), ((Number) row[1]).doubleValue());
        }


        LocalDate curDate = latestDate.toLocalDate();
        double prevClose = endClose;
        for (int i = 1; i <= numDays; i++) {
            curDate = curDate.plusDays(1);
            double nextPrice = prevClose;
            int extras = 1;
            double weights = 0;
            double sum = 0;
            for(int j = 0; j < i + 3; j ++){
                
                long cDay = curDate.plusDays(-(j + extras)).toEpochDay();
                while(!dta.containsKey(cDay)){
                    extras += 1;
                    cDay = curDate.plusDays(-(j + extras)).toEpochDay();
                }
                int e = 1;
                boolean valid = true;
                while(!dta.containsKey(cDay - e)){
                    e += 1;
                    if(e > 365){
                        valid = false;

                    }
                }
                if(!valid) break;
                double before = dta.get(cDay - e);
                double x = dta.get(cDay) - before;
                double m = (1 + 1.3 * Math.pow(2, -j));
                sum += x * m;
                weights += m;
            }
            weights = Math.max(0.00001, weights);
            sum /= weights;
            nextPrice += sum;
            if (nextPrice < 0) {
                nextPrice = 0;
            }

            pred.dates.add(curDate.toString());
            pred.past.add(null);
            pred.predicted.add(nextPrice);
            prevClose = nextPrice;
        }

        return pred;
    }


    // Simple straight-line prediction using average daily change over the last year
    // of closes
    public Prediction predictOld(String symbol, int numDays) throws SQLException {
        Date latestDate = lastDate(symbol);
        if (latestDate == null) {
            throw new AppException("No data for " + symbol + ".");
        }

        LocalDate oneYearAgo = latestDate.toLocalDate().minusYears(1);
        Db.Result rows = db.query(
                "SELECT Timestamp, Close FROM StockRecord " +
                        "WHERE Symbol = ? AND Close IS NOT NULL AND Timestamp >= ? " +
                        "ORDER BY Timestamp",
                symbol, Date.valueOf(oneYearAgo));

        if (rows.size() < 2) {
            throw new AppException("Not enough data for " + symbol + " to make a prediction.");
        }

        Object[] firstRow = rows.rows.get(0);
        LocalDate firstDate = ((Date) firstRow[0]).toLocalDate();
        double firstClose = ((Number) firstRow[1]).doubleValue();

        Object[] lastRow = rows.rows.get(rows.size() - 1);
        LocalDate endDate = ((Date) lastRow[0]).toLocalDate();
        double endClose = ((Number) lastRow[1]).doubleValue();

        long totalDays = endDate.toEpochDay() - firstDate.toEpochDay();
        double dailyChange = 0;

        if (totalDays > 0) {
            dailyChange = (endClose - firstClose) / totalDays;
        }

        Prediction pred = new Prediction();
        pred.slopePerDay = dailyChange;

        LocalDate ninetyDaysAgo = latestDate.toLocalDate().minusDays(90);

        for (Object[] row : rows.rows) {
            LocalDate rowDate = ((Date) row[0]).toLocalDate();

            if (!rowDate.isBefore(ninetyDaysAgo)) {
                pred.dates.add(row[0].toString());
                pred.past.add(((Number) row[1]).doubleValue());
                pred.predicted.add(null);
            }
        }

        LocalDate curDate = latestDate.toLocalDate();

        for (int i = 1; i <= numDays; i++) {
            curDate = curDate.plusDays(1);
            double nextPrice = endClose + dailyChange * i;

            if (nextPrice < 0) {
                nextPrice = 0;
            }

            pred.dates.add(curDate.toString());
            pred.past.add(null);
            pred.predicted.add(nextPrice);
        }

        return pred;
    }
}
