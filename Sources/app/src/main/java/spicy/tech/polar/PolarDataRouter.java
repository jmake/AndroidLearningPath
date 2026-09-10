package spicy.tech.polar;

import spicy.tech.plotter.DataBuffer;
import spicy.tech.operations.FFTStreamProcessor;

public class PolarDataRouter {
    public final DataBuffer accBuffer = new DataBuffer("ACC", 200f, 1800, 0f, 3000f, android.graphics.Color.BLUE);
    public final DataBuffer hrBuffer = new DataBuffer("HR", 1f, 1800, 40f, 200f, android.graphics.Color.RED);
    public final DataBuffer accXBuffer = new DataBuffer("ACC_X", 200f, 1800, -1f, 1f, android.graphics.Color.RED);
    public final DataBuffer accYBuffer = new DataBuffer("ACC_Y", 200f, 1800, -1f, 1f, android.graphics.Color.GREEN);
    public final DataBuffer accZBuffer = new DataBuffer("ACC_Z", 200f, 1800, -1f, 1f, android.graphics.Color.BLUE);
    public final DataBuffer accZFilteredBuffer = new DataBuffer("ACC_Z_IFFT", 200f, 1800, -1f, 1f, android.graphics.Color.RED);
    
    private final FFTStreamProcessor accZProcessor;

    public PolarDataRouter() {
        accBuffer.setAutoScale(true);
        accBuffer.setAutoScaleLimits(0f, 3f);

        hrBuffer.setAutoScale(true);
        hrBuffer.setAutoScaleLimits(40f, 200f);
        hrBuffer.addHorizontalLine(110f, android.graphics.Color.LTGRAY, 4f);
        hrBuffer.addHorizontalLine(135f, android.graphics.Color.BLUE, 4f);
        hrBuffer.addHorizontalLine(146f, android.graphics.Color.GREEN, 4f);
        hrBuffer.addHorizontalLine(151f, android.graphics.Color.YELLOW, 4f);
        hrBuffer.addHorizontalLine(156f, android.graphics.Color.rgb(255, 165, 0), 4f);
        hrBuffer.addHorizontalLine(168f, android.graphics.Color.RED, 4f);

        accXBuffer.setAutoScale(true);
        accXBuffer.setAutoScaleLimits(-1.2f, 1.1f);
        accXBuffer.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
        accXBuffer.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
        accXBuffer.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);

        accYBuffer.setAutoScale(true);
        accYBuffer.setAutoScaleLimits(-1.2f, 1.1f);
        accYBuffer.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
        accYBuffer.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
        accYBuffer.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);

        accZBuffer.setAutoScale(true);
        accZBuffer.setAutoScaleLimits(-1.2f, 1.1f);
        accZBuffer.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
        accZBuffer.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
        accZBuffer.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);

        accZFilteredBuffer.setAutoScale(true);
        accZFilteredBuffer.setAutoScaleLimits(-1.2f, 1.1f);
        accZFilteredBuffer.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
        accZFilteredBuffer.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
        accZFilteredBuffer.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);
        accZProcessor = new FFTStreamProcessor(256, 200f, 0.1f, 8f, accZFilteredBuffer);
    }

    public void routeHeartRate(float time, float hr) {
        hrBuffer.addData(time, hr);
    }

    public void routeAccelerometer(float time, double x, double y, double z) {
        double mod = Math.sqrt(x * x + y * y + z * z);
        accBuffer.addData(time, (float) mod);

        if (mod > 0) {
            accXBuffer.addData(time, (float) (x / mod));
            accYBuffer.addData(time, (float) (y / mod));
            accZBuffer.addData(time, (float) (z / mod));
            accZProcessor.process(time, (float) (z / mod));
        } else {
            accXBuffer.addData(time, 0f);
            accYBuffer.addData(time, 0f);
            accZBuffer.addData(time, 0f);
            accZProcessor.process(time, 0f);
        }
    }
}
