package app.authnix.security;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/**
 * Pure Java minimal SNTP (RFC 4330) UDP client for manual clock drift detection.
 * Called strictly when the user explicitly taps "Check Time Sync".
 */
public final class NtpClockChecker {
    private static final String DEFAULT_NTP_HOST = "pool.ntp.org";
    private static final int NTP_PORT = 123;
    private static final int NTP_PACKET_SIZE = 48;
    private static final int TIMEOUT_MILLIS = 4000;
    private static final long OFFSET_1900_TO_1970 = 2_208_988_800L;

    public static final class Result {
        public final long driftMillis;
        public final long ntpTimeMillis;
        public final String server;

        public Result(long driftMillis, long ntpTimeMillis, String server) {
            this.driftMillis = driftMillis;
            this.ntpTimeMillis = ntpTimeMillis;
            this.server = server;
        }
    }

    private NtpClockChecker() {
    }

    public static Result checkDrift() throws IOException {
        return checkDrift(DEFAULT_NTP_HOST);
    }

    public static Result checkDrift(String host) throws IOException {
        byte[] buffer = new byte[NTP_PACKET_SIZE];
        // LI = 0, Version = 3, Mode = 3 (client)
        buffer[0] = 0b00_011_011;

        InetAddress address = InetAddress.getByName(host);
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(TIMEOUT_MILLIS);
            long requestTime = System.currentTimeMillis();
            writeTimestamp(buffer, 40, requestTime);

            DatagramPacket requestPacket = new DatagramPacket(buffer, buffer.length, address, NTP_PORT);
            socket.send(requestPacket);

            DatagramPacket responsePacket = new DatagramPacket(buffer, buffer.length);
            socket.receive(responsePacket);
            long responseTime = System.currentTimeMillis();

            long originateTime = readTimestamp(buffer, 24);
            long receiveTime = readTimestamp(buffer, 32);
            long transmitTime = readTimestamp(buffer, 40);

            long clockOffset = ((receiveTime - originateTime) + (transmitTime - responseTime)) / 2;
            long ntpTime = responseTime + clockOffset;
            return new Result(clockOffset, ntpTime, host);
        }
    }

    private static long read32(byte[] buffer, int offset) {
        long b0 = buffer[offset] & 0xFFL;
        long b1 = buffer[offset + 1] & 0xFFL;
        long b2 = buffer[offset + 2] & 0xFFL;
        long b3 = buffer[offset + 3] & 0xFFL;
        return (b0 << 24) | (b1 << 16) | (b2 << 8) | b3;
    }

    private static long readTimestamp(byte[] buffer, int offset) {
        long seconds = read32(buffer, offset);
        long fraction = read32(buffer, offset + 4);
        if (seconds == 0 && fraction == 0) {
            return 0L;
        }
        return ((seconds - OFFSET_1900_TO_1970) * 1000L) + ((fraction * 1000L) / 0x100000000L);
    }

    private static void writeTimestamp(byte[] buffer, int offset, long timeMillis) {
        long seconds = timeMillis / 1000L;
        long milliseconds = timeMillis - seconds * 1000L;
        seconds += OFFSET_1900_TO_1970;

        buffer[offset] = (byte) (seconds >> 24);
        buffer[offset + 1] = (byte) (seconds >> 16);
        buffer[offset + 2] = (byte) (seconds >> 8);
        buffer[offset + 3] = (byte) seconds;

        long fraction = milliseconds * 0x100000000L / 1000L;
        buffer[offset + 4] = (byte) (fraction >> 24);
        buffer[offset + 5] = (byte) (fraction >> 16);
        buffer[offset + 6] = (byte) (fraction >> 8);
        buffer[offset + 7] = (byte) fraction;
    }
}
