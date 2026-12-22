package fi.vladi.versome.game

/** Translation-only overlays use immutable content IDs. They cannot change weights,
 * character IDs, rarity, statistics, pictures or the catalog version. */
object CatalogLocalization {
    fun withPacks(catalog: Catalog, packs: Map<String, Map<String,String>>, required: Set<String>): Catalog {
        require(required.all { it in Languages.target })
        require(packs.keys.all { it in Languages.target && it !in setOf("en","ru") })
        val visited = hashSetOf<String>()
        fun local(key: String, text: LocalText): LocalText {
            check(visited.add(key)) { "Duplicate catalog translation key: $key" }
            val additional = packs.mapNotNull { (lang, messages) ->
                messages[key]?.let { value ->
                    require(value.isNotBlank()) { "Empty catalog translation: $lang/$key" }
                    require(text.extra[lang] == null || text.extra[lang] == value) { "Conflicting catalog translation: $lang/$key" }
                    lang to value
                }
            }.toMap()
            val merged = text.copy(extra = text.extra + additional)
            require(required.all { it == "en" || it == "ru" || it in merged.extra }) {
                "Missing active catalog translation: $key"
            }
            return merged
        }
        val translated = catalog.copy(universes = catalog.universes.map { universe ->
            universe.copy(
                title = local("${universe.id}.title",universe.title),
                characters = universe.characters.map { c ->
                    c.copy(type=local("${c.id}.type",c.type),origin=local("${c.id}.origin",c.origin),
                        biography=local("${c.id}.biography",c.biography),power=local("${c.id}.power",c.power),
                        strength=local("${c.id}.strength",c.strength),weakness=local("${c.id}.weakness",c.weakness),
                        mission=local("${c.id}.mission",c.mission))
                },
                questions = universe.questions.map { q ->
                    q.copy(text=local("${q.id}.text",q.text),answers=q.answers.map { a ->
                        a.copy(text=local("${a.id}.text",a.text))
                    })
                }
            )
        })
        require(packs.values.all { visited.containsAll(it.keys) }) { "Unknown catalog translation key" }
        return translated
    }
}
