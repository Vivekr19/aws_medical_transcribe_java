package transcribe;

import java.io.IOException;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class TokenController extends HttpServlet{
	@Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String apiKey = req.getParameter("apiKey");
        if (apiKey != null && ApiKeyStore.isValid(apiKey)) {
            String token = JwtUtils.generateToken(apiKey);
            resp.setContentType("application/json");
            resp.getWriter().write("{\"token\":\"" + token + "\"}");
        } else {
            resp.setStatus(401);
            resp.getWriter().write("{\"error\":\"Invalid API key\"}");
        }
    }

}
