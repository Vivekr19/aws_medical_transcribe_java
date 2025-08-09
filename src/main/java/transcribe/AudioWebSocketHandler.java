package transcribe;

import java.io.IOException;
import java.nio.ByteBuffer;

import org.eclipse.jetty.websocket.api.Session;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketClose;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketConnect;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketMessage;
import org.eclipse.jetty.websocket.api.annotations.WebSocket;

@WebSocket
public class AudioWebSocketHandler {
	private AWSTranscribeClient transcribeClient;

    @OnWebSocketConnect
    public void onConnect(Session session) throws IOException {
        String token = session.getUpgradeRequest().getParameterMap().getOrDefault("token", java.util.List.of("" )).get(0);
        String specialty = session.getUpgradeRequest().getParameterMap().getOrDefault("specialty", java.util.List.of("PRIMARYCARE" )).get(0);
        String type = session.getUpgradeRequest().getParameterMap().getOrDefault("type", java.util.List.of("CONVERSATION" )).get(0);
        try {
            String userId = JwtUtils.validateToken(token);
            transcribeClient = new AWSTranscribeClient(userId, session, specialty, type);
        } catch (Exception e) {
            session.close(4001, "Invalid token");
        }
    }

    @OnWebSocketMessage
    public void onBinary(Session session, byte[] buffer, int offset, int length) {
        if (transcribeClient != null) {
            transcribeClient.sendAudio(ByteBuffer.wrap(buffer, offset, length));
        }
    }

    @OnWebSocketClose
    public void onClose(Session session, int statusCode, String reason) {
        if (transcribeClient != null) transcribeClient.close();
    }
}
