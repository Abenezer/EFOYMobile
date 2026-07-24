import java.text.SimpleDateFormat
import java.util.*

fun main() {
    val dateStr = "15-07-2026 20:42:54"
    val format = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US)
    try {
        val date = format.parse(dateStr)
        println("Parsed date: $date")
        println("Timestamp: ${date?.time}")
    } catch (e: Exception) {
        println("Failed to parse: ${e.message}")
    }
}
