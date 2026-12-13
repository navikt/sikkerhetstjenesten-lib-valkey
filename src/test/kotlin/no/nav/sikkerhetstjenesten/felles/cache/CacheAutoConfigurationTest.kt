package no.nav.sikkerhetstjenesten.felles.cache

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.valkey.springframework.boot.autoconfigure.data.valkey.ValkeyAutoConfiguration
import io.valkey.springframework.data.valkey.cache.ValkeyCache
import io.valkey.springframework.data.valkey.cache.ValkeyCacheManager
import io.valkey.springframework.data.valkey.connection.ValkeyConnectionFactory
import io.valkey.springframework.data.valkey.connection.valkeyglide.ValkeyGlideConnectionFactory
import io.valkey.springframework.data.valkey.core.StringValkeyTemplate
import io.valkey.springframework.data.valkey.listener.ValkeyMessageListenerContainer
import org.springframework.boot.autoconfigure.ImportAutoConfiguration
import org.springframework.cache.annotation.EnableCaching
import org.springframework.cache.interceptor.AbstractCacheResolver
import org.springframework.cache.interceptor.CacheInterceptor
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.MapPropertySource
import java.util.function.Supplier

class CacheAutoConfigurationTest : BehaviorSpec({

    Given("cache auto-configuration") {
        Then("caching uses the managed manager with initialized JSON serialization") {
            AnnotationConfigApplicationContext().use { context ->
                context.environment.propertySources.addFirst(
                    MapPropertySource("test", mapOf("NAIS_CLUSTER_NAME" to "prod-gcp"))
                )
                context.registerBean(MeterRegistry::class.java, Supplier { SimpleMeterRegistry() })
                context.registerBean(CachableRestConfig::class.java, Supplier {
                    object : CachableRestConfig {
                        override val navn = "pdl"
                        override val caches = setOf(CacheNøkkelConfig(navn))
                    }
                })
                context.register(CachingTestConfig::class.java)
                context.addBeanFactoryPostProcessor {
                    it.getBeanDefinition("valkeyMessageListenerContainer").propertyValues.add("autoStartup", false)
                    it.getBeanDefinition("valkeyCacheOperations").isLazyInit = true
                }
                context.refresh()

                val factory = context.getBean(ValkeyConnectionFactory::class.java)
                factory.javaClass shouldBe ValkeyGlideConnectionFactory::class.java
                context.getBean(StringValkeyTemplate::class.java).connectionFactory shouldBeSameInstanceAs factory
                context.getBeansOfType(ValkeyMessageListenerContainer::class.java).keys shouldBe
                    setOf("valkeyMessageListenerContainer")

                val manager = context.getBean(ValkeyCacheManager::class.java)
                val interceptor = context.getBean(CacheInterceptor::class.java)
                val resolver = interceptor.cacheResolver as AbstractCacheResolver
                resolver.cacheManager shouldBeSameInstanceAs manager
                manager.cacheNames.toSet() shouldBe setOf("pdl")

                val cache = manager.getCache("pdl") as ValkeyCache
                val serialization = cache.cacheConfiguration.valueSerializationPair
                val person = CachedPerson("test")
                serialization.read(serialization.write(person)) shouldBe person
            }
        }
    }
}) {
    @Configuration(proxyBeanMethods = false)
    @EnableCaching
    @ImportAutoConfiguration(ValkeyAutoConfiguration::class, CacheAutoConfiguration::class)
    class CachingTestConfig

    data class CachedPerson(val id: String)
}
