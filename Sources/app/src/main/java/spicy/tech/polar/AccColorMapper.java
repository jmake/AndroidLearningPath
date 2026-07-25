package spicy.tech.polar;

import android.graphics.Color;

public class AccColorMapper {
    public static int mapToColor(double x, double y, double z) {
        double modulus = Math.sqrt(x * x + y * y + z * z);
        if (modulus == 0) {
            return Color.rgb(127, 127, 127);
        }
        
        // Normalize to [-1, 1]
        double nx = x / modulus;
        double ny = y / modulus;
        double nz = z / modulus;
        
        // Map absolute [-1, 1] to [0, 255] for saturated colors
        int r = (int) (Math.abs(nx) * 255);
        int g = (int) (Math.abs(ny) * 255);
        int b = (int) (Math.abs(nz) * 255);
        
        // Clamp just in case of precision issues
        r = Math.max(0, Math.min(255, r));
        g = Math.max(0, Math.min(255, g));
        b = Math.max(0, Math.min(255, b));
        
        return Color.rgb(r, g, b);
    }
}
