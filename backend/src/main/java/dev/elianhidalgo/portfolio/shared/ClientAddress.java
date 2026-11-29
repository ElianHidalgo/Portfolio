package dev.elianhidalgo.portfolio.shared;

import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Identifies the client behind a request, as a rate-limit key.
 *
 * <p>Render sits behind Cloudflare, which sets {@code CF-Connecting-IP} to the real visitor
 * address and overwrites any value a client sends. {@code X-Forwarded-For} is never trusted,
 * since a client can put anything in it. Without Cloudflare (local runs) the socket address is used.
 *
 * <p>IPv6 clients are keyed by their /64 prefix, since one subscriber typically controls a whole /64
 * and could otherwise rotate through addresses to dodge limits. IPv4-mapped IPv6 addresses count as IPv4.
 */
public final class ClientAddress {

    private static final Pattern ADDRESS_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]+$");

    private ClientAddress() {}

    public static String of(HttpServletRequest request) {
        String cloudflareClientIp = request.getHeader("CF-Connecting-IP");
        String address = cloudflareClientIp != null && !cloudflareClientIp.isBlank() ? cloudflareClientIp : request.getRemoteAddr();
        return keyFor(address);
    }

    static String keyFor(String address) {
        // Only address literals are parsed, so InetAddress.getByName never performs a DNS lookup.
        if (address == null || !address.contains(":") || !ADDRESS_LITERAL.matcher(address).matches()) {
            return address;
        }
        try {
            InetAddress parsed = InetAddress.getByName(address);
            if (parsed instanceof Inet4Address) {
                return parsed.getHostAddress();
            }
            byte[] prefix = Arrays.copyOf(parsed.getAddress(), 16);
            Arrays.fill(prefix, 8, 16, (byte) 0);
            return InetAddress.getByAddress(prefix).getHostAddress() + "/64";
        } catch (UnknownHostException e) {
            return address;
        }
    }
}
