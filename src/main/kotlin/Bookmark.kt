import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

@Serializable
data class Bookmark(
    val id: Int,
    val name: String,
    val url: String
)

fun getBookmarks(): List<Bookmark> {
    return try {
        val bookmarksFile = File(System.getProperty("user.home"), ".config/mordomo-bookmarks/bookmarks.json")
        val bookmarksJson = bookmarksFile.readText()
        val bookmarks: List<Bookmark> = Json.decodeFromString(bookmarksJson)
        bookmarks
    } catch (e: Exception) {
        println("Failed to get bookmarks. $e")
        emptyList()
    }
}

fun writeBookmarks(bookmarks: List<Bookmark>) {
    try {
        val bookmarksFolder = File(System.getProperty("user.home"), ".config/mordomo-bookmarks").apply { mkdirs() }
        val bookmarksFile = File(bookmarksFolder, "bookmarks.json")
        val bookmarksJson = Json.encodeToString(bookmarks)
        bookmarksFile.writeText(bookmarksJson)
    } catch (e: Exception) {
        val logFile = File(System.getProperty("user.home"), ".config/mordomo-bookmarks-debug.log")
        logFile.appendText(e.message.toString())
    }
}

fun downloadFavicon(id: Int, url: String) {
    val parsedUrl = "https://favicon.is/${url.removePrefix("https://").removePrefix("http://").replace("%s", "")}"

    val request = HttpRequest.newBuilder()
        .uri(URI.create(parsedUrl))
        .GET()
        .build()

    val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray())
    val imageBytes = response.body()

    val faviconsFolder = File(System.getProperty("user.home"), ".config/mordomo-bookmarks/favicons").apply { mkdirs() }
    File(faviconsFolder, "${id}.png")
        .writeBytes(imageBytes)
}