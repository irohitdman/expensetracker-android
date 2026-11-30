package app.expenseslog.sms

import java.io.File
import java.time.LocalDateTime

/** One case from a `.sms` fixture file. See the header of `fixtures/synthetic.sms` for the format. */
data class SmsFixture(
    val file: String,
    val name: String,
    val sender: String,
    val received: LocalDateTime,
    val body: String,
    val expect: Map<String, String>,
)

object SmsFixtures {

    fun parseFile(file: File): List<SmsFixture> = parse(file.name, file.readText())

    fun parse(fileName: String, text: String): List<SmsFixture> {
        val out = mutableListOf<SmsFixture>()
        val blocks = text.split(Regex("""(?m)^### """)).drop(1)
        for (block in blocks) {
            val lines = block.lines()
            val name = lines.first().trim()
            var sender = ""
            var received = ""
            val body = StringBuilder()
            var expect = ""
            var inBody = false
            for (line in lines.drop(1)) {
                when {
                    line.startsWith("sender:") -> sender = line.removePrefix("sender:").trim()
                    line.startsWith("received:") -> received = line.removePrefix("received:").trim()
                    line.startsWith("body:") -> { body.append(line.removePrefix("body:").trim()); inBody = true }
                    line.startsWith("expect:") -> { expect = line.removePrefix("expect:").trim(); inBody = false }
                    inBody -> body.append('\n').append(line)
                }
            }
            out += SmsFixture(fileName, name, sender, LocalDateTime.parse(received), body.toString().trim(), parseExpect(expect))
        }
        return out
    }

    private val pair = Regex("""(\w+)=("([^"]*)"|\S+)""")

    private fun parseExpect(s: String): Map<String, String> =
        pair.findAll(s).associate { m -> m.groupValues[1] to (m.groups[3]?.value ?: m.groupValues[2]) }
}
