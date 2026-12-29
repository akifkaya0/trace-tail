package io.github.akifkaya0.tracetail.ui

import io.github.akifkaya0.tracetail.model.Requests.line
import io.github.akifkaya0.tracetail.model.TraceModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TraceTreeTest {

    @Test
    fun namesARequestWithoutOneMainStepByItsFirstLine() {
        // two deliveries of one send, whose own lines are in an app that is not in view
        val model = TraceModel()
        model.add(listOf("m1", "m2").map { span ->
            line("""{"@timestamp":"2026-10-07T10:00:00Z","log.level":"INFO","service.name":"backend","message":"MQ_IN","trace.id":"b77cbba8ffff","span.id":"$span","parentId":"out","event.action":"MQ_IN","phase":"START","queue":"RATE.ALTERNATIVE"}""")
        })
        val trace = model.traces.getValue("b77cbba8ffff")
        assertEquals(2, trace.analyse(0).roots.size)

        val row = LineRow(trace, trace.lines.first(), null, true, emptyList())
        fun text(expanded: Boolean) = lineParts(row, expanded).joinToString("") { it.first }
        assertEquals("MQ_IN queue=RATE.ALTERNATIVE user=- trace=b77cbba8", text(expanded = false))
        assertEquals("trace b77cbba8", text(expanded = true))
    }
}
