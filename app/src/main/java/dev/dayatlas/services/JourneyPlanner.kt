package dev.dayatlas.services

import dev.dayatlas.model.*

class JourneyPlanner(private val update: (JourneyKey) -> Unit) {
    private val cache = linkedMapOf<JourneyKey, Routing>()
    private var wanted: List<JourneyKey> = emptyList()
    private var active: JourneyKey? = null
    private var generation = 0
    private var provider: TransitProvider? = MockTransitProvider()

    operator fun get(key: JourneyKey): Routing? = cache[key] ?: when {
        key.from.point == key.to.point -> Routing.NoRoute
        provider is MockTransitProvider -> Routing.Unavailable
        else -> null
    }

    fun connect(next: TransitProvider?) {
        generation++
        provider = next
        active = null
        cache.clear()
        advance()
    }

    fun plan(legs: List<Leg>) {
        wanted = legs.map { it.key }.distinct().filter { it.from.point != it.to.point }
        advance()
    }

    fun retry(key: JourneyKey) {
        if (active == key) return
        cache.remove(key)
        wanted = listOf(key) + wanted.filterNot { it == key }
        advance()
    }

    private fun advance() {
        val service = provider ?: return
        if (service is MockTransitProvider || active != null) return
        val next = wanted.firstOrNull { it !in cache } ?: return
        active = next
        cache[next] = Routing.Loading
        val requestGeneration = generation
        service.plan(next) { result ->
            if (generation != requestGeneration || active != next) return@plan
            active = null
            cache[next] = result
            if (cache.size > 256) {
                val expired = cache.keys.firstOrNull { it !in wanted }
                if (expired != null) cache.remove(expired)
            }
            update(next)
            advance()
        }
    }
}
