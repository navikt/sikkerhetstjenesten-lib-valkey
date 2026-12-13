package no.nav.sikkerhetstjenesten.felles.cache

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class CacheConfigTest : BehaviorSpec({
    Given("a Valkey cache endpoint") {
        Then("the GLIDE client configuration preserves the address, TLS and credentials") {
            val config = CacheConfig("test-user", "test-password", "valkey.example.test", "6380")
                .clientConfiguration

            config.addresses.single().host shouldBe "valkey.example.test"
            config.addresses.single().port shouldBe 6380
            config.isUseTLS shouldBe true
            config.credentials.username shouldBe "test-user"
            config.credentials.password shouldBe "test-password"
        }
    }
})
