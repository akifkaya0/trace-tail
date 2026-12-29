package io.github.akifkaya0.tracetail.ui

import io.github.akifkaya0.tracetail.model.Requests.at
import io.github.akifkaya0.tracetail.model.LogLine
import io.github.akifkaya0.tracetail.model.Requests.line
import io.github.akifkaya0.tracetail.model.Requests.lines
import io.github.akifkaya0.tracetail.model.TraceModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** A request drawn as a sequence diagram, checked through the Mermaid text that Copy as Mermaid gives. */
class SequenceTest {

    @Test
    fun drawsARequestAcrossApps() {
        // stock's HTTP_IN is the far end of shop's call: one arrow, not two
        assertEquals(
            """
            sequenceDiagram
                actor P0 as User
                box rgb(244,247,250) shop
                participant P1 as shop
                participant P2 as OrderService
                end
                participant P3 as stock
                participant P4 as payments
                participant P5 as Queue
                P0->>P1: /order
                activate P1
                P1->>P2: place()
                activate P2
                P2->>P3: reserve
                activate P3
                Note right of P3: Reserved item=chair count=2
                P3-->>P2: 200 SUCCESS · 30 ms
                deactivate P3
                P2->>P4: charge
                activate P4
                P4-->>P2: 200 SUCCESS · 50 ms
                deactivate P4
                P2->>P5: shipping
                activate P5
                P5-->>P2: queued · 5 ms
                deactivate P5
                P2-->>P1: returned · 101 ms
                deactivate P2
                P1-->>P0: 200 SUCCESS · 110 ms
                deactivate P1
                P5-)P3: shipping
                activate P3
                P3-->>P5: ack · 40 ms
                deactivate P3
            """.trimIndent(),
            mermaid("order"),
        )
    }

    @Test
    fun drawsAFailedRequest() {
        // a note's # and ; would break the Mermaid text, so they are left out
        assertEquals(
            """
            sequenceDiagram
                actor P0 as User
                participant P1 as shop
                box rgb(244,247,250) stock
                participant P2 as stock
                participant P3 as Warehouse
                end
                P0->>P1: /order
                activate P1
                P1->>P2: reserve
                activate P2
                P2->>P3: take()
                activate P3
                Note right of P3: Shelf 4 is empty 0 left
                P3-->>P2: ✕ IllegalStateException · 3 ms
                deactivate P3
                P2-->>P1: 500 FAILURE · 12 ms
                deactivate P2
                P1-->>P0: 502 FAILURE · 15 ms
                deactivate P1
            """.trimIndent(),
            mermaid("failed"),
        )
    }

    @Test
    fun marksAStepThatWillNotFinish() {
        assertEquals(
            """
            sequenceDiagram
                actor P0 as User
                box rgb(244,247,250) shop
                participant P1 as shop
                participant P2 as OrderService
                end
                participant P3 as Queue
                participant P4 as stock
                P0->>P1: /order
                activate P1
                P1->>P2: place()
                activate P2
                P1->>P3: shipping
                activate P3
                P3-->>P1: queued · 5 ms
                deactivate P3
                P3-)P4: shipping
                activate P4
                P1-->>P0: 200 SUCCESS · 100 ms
                deactivate P1
                Note over P2: unfinished
            """.trimIndent(),
            mermaid("unfinished"),
        )
    }

    @Test
    fun drawsACallAtTheAppThatTookIt() {
        // shop calls its target stock, but the run configuration that took the call is named stock-dev
        val renamed = lines("order").map {
            if (it.app == "stock") line(it.json.replace("\"service.name\":\"stock\"", "\"service.name\":\"stock-dev\"")) else it
        }
        assertEquals(mermaid("order").replace("P3 as stock", "P3 as stock-dev"), mermaid("order", renamed))
    }

    @Test
    fun drawsTheUserAndTheLdapMailAndDatabaseSystems() {
        // STOMP frames come from the user and go back to them; a heartbeat has no destination
        fun step(ms: Int, span: String, event: String, phase: String, parent: String?, fields: String) = line(
            """{"@timestamp":"2026-10-07T10:00:00.0${ms}Z","service.name":"chat","trace.id":"ws","span.id":"$span",""" +
                (parent?.let { """"parent.id":"$it",""" } ?: "") +
                """"event.action":"$event","phase":"$phase"$fields}""",
        )
        fun end(outcome: String) = ""","outcome":"$outcome","durationMs":"5""""
        val lines = listOf(
            step(10, "w1", "WS_IN", "START", null, ""","command":"SEND","destination":"/app/history""""),
            step(20, "w2", "LDAP_OUT", "START", "w1", ""","op":"search""""),
            step(25, "w2", "LDAP_OUT", "END", "w1", end("SUCCESS")),
            step(30, "w3", "MAIL_OUT", "START", "w1", ""","op":"send""""),
            step(35, "w3", "MAIL_OUT", "END", "w1", end("ERROR")),
            step(36, "w6", "DB_OUT", "START", "w1", ""","target":"OrderRepository","op":"findById""""),
            step(37, "w6", "DB_OUT", "END", "w1", end("SUCCESS")),
            step(40, "w4", "WS_OUT", "START", "w1", ""","command":"MESSAGE","destination":"/user/queue/history""""),
            step(45, "w4", "WS_OUT", "END", "w1", end("SUCCESS")),
            step(50, "w1", "WS_IN", "END", null, end("SUCCESS")),
            step(60, "w5", "WS_IN", "START", null, ""","command":"HEARTBEAT""""),
            step(65, "w5", "WS_IN", "END", null, end("REJECTED")),
        )
        assertEquals(
            """
            sequenceDiagram
                actor P0 as User
                participant P1 as chat
                participant P2 as ldap
                participant P3 as mail
                participant P4 as database
                P0->>P1: SEND /app/history
                activate P1
                P1->>P2: search
                activate P2
                P2-->>P1: SUCCESS · 5 ms
                deactivate P2
                P1->>P3: send
                activate P3
                P3-->>P1: ERROR · 5 ms
                deactivate P3
                P1->>P4: OrderRepository.findById
                activate P4
                P4-->>P1: SUCCESS · 5 ms
                deactivate P4
                P1->>P0: MESSAGE /user/queue/history
                activate P0
                P0-->>P1: SUCCESS · 5 ms
                deactivate P0
                P1-->>P0: SUCCESS · 5 ms
                deactivate P1
                P0->>P1: HEARTBEAT
                activate P1
                P1-->>P0: REJECTED · 5 ms
                deactivate P1
            """.trimIndent(),
            mermaid("ws", lines),
        )
    }

    @Test
    fun drawsALifecycleStepOnItsTarget() {
        // the shutdown stops each service inside it, every one on its own class next to the app
        fun step(ms: Int, span: String, phase: String, parent: String?, target: String, end: String = "") = line(
            """{"@timestamp":"2026-10-07T10:00:00.0${ms}Z","service.name":"mw","trace.id":"lc","span.id":"$span",""" +
                (parent?.let { """"parent.id":"$it",""" } ?: "") +
                """"event.action":"LIFECYCLE","phase":"$phase","target":"$target","op":"STOP"$end}""",
        )
        val end = ""","outcome":"SUCCESS","durationMs":"5""""
        val lines = listOf(
            step(10, "l1", "START", null, "Application"),
            step(20, "l2", "START", "l1", "RateService"),
            step(30, "l2", "END", "l1", "RateService", end),
            step(40, "l1", "END", null, "Application", end),
        )
        assertEquals(
            """
            sequenceDiagram
                box rgb(244,247,250) mw
                participant P0 as mw
                participant P1 as Application
                participant P2 as RateService
                end
                P0->>P1: STOP
                activate P1
                P1->>P2: STOP
                activate P2
                P2-->>P1: SUCCESS · 5 ms
                deactivate P2
                P1-->>P0: SUCCESS · 5 ms
                deactivate P1
            """.trimIndent(),
            mermaid("lc", lines),
        )
    }

    @Test
    fun drawsAnEmbeddedHazelcastInsideTheAppAndARemoteOneOutside() {
        fun step(ms: Int, span: String, event: String, phase: String, parent: String?, end: String = "") = line(
            """{"@timestamp":"2026-10-07T10:00:00.0${ms}Z","service.name":"mw","trace.id":"hz","span.id":"$span",""" +
                (parent?.let { """"parent.id":"$it",""" } ?: "") +
                """"event.action":"$event","phase":"$phase","map":"rates","op":"get"$end}""",
        )
        val end = ""","outcome":"SUCCESS","durationMs":"5""""
        val lines = listOf(
            step(10, "h1", "HTTP_IN", "START", null),
            step(20, "h2", "HZ_EMBEDDED", "START", "h1"),
            step(30, "h2", "HZ_EMBEDDED", "END", "h1", end),
            step(40, "h3", "HZ_OUT", "START", "h1"),
            step(50, "h3", "HZ_OUT", "END", "h1", end),
            step(60, "h1", "HTTP_IN", "END", null, end),
        )
        assertEquals(
            """
            sequenceDiagram
                actor P0 as User
                box rgb(244,247,250) mw
                participant P1 as mw
                participant P2 as hazelcast
                end
                participant P3 as hazelcast
                P0->>P1: HTTP
                activate P1
                P1->>P2: rates get
                activate P2
                P2-->>P1: SUCCESS · 5 ms
                deactivate P2
                P1->>P3: rates get
                activate P3
                P3-->>P1: SUCCESS · 5 ms
                deactivate P3
                P1-->>P0: SUCCESS · 5 ms
                deactivate P1
            """.trimIndent(),
            mermaid("hz", lines),
        )
    }

    @Test
    fun drawsAMapEventAndTheOutcomeOfEachFailedStep() {
        fun step(ms: Int, span: String, event: String, phase: String, parent: String?, fields: String) = line(
            """{"@timestamp":"2026-10-07T10:00:00.0${ms}Z","service.name":"mw","traceId":"ev","spanId":"$span",""" +
                (parent?.let { """"parentId":"$it",""" } ?: "") +
                """"event.action":"$event","phase":"$phase",$fields}""",
        )
        val failed = ""","outcome":"ERROR","durationMs":"5","error.type":"java.lang.IllegalStateException""""
        val lines = listOf(
            step(10, "e1", "HZ_IN", "START", null, """"map":"SESSIONS","op":"EXPIRED""""),
            step(20, "e2", "METHOD", "START", "e1", """"method":"SessionService.close""""),
            step(30, "e3", "MQ_OUT", "START", "e2", """"queue":"events/closed""""),
            step(35, "e3", "MQ_OUT", "END", "e2", """"queue":"events/closed"$failed"""),
            step(40, "e2", "METHOD", "END", "e1", """"method":"SessionService.close"$failed"""),
            step(50, "e1", "HZ_IN", "END", null, """"map":"SESSIONS","op":"EXPIRED"$failed"""),
            step(60, "e4", "MQ_IN", "START", null, """"queue":"rates""""),
            step(65, "e4", "MQ_IN", "END", null, """"queue":"rates"$failed"""),
            step(70, "e5", "JOB", "START", null, """"job":"Cleaner.run""""),
            step(75, "e5", "JOB", "END", null, """"job":"Cleaner.run"$failed"""),
        )
        assertEquals(
            """
            sequenceDiagram
                participant P0 as hazelcast
                box rgb(244,247,250) mw
                participant P1 as mw
                participant P2 as SessionService
                end
                participant P3 as Queue
                participant P4 as Scheduler
                P0-)P1: SESSIONS EXPIRED
                activate P1
                P1->>P2: close()
                activate P2
                P2->>P3: events/closed
                activate P3
                P3-->>P2: ERROR · 5 ms
                deactivate P3
                P2-->>P1: ✕ IllegalStateException · 5 ms
                deactivate P2
                P1-->>P0: ERROR · 5 ms
                deactivate P1
                P3-)P1: rates
                activate P1
                P1-->>P3: ERROR · 5 ms
                deactivate P1
                P4->>P1: Cleaner.run
                activate P1
                P1-->>P4: ERROR · 5 ms
                deactivate P1
            """.trimIndent(),
            mermaid("ev", lines),
        )
    }

    /** The request's diagram as the Sequence tab draws it a second after the request started. */
    private fun mermaid(name: String, lines: List<LogLine> = lines(name)): String {
        val model = TraceModel()
        model.add(lines)
        val trace = model.traces.getValue(name)
        trace.analyse(at("10:00:01"))
        return Sequence(trace) { it in model.apps }.mermaid()
    }
}
