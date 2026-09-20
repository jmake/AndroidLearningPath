package spicy.tech.physiotracking;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Calendar;
import java.util.TimeZone;

public class FitTelemetryFormatter implements TelemetryFormatterBinary {
    
    private ByteArrayOutputStream records;
    private long startTimestampMillis;
    private long lastLapTimestampMillis;
    private long lastTrackpointTimestampMillis;
    private int currentSport = 15;
    private boolean isMultiSport = false;
    private int lapCount = 0;
    
    public void setMultiSport(boolean isMultiSport) {
        this.isMultiSport = isMultiSport;
    }
    
    public void setCurrentSport(int sport) {
        this.currentSport = sport;
    }
    
    private static final long FIT_EPOCH_MS;
    static {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.set(1989, Calendar.DECEMBER, 31, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        FIT_EPOCH_MS = cal.getTimeInMillis();
    }
    
    @Override
    public void initialize(String sport, long startTimeMillis) {
        this.startTimestampMillis = startTimeMillis;
        this.lastLapTimestampMillis = startTimeMillis;
        this.lapCount = 0;
        this.records = new ByteArrayOutputStream();
        
        defineFileId();
        writeFileId();
        defineLap();
        defineRecord();
        defineSession();
        defineActivity();
    }
    
    private int getFitTimestamp(long timestampMillis) {
        return (int) ((timestampMillis - FIT_EPOCH_MS) / 1000);
    }
    
    private void defineFileId() {
        byte[] def = new byte[] {
            0x40, 0x00, 0x00, 0x00, 0x00, 0x03, 
            0x00, 0x01, 0x00,
            0x01, 0x02, (byte)0x84,
            0x04, 0x04, (byte)0x86
        };
        try { records.write(def); } catch (Exception e){}
    }
    
    private void writeFileId() {
        ByteBuffer bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 0x00);
        bb.put((byte) 4);
        bb.putShort((short) 255);
        bb.putInt(getFitTimestamp(startTimestampMillis));
        try { records.write(bb.array()); } catch (Exception e){}
    }
    
    private void defineLap() {
        byte[] def = new byte[] {
            0x41, 0x00, 0x00, 0x13, 0x00, 0x06,
            (byte)253, 0x04, (byte)0x86,
            0x02, 0x04, (byte)0x86,
            0x07, 0x04, (byte)0x86,
            0x08, 0x04, (byte)0x86,
            25, 0x01, 0x00,
            39, 0x01, 0x00
        };
        try { records.write(def); } catch (Exception e){}
    }
    
    private void defineRecord() {
        byte[] def = new byte[] {
            0x42, 0x00, 0x00, 0x14, 0x00, 0x08,
            (byte)253, 0x04, (byte)0x86,
            0x03, 0x01, 0x02,
            0x05, 0x04, (byte)0x86,
            0x06, 0x02, (byte)0x84,
            0x07, 0x02, (byte)0x84,
            0x04, 0x01, 0x02,
            18, 0x01, 0x02,
            110, 0x01, 0x02
        };
        try { records.write(def); } catch (Exception e){}
    }

    private void defineSession() {
        byte[] def = new byte[] {
            0x43, 0x00, 0x00, 0x12, 0x00, 0x07,
            (byte)253, 0x04, (byte)0x86,
            0x02, 0x04, (byte)0x86,
            0x07, 0x04, (byte)0x86,
            0x08, 0x04, (byte)0x86,
            26, 0x02, (byte)0x84,
            0x05, 0x01, 0x00,
            0x06, 0x01, 0x00
        };
        try { records.write(def); } catch (Exception e){}
    }

    private void defineActivity() {
        byte[] def = new byte[] {
            0x44, 0x00, 0x00, 0x22, 0x00, 0x04,
            (byte)253, 0x04, (byte)0x86,
            0x00, 0x04, (byte)0x86,
            0x01, 0x02, (byte)0x84,
            (byte)254, 0x04, (byte)0x86
        };
        try { records.write(def); } catch (Exception e){}
    }

    @Override
    public byte[] getFileHeader() {
        return new byte[0];
    }

    @Override
    public byte[] newLap(long timestampMillis) {
        writeLap(timestampMillis);
        lastLapTimestampMillis = timestampMillis;
        return new byte[0];
    }
    
    private void writeLap(long endTimestampMillis) {
        lapCount++;
        ByteBuffer bb = ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 0x01);
        bb.putInt(getFitTimestamp(endTimestampMillis));
        bb.putInt(getFitTimestamp(lastLapTimestampMillis));
        int elapsed = Math.max(0, (int)((endTimestampMillis - lastLapTimestampMillis) / 1000));
        bb.putInt(elapsed * 1000);
        bb.putInt(elapsed * 1000);
        bb.put((byte) currentSport);
        bb.put((byte) 0);
        try { records.write(bb.array()); } catch (Exception e){}
    }

    @Override
    public byte[] format(long timestampMillis, Object... data) {
        lastTrackpointTimestampMillis = timestampMillis;
        int hr = 0;
        int power = 0;
        long distanceScaled = 0;
        int speedScaled = 0;
        int strokeState = 0;
        int cadence = 0;

        if (data != null) {
            if (data.length > 0 && data[0] instanceof Number) hr = ((Number) data[0]).intValue();
            if (data.length > 1 && data[1] instanceof Number) power = ((Number) data[1]).intValue();
            if (data.length > 2 && data[2] instanceof Number) {
                double distMeters = ((Number) data[2]).doubleValue();
                distanceScaled = (long) (distMeters * 100.0);
            }
            if (data.length > 3 && data[3] instanceof Number) {
                double speedMs = ((Number) data[3]).doubleValue();
                speedScaled = (int) (speedMs * 1000.0);
            }
            if (data.length > 4 && data[4] instanceof Number) {
                strokeState = ((Number) data[4]).intValue();
            }
            if (data.length > 5 && data[5] instanceof Number) {
                cadence = ((Number) data[5]).intValue();
            }
        }
        
        ByteBuffer bb = ByteBuffer.allocate(17).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 0x02);
        bb.putInt(getFitTimestamp(timestampMillis));
        bb.put((byte) Math.min(254, Math.max(0, hr)));
        bb.putInt((int) distanceScaled);
        bb.putShort((short) Math.min(65535, Math.max(0, speedScaled)));
        bb.putShort((short) Math.min(65535, Math.max(0, power)));
        bb.put((byte) Math.min(255, Math.max(0, cadence)));
        bb.put((byte) Math.min(255, Math.max(0, cadence)));
        bb.put((byte) Math.min(255, Math.max(0, strokeState)));
        try { records.write(bb.array()); } catch (Exception e){}
        
        return new byte[0];
    }

    private void writeSession(long endTimestampMillis) {
        ByteBuffer bb = ByteBuffer.allocate(21).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 0x03);
        bb.putInt(getFitTimestamp(endTimestampMillis));
        bb.putInt(getFitTimestamp(startTimestampMillis));
        int elapsed = (int)((endTimestampMillis - startTimestampMillis) / 1000);
        bb.putInt(elapsed * 1000);
        bb.putInt(elapsed * 1000);
        bb.putShort((short) Math.max(1, lapCount));
        if (isMultiSport) {
            bb.put((byte) 20);
        } else {
            bb.put((byte) currentSport);
        }
        bb.put((byte) 0);
        try { records.write(bb.array()); } catch (Exception e){}
    }

    private void writeActivity(long endTimestampMillis) {
        ByteBuffer bb = ByteBuffer.allocate(15).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 0x04);
        bb.putInt(getFitTimestamp(endTimestampMillis));
        int elapsed = (int)((endTimestampMillis - startTimestampMillis) / 1000);
        bb.putInt(elapsed * 1000);
        bb.putShort((short) 1);
        long localOffset = TimeZone.getDefault().getOffset(endTimestampMillis);
        bb.putInt(getFitTimestamp(endTimestampMillis + localOffset));
        try { records.write(bb.array()); } catch (Exception e){}
    }

    @Override
    public byte[] getFileFooter() {
        writeLap(lastTrackpointTimestampMillis);
        writeSession(lastTrackpointTimestampMillis);
        writeActivity(lastTrackpointTimestampMillis);
        byte[] recs = records.toByteArray();
        int dataSize = recs.length;
        
        ByteBuffer header = ByteBuffer.allocate(14).order(ByteOrder.LITTLE_ENDIAN);
        header.put((byte) 14);
        header.put((byte) 0x10);
        header.putShort((short) 2085);
        header.putInt(dataSize);
        header.put(".FIT".getBytes());
        int headerCrc = computeCrc(header.array(), 0, 12);
        header.putShort((short) headerCrc);
        
        byte[] fullFile = new byte[14 + dataSize + 2];
        System.arraycopy(header.array(), 0, fullFile, 0, 14);
        System.arraycopy(recs, 0, fullFile, 14, dataSize);
        
        int fileCrc = computeCrc(fullFile, 0, 14 + dataSize);
        fullFile[fullFile.length - 2] = (byte) (fileCrc & 0xFF);
        fullFile[fullFile.length - 1] = (byte) ((fileCrc >> 8) & 0xFF);
        
        return fullFile;
    }

    private int computeCrc(byte[] data, int offset, int length) {
        int crc = 0;
        int[] crcTable = {
            0x0000, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401,
            0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400
        };
        for (int i = offset; i < offset + length; i++) {
            int b = data[i] & 0xFF;
            int tmp = crcTable[crc & 0xF];
            crc = (crc >> 4) & 0x0FFF;
            crc = crc ^ tmp ^ crcTable[b & 0xF];
            
            tmp = crcTable[crc & 0xF];
            crc = (crc >> 4) & 0x0FFF;
            crc = crc ^ tmp ^ crcTable[(b >> 4) & 0xF];
        }
        return crc;
    }

    @Override
    public String getFileExtension() {
        return ".fit";
    }
}
