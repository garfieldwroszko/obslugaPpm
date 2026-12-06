package pl.edu.project.project.processing;

import pl.edu.project.project.model.ImageModel;

/**
 * Binaryzacja i metody wyznaczania progu.
 * Wszystkie metody pracują na histogramie jasności (256 kubełków)
 * i zwracają próg T: piksele o jasności <= T stają się czarne, pozostałe białe.
 */
public final class Thresholding {

    private Thresholding() {
    }

    // ------------------------------------------------------------------
    // binaryzacja
    // ------------------------------------------------------------------

    public static ImageModel binarize(int[] gray, int width, int height, int threshold) {
        ImageModel result = new ImageModel(width, height);
        int[] dst = result.getPixels();
        final int black = 0xFF000000;
        final int white = 0xFFFFFFFF;
        for (int i = 0; i < gray.length; i++) {
            dst[i] = gray[i] <= threshold ? black : white;
        }
        return result;
    }

    public static ImageModel binarize(ImageModel source, int threshold) {
        return binarize(Histogram.toGray(source), source.getWidth(), source.getHeight(), threshold);
    }

    // ------------------------------------------------------------------
    // 2. Procentowa selekcja czarnego (Percent Black Selection)
    // ------------------------------------------------------------------

    //najmniejszy próg T, przy którym co najmniej percent% pikseli jest czarnych
    public static int percentBlack(int[] hist, double percent) {
        if (percent <= 0) return -1;  //nic nie jest czarne
        long n = Histogram.total(hist);
        double target = percent / 100.0 * n;
        long sum = 0;
        for (int t = 0; t < hist.length; t++) {
            sum += hist[t];
            if (sum >= target) return t;
        }
        return hist.length - 1;
    }

    // ------------------------------------------------------------------
    // 3. Selekcja iteratywna średniej (Mean Iterative Selection, Ridler–Calvard)
    // ------------------------------------------------------------------

    public static int meanIterative(int[] hist) {
        double t = mean(hist, 0, hist.length - 1);
        if (Double.isNaN(t)) return 127;

        for (int iter = 0; iter < 1000; iter++) {
            int split = (int) Math.floor(t);
            double m0 = mean(hist, 0, split);
            double m1 = mean(hist, split + 1, hist.length - 1);

            //jedna z klas pusta - kończymy na bieżącym progu
            if (Double.isNaN(m0) || Double.isNaN(m1)) break;

            double newT = (m0 + m1) / 2.0;
            if (Math.abs(newT - t) < 0.5) {
                t = newT;
                break;
            }
            t = newT;
        }
        return (int) Math.floor(t);
    }

    // ------------------------------------------------------------------
    // 4. Selekcja entropii (Entropy Selection, Kapur–Sahoo–Wong)
    // ------------------------------------------------------------------

    //maksymalizacja sumy entropii tła i obiektu
    public static int entropy(int[] hist) {
        double n = Histogram.total(hist);
        double[] p = new double[hist.length];
        for (int i = 0; i < hist.length; i++) p[i] = hist[i] / n;

        int bestT = -1;
        double bestH = Double.NEGATIVE_INFINITY;

        for (int t = 0; t < hist.length - 1; t++) {
            double p0 = 0;
            for (int i = 0; i <= t; i++) p0 += p[i];
            double p1 = 1.0 - p0;
            if (p0 <= 0 || p1 <= 0) continue;

            double h0 = 0;
            for (int i = 0; i <= t; i++) {
                if (p[i] > 0) {
                    double q = p[i] / p0;
                    h0 -= q * Math.log(q);
                }
            }
            double h1 = 0;
            for (int i = t + 1; i < hist.length; i++) {
                if (p[i] > 0) {
                    double q = p[i] / p1;
                    h1 -= q * Math.log(q);
                }
            }

            double h = h0 + h1;
            if (h > bestH) {
                bestH = h;
                bestT = t;
            }
        }
        return bestT >= 0 ? bestT : meanIterative(hist);
    }

    // ------------------------------------------------------------------
    // 5. Błąd minimalny (Minimum Error, Kittler–Illingworth)
    // ------------------------------------------------------------------

    //minimalizacja J(T) = 1 + 2[P0 ln σ0 + P1 ln σ1] - 2[P0 ln P0 + P1 ln P1]
    public static int minimumError(int[] hist) {
        double n = Histogram.total(hist);

        int bestT = -1;
        double bestJ = Double.POSITIVE_INFINITY;

        for (int t = 0; t < hist.length - 1; t++) {
            double[] c0 = classStats(hist, 0, t, n);
            double[] c1 = classStats(hist, t + 1, hist.length - 1, n);
            double p0 = c0[0], var0 = c0[2];
            double p1 = c1[0], var1 = c1[2];

            //klasy puste lub o zerowej wariancji pomijamy (log(0) nieokreślony)
            if (p0 <= 0 || p1 <= 0 || var0 <= 0 || var1 <= 0) continue;

            //P ln σ = 0.5 * P ln σ²
            double j = 1 + (p0 * Math.log(var0) + p1 * Math.log(var1))
                    - 2 * (p0 * Math.log(p0) + p1 * Math.log(p1));

            if (j < bestJ) {
                bestJ = j;
                bestT = t;
            }
        }
        return bestT >= 0 ? bestT : meanIterative(hist);
    }

    // ------------------------------------------------------------------
    // 6. Metoda rozmytego błędu minimalnego (Fuzzy Minimum Error, Huang–Wang)
    // ------------------------------------------------------------------

    //przynależność μ(g) = 1 / (1 + |g - m_klasy| / C), C = max - min;
    //minimalizacja entropii rozmytej Σ h(g) * S(μ(g)),
    //S(μ) = -μ ln μ - (1-μ) ln(1-μ)
    public static int fuzzyMinimumError(int[] hist) {
        int first = 0;
        while (first < hist.length && hist[first] == 0) first++;
        int last = hist.length - 1;
        while (last >= 0 && hist[last] == 0) last--;

        if (first >= last) return Math.max(first, 0);  //jeden poziom szarości

        double c = last - first;
        int bestT = first;
        double bestE = Double.POSITIVE_INFINITY;

        for (int t = first; t < last; t++) {
            double mu0 = mean(hist, first, t);
            double mu1 = mean(hist, t + 1, last);
            if (Double.isNaN(mu0) || Double.isNaN(mu1)) continue;

            double e = 0;
            for (int g = first; g <= last; g++) {
                if (hist[g] == 0) continue;
                double m = g <= t ? mu0 : mu1;
                double mu = 1.0 / (1.0 + Math.abs(g - m) / c);
                e += hist[g] * shannon(mu);
            }

            if (e < bestE) {
                bestE = e;
                bestT = t;
            }
        }
        return bestT;
    }

    // ------------------------------------------------------------------
    // funkcje pomocnicze
    // ------------------------------------------------------------------

    //średnia poziomów z przedziału [from, to], NaN gdy przedział pusty
    private static double mean(int[] hist, int from, int to) {
        double count = 0, sum = 0;
        for (int i = Math.max(0, from); i <= to && i < hist.length; i++) {
            count += hist[i];
            sum += (double) i * hist[i];
        }
        return count == 0 ? Double.NaN : sum / count;
    }

    //{prawdopodobieństwo klasy, średnia, wariancja}
    private static double[] classStats(int[] hist, int from, int to, double n) {
        double count = 0, sum = 0;
        for (int i = from; i <= to; i++) {
            count += hist[i];
            sum += (double) i * hist[i];
        }
        if (count == 0) return new double[]{0, 0, 0};
        double mu = sum / count;
        double var = 0;
        for (int i = from; i <= to; i++) {
            double d = i - mu;
            var += d * d * hist[i];
        }
        return new double[]{count / n, mu, var / count};
    }

    private static double shannon(double mu) {
        if (mu <= 0 || mu >= 1) return 0;
        return -mu * Math.log(mu) - (1 - mu) * Math.log(1 - mu);
    }
}
