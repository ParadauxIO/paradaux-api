package io.paradaux.api.utils;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.util.Optional;

public class IPUtils {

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
     * Parses an IPv4/IPv6 literal without any DNS lookup and returns it in
     * canonical textual form, or empty if the input is not a plain IP address
     * (hostnames, CIDR ranges and scoped IPv6 addresses are rejected).
     */
    public static Optional<String> normalizeIp(String candidate) {
        if (candidate == null || candidate.isBlank() || candidate.indexOf('%') >= 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(InetAddress.ofLiteral(candidate.trim()).getHostAddress());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
