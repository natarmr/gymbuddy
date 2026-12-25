package com.heracles.coach.core.exercises

class ExerciseRegistry(definitions: Collection<ExerciseDefinition> = DEFAULT_EXERCISES) {
    private val items = LinkedHashMap<String, ExerciseDefinition>()
    private val aliases = HashMap<String, String>()

    init {
        definitions.forEach(::register)
    }

    fun register(definition: ExerciseDefinition) {
        val key = definition.name.trim().lowercase()
        require(key !in items) { "duplicate exercise: $key" }
        items[key] = definition
        val normalizedAliases = (listOf(key) + definition.aliases)
            .map { it.trim().lowercase().replace('_', '-').replace(' ', '-') }
            .distinct()
        for (normalized in normalizedAliases) {
            require(normalized !in aliases) { "duplicate exercise alias: $normalized" }
            aliases[normalized] = key
        }
    }

    fun select(name: String): ExerciseDefinition {
        val normalized = name.trim().lowercase().replace('_', '-').replace(' ', '-')
        val key = aliases[normalized] ?: throw UnknownExercise(name, items.values.toList())
        return items.getValue(key)
    }

    fun get(name: String): ExerciseDefinition = select(name)

    fun list(): List<ExerciseDefinition> = items.values.toList()

    fun supported(): List<Map<String, Any>> = list().map { it.publicMap() }
}

val defaultRegistry = ExerciseRegistry()
