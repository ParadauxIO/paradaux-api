package io.paradaux.api.utils;

import io.paradaux.api.models.geoip.lookup.IpScope;
import jakarta.servlet.http.HttpServletRequest;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class IPUtils {

    /**
     * Special-purpose ranges (IANA special-purpose registries), most specific
     * first. Anything not listed is treated as public.
     */
    private static final Map<String, IpScope> SPECIAL_RANGES = new LinkedHashMap<>();

    static {
        SPECIAL_RANGES.put("10.0.0.0/8", IpScope.PRIVATE);
        SPECIAL_RANGES.put("172.16.0.0/12", IpScope.PRIVATE);
        SPECIAL_RANGES.put("192.168.0.0/16", IpScope.PRIVATE);
        SPECIAL_RANGES.put("100.64.0.0/10", IpScope.CARRIER_NAT);
        SPECIAL_RANGES.put("127.0.0.0/8", IpScope.LOOPBACK);
        SPECIAL_RANGES.put("169.254.0.0/16", IpScope.LINK_LOCAL);
        SPECIAL_RANGES.put("224.0.0.0/4", IpScope.MULTICAST);
        SPECIAL_RANGES.put("0.0.0.0/8", IpScope.RESERVED);        // "this network"
        SPECIAL_RANGES.put("192.0.0.0/24", IpScope.RESERVED);     // IETF protocol assignments
        SPECIAL_RANGES.put("192.0.2.0/24", IpScope.RESERVED);     // documentation
        SPECIAL_RANGES.put("198.18.0.0/15", IpScope.RESERVED);    // benchmarking
        SPECIAL_RANGES.put("198.51.100.0/24", IpScope.RESERVED);  // documentation
        SPECIAL_RANGES.put("203.0.113.0/24", IpScope.RESERVED);   // documentation
        SPECIAL_RANGES.put("240.0.0.0/4", IpScope.RESERVED);      // future use + broadcast

        SPECIAL_RANGES.put("::1/128", IpScope.LOOPBACK);
        SPECIAL_RANGES.put("::/128", IpScope.RESERVED);           // unspecified
        SPECIAL_RANGES.put("fc00::/7", IpScope.PRIVATE);          // unique local
        SPECIAL_RANGES.put("fe80::/10", IpScope.LINK_LOCAL);
        SPECIAL_RANGES.put("ff00::/8", IpScope.MULTICAST);
        SPECIAL_RANGES.put("2001:db8::/32", IpScope.RESERVED);    // documentation
    }

    /**
     * Resolves the client address for rate limiting and audit fields.
     * <p>
     * The gateway in front of this service appends the address it accepted the
     * connection from to X-Forwarded-For, so only the LAST entry is trustworthy.
     * Anything before it is supplied by the caller and can be forged to dodge the
     * rate limiter.
     */
    public static String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader != null) {
            String last = xfHeader.substring(xfHeader.lastIndexOf(',') + 1).trim();
            if (!last.isEmpty()) {
                return last;
            }
        }
        return request.getRemoteAddr();
    }

    /**
     * Parses an IPv4/IPv6 literal without any DNS lookup. Empty if the input is
     * not a plain IP address (hostnames, CIDR ranges and scoped IPv6 addresses are
     * rejected). IPv4-mapped IPv6 addresses come back as IPv4.
     */
    public static Optional<InetAddress> parse(String candidate) {
        if (candidate == null || candidate.isBlank() || candidate.indexOf('%') >= 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(InetAddress.ofLiteral(candidate.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Returns the network containing {@code address} with the given prefix length
     * (host bits cleared), or empty if the prefix length is out of range for the
     * address family.
     */
    public static Optional<InetAddress> networkOf(InetAddress address, int prefixLength) {
        byte[] bytes = address.getAddress();
        if (prefixLength < 0 || prefixLength > bytes.length * 8) {
            return Optional.empty();
        }
        for (int bit = prefixLength; bit < bytes.length * 8; bit++) {
            bytes[bit / 8] &= (byte) ~(0x80 >> (bit % 8));
        }
        try {
            return Optional.of(InetAddress.getByAddress(bytes));
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e); // unreachable: the length came from a valid address
        }
    }

    /** Classifies an address as public or one of the special-purpose kinds. */
    public static IpScope scopeOf(InetAddress address) {
        for (Map.Entry<String, IpScope> range : SPECIAL_RANGES.entrySet()) {
            if (contains(range.getKey(), address)) {
                return range.getValue();
            }
        }
        return IpScope.PUBLIC;
    }

    /** Canonical text form: dotted quad for IPv4, RFC 5952 (lower case, "::" compressed) for IPv6. */
    public static String format(InetAddress address) {
        if (!(address instanceof Inet6Address)) {
            return address.getHostAddress();
        }
        byte[] bytes = address.getAddress();
        int[] groups = new int[8];
        for (int i = 0; i < 8; i++) {
            groups[i] = ((bytes[2 * i] & 0xff) << 8) | (bytes[2 * i + 1] & 0xff);
        }

        // Longest run of two or more zero groups (first one wins on a tie) becomes "::".
        int bestStart = -1;
        int bestLength = 1;
        for (int i = 0; i < 8; i++) {
            int length = 0;
            while (i + length < 8 && groups[i + length] == 0) {
                length++;
            }
            if (length > bestLength) {
                bestStart = i;
                bestLength = length;
            }
            i += Math.max(length - 1, 0);
        }

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i == bestStart) {
                text.append("::");
                i += bestLength - 1;
                continue;
            }
            if (!text.isEmpty() && text.charAt(text.length() - 1) != ':') {
                text.append(':');
            }
            text.append(Integer.toHexString(groups[i]));
        }
        return text.toString();
    }

    private static boolean contains(String cidr, InetAddress address) {
        int slash = cidr.indexOf('/');
        byte[] network = InetAddress.ofLiteral(cidr.substring(0, slash)).getAddress();
        byte[] candidate = address.getAddress();
        if (network.length != candidate.length) {
            return false;
        }
        int prefixLength = Integer.parseInt(cidr.substring(slash + 1));
        for (int bit = 0; bit < prefixLength; bit++) {
            int mask = 0x80 >> (bit % 8);
            if ((network[bit / 8] & mask) != (candidate[bit / 8] & mask)) {
                return false;
            }
        }
        return true;
    }
}
