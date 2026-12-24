package io.auth.bola;

import io.auth.bola.parser.SafeDocumentFetcher;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafeDocumentFetcherTest {

    private final SafeDocumentFetcher fetcher = new SafeDocumentFetcher(false);

    @Test
    void rejectsUnsafeUrls() {
        for (String url : List.of(
                "file:///etc/passwd",
                "/etc/passwd",
                "http://127.0.0.1/docs",
                "http://localhost/docs",
                "http://10.0.0.1/docs",
                "http://169.254.169.254/latest",
                "http://[::1]/docs",
                "http://user@example.com/docs")) {
            assertThatThrownBy(() -> fetcher.fetch(url))
                    .as(url)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
