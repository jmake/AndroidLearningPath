package spicy.tech.operations;

public class FFT {
    public static void fft(Complex[] x) {
        int n = x.length;
        if (n <= 1) return;

        Complex[] even = new Complex[n / 2];
        Complex[] odd = new Complex[n / 2];
        for (int k = 0; k < n / 2; k++) {
            even[k] = x[2 * k];
            odd[k] = x[2 * k + 1];
        }

        fft(even);
        fft(odd);

        for (int k = 0; k < n / 2; k++) {
            double t = -2 * Math.PI * k / n;
            Complex exp = new Complex(Math.cos(t), Math.sin(t));
            double tempReal = exp.real * odd[k].real - exp.imag * odd[k].imag;
            double tempImag = exp.real * odd[k].imag + exp.imag * odd[k].real;
            x[k] = new Complex(even[k].real + tempReal, even[k].imag + tempImag);
            x[k + n / 2] = new Complex(even[k].real - tempReal, even[k].imag - tempImag);
        }
    }

    public static void ifft(Complex[] x) {
        int n = x.length;
        for (int i = 0; i < n; i++) x[i].imag = -x[i].imag;
        fft(x);
        for (int i = 0; i < n; i++) {
            x[i].imag = -x[i].imag / n;
            x[i].real = x[i].real / n;
        }
    }

    public static void bandpassFilter(Complex[] data, float sampleRate, float minFreq, float maxFreq) {
        fft(data);
        int n = data.length;
        for (int i = 0; i < n; i++) {
            float freq = (float) i * sampleRate / n;
            if (i > n / 2) freq = (float) (n - i) * sampleRate / n;
            if (i == 0) continue;
            if (freq < minFreq || freq > maxFreq) {
                data[i].real = 0;
                data[i].imag = 0;
            }
        }
        ifft(data);
    }
}
