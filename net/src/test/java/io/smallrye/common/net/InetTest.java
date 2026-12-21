package io.smallrye.common.net;

import static io.smallrye.common.net.Inet.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.junit.jupiter.api.Test;

/**
 * @author <a href="mailto:david.lloyd@redhat.com">David M. Lloyd</a>
 */
public class InetTest {

    @Test
    public void testRepresentation1() throws Exception {
        assertEquals("::1", toOptimalString(InetAddress.getByName("0:0::1")));
        assertEquals("::", toOptimalString(InetAddress.getByName("0:0:0:0:0:0:0:0")));
        assertEquals("1::", toOptimalString(InetAddress.getByName("1:0:0:0:0:0:0:0")));
        assertEquals("1:1::1:1", toOptimalString(InetAddress.getByName("1:1:0:0:0:0:1:1")));
        assertEquals("1:1::1:1", toOptimalString(getInet6Address(1, 1, 0, 0, 0, 0, 1, 1)));
        assertEquals("1:2:3:4:5:6:7:8", toOptimalString(InetAddress.getByName("1:2:3:4:5:6:7:8")));
        assertEquals("9:a:b:cc:dd:0:eee:ffff",
                toOptimalString(InetAddress.getByName("0009:000A:000B:00CC:00DD:0000:0EEE:FFFF")));
        assertEquals("1:2:3:0:5:6:7:8", toOptimalString(InetAddress.getByName("1:2:3:0:5:6:7:8")));
        assertEquals("1:0:3:0:5:6:7:8", toOptimalString(InetAddress.getByName("1:0:3:0:5:6:7:8")));
        assertEquals("1:0:3::6:7:8", toOptimalString(InetAddress.getByName("1:0:3:0:0:6:7:8")));
        assertEquals("1::4:0:0:7:8", toOptimalString(InetAddress.getByName("1:0:0:4:0:0:7:8")));
        assertEquals("::ffff:0:127.0.0.1", toOptimalString(InetAddress.getByName("0::ffff:0:127.0.0.1")));
        assertEquals("::ffff:127.0.0.1", toOptimalString(toInet6Address(getInet4Address(127, 0, 0, 1))));
    }

    @Test
    public void testUnresolved() throws Exception {
        assertEquals("foo bar", getHostNameIfResolved(InetAddress.getByAddress("foo bar", new byte[] { 127, 0, 0, 1 })));
        assertEquals("", getHostNameIfResolved(InetAddress.getByAddress("", new byte[] { 127, 0, 0, 1 })));
        assertNull(getHostNameIfResolved(InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 })));
    }

    @Test
    public void testInet6AddressToBytes() throws Exception {
        checkAddressToBytes("::");
        checkAddressToBytes("::1");
        checkAddressToBytes("::7:8");
        checkAddressToBytes("1::");
        checkAddressToBytes("1:2::");
        checkAddressToBytes("1:2::7:8");
        checkAddressToBytes("1:2:3:4:5::7:8");
        checkAddressToBytes("1:2:3:4:5:6:7:8");
        checkAddressToBytes("ff1:ff2:ff3:ff4:ff5:ff6:ff7:ff8");
        checkAddressToBytes("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff");
        checkAddressToBytes("000F:00EF:0DEF:CDEF::");

        assertArrayEquals(bytes(0, 0, 0, 0, 0, 0xffff, 0x0a00, 1), parseInet6AddressToBytes("::ffff:10.0.0.1"));
        assertArrayEquals(bytes(0, 0, 0, 0, 0, 0, 0x7f00, 1), parseInet6AddressToBytes("::127.0.0.1"));
        assertArrayEquals(bytes(0, 0, 0, 0, 0, 0, 0x7f00, 1), parseInet6AddressToBytes("0:0:0:0:0:0:127.0.0.1"));

        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7:8:9"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7:1.1.1.1"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:1.1.1.1"));
        assertNull(parseInet6AddressToBytes("1:2::5::8"));
        assertNull(parseInet6AddressToBytes("1:2:::8"));
        assertNull(parseInet6AddressToBytes("1:2:::10000"));
        assertNull(parseInet6AddressToBytes("1:2:::x"));
        assertNull(parseInet6AddressToBytes("::1.2.3"));
        assertNull(parseInet6AddressToBytes("::1.2.3.4.5"));
        assertNull(parseInet6AddressToBytes("::1.2.3.256"));
    }

    @Test
    public void testCompressionWithoutZeroGroupsRejected() {
        // RFC 4291 section 2.2: "::" stands for one or more groups of zeros
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7::8"));
        assertNull(parseInet6AddressToBytes("1::2:3:4:5:6:7:8"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6::1.2.3.4"));
        assertNull(parseInet6AddressToBytes("::1:2:3:4:5:6:1.2.3.4"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7::1.2.3.4"));
        assertNull(parseInet6AddressToBytes("1::2:3:4:5:6:7:1.2.3.4"));
        assertNull(parseInet6Address("1:2:3:4:5:6:7::1.2.3.4"));
        assertFalse(isInet6Address("1:2:3:4:5:6:7::1.2.3.4"));
        assertNull(parseCidrAddress("1:2:3:4:5:6:7::1.2.3.4/64"));
        assertArrayEquals(parseInet6AddressToBytes("1:2:3:4:5:6:7:0"), parseInet6AddressToBytes("1:2:3:4:5:6:7::"));
        assertArrayEquals(parseInet6AddressToBytes("0:2:3:4:5:6:7:8"), parseInet6AddressToBytes("::2:3:4:5:6:7:8"));
        assertArrayEquals(parseInet6AddressToBytes("1:2:3:4:5:0:7:8"), parseInet6AddressToBytes("1:2:3:4:5::7:8"));
        assertArrayEquals(parseInet6AddressToBytes("1:2:3:4:5:0:1.2.3.4"), parseInet6AddressToBytes("1:2:3:4:5::1.2.3.4"));
        assertArrayEquals(parseInet6AddressToBytes("0:2:3:4:5:6:1.2.3.4"), parseInet6AddressToBytes("::2:3:4:5:6:1.2.3.4"));
    }

    @Test
    public void testInet4AddressToBytes() {
        assertArrayEquals(bytes(1, 2, 3, 4), parseInet4AddressToBytes("1.2.3.4"));
        assertArrayEquals(bytes(1, 0, 0, 10), parseInet4AddressToBytes("1.0.0.010")); // octal numbers not supported
        assertArrayEquals(bytes(255, 255, 255, 255), parseInet4AddressToBytes("255.255.255.255"));

        assertNull(parseInet4AddressToBytes(".1.1.1"));
        assertNull(parseInet4AddressToBytes("1..1.1"));
        assertNull(parseInet4AddressToBytes("1.1.1."));
        assertNull(parseInet4AddressToBytes("1.1.1.1.1"));
        assertNull(parseInet4AddressToBytes("1.1.1.256")); // higher than 256 numbers not supported
        assertNull(parseInet4AddressToBytes("1.1.1.0256")); // octal numbers not supported
        assertNull(parseInet4AddressToBytes("1.1.1.0xf")); // hexadecimal numbers not supported
        assertNull(parseInet4AddressToBytes("1.1.1")); // short notation not supported
        assertNull(parseInet4AddressToBytes("1.1"));
        assertNull(parseInet4AddressToBytes("1"));
    }

    @Test
    public void testNonAsciiDigitsRejected() {
        // Arabic-Indic digits (U+0660..U+0669) and fullwidth digits (U+FF10..U+FF19) are Unicode digits, not ASCII
        assertNull(parseInet4AddressToBytes("\u0661\u0662\u0667.0.0.1"));
        assertNull(parseInet4AddressToBytes("127.0.0.\uff11"));
        assertNull(parseInet4Address("127.0.0.\uff11"));
        assertNull(parseInet6AddressToBytes("::\uff11"));
        assertNull(parseInet6AddressToBytes("::ffff:127.0.0.\u0661"));
        assertNull(parseInet6AddressToBytes("\uff21::1")); // fullwidth A
        assertNull(parseInet6Address("::\uff11"));
    }

    /**
     * Test IPv6 formatting for addresses ending in a single zero.
     *
     * @throws Exception if an address resolution fails
     */
    @Test
    public void testTrailingSingleZero() throws Exception {
        assertEquals("1:2:3:4:5:6:7:0", toOptimalString(InetAddress.getByName("1:2:3:4:5:6:7:0")));
        assertEquals("1:0:3:4:5:6:7:0", toOptimalString(InetAddress.getByName("1:0:3:4:5:6:7:0")));
        assertEquals("1::4:5:6:7:0", toOptimalString(InetAddress.getByName("1:0:0:4:5:6:7:0")));
    }

    @Test
    public void testOverlongHexGroupsRejected() {
        // RFC 4291 section 2.2: each group is one to four hexadecimal digits
        assertNull(parseInet6AddressToBytes("00001::"));
        assertNull(parseInet6AddressToBytes("::00001"));
        assertNull(parseInet6AddressToBytes("1:2:3:4:5:6:7:00008"));
        assertNull(parseInet6AddressToBytes("1::000ff:1.2.3.4"));
        assertNull(parseInet6Address("00001::"));
        assertArrayEquals(parseInet6AddressToBytes("1::"), parseInet6AddressToBytes("0001::"));
        assertArrayEquals(parseInet6AddressToBytes("1:2:3:4:5:6:7:8"), parseInet6AddressToBytes("0001:2:3:4:5:6:7:0008"));
    }

    /**
     * Test IPv6 formatting adheres to RFC 5952 §4.2.3 (compressing the longest run of zeroes,
     * or the first run in case of a tie).
     *
     * @throws Exception if an address resolution fails
     */
    @Test
    public void testLongestZeroRunCompression() throws Exception {
        // Longer run at the end: 0:0:0 vs 0:0 -> 2001:0:0:1::1
        assertEquals("2001:0:0:1::1", toOptimalString(InetAddress.getByName("2001:0:0:1:0:0:0:1")));
        // Longer run at the beginning: 0:0:0 vs 0:0 -> 2001::1:0:0:1
        assertEquals("2001::1:0:0:1", toOptimalString(InetAddress.getByName("2001:0:0:0:1:0:0:1")));
        // Tie of length 2: compress first run -> 2001::1:0:0:1:1
        assertEquals("2001::1:0:0:1:1", toOptimalString(InetAddress.getByName("2001:0:0:1:0:0:1:1")));
    }

    /**
     * Test IPv6 formatting with leading single zero and boundary compression cases.
     *
     * @throws Exception if an address resolution fails
     */
    @Test
    public void testLeadingAndBoundaryZeroCompression() throws Exception {
        assertEquals("0:1:2:3:4:5:6:7", toOptimalString(InetAddress.getByName("0:1:2:3:4:5:6:7")));
        assertEquals("::3:4:5:6:7:8", toOptimalString(InetAddress.getByName("0:0:3:4:5:6:7:8")));
        assertEquals("1:2:3:4:5:6::", toOptimalString(InetAddress.getByName("1:2:3:4:5:6:0:0")));
        assertEquals("0:1::", toOptimalString(InetAddress.getByName("0:1:0:0:0:0:0:0")));
        assertEquals("::1:0", toOptimalString(InetAddress.getByName("0:0:0:0:0:0:1:0")));
        assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff",
                toOptimalString(InetAddress.getByName("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff")));
    }

    /**
     * Test IPv6 formatting for special address ranges (IPv4-mapped and SIIT boundary addresses).
     *
     * @throws Exception if an address resolution fails
     */
    @Test
    public void testSpecialAddressRanges() throws Exception {
        assertEquals("::ffff:0.0.0.0", toOptimalString(toInet6Address(getInet4Address(0, 0, 0, 0))));
        assertEquals("::ffff:255.255.255.255", toOptimalString(toInet6Address(getInet4Address(255, 255, 255, 255))));
        assertEquals("::ffff:0:0.0.0.0", toOptimalString(bytes(0, 0, 0, 0, 0xffff, 0, 0, 0)));
        assertEquals("::ffff:0:255.255.255.255", toOptimalString(bytes(0, 0, 0, 0, 0xffff, 0, 0xffff, 0xffff)));
        assertEquals("1::ffff:0:0:0", toOptimalString(bytes(1, 0, 0, 0, 0xffff, 0, 0, 0)));
    }

    @Test
    public void testCidrMaskAsciiDigitsOnly() {
        assertEquals(24, parseCidrAddress("10.0.0.0/24").getNetmaskBits());
        assertEquals(128, parseCidrAddress("::1/128").getNetmaskBits());
        // the netmask is decimal digits only: no sign, no non-ASCII digits
        assertNull(parseCidrAddress("10.0.0.0/+24"));
        assertNull(parseCidrAddress("10.0.0.0/-0"));
        assertNull(parseCidrAddress("::1/+128"));
        assertNull(parseCidrAddress("::/-0"));
        assertNull(parseCidrAddress("10.0.0.0/\u0662\u0664")); // Arabic-Indic 24
        assertNull(parseCidrAddress("10.0.0.0/\uff18")); // fullwidth 8
        assertNull(parseCidrAddress("10.0.0.0/"));
    }

    /**
     * Test {@link Inet#toOptimalString(byte[])} directly and error validation.
     */
    @Test
    public void testToOptimalStringBytesAndValidation() {
        assertEquals("::1", toOptimalString(bytes(0, 0, 0, 0, 0, 0, 0, 1)));
        assertEquals("1.2.3.4", toOptimalString(bytes(1, 2, 3, 4)));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString((byte[]) null));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString((InetAddress) null));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString(new byte[5]));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString(new byte[15]));
        assertThrows(IllegalArgumentException.class, () -> toOptimalString(new byte[17]));
    }

    /**
     * Test {@link Inet#toURLString(byte[])} and {@link Inet#toURLString(InetAddress, boolean)}.
     *
     * @throws Exception if an address resolution fails
     */
    @Test
    public void testToURLString() throws Exception {
        assertEquals("[::1]", toURLString(bytes(0, 0, 0, 0, 0, 0, 0, 1)));
        assertEquals("1.2.3.4", toURLString(bytes(1, 2, 3, 4)));
        assertEquals("[::1]", toURLString(InetAddress.getByName("::1"), false));
        assertEquals("1.2.3.4", toURLString(InetAddress.getByName("1.2.3.4"), false));
        assertEquals("[2001:db8::1]", toURLString(InetAddress.getByName("2001:db8::1"), false));
    }

    private void checkAddressToBytes(String ipv6) throws UnknownHostException {
        byte[] bytes = parseInet6AddressToBytes(ipv6);
        assertNotNull(bytes);
        assertArrayEquals(InetAddress.getByName(ipv6).getAddress(), bytes);
    }

    private byte[] bytes(int s1, int s2, int s3, int s4) {
        return new byte[] { (byte) s1, (byte) s2, (byte) s3, (byte) s4 };
    }

    private byte[] bytes(int s1, int s2, int s3, int s4, int s5, int s6, int s7, int s8) {
        byte[] bytes = new byte[16];
        bytes[0] = (byte) (s1 >> 8);
        bytes[1] = (byte) s1;
        bytes[2] = (byte) (s2 >> 8);
        bytes[3] = (byte) s2;
        bytes[4] = (byte) (s3 >> 8);
        bytes[5] = (byte) s3;
        bytes[6] = (byte) (s4 >> 8);
        bytes[7] = (byte) s4;
        bytes[8] = (byte) (s5 >> 8);
        bytes[9] = (byte) s5;
        bytes[10] = (byte) (s6 >> 8);
        bytes[11] = (byte) s6;
        bytes[12] = (byte) (s7 >> 8);
        bytes[13] = (byte) s7;
        bytes[14] = (byte) (s8 >> 8);
        bytes[15] = (byte) s8;
        return bytes;
    }
}
