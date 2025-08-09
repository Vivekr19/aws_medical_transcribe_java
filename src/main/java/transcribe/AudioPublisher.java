package transcribe;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import org.reactivestreams.Publisher;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.transcribestreaming.model.AudioEvent;
import software.amazon.awssdk.services.transcribestreaming.model.AudioStream;

public class AudioPublisher implements Publisher<AudioStream> {
	
	private final Queue<byte[]> queue = new ConcurrentLinkedQueue<>();
    private volatile Subscriber<? super AudioStream> subscriber;
    private final AtomicBoolean completed = new AtomicBoolean(false);

    public void subscribe(Subscriber<? super AudioStream> s) {
        this.subscriber = s;
        s.onSubscribe(new Subscription() {
            @Override
            public void request(long n) { drain(); }

            @Override
            public void cancel() { completed.set(true); }
        });
    }

    public void publish(byte[] pcm) {
        if (completed.get()) return;
        queue.add(pcm);
        drain();
    }

    private void drain() {
        Subscriber<? super AudioStream> s = subscriber;
        if (s == null) return;
        while (!queue.isEmpty()) {
            byte[] pcm = queue.poll();
            AudioEvent ev = AudioEvent.builder().audioChunk(SdkBytes.fromByteArray(pcm)).build();
            s.onNext(ev);
        }
    }

    public void complete() {
        completed.set(true);
        Subscriber<? super AudioStream> s = subscriber;
        if (s != null) s.onComplete();
    }

}
