package transcribe;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.jetty.websocket.api.Session;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.async.SdkPublisher;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.transcribestreaming.TranscribeStreamingAsyncClient;
import software.amazon.awssdk.services.transcribestreaming.model.MediaEncoding;
import software.amazon.awssdk.services.transcribestreaming.model.MedicalAlternative;
import software.amazon.awssdk.services.transcribestreaming.model.MedicalTranscriptEvent;
import software.amazon.awssdk.services.transcribestreaming.model.MedicalTranscriptResultStream;
import software.amazon.awssdk.services.transcribestreaming.model.StartMedicalStreamTranscriptionRequest;
import software.amazon.awssdk.services.transcribestreaming.model.StartMedicalStreamTranscriptionResponse;
import software.amazon.awssdk.services.transcribestreaming.model.StartMedicalStreamTranscriptionResponseHandler;

public class AWSTranscribeClient {

	private final String userId;
    private final Session wsSession;
    private final TranscribeStreamingAsyncClient client;
    private final AudioPublisher publisher;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final CompletableFuture<Void> transcribeFuture;

    public AWSTranscribeClient(String userId, Session wsSession, String specialty, String type) {
        this.userId = userId;
        this.wsSession = wsSession;

        this.client = TranscribeStreamingAsyncClient.builder()
                .credentialsProvider(DefaultCredentialsProvider.create())
                .region(Region.of(System.getProperty("aws.region", "us-east-1")))
                .build();

        this.publisher = new AudioPublisher();

        StartMedicalStreamTranscriptionRequest request = StartMedicalStreamTranscriptionRequest.builder()
                .languageCode("en-US")
                .mediaEncoding(MediaEncoding.PCM)
                .mediaSampleRateHertz(16000)
                .specialty(specialty)
                .type(type)
                .build();

        StartMedicalStreamTranscriptionResponseHandler handler = new StartMedicalStreamTranscriptionResponseHandler() {
            @Override
            public void responseReceived(StartMedicalStreamTranscriptionResponse response) {
                // can log or send meta to client
                sendJsonSafely("{\"event\":\"transcribe_session_started\"}");
            }

            @Override
            public void onEventStream(SdkPublisher<MedicalTranscriptResultStream> publisher) {
            	publisher.subscribe(event -> {
                    if (event instanceof MedicalTranscriptEvent) {
                        MedicalTranscriptEvent transcriptEvent = (MedicalTranscriptEvent) event;
                        transcriptEvent.transcript().results().forEach(result -> {
                            String text = result.alternatives().stream()
                                    .map(MedicalAlternative::transcript)
                                    .reduce("", (a, b) -> a + b);
                            if (!text.isEmpty()) {
                                try {
                                    wsSession.getRemote().sendString(
                                            "{\"transcript\":\"" + text + "\"}"
                                    );
                                } catch (IOException e) {
                                    e.printStackTrace();
                                }
                            }
                        });
                    }
                });
            }

            @Override
            public void exceptionOccurred(Throwable throwable) {
                sendJsonSafely("{\"error\":\"transcription_error\"}");
            }

            @Override
            public void complete() {
                sendJsonSafely("{\"event\":\"transcription_complete\"}");
            }

//			@Override
//			public void onEventStream(SdkPublisher<MedicalTranscriptResultStream> publisher) {
//				// TODO Auto-generated method stub
//				
//			}
        };

        this.transcribeFuture = client.startMedicalStreamTranscription(request, publisher, handler);
        this.transcribeFuture.exceptionally(ex -> {
            sendJsonSafely("{\"error\":\"transcribe_start_failed\"}");
            return null;
        });
    }

    public void sendAudio(ByteBuffer audio) {
        if (closed.get()) return;
        byte[] bytes = new byte[audio.remaining()];
        audio.get(bytes);
        publisher.publish(bytes);
    }

    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        try {
            publisher.complete();
            transcribeFuture.whenComplete((v, t) -> client.close());
        } catch (Exception ignored) {
            client.close();
        }
    }

    private void sendJsonSafely(String json) {
        try {
            if (wsSession.isOpen()) wsSession.getRemote().sendString(json);
        } catch (IOException e) {
            // ignore send errors, connection may be closed
        }
    }

    private static String escapeJson(String s) {
        return s.replace("\"", "\\").replace("\"", "\\");
    }
}
