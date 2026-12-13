package no.nav.sikkerhetstjenesten.felles.notifikasjon

import com.github.benmanes.caffeine.cache.Caffeine
import com.github.benmanes.caffeine.cache.Expiry
import io.valkey.springframework.data.valkey.core.StringValkeyTemplate
import java.time.Duration

class MessageDeduplicator(
    private val valkey: StringValkeyTemplate? = null,
    ticker: () -> Long = System::nanoTime,
) {
    private val local = Caffeine.newBuilder()
        .ticker { ticker() }
        .expireAfter(Expiry.creating<String, Duration> { _, ttl -> ttl })
        .build<String, Duration>()

    fun claim(key: String, ttl: Duration): Boolean =
        if (valkey != null) {
            checkNotNull(valkey.opsForValue().setIfAbsent(key, "true", ttl)) {
                "Valkey did not return a result for notification deduplication"
            }
        } else {
            local.asMap().putIfAbsent(key, ttl) == null
        }
}