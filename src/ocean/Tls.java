package ocean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

final class Tls {
    private static final char[] STORE_PASSWORD = "ocean-demo-store".toCharArray();

    private Tls() {}

    static SSLContext context(Path path, boolean server) throws IOException, GeneralSecurityException {
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(path)) {
            store.load(input, STORE_PASSWORD);
        }
        SSLContext context = SSLContext.getInstance("TLSv1.3");
        if (server) {
            var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            managers.init(store, STORE_PASSWORD);
            context.init(managers.getKeyManagers(), null, null);
        } else {
            var managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            managers.init(store);
            context.init(null, managers.getTrustManagers(), null);
        }
        return context;
    }
}
