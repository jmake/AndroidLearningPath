package spicy.tech.operations;

import spicy.tech.plotter.DataBuffer;

public class FFTStreamProcessor {
    private final int N;
    private final Complex[] buffer;
    private final float[] times;
    private int count = 0;
    private final float sampleRate;
    private float minFreq;
    private float maxFreq;
    private final DataBuffer outputBuffer;

    public FFTStreamProcessor(int n, float sampleRate, float minFreq, float maxFreq, DataBuffer outputBuffer) {
        this.N = n;
        this.buffer = new Complex[n];
        this.times = new float[n];
        this.sampleRate = sampleRate;
        this.minFreq = minFreq;
        this.maxFreq = maxFreq;
        this.outputBuffer = outputBuffer;
    }

    public void setMinFreq(float minFreq) {
        this.minFreq = minFreq;
    }

    public void setMaxFreq(float maxFreq) {
        this.maxFreq = maxFreq;
    }

    public void process(float time, float value) {
        buffer[count] = new Complex(value, 0);
        times[count] = time;
        count++;

        if (count == N) {
            Complex[] window = new Complex[N];
            for (int i = 0; i < N; i++) {
                window[i] = new Complex(buffer[i].real, 0);
            }

            FFT.bandpassFilter(window, sampleRate, minFreq, maxFreq);

            for (int i = N / 2; i < N; i++) {
                outputBuffer.addData(times[i], (float) window[i].real);
            }

            int overlap = N / 2;
            for (int i = 0; i < overlap; i++) {
                buffer[i] = buffer[i + overlap];
                times[i] = times[i + overlap];
            }
            count = overlap;
        }
    }
}
