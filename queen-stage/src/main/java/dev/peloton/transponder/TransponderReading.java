package dev.peloton.transponder;

/** One chip crossing a timing mat: which rider, where, and how many seconds after the stage started. */
public class TransponderReading {
    private final int bib;
    private final double km;
    private final int seconds;

    public TransponderReading(int bib, double km, int seconds) {
        this.bib = bib;
        this.km = km;
        this.seconds = seconds;
    }

    public int getBib() {
        return bib;
    }

    public double getKm() {
        return km;
    }

    public int getSeconds() {
        return seconds;
    }

    public boolean isFinish(double stageKm) {
        return km == stageKm;
    }

    @Override
    public String toString() {
        return "TransponderReading[bib=" + bib + ", km=" + km + ", seconds=" + seconds + "]";
    }
}
