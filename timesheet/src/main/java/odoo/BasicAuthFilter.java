package odoo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Protects every page and API with a browser login prompt (HTTP Basic over https)
@WebFilter("/*")
public class BasicAuthFilter implements Filter {

    private byte[] expected;   // "user:password", null means everything is blocked

    @Override
    public void init(FilterConfig cfg) {
        String u = System.getenv("APP_USER");
        String p = System.getenv("APP_PASS");
        // Fail closed: without APP_USER and APP_PASS nobody can open the app
        if (u != null && !u.isEmpty() && p != null && !p.isEmpty()) {
            expected = (u + ":" + p).getBytes(StandardCharsets.UTF_8);
        }
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest rq = (HttpServletRequest) req;
        HttpServletResponse rs = (HttpServletResponse) res;

        String h = rq.getHeader("Authorization");
        if (expected != null && h != null && h.startsWith("Basic ")) {
            try {
                byte[] given = Base64.getDecoder().decode(h.substring(6).trim());
                // Constant time comparison
                if (MessageDigest.isEqual(given, expected)) {
                    chain.doFilter(req, res);
                    return;
                }
            } catch (IllegalArgumentException e) {
                // Bad Base64, fall through to 401
            }
        }
        rs.setHeader("WWW-Authenticate", "Basic realm=\"Timesheet\"");
        rs.sendError(HttpServletResponse.SC_UNAUTHORIZED);
    }

    // Servlet 3.1 containers (older Jetty) have no default implementation, so it must exist
    @Override
    public void destroy() {
        // Nothing to clean up
    }
}