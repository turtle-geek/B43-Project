package b43;

import java.util.ArrayList;
import java.util.List;

public final class AsciiChart {
    public static final class Series {
        final String name;
        final char mark;
        final double[] values;

        public Series(String name, char mark, double[] values) {
            this.name = name;
            this.mark = mark;
            this.values = values;
        }
    }

    private static final int WIDTH = 72;
    private static final int HEIGHT = 18;

    private AsciiChart() {}

    public static void plot(String title, List<String> dates, List<Series> seriesList) {
        int numPoints = dates.size();
        if (numPoints == 0) {
            System.out.println("  (no data to plot)");
            return;
        }

        int cols = Math.min(WIDTH, numPoints);
        List<double[]> bucketedSeries = new ArrayList<>();
        double minVal = Double.POSITIVE_INFINITY;
        double maxVal = Double.NEGATIVE_INFINITY;

        // Average values into `cols` horizontal buckets so long histories fit on screen
        for (Series s : seriesList) {
            double[] buckets = new double[cols];
            for (int col = 0; col < cols; col++) {
                int from = (int) ((long) col * numPoints / cols);
                int to = (int) ((long) (col + 1) * numPoints / cols);
                double sum = 0;
                int count = 0;

                for (int i = from; i < Math.max(to, from + 1) && i < numPoints; i++) {
                    if (!Double.isNaN(s.values[i])) {
                        sum += s.values[i];
                        count++;
                    }
                }

                if (count == 0) {
                    buckets[col] = Double.NaN;
                } else {
                    buckets[col] = sum / count;
                    minVal = Math.min(minVal, buckets[col]);
                    maxVal = Math.max(maxVal, buckets[col]);
                }
            }
            bucketedSeries.add(buckets);
        }

        if (minVal == Double.POSITIVE_INFINITY) {
            System.out.println("  (no data to plot)");
            return;
        }
        if (maxVal - minVal < 1e-9) {
            maxVal += 1;
            minVal -= 1;
        }

        char[][] grid = new char[HEIGHT][cols];
        for (char[] row : grid) {
            java.util.Arrays.fill(row, ' ');
        }

        for (int si = 0; si < seriesList.size(); si++) {
            double[] buckets = bucketedSeries.get(si);
            char mark = seriesList.get(si).mark;
            for (int col = 0; col < cols; col++) {
                if (Double.isNaN(buckets[col])) {
                    continue;
                }
                int row = (int) Math.round((maxVal - buckets[col]) / (maxVal - minVal) * (HEIGHT - 1));
                grid[row][col] = mark;
            }
        }

        System.out.println();
        System.out.println("  " + title);
        for (int row = 0; row < HEIGHT; row++) {
            String yLabel = "";
            if (row == 0 || row == HEIGHT - 1 || row == HEIGHT / 2) {
                double val = maxVal - (maxVal - minVal) * row / (HEIGHT - 1);
                yLabel = String.format("%.2f", val);
            }
            System.out.printf("  %10s |%s%n", yLabel, new String(grid[row]));
        }

        System.out.println("  " + Out.repeat(' ', 10) + " +" + Out.repeat('-', cols));
        String firstDate = dates.get(0);
        String lastDate = dates.get(numPoints - 1);
        int gap = Math.max(1, cols - firstDate.length() - lastDate.length());
        System.out.println("  " + Out.repeat(' ', 12) + firstDate + Out.repeat(' ', gap) + lastDate);

        StringBuilder legend = new StringBuilder("  Legend: ");
        for (Series s : seriesList) {
            legend.append("'").append(s.mark).append("' ").append(s.name).append("   ");
        }
        System.out.println(legend);
    }
}
