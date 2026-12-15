package dev.dayatlas.model

data class Stop(val name: String, val city: String, val point: Point)

data class JourneyKey(val from: Stop, val to: Stop)

enum class Mode(val label: String) { Walk("Walk"), Metro("Metro"), Bus("Bus"), Rail("Rail") }

data class Section(
    val mode: Mode,
    val seconds: Int?,
    val metres: Int?,
    val path: List<Point>,
    val line: String? = null,
    val board: String? = null,
    val exit: String? = null,
    val entrance: String? = null,
    val exitGate: String? = null
)

data class Journey(
    val seconds: Int?,
    val walkingMetres: Int?,
    val fare: Double?,
    val sections: List<Section>
) {
    val transfers get() = (sections.count { it.mode != Mode.Walk } - 1).coerceAtLeast(0)
    val method: String get() = sections.map { it.mode.label }.distinct().joinToString(" + ")
}

sealed interface Routing {
    data object Loading : Routing
    data object Unavailable : Routing
    data object NoRoute : Routing
    data class Error(val message: String) : Routing
    data class Ready(val routes: List<Journey>, val partial: Boolean = false) : Routing
}
