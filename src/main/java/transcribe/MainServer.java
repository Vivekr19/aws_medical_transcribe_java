package transcribe;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.eclipse.jetty.websocket.server.config.JettyWebSocketServletContainerInitializer;

public class MainServer {
	
	public static void main(String[] args) {
		Server server = new Server(49153);
		ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
		context.setContextPath("/");
		
		context.addServlet(new ServletHolder(new TokenController()), "/getToken");
		
		JettyWebSocketServletContainerInitializer.configure(context, (serverletContext, container) -> {
			container.addMapping("/stream", (req, res) -> new AudioWebSocketHandler());
		});
	}

}
