package io.github.youndie.kompot.client.tck

import kotlinx.serialization.json.Json

public data class ClientFinding(
    val case: String,
    val clause: String,
    val message: String,
) {
    override fun toString(): String = "[$clause] $case — $message"
}

public data class ClientReport(
    val findings: List<ClientFinding>,
    val casesRun: Int,
    // Cases whose expectation this adapter cannot answer — it does not implement the operation they
    // read. Reported apart from findings and apart from passes, because a check that could not run is
    // not a check that passed, and calling it either would be a lie in one direction or the other.
    val unchecked: List<ClientFinding> = emptyList(),
) {
    val isClean: Boolean get() = findings.isEmpty()

    override fun toString(): String =
        buildString {
            append(
                if (isClean) {
                    "Client corpus: $casesRun cases, no violations"
                } else {
                    "Client corpus: ${findings.size} violations out of $casesRun cases\n" + findings.joinToString("\n")
                },
            )
            if (unchecked.isNotEmpty()) {
                append("\n${unchecked.size} case(s) this adapter cannot answer:\n")
                append(unchecked.joinToString("\n"))
            }
        }
}

// Drives a client through the corpus. It knows nothing about how a client is built — only the
// operations of KompotFormClient — and nothing about a domain: every case is written in the toolkit's
// own vocabulary, so this ships with the protocol rather than with an application.
public class ClientCorpusRunner(
    private val cases: List<ClientCase>,
    // A fresh client per case: state left behind by one case turning the next one green (or red) is
    // the classic way a corpus stops meaning anything.
    private val clientFactory: () -> KompotFormClient,
) {
    public fun run(): ClientReport {
        val outcomes = cases.map { case -> runCase(case) }
        return ClientReport(
            findings = outcomes.flatMap { it.findings },
            casesRun = cases.size,
            unchecked = outcomes.flatMap { it.unchecked },
        )
    }

    private data class CaseOutcome(
        val findings: List<ClientFinding>,
        val unchecked: List<ClientFinding>,
    )

    private fun runCase(case: ClientCase): CaseOutcome {
        val client = clientFactory()
        val findings = mutableListOf<ClientFinding>()
        // Counted, not assumed. A conformance kit's one job is to fail when the implementation is
        // wrong, and the way it stops doing that job is not by asserting the wrong thing but by
        // asserting nothing — a key read as the wrong shape, a clause nobody noticed was optional —
        // and reporting the same green as a case that really ran. A reader cannot tell those apart
        // from the outside, so the runner refuses to call a case passed when it checked nothing.
        var checks = 0

        // A screen this adapter cannot draw leaves the whole case unrun — not passed, not failed — for
        // the same reason requests() can: the question was never asked.
        val drawn = runCatching { case.screen?.let { client.show(it) } ?: true }
        if (drawn.getOrNull() == false) {
            return CaseOutcome(
                emptyList(),
                listOf(
                    ClientFinding(
                        case.id,
                        case.clause,
                        "this adapter draws no screens, so the case was not run — see KompotFormClient.show",
                    ),
                ),
            )
        }

        runCatching {
            // A screen that threw is the case's failure, reported below with everything else that threw.
            val screenFailure = drawn.exceptionOrNull()
            if (screenFailure != null) throw screenFailure
            case.form?.let { client.load(it) }
            case.steps.forEach { step ->
                when (step) {
                    is ClientStep.Set -> client.set(step.fieldId, step.value)
                    is ClientStep.Blur -> client.blur(step.fieldId)
                    is ClientStep.Patch -> client.applyPatch(step.patch)
                    ClientStep.Submit -> client.submit()
                    is ClientStep.Answer -> client.answer(step.action)
                }
            }
        }.onFailure { failure ->
            return CaseOutcome(
                listOf(ClientFinding(case.id, case.clause, "the case could not be run: $failure")),
                emptyList(),
            )
        }

        val unchecked = mutableListOf<ClientFinding>()

        case.expect.visibleFields?.let { expected ->
            checks++
            val actual = client.visibleFields().sorted()
            if (actual != expected.sorted()) {
                findings +=
                    ClientFinding(
                        case.id,
                        case.clause,
                        "visible fields are $actual, expected ${expected.sorted()} — ${case.why}",
                    )
            }
        }

        case.expect.payloadBlocked?.let { blocked ->
            checks++
            val payload = client.payload()
            if (blocked && payload != null) {
                findings += ClientFinding(case.id, case.clause, "the submit was allowed with $payload — ${case.why}")
            }
            if (!blocked && payload == null) {
                findings += ClientFinding(case.id, case.clause, "the submit was blocked — ${case.why}")
            }
        }

        case.expect.payload?.let { expected ->
            checks++
            when (val actual = client.payload()) {
                null -> {
                    findings +=
                        ClientFinding(case.id, case.clause, "the submit was blocked, expected $expected — ${case.why}")
                }

                else -> {
                    if (actual != expected) {
                        findings +=
                            ClientFinding(
                                case.id,
                                case.clause,
                                "the payload is $actual, expected $expected — ${case.why}",
                            )
                    }
                }
            }
        }

        case.expect.errors?.forEach { (fieldId, message) ->
            checks++
            val actual = client.errors()[fieldId]
            if (actual != message) {
                findings +=
                    ClientFinding(
                        case.id,
                        case.clause,
                        "the error on \"$fieldId\" is ${actual ?: "absent"}, expected \"$message\" — ${case.why}",
                    )
            }
        }

        case.expect.noErrors?.forEach { fieldId ->
            checks++
            client.errors()[fieldId]?.let { message ->
                findings +=
                    ClientFinding(
                        case.id,
                        case.clause,
                        "\"$fieldId\" carries the error \"$message\" and should carry none — ${case.why}",
                    )
            }
        }

        // The one expectation an adapter may be unable to answer at all, so it is the one place the
        // runner reports something that is neither a pass nor a violation.
        case.expect.requests?.let { expected ->
            when (val actual = client.requests()) {
                null -> {
                    unchecked +=
                        ClientFinding(
                            case.id,
                            case.clause,
                            "this adapter does not record what the client sends, so the case was not run — see KompotFormClient.requests",
                        )
                }

                else -> {
                    checks++
                    if (actual != expected) {
                        findings +=
                            ClientFinding(
                                case.id,
                                case.clause,
                                "the client sent $actual, expected $expected — ${case.why}",
                            )
                    }
                }
            }
        }

        // At least the keys the case names, with the values it names: see ClientExpectation.nodes.
        case.expect.nodes?.forEach { (id, expected) ->
            checks++
            val actual = client.node(id)
            when {
                actual == null -> {
                    findings +=
                        ClientFinding(
                            case.id,
                            case.clause,
                            "nothing is drawn under \"$id\", expected $expected — ${case.why}",
                        )
                }

                expected.any { (key, value) -> actual[key] != value } -> {
                    findings +=
                        ClientFinding(
                            case.id,
                            case.clause,
                            "\"$id\" is drawn as $actual, expected at least $expected — ${case.why}",
                        )
                }
            }
        }

        case.expect.absent?.forEach { id ->
            checks++
            client.node(id)?.let { actual ->
                findings +=
                    ClientFinding(case.id, case.clause, "\"$id\" is drawn as $actual and should not be — ${case.why}")
            }
        }

        case.expect.addresses?.let { expected ->
            when (val actual = client.addresses()) {
                null -> {
                    unchecked +=
                        ClientFinding(
                            case.id,
                            case.clause,
                            "this adapter does not record the addresses the client hands over, so the case was not run — see KompotFormClient.addresses",
                        )
                }

                else -> {
                    checks++
                    if (actual != expected) {
                        findings +=
                            ClientFinding(
                                case.id,
                                case.clause,
                                "the client handed over $actual, expected $expected — ${case.why}",
                            )
                    }
                }
            }
        }

        // Inside the case rather than over the whole run: a corpus where one case in twelve is inert
        // reports eleven passes and one silence, and the silence is what a total would hide. An empty
        // `errors: {}` or `noErrors: []` counts as nothing here for the same reason — it is a clause
        // that names no subject.
        // A case left unrun by a missing operation is not a case that asserted nothing: the first is
        // the adapter's silence, the second is the corpus's own, and only the second is a defect here.
        if (checks == 0 && unchecked.isEmpty()) {
            findings +=
                ClientFinding(
                    case.id,
                    case.clause,
                    "the case asserted nothing: its `expect` produced no check, so a client cannot fail it",
                )
        }

        return CaseOutcome(findings, unchecked)
    }

    public companion object {
        // Strict about keys, deliberately. ignoreUnknownKeys would turn a misspelt or unsupported
        // expectation into a case that runs, asserts less than it says, and passes — the same silence
        // the check counter exists for, arriving one layer earlier. A corpus read by a runner that
        // does not know a key must stop, not shrug.
        // Internal: the runner's own parser, not something the kit offers. A consumer reads cases
        // through casesFrom or ClientCorpusResources; the discriminator this configures is a fact of
        // the case schema that ships beside the corpus, so nobody needs this instance to know it.
        internal val json =
            Json {
                ignoreUnknownKeys = false
                classDiscriminator = "step"
            }

        public fun casesFrom(
            index: String,
            read: (String) -> String,
        ): List<ClientCase> =
            json
                .decodeFromString(ClientCorpusIndex.serializer(), index)
                .cases
                .map { json.decodeFromString(ClientCase.serializer(), read(it)) }
    }
}
