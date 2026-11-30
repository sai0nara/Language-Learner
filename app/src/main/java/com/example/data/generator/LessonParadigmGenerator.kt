package com.example.data.generator

import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlin.random.Random

@JsonClass(generateAdapter = true)
data class ParadigmVerb(
    val srPresent: List<String>,          // 6 forms: 1SG, 2SG, 3SG, 1PL, 2PL, 3PL
    val srLParticipleSg: String,          // e.g. "radio"
    val srLParticiplePl: String,          // e.g. "radili"
    val infinitive: String,               // e.g. "raditi"
    val isReflexive: Boolean = false,
    val ruPresent: List<String>,          // 6 forms
    val ruPast: List<String>,             // 6 forms
    val ruFuture: List<String>,           // 6 forms
    val complementSr: String = "",        // optional object/complement
    val complementRu: String = ""
)

@JsonClass(generateAdapter = true)
data class ParadigmModifier(
    val sr: String,
    val ru: String
)

@JsonClass(generateAdapter = true)
data class LessonParadigmSpec(
    val lessonId: String,
    val tenseModes: List<String> = listOf("PAST", "PRESENT", "FUTURE"),
    val verbs: List<ParadigmVerb>,
    val modifiers: List<ParadigmModifier> = emptyList(),
    val defaultHint: String = "Обратите внимание на порядок слов, личные окончания и энклитики (sam/si/je, ću/ćeš/će)."
)

/**
 * Combinatorial Polyglot sentence synthesizer generating >= 50 distinct Affirmative, Negative,
 * and Interrogative prompts per lesson from dictionary/paradigm definitions plus stored examples.
 */
object LessonParadigmGenerator {
    private val moshi = Moshi.Builder().build()
    private val specAdapter = moshi.adapter(LessonParadigmSpec::class.java)
    private val strListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val strListAdapter = moshi.adapter<List<String>>(strListType)

    private val personGroups = listOf("1SG", "2SG", "3SG", "1PL", "2PL", "3PL")
    private val srSubjects = listOf("Ja", "Ti", "On", "Mi", "Vi", "Oni")
    private val ruSubjects = listOf("Я", "Ты", "Он", "Мы", "Вы", "Они")
    private val bitiPos = listOf("sam", "si", "je", "smo", "ste", "su")
    private val bitiNeg = listOf("nisam", "nisi", "nije", "nismo", "niste", "nisu")
    private val htetiPos = listOf("ću", "ćeš", "će", "ćemo", "ćete", "će")
    private val htetiNeg = listOf("neću", "nećeš", "neće", "nećemo", "nećete", "neće")
    private val htetiQ = listOf("Hoću", "Hoćeš", "Hoće", "Hoćemo", "Hoćete", "Hoće")

    private val auxiliaryDistractorPool = listOf(
        "sam", "si", "je", "smo", "ste", "su",
        "nisam", "nisi", "nije", "nismo", "niste", "nisu",
        "ću", "ćeš", "će", "ćemo", "ćete",
        "neću", "nećeš", "neće", "nećemo", "nećete",
        "bih", "bi", "bismo", "biste",
        "ne", "li", "se", "da"
    )

    fun cleanToken(raw: String): String =
        raw.trim().lowercase().replace(Regex("[\\p{P}\\p{S}]"), "")

    fun parseSpec(paradigmJson: String): LessonParadigmSpec? {
        if (paradigmJson.isBlank()) return null
        return try {
            specAdapter.fromJson(paradigmJson)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Generates distinct [SentenceEntity] prompts by merging [storedSentences] with combinatorial
     * permutations from [lesson.paradigmJson] (if non-blank), optionally filtered to [allowedCoords].
     */
    fun generateDistinctSentences(
        lesson: LessonEntity,
        storedSentences: List<SentenceEntity>,
        allowedCoords: Set<String> = emptySet(),
        maxCount: Int = 250
    ): List<SentenceEntity> {
        val merged = linkedMapOf<String, SentenceEntity>()

        fun addIfEligible(item: SentenceEntity) {
            if (allowedCoords.isNotEmpty() && item.matrixCoordinateKey() !in allowedCoords) return
            if (merged.size >= maxCount) return
            val key = item.sourceSentence.trim().lowercase()
            if (key.isNotEmpty() && key !in merged) {
                merged[key] = item
            }
        }

        storedSentences.forEach { addIfEligible(it) }

        val spec = parseSpec(lesson.paradigmJson)
        if (spec != null && spec.verbs.isNotEmpty()) {
            val forms = listOf("AFFIRMATIVE", "NEGATIVE", "INTERROGATIVE")
            val tenses = spec.tenseModes.ifEmpty { listOf("PAST", "PRESENT", "FUTURE") }
            val modifiers = spec.modifiers

            for ((vIdx, verb) in spec.verbs.withIndex()) {
                if (verb.srPresent.size < 6 || verb.ruPresent.size < 6 ||
                    verb.ruPast.size < 6 || verb.ruFuture.size < 6
                ) continue

                for (pIdx in 0 until 6) {
                    for ((tIdx, tense) in tenses.withIndex()) {
                        for ((fIdx, form) in forms.withIndex()) {
                            if (merged.size >= maxCount) break
                            val mod = if (modifiers.isNotEmpty()) {
                                modifiers[(vIdx + pIdx + tIdx + fIdx) % modifiers.size]
                            } else {
                                null
                            }
                            val candidate = buildSentence(
                                lessonId = lesson.id,
                                index = merged.size,
                                verb = verb,
                                personIdx = pIdx,
                                tense = tense.uppercase(),
                                form = form,
                                modifier = mod,
                                defaultHint = spec.defaultHint
                            )
                            addIfEligible(candidate)
                        }
                    }
                }
            }
        }

        return merged.values.toList()
    }

    /**
     * Selects the next prompt in an endless loop without repeating [lastSourceSentence] when possible.
     * When [biasedCoords] contains coordinates from recent mistakes, prioritizes matching prompts.
     */
    fun nextPrompt(
        pool: List<SentenceEntity>,
        lastSourceSentence: String?,
        biasedCoords: List<String> = emptyList(),
        random: Random = Random.Default
    ): SentenceEntity? {
        if (pool.isEmpty()) return null
        if (pool.size == 1) return pool.first()

        val nonRepeating = pool.filter { it.sourceSentence != lastSourceSentence }
            .ifEmpty { pool }

        if (biasedCoords.isNotEmpty()) {
            val targetCoord = biasedCoords.first()
            val biasedMatches = nonRepeating.filter { it.matrixCoordinateKey() == targetCoord }
            if (biasedMatches.isNotEmpty()) {
                return biasedMatches[random.nextInt(biasedMatches.size)]
            }
        }
        return nonRepeating[random.nextInt(nonRepeating.size)]
    }

    private fun buildSentence(
        lessonId: String,
        index: Int,
        verb: ParadigmVerb,
        personIdx: Int,
        tense: String,
        form: String,
        modifier: ParadigmModifier?,
        defaultHint: String
    ): SentenceEntity {
        val subjSr = srSubjects[personIdx]
        val subjRu = ruSubjects[personIdx]
        val group = personGroups[personIdx]
        val participle = if (personIdx < 3) verb.srLParticipleSg else verb.srLParticiplePl
        val compSr = verb.complementSr.trim()
        val compRu = verb.complementRu.trim()
        val modSr = modifier?.sr?.trim().orEmpty()
        val modRu = modifier?.ru?.trim().orEmpty()

        fun joinParts(vararg parts: String): String =
            parts.filter { it.isNotBlank() }.joinToString(" ").replace(" ?", "?")

        val srText: String
        val ruText: String

        when (tense) {
            "PAST" -> {
                val ruPastVerb = verb.ruPast[personIdx]
                when (form) {
                    "AFFIRMATIVE" -> {
                        srText = if (verb.isReflexive) {
                            if (personIdx == 2) {
                                joinParts(subjSr, "se", participle, compSr, modSr) + "."
                            } else {
                                joinParts(subjSr, bitiPos[personIdx], "se", participle, compSr, modSr) + "."
                            }
                        } else {
                            joinParts(subjSr, bitiPos[personIdx], participle, compSr, modSr) + "."
                        }
                        ruText = joinParts(subjRu, ruPastVerb, compRu, modRu) + "."
                    }
                    "NEGATIVE" -> {
                        srText = if (verb.isReflexive) {
                            joinParts(subjSr, "se", bitiNeg[personIdx], participle, compSr, modSr) + "."
                        } else {
                            joinParts(subjSr, bitiNeg[personIdx], participle, compSr, modSr) + "."
                        }
                        ruText = joinParts(subjRu, "не", ruPastVerb, compRu, modRu) + "."
                    }
                    else -> {
                        srText = if (verb.isReflexive) {
                            joinParts("Da li", bitiPos[personIdx], "se", subjSr.lowercase(), participle, compSr, modSr) + "?"
                        } else {
                            joinParts("Da li", bitiPos[personIdx], subjSr.lowercase(), participle, compSr, modSr) + "?"
                        }
                        ruText = joinParts(subjRu, ruPastVerb, compRu, modRu) + "?"
                    }
                }
            }
            "FUTURE" -> {
                val ruFutVerb = verb.ruFuture[personIdx]
                when (form) {
                    "AFFIRMATIVE" -> {
                        srText = if (verb.isReflexive) {
                            joinParts(subjSr, htetiPos[personIdx], "se", verb.infinitive, compSr, modSr) + "."
                        } else {
                            joinParts(subjSr, htetiPos[personIdx], verb.infinitive, compSr, modSr) + "."
                        }
                        ruText = joinParts(subjRu, ruFutVerb, compRu, modRu) + "."
                    }
                    "NEGATIVE" -> {
                        srText = if (verb.isReflexive) {
                            joinParts(subjSr, "se", htetiNeg[personIdx], verb.infinitive, compSr, modSr) + "."
                        } else {
                            joinParts(subjSr, htetiNeg[personIdx], verb.infinitive, compSr, modSr) + "."
                        }
                        val ruNegFut = ruFutVerb.replaceFirst("буд", "не буд")
                        ruText = joinParts(subjRu, ruNegFut, compRu, modRu) + "."
                    }
                    else -> {
                        srText = if (verb.isReflexive) {
                            joinParts(htetiQ[personIdx], "li", "se", subjSr.lowercase(), verb.infinitive, compSr, modSr) + "?"
                        } else {
                            joinParts(htetiQ[personIdx], "li", subjSr.lowercase(), verb.infinitive, compSr, modSr) + "?"
                        }
                        ruText = joinParts(subjRu, ruFutVerb, compRu, modRu) + "?"
                    }
                }
            }
            else -> {
                val srPresVerb = verb.srPresent[personIdx]
                val ruPresVerb = verb.ruPresent[personIdx]
                when (form) {
                    "AFFIRMATIVE" -> {
                        srText = if (verb.isReflexive) {
                            joinParts(subjSr, "se", srPresVerb, compSr, modSr) + "."
                        } else {
                            joinParts(subjSr, srPresVerb, compSr, modSr) + "."
                        }
                        ruText = joinParts(subjRu, ruPresVerb, compRu, modRu) + "."
                    }
                    "NEGATIVE" -> {
                        srText = if (verb.isReflexive) {
                            joinParts(subjSr, "se", "ne", srPresVerb, compSr, modSr) + "."
                        } else {
                            joinParts(subjSr, "ne", srPresVerb, compSr, modSr) + "."
                        }
                        ruText = joinParts(subjRu, "не", ruPresVerb, compRu, modRu) + "."
                    }
                    else -> {
                        srText = if (verb.isReflexive) {
                            joinParts("Da li", "se", subjSr.lowercase(), srPresVerb, compSr, modSr) + "?"
                        } else {
                            joinParts("Da li", subjSr.lowercase(), srPresVerb, compSr, modSr) + "?"
                        }
                        ruText = joinParts(subjRu, ruPresVerb, compRu, modRu) + "?"
                    }
                }
            }
        }

        val cleanTargets = srText.split(" ").map { cleanToken(it) }.filter { it.isNotBlank() }
        val targetSet = cleanTargets.toSet()

        val verbDistractors = (verb.srPresent + listOf(verb.srLParticipleSg, verb.srLParticiplePl, verb.infinitive))
            .map { cleanToken(it) }
            .filter { it.isNotBlank() && it !in targetSet }

        val auxDistractors = auxiliaryDistractorPool
            .map { cleanToken(it) }
            .filter { it.isNotBlank() && it !in targetSet }

        val finalDistractors = (verbDistractors + auxDistractors)
            .distinct()
            .take(3)
            .let { list ->
                if (list.size < 2) {
                    (list + listOf("ne", "li", "sam", "ću").filter { it !in targetSet && it !in list }).take(3)
                } else {
                    list
                }
            }

        return SentenceEntity(
            id = "gen_${lessonId}_${tense}_${form}_${group}_$index",
            lessonId = lessonId,
            sourceSentence = ruText,
            targetSentence = srText,
            targetSentenceLatin = srText,
            tokensJson = strListAdapter.toJson(cleanTargets),
            distractorTokensJson = strListAdapter.toJson(finalDistractors),
            grammarHint = defaultHint,
            matrixTense = tense,
            matrixForm = form,
            personGroup = group
        )
    }

    fun builtInSpecJson(lessonId: String): String =
        builtInSpecs[lessonId]?.let { specAdapter.toJson(it) }.orEmpty()

    private fun verb(
        present: List<String>,
        partSg: String,
        partPl: String,
        infinitive: String,
        ruPres: List<String>,
        ruPastRootSg: String,
        ruPastRootPl: String,
        ruInf: String,
        compSr: String = "",
        compRu: String = "",
        reflexive: Boolean = false
    ) = ParadigmVerb(
        srPresent = present,
        srLParticipleSg = partSg,
        srLParticiplePl = partPl,
        infinitive = infinitive,
        isReflexive = reflexive,
        ruPresent = ruPres,
        ruPast = listOf(ruPastRootSg, ruPastRootSg, ruPastRootSg, ruPastRootPl, ruPastRootPl, ruPastRootPl),
        ruFuture = listOf(
            "буду $ruInf", "будешь $ruInf", "будет $ruInf",
            "будем $ruInf", "будете $ruInf", "будут $ruInf"
        ),
        complementSr = compSr,
        complementRu = compRu
    )

    private val defaultModifiers = listOf(
        ParadigmModifier("danas", "сегодня"),
        ParadigmModifier("svaki dan", "каждый день"),
        ParadigmModifier("pažljivo", "внимательно")
    )

    private val builtInSpecs: Map<String, LessonParadigmSpec> by lazy {
        mapOf(
            "lesson_1" to LessonParadigmSpec(
                lessonId = "lesson_1",
                verbs = listOf(
                    verb(
                        present = listOf("radim", "radiš", "radi", "radimo", "radite", "rade"),
                        partSg = "radio", partPl = "radili", infinitive = "raditi",
                        ruPres = listOf("работаю", "работаешь", "работает", "работаем", "работаете", "работают"),
                        ruPastRootSg = "работал", ruPastRootPl = "работали", ruInf = "работать",
                        compSr = "u kancelariji", compRu = "в офисе"
                    ),
                    verb(
                        present = listOf("govorim", "govoriš", "govori", "govorimo", "govorite", "govore"),
                        partSg = "govorio", partPl = "govorili", infinitive = "govoriti",
                        ruPres = listOf("говорю", "говоришь", "говорит", "говорим", "говорите", "говорят"),
                        ruPastRootSg = "говорил", ruPastRootPl = "говорили", ruInf = "говорить",
                        compSr = "srpski", compRu = "по-сербски"
                    ),
                    verb(
                        present = listOf("učim", "učiš", "uči", "učimo", "učite", "uče"),
                        partSg = "učio", partPl = "učili", infinitive = "učiti",
                        ruPres = listOf("учу", "учишь", "учит", "учим", "учите", "учат"),
                        ruPastRootSg = "учил", ruPastRootPl = "учили", ruInf = "учить",
                        compSr = "nove reči", compRu = "новые слова"
                    ),
                    verb(
                        present = listOf("čitam", "čitaš", "čita", "čitamo", "čitate", "čitaju"),
                        partSg = "čitao", partPl = "čitali", infinitive = "čitati",
                        ruPres = listOf("читаю", "читаешь", "читает", "читаем", "читаете", "читают"),
                        ruPastRootSg = "читал", ruPastRootPl = "читали", ruInf = "читать",
                        compSr = "knjigu", compRu = "книгу"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Презент (-m/-š/-/mo/te/ju), Перфекат (biti + о/li), Футур I (ću/ćeš/će + инфинитив)."
            ),
            "lesson_2" to LessonParadigmSpec(
                lessonId = "lesson_2",
                verbs = listOf(
                    verb(
                        present = listOf("sećam", "sećaš", "seća", "sećamo", "sećate", "sećaju"),
                        partSg = "sećao", partPl = "sećali", infinitive = "sećati",
                        ruPres = listOf("помню", "помнишь", "помнит", "помним", "помните", "помнят"),
                        ruPastRootSg = "помнил", ruPastRootPl = "помнили", ruInf = "помнить",
                        compSr = "tog dana", compRu = "тот день", reflexive = true
                    ),
                    verb(
                        present = listOf("nadam", "nadaš", "nada", "nadamo", "nadate", "nadaju"),
                        partSg = "nadao", partPl = "nadali", infinitive = "nadati",
                        ruPres = listOf("надеюсь", "надеешься", "надеется", "надеемся", "надеетесь", "надеются"),
                        ruPastRootSg = "надеялся", ruPastRootPl = "надеялись", ruInf = "надеяться",
                        compSr = "dobrom rezultatu", compRu = "на хороший результат", reflexive = true
                    ),
                    verb(
                        present = listOf("bavim", "baviš", "bavi", "bavimo", "bavite", "bave"),
                        partSg = "bavio", partPl = "bavili", infinitive = "baviti",
                        ruPres = listOf("занимаюсь", "занимаешься", "занимается", "занимаемся", "занимаетесь", "занимаются"),
                        ruPastRootSg = "занимался", ruPastRootPl = "занимались", ruInf = "заниматься",
                        compSr = "sportom", compRu = "спортом", reflexive = true
                    )
                ),
                modifiers = listOf(
                    ParadigmModifier("sada", "сейчас"),
                    ParadigmModifier("stalno", "постоянно"),
                    ParadigmModifier("često", "часто")
                ),
                defaultHint = "Возвратная частица 'se' ставится на второе место в предложении."
            ),
            "lesson_3" to LessonParadigmSpec(
                lessonId = "lesson_3",
                verbs = listOf(
                    verb(
                        present = listOf("moram", "moraš", "mora", "moramo", "morate", "moraju"),
                        partSg = "morao", partPl = "morali", infinitive = "morati",
                        ruPres = listOf("должен", "должен", "должен", "должны", "должны", "должны"),
                        ruPastRootSg = "был должен", ruPastRootPl = "были должны", ruInf = "должен",
                        compSr = "da radim", compRu = "работать"
                    ),
                    verb(
                        present = listOf("mogu", "možeš", "može", "možemo", "možete", "mogu"),
                        partSg = "mogao", partPl = "mogli", infinitive = "moći",
                        ruPres = listOf("могу", "можешь", "может", "можем", "можете", "могут"),
                        ruPastRootSg = "мог", ruPastRootPl = "могли", ruInf = "мочь",
                        compSr = "da pomognem", compRu = "помочь"
                    ),
                    verb(
                        present = listOf("želim", "želiš", "želi", "želimo", "želite", "žele"),
                        partSg = "želeo", partPl = "želeli", infinitive = "želeti",
                        ruPres = listOf("хочу", "хочешь", "хочет", "хотим", "хотите", "хотят"),
                        ruPastRootSg = "хотел", ruPastRootPl = "хотели", ruInf = "хотеть",
                        compSr = "da učim", compRu = "учиться"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "После модальных глаголов в сербском используется конструкция 'da + презент'."
            ),
            "lesson_4" to LessonParadigmSpec(
                lessonId = "lesson_4",
                verbs = listOf(
                    verb(
                        present = listOf("putujem", "putuješ", "putuje", "putujemo", "putujete", "putuju"),
                        partSg = "putovao", partPl = "putovali", infinitive = "putovati",
                        ruPres = listOf("путешествую", "путешествуешь", "путешествует", "путешествуем", "путешествуете", "путешествуют"),
                        ruPastRootSg = "путешествовал", ruPastRootPl = "путешествовали", ruInf = "путешествовать",
                        compSr = "vozom", compRu = "на поезде"
                    ),
                    verb(
                        present = listOf("kupujem", "kupuješ", "kupuje", "kupujemo", "kupujete", "kupuju"),
                        partSg = "kupovao", partPl = "kupovali", infinitive = "kupovati",
                        ruPres = listOf("покупаю", "покупаешь", "покупает", "покупаем", "покупаете", "покупают"),
                        ruPastRootSg = "покупал", ruPastRootPl = "покупали", ruInf = "покупать",
                        compSr = "karte", compRu = "билеты"
                    ),
                    verb(
                        present = listOf("čekam", "čekaš", "čeka", "čekamo", "čekate", "čekaju"),
                        partSg = "čekao", partPl = "čekali", infinitive = "čekati",
                        ruPres = listOf("жду", "ждёшь", "ждёт", "ждём", "ждёте", "ждут"),
                        ruPastRootSg = "ждал", ruPastRootPl = "ждали", ruInf = "ждать",
                        compSr = "odgovor", compRu = "ответ"
                    )
                ),
                modifiers = listOf(
                    ParadigmModifier("juče", "вчера"),
                    ParadigmModifier("rano", "рано"),
                    ParadigmModifier("dugo", "долго")
                ),
                defaultHint = "Перфекат: вспомогательный глагол biti (sam/si/je/smo/ste/su) + l-причастие."
            ),
            "lesson_5" to LessonParadigmSpec(
                lessonId = "lesson_5",
                verbs = listOf(
                    verb(
                        present = listOf("plániram", "planiraš", "planira", "planiramo", "planirate", "planiraju"),
                        partSg = "planirao", partPl = "planirali", infinitive = "planirati",
                        ruPres = listOf("планирую", "планируешь", "планирует", "планируем", "планируете", "планируют"),
                        ruPastRootSg = "планировал", ruPastRootPl = "планировали", ruInf = "планировать",
                        compSr = "sastanak", compRu = "встречу"
                    ),
                    verb(
                        present = listOf("pripremam", "pripremaš", "priprema", "pripremamo", "pripremate", "pripremaju"),
                        partSg = "pripremao", partPl = "pripremali", infinitive = "pripremati",
                        ruPres = listOf("готовлю", "готовишь", "готовит", "готовим", "готовите", "готовят"),
                        ruPastRootSg = "готовил", ruPastRootPl = "готовили", ruInf = "готовить",
                        compSr = "večeru", compRu = "ужин"
                    ),
                    verb(
                        present = listOf("šaljem", "šalješ", "šalje", "šaljemo", "šaljete", "šalju"),
                        partSg = "slao", partPl = "slali", infinitive = "slati",
                        ruPres = listOf("отправляю", "отправляешь", "отправляет", "отправляем", "отправляете", "отправляют"),
                        ruPastRootSg = "отправлял", ruPastRootPl = "отправляли", ruInf = "отправлять",
                        compSr = "poruku", compRu = "сообщение"
                    )
                ),
                modifiers = listOf(
                    ParadigmModifier("sutra", "завтра"),
                    ParadigmModifier("uveče", "вечером"),
                    ParadigmModifier("uskoro", "скоро")
                ),
                defaultHint = "Футур I: ću/ćeš/će/ćemo/ćete/će + инфинитив; отрицание — neću/nećeš..."
            ),
            "lesson_6" to LessonParadigmSpec(
                lessonId = "lesson_6",
                verbs = listOf(
                    verb(
                        present = listOf("pišem", "pišeš", "piše", "pišemo", "pišete", "pišu"),
                        partSg = "pisao", partPl = "pisali", infinitive = "pisati",
                        ruPres = listOf("пишу", "пишешь", "пишет", "пишем", "пишете", "пишут"),
                        ruPastRootSg = "писал", ruPastRootPl = "писали", ruInf = "писать",
                        compSr = "pismo", compRu = "письмо"
                    ),
                    verb(
                        present = listOf("napišem", "napišeš", "napiše", "napišemo", "napišete", "napišu"),
                        partSg = "napisao", partPl = "napisali", infinitive = "napisati",
                        ruPres = listOf("напишу", "напишешь", "напишет", "напишем", "напишете", "напишут"),
                        ruPastRootSg = "написал", ruPastRootPl = "написали", ruInf = "написать",
                        compSr = "izveštaj", compRu = "отчёт"
                    ),
                    verb(
                        present = listOf("kupim", "kupiš", "kupi", "kupimo", "kupite", "kupe"),
                        partSg = "kupio", partPl = "kupili", infinitive = "kupiti",
                        ruPres = listOf("куплю", "купишь", "купит", "купим", "купите", "купят"),
                        ruPastRootSg = "купил", ruPastRootPl = "купили", ruInf = "купить",
                        compSr = "hleb", compRu = "хлеб"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Сравните несовершенный вид (процесс: pisati) и совершенный вид (результат: napisati)."
            ),
            "lesson_7" to LessonParadigmSpec(
                lessonId = "lesson_7",
                verbs = listOf(
                    verb(
                        present = listOf("slušam", "slušaš", "sluša", "slušamo", "slušate", "slušaju"),
                        partSg = "slušao", partPl = "slušali", infinitive = "slušati",
                        ruPres = listOf("слушаю", "слушаешь", "слушает", "слушаем", "слушаете", "слушают"),
                        ruPastRootSg = "слушал", ruPastRootPl = "слушали", ruInf = "слушать",
                        compSr = "predavanje", compRu = "лекцию"
                    ),
                    verb(
                        present = listOf("otvaram", "otvaraš", "otvara", "otvaramo", "otvarate", "otvaraju"),
                        partSg = "otvarao", partPl = "otvarali", infinitive = "otvarati",
                        ruPres = listOf("открываю", "открываешь", "открывает", "открываем", "открываете", "открывают"),
                        ruPastRootSg = "открывал", ruPastRootPl = "открывали", ruInf = "открывать",
                        compSr = "prozor", compRu = "окно"
                    ),
                    verb(
                        present = listOf("zatvaram", "zatvaraš", "zatvara", "zatvaramo", "zatvarate", "zatvaraju"),
                        partSg = "zatvarao", partPl = "zatvarali", infinitive = "zatvarati",
                        ruPres = listOf("закрываю", "закрываешь", "закрывает", "закрываем", "закрываете", "закрывают"),
                        ruPastRootSg = "закрывал", ruPastRootPl = "закрывали", ruInf = "закрывать",
                        compSr = "vrata", compRu = "дверь"
                    )
                ),
                modifiers = listOf(
                    ParadigmModifier("brzo", "быстро"),
                    ParadigmModifier("odmah", "сразу"),
                    ParadigmModifier("tiho", "тихо")
                ),
                defaultHint = "Императив и вежливые просьбы: слушай / слушайте / nemoj da..."
            ),
            "lesson_8" to LessonParadigmSpec(
                lessonId = "lesson_8",
                verbs = listOf(
                    verb(
                        present = listOf("volim", "voliš", "voli", "volimo", "volite", "vole"),
                        partSg = "voleo", partPl = "voleli", infinitive = "voleti",
                        ruPres = listOf("люблю", "любишь", "любит", "любим", "любите", "любят"),
                        ruPastRootSg = "любил", ruPastRootPl = "любили", ruInf = "любить",
                        compSr = "muziku", compRu = "музыку"
                    ),
                    verb(
                        present = listOf("biram", "biraš", "bira", "biramo", "birate", "biraju"),
                        partSg = "birao", partPl = "birali", infinitive = "birati",
                        ruPres = listOf("выбираю", "выбираешь", "выбирает", "выбираем", "выбираете", "выбирают"),
                        ruPastRootSg = "выбирал", ruPastRootPl = "выбирали", ruInf = "выбирать",
                        compSr = "posao", compRu = "работу"
                    ),
                    verb(
                        present = listOf("menjam", "menjaš", "menja", "menjamo", "menjate", "menjaju"),
                        partSg = "menjao", partPl = "menjali", infinitive = "menjati",
                        ruPres = listOf("меняю", "меняешь", "меняет", "меняем", "меняете", "меняют"),
                        ruPastRootSg = "менял", ruPastRootPl = "меняли", ruInf = "менять",
                        compSr = "plan", compRu = "план"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Условное наклонение (Потенциал): bih/bi/bismo/biste + l-причастие."
            ),
            "lesson_9" to LessonParadigmSpec(
                lessonId = "lesson_9",
                verbs = listOf(
                    verb(
                        present = listOf("idem", "ideš", "ide", "idemo", "idete", "idu"),
                        partSg = "išao", partPl = "išli", infinitive = "ići",
                        ruPres = listOf("иду", "идёшь", "идёт", "идём", "идёте", "идут"),
                        ruPastRootSg = "шёл", ruPastRootPl = "шли", ruInf = "идти",
                        compSr = "u grad", compRu = "в город"
                    ),
                    verb(
                        present = listOf("dolazim", "dolaziš", "dolazi", "dolazimo", "dolazite", "dolaze"),
                        partSg = "dolazio", partPl = "dolazili", infinitive = "dolaziti",
                        ruPres = listOf("прихожу", "приходишь", "приходит", "приходим", "приходите", "приходят"),
                        ruPastRootSg = "приходил", ruPastRootPl = "приходили", ruInf = "приходить",
                        compSr = "kući", compRu = "домой"
                    ),
                    verb(
                        present = listOf("ulazim", "ulaziš", "ulazi", "ulazimo", "ulazite", "ulaze"),
                        partSg = "ulazio", partPl = "ulazili", infinitive = "ulaziti",
                        ruPres = listOf("вхожу", "входишь", "входит", "входим", "входите", "входят"),
                        ruPastRootSg = "входил", ruPastRootPl = "входили", ruInf = "входить",
                        compSr = "u salu", compRu = "в зал"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Глаголы движения: ići/dolaziti/ulaziti + винительный падеж направления (u grad)."
            ),
            "lesson_10" to LessonParadigmSpec(
                lessonId = "lesson_10",
                verbs = listOf(
                    verb(
                        present = listOf("dajem", "daješ", "daje", "dajemo", "dajete", "daju"),
                        partSg = "davao", partPl = "davali", infinitive = "davati",
                        ruPres = listOf("даю", "даёшь", "даёт", "даём", "даёте", "дают"),
                        ruPastRootSg = "давал", ruPastRootPl = "давали", ruInf = "давать",
                        compSr = "savet prijatelju", compRu = "совет другу"
                    ),
                    verb(
                        present = listOf("pomažem", "pomažeš", "pomaže", "pomažemo", "pomažete", "pomažu"),
                        partSg = "pomagao", partPl = "pomagali", infinitive = "pomagati",
                        ruPres = listOf("помогаю", "помогаешь", "помогает", "помогаем", "помогаете", "помогают"),
                        ruPastRootSg = "помогал", ruPastRootPl = "помогали", ruInf = "помогать",
                        compSr = "kolegi", compRu = "коллеге"
                    ),
                    verb(
                        present = listOf("odgovaram", "odgovaraš", "odgovara", "odgovaramo", "odgovarate", "odgovaraju"),
                        partSg = "odgovarao", partPl = "odgovarali", infinitive = "odgovarati",
                        ruPres = listOf("отвечаю", "отвечаешь", "отвечает", "отвечаем", "отвечаете", "отвечают"),
                        ruPastRootSg = "отвечал", ruPastRootPl = "отвечали", ruInf = "отвечать",
                        compSr = "profesoru", compRu = "преподавателю"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Дательный падеж адресата (komu / čemu): prijatelju, kolegi, mi/ti/mu/joj."
            ),
            "lesson_11" to LessonParadigmSpec(
                lessonId = "lesson_11",
                verbs = listOf(
                    verb(
                        present = listOf("ostajem", "ostaješ", "ostaje", "ostajemo", "ostajete", "ostaju"),
                        partSg = "ostajao", partPl = "ostajali", infinitive = "ostajati",
                        ruPres = listOf("остаюсь", "остаёшься", "остаётся", "остаёмся", "остаётесь", "остаются"),
                        ruPastRootSg = "оставался", ruPastRootPl = "оставались", ruInf = "оставаться",
                        compSr = "u gradu", compRu = "в городе"
                    ),
                    verb(
                        present = listOf("živim", "živiš", "živi", "živimo", "živite", "žive"),
                        partSg = "živeo", partPl = "živeli", infinitive = "živeti",
                        ruPres = listOf("живу", "живёшь", "живёт", "живём", "живёте", "живут"),
                        ruPastRootSg = "жил", ruPastRootPl = "жили", ruInf = "жить",
                        compSr = "u Beogradu", compRu = "в Белграде"
                    ),
                    verb(
                        present = listOf("boravim", "boraviš", "boravi", "boravimo", "boravite", "borave"),
                        partSg = "boravio", partPl = "boravili", infinitive = "boraviti",
                        ruPres = listOf("нахожусь", "находишься", "находится", "находимся", "находитесь", "находятся"),
                        ruPastRootSg = "находился", ruPastRootPl = "находились", ruInf = "находиться",
                        compSr = "u hotelu", compRu = "в отеле"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Локатив (где?): u gradu, u Beogradu; Винительный (куда?): u grad."
            ),
            "lesson_12" to LessonParadigmSpec(
                lessonId = "lesson_12",
                verbs = listOf(
                    verb(
                        present = listOf("tražim", "tražiš", "traži", "tražimo", "tražite", "traže"),
                        partSg = "tražio", partPl = "tražili", infinitive = "tražiti",
                        ruPres = listOf("ищу", "ищешь", "ищет", "ищем", "ищете", "ищут"),
                        ruPastRootSg = "искал", ruPastRootPl = "искали", ruInf = "искать",
                        compSr = "svoj telefon", compRu = "свой телефон"
                    ),
                    verb(
                        present = listOf("čuvam", "čuvaš", "čuva", "čuvamo", "čuvate", "čuvaju"),
                        partSg = "čuvao", partPl = "čuvali", infinitive = "čuvati",
                        ruPres = listOf("берегу", "бережёшь", "бережёт", "бережём", "бережёте", "берегут"),
                        ruPastRootSg = "берёг", ruPastRootPl = "берегли", ruInf = "беречь",
                        compSr = "naše vreme", compRu = "наше время"
                    ),
                    verb(
                        present = listOf("poznajem", "poznaješ", "poznaje", "poznajemo", "poznajete", "poznaju"),
                        partSg = "poznavao", partPl = "poznavali", infinitive = "poznavati",
                        ruPres = listOf("знаю", "знаешь", "знает", "знаем", "знаете", "знают"),
                        ruPastRootSg = "знал", ruPastRootPl = "знали", ruInf = "знать",
                        compSr = "tvoj rad", compRu = "твою работу"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Притяжательные местоимения согласуются с существительным: moj/tvoj/naš/vaš."
            ),
            "lesson_13" to LessonParadigmSpec(
                lessonId = "lesson_13",
                verbs = listOf(
                    verb(
                        present = listOf("pronalazim", "pronalaziš", "pronalazi", "pronalazimo", "pronalazite", "pronalaze"),
                        partSg = "pronalazio", partPl = "pronalazili", infinitive = "pronalaziti",
                        ruPres = listOf("нахожу", "находишь", "находит", "находим", "находите", "находят"),
                        ruPastRootSg = "находил", ruPastRootPl = "находили", ruInf = "находить",
                        compSr = "bolje rešenje", compRu = "лучшее решение"
                    ),
                    verb(
                        present = listOf("poredim", "porediš", "poredi", "poredimo", "poredite", "porede"),
                        partSg = "poredio", partPl = "poredili", infinitive = "porediti",
                        ruPres = listOf("сравниваю", "сравниваешь", "сравнивает", "сравниваем", "сравниваете", "сравнивают"),
                        ruPastRootSg = "сравнивал", ruPastRootPl = "сравнивали", ruInf = "сравнивать",
                        compSr = "brži put", compRu = "более быстрый путь"
                    ),
                    verb(
                        present = listOf("koristim", "koristiš", "koristi", "koristimo", "koristite", "koriste"),
                        partSg = "koristio", partPl = "koristili", infinitive = "koristiti",
                        ruPres = listOf("использую", "используешь", "использует", "используем", "используете", "используют"),
                        ruPastRootSg = "использовал", ruPastRootPl = "использовали", ruInf = "использовать",
                        compSr = "najlakši metod", compRu = "самый лёгкий метод"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Компаратив и суперлатив: lakši / teži / bolji / najvažniji."
            ),
            "lesson_14" to LessonParadigmSpec(
                lessonId = "lesson_14",
                verbs = listOf(
                    verb(
                        present = listOf("pijem", "piješ", "pije", "pijemo", "pijete", "piju"),
                        partSg = "pio", partPl = "pili", infinitive = "piti",
                        ruPres = listOf("пью", "пьёшь", "пьёт", "пьём", "пьёте", "пьют"),
                        ruPastRootSg = "пил", ruPastRootPl = "пили", ruInf = "пить",
                        compSr = "kafu", compRu = "кофе"
                    ),
                    verb(
                        present = listOf("završavam", "završavaš", "završava", "završavamo", "završavate", "završavaju"),
                        partSg = "završavao", partPl = "završavali", infinitive = "završavati",
                        ruPres = listOf("заканчиваю", "заканчиваешь", "заканчивает", "заканчиваем", "заканчиваете", "заканчивают"),
                        ruPastRootSg = "заканчивал", ruPastRootPl = "заканчивали", ruInf = "заканчивать",
                        compSr = "posao", compRu = "работу"
                    ),
                    verb(
                        present = listOf("proveravam", "proveravaš", "proverava", "proveravamo", "proveravate", "proveravaju"),
                        partSg = "proveravao", partPl = "proveravali", infinitive = "proveravati",
                        ruPres = listOf("проверяю", "проверяешь", "проверяет", "проверяем", "проверяете", "проверяют"),
                        ruPastRootSg = "проверял", ruPastRootPl = "проверяли", ruInf = "проверять",
                        compSr = "beleške", compRu = "заметки"
                    )
                ),
                modifiers = listOf(
                    ParadigmModifier("kada imam vremena", "когда есть время"),
                    ParadigmModifier("pre sastanka", "до встречи"),
                    ParadigmModifier("posle časa", "после урока")
                ),
                defaultHint = "Союзы в сложных предложениях: dok, čim, zato što, iako, kada."
            ),
            "lesson_15" to LessonParadigmSpec(
                lessonId = "lesson_15",
                verbs = listOf(
                    verb(
                        present = listOf("rezervišem", "rezervišeš", "rezerviše", "rezervišemo", "rezervišete", "rezervišu"),
                        partSg = "rezervisao", partPl = "rezervisali", infinitive = "rezervisati",
                        ruPres = listOf("бронирую", "бронируешь", "бронирует", "бронируем", "бронируете", "бронируют"),
                        ruPastRootSg = "бронировал", ruPastRootPl = "бронировали", ruInf = "бронировать",
                        compSr = "sto", compRu = "столик"
                    ),
                    verb(
                        present = listOf("dozvoljavam", "dozvoljavaš", "dozvoljava", "dozvoljavamo", "dozvoljavate", "dozvoljavaju"),
                        partSg = "dozvoljavao", partPl = "dozvoljavali", infinitive = "dozvoljavati",
                        ruPres = listOf("разрешаю", "разрешаешь", "разрешает", "разрешаем", "разрешаете", "разрешают"),
                        ruPastRootSg = "разрешал", ruPastRootPl = "разрешали", ruInf = "разрешать",
                        compSr = "ulaz", compRu = "вход"
                    ),
                    verb(
                        present = listOf("pripremam", "pripremaš", "priprema", "pripremamo", "pripremate", "pripremaju"),
                        partSg = "pripremao", partPl = "pripremali", infinitive = "pripremati",
                        ruPres = listOf("подготавливаю", "подготавливаешь", "подготавливает", "подготавливаем", "подготавливаете", "подготавливают"),
                        ruPastRootSg = "подготавливал", ruPastRootPl = "подготавливали", ruInf = "подготавливать",
                        compSr = "dokument", compRu = "документ"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Безличные и пассивные обороты: ovde se govori..., potrebno je..., zabranjeno je..."
            ),
            "lesson_16" to LessonParadigmSpec(
                lessonId = "lesson_16",
                verbs = listOf(
                    verb(
                        present = listOf("vežbam", "vežbaš", "vežba", "vežbamo", "vežbate", "vežbaju"),
                        partSg = "vežbao", partPl = "vežbali", infinitive = "vežbati",
                        ruPres = listOf("тренирую", "тренируешь", "тренирует", "тренируем", "тренируете", "тренируют"),
                        ruPastRootSg = "тренировал", ruPastRootPl = "тренировали", ruInf = "тренировать",
                        compSr = "svaku frazu", compRu = "каждую фразу"
                    ),
                    verb(
                        present = listOf("razumem", "razumeš", "razume", "razumemo", "razumete", "razumeju"),
                        partSg = "razumeo", partPl = "razumeli", infinitive = "razumeti",
                        ruPres = listOf("понимаю", "понимаешь", "понимает", "понимаем", "понимаете", "понимают"),
                        ruPastRootSg = "понимал", ruPastRootPl = "понимали", ruInf = "понимать",
                        compSr = "sve detalje", compRu = "все детали"
                    ),
                    verb(
                        present = listOf("nastavljam", "nastavljaš", "nastavlja", "nastavljamo", "nastavljate", "nastavljaju"),
                        partSg = "nastavljao", partPl = "nastavljali", infinitive = "nastavljati",
                        ruPres = listOf("продолжаю", "продолжаешь", "продолжает", "продолжаем", "продолжаете", "продолжают"),
                        ruPastRootSg = "продолжал", ruPastRootPl = "продолжали", ruInf = "продолжать",
                        compSr = "razgovor", compRu = "разговор"
                    ),
                    verb(
                        present = listOf("pamtim", "pamtiš", "pamti", "pamtimo", "pamtite", "pamte"),
                        partSg = "pamtio", partPl = "pamtili", infinitive = "pamtiti",
                        ruPres = listOf("запоминаю", "запоминаешь", "запоминает", "запоминаем", "запоминаете", "запоминают"),
                        ruPastRootSg = "запоминал", ruPastRootPl = "запоминали", ruInf = "запоминать",
                        compSr = "korisna pravila", compRu = "полезные правила"
                    )
                ),
                modifiers = defaultModifiers,
                defaultHint = "Итоговый синтез: свободно чередуйте Past, Present, Future и вопросительные формы."
            )
        )
    }
}
