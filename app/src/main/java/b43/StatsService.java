package b43;

import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StatsService {
    private final Db db;
    private final Map<String, Db.Result[]> cache = new HashMap<>();

    public StatsService(Db db) {
        this.db = db;
    }

    public void clearCache() {
        cache.clear();
    }

    // COV = stddev / mean, Beta = Cov(stock, market) / Var(market)
    public void show(String symbolsQuery, int id, Date start, Date end) throws SQLException {
        List<String> symbols = new ArrayList<>();
        Db.Result symbolRows = db.query(symbolsQuery + " ORDER BY Symbol", id);
        for (Object[] row : symbolRows.rows) {
            symbols.add((String) row[0]);
        }

        if (symbols.isEmpty()) {
            System.out.println("  There are no stocks to analyse.");
            return;
        }

        String cacheKey = String.join(",", symbols) + "|" + start + "|" + end;
        Db.Result[] results = cache.get(cacheKey);
        long startTime = System.currentTimeMillis();
        boolean fromCache = results != null;

        if (!fromCache) {
            Db.Result stockStats = perStock(symbolsQuery, id, start, end);
            Db.Result pairStats = pairs(symbolsQuery, id, start, end);
            results = new Db.Result[]{stockStats, pairStats};
            cache.put(cacheKey, results);
        }
        long elapsedMs = System.currentTimeMillis() - startTime;

        Out.header("Statistics from " + start + " to " + end);
        if (fromCache) {
            System.out.println("  From cache. Based on daily close prices; the market is the average close of all stocks.");
        } else {
            System.out.println("  Computed in " + elapsedMs + " ms. Based on daily close prices; the market is the average close of all stocks.");
        }

        List<String[]> tableRows = new ArrayList<>();
        for (Object[] row : results[0].rows) {
            double mean = toDouble(row[2]);
            double variance = toDouble(row[3]);
            double covWithMarket = toDouble(row[4]);
            double marketVariance = toDouble(row[5]);

            String covText = "-";
            if (mean > 0) {
                double stdDev = Math.sqrt(Math.max(0, variance));
                covText = String.format("%.4f", stdDev / mean);
            }

            String betaText = "-";
            if (marketVariance > 0) {
                betaText = String.format("%.4f", covWithMarket / marketVariance);
            }

            tableRows.add(new String[]{(String) row[0], Out.fmt(row[1]), covText, betaText});
        }
        Out.table(java.util.Arrays.asList("Symbol", "Days", "COV", "Beta"), tableRows);

        Map<String, double[]> pairMap = new HashMap<>();
        for (Object[] row : results[1].rows) {
            double cov = toDouble(row[2]);
            double varA = toDouble(row[3]);
            double varB = toDouble(row[4]);

            double corr = Double.NaN;
            if (varA > 0 && varB > 0) {
                corr = cov / Math.sqrt(varA * varB);
            }

            String symA = (String) row[0];
            String symB = (String) row[1];
            double[] values = new double[]{cov, corr};
            pairMap.put(symA + "|" + symB, values);
            pairMap.put(symB + "|" + symA, values);
        }

        printMatrix("Covariance matrix", symbols, pairMap, 0, "%.4f");
        printMatrix("Correlation matrix", symbols, pairMap, 1, "%.3f");
    }

    private Db.Result perStock(String symbolsQuery, int id, Date start, Date end) throws SQLException {
        return db.query(
                "SELECT s.Symbol, COUNT(*) AS Days, AVG(s.Close) AS Mean, " +
                "       AVG(s.Close * s.Close) - AVG(s.Close) * AVG(s.Close) AS Var, " +
                "       AVG(s.Close * m.MarketClose) - AVG(s.Close) * AVG(m.MarketClose) AS CovMarket, " +
                "       AVG(m.MarketClose * m.MarketClose) - AVG(m.MarketClose) * AVG(m.MarketClose) AS VarMarket " +
                "FROM StockRecord s, MarketDaily m " +
                "WHERE s.Timestamp = m.Timestamp " +
                "  AND s.Symbol IN (" + symbolsQuery + ") " +
                "  AND s.Timestamp >= ? AND s.Timestamp <= ? " +
                "  AND m.Timestamp >= ? AND m.Timestamp <= ? " +
                "  AND s.Close IS NOT NULL " +
                "GROUP BY s.Symbol " +
                "ORDER BY s.Symbol",
                id, start, end, start, end);
    }

    private Db.Result pairs(String symbolsQuery, int id, Date start, Date end) throws SQLException {
        return db.query(
                "SELECT a.Symbol, b.Symbol, " +
                "       AVG(a.Close * b.Close) - AVG(a.Close) * AVG(b.Close) AS Cov, " +
                "       AVG(a.Close * a.Close) - AVG(a.Close) * AVG(a.Close) AS VarA, " +
                "       AVG(b.Close * b.Close) - AVG(b.Close) * AVG(b.Close) AS VarB " +
                "FROM StockRecord a, StockRecord b " +
                "WHERE a.Timestamp = b.Timestamp AND a.Symbol <= b.Symbol " +
                "  AND a.Symbol IN (" + symbolsQuery + ") " +
                "  AND b.Symbol IN (" + symbolsQuery + ") " +
                "  AND a.Timestamp >= ? AND a.Timestamp <= ? " +
                "  AND a.Close IS NOT NULL AND b.Close IS NOT NULL " +
                "GROUP BY a.Symbol, b.Symbol",
                id, id, start, end);
    }

    private static double toDouble(Object value) {
        if (value == null) {
            return Double.NaN;
        }
        return ((Number) value).doubleValue();
    }

    private static void printMatrix(String title, List<String> symbols, Map<String, double[]> pairMap,
                                    int valueIndex, String format) {
        System.out.println();
        System.out.println("  " + title);

        List<String> headers = new ArrayList<>();
        headers.add("");
        headers.addAll(symbols);

        List<String[]> rows = new ArrayList<>();
        for (String rowSym : symbols) {
            String[] row = new String[symbols.size() + 1];
            row[0] = rowSym;
            for (int j = 0; j < symbols.size(); j++) {
                double[] values = pairMap.get(rowSym + "|" + symbols.get(j));
                if (values == null || Double.isNaN(values[valueIndex])) {
                    row[j + 1] = "-";
                } else {
                    row[j + 1] = String.format(format, values[valueIndex]);
                }
            }
            rows.add(row);
        }
        Out.table(headers, rows);
    }
}
