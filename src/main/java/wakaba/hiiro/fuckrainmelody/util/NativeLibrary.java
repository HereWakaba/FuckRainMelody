package wakaba.hiiro.fuckrainmelody.util;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class NativeLibrary {
    private static final String TAG = "[native]";
    private static final String RESOURCE = "/native/clear_native.dll";

    private static int state;
    private static String failure;

    private NativeLibrary() {
    }

    public static synchronized boolean ensureLoaded() {
        if (state != 0) {
            return state == 1;
        }
        try {
            Path dir = Files.createTempDirectory("clear-native-");
            Path dll = dir.resolve("clear_native.dll");
            try (InputStream in = NativeLibrary.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new IllegalStateException("资源缺失 " + RESOURCE);
                }
                Files.copy(in, dll, StandardCopyOption.REPLACE_EXISTING);
            }
            System.load(dll.toAbsolutePath().toString());
            state = 1;
            System.out.println(TAG + " 已加载 " + dll);
            return true;
        } catch (Throwable error) {
            failure = String.valueOf(error);
            state = -1;
            System.out.println(TAG + " 加载失败: " + error);
            return false;
        }
    }

    public static boolean isLoaded() {
        return state == 1;
    }

    public static String failure() {
        return failure;
    }
}
