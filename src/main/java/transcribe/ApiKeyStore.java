package transcribe;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ApiKeyStore {
	private static final Set<String> validKeys = ConcurrentHashMap.newKeySet();
    static {
        validKeys.add("API_KEY_123");
    }
    public static boolean isValid(String key) {
        return validKeys.contains(key);
    }
}
