import com.whiskersapps.lib.Sniffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import lib.CopyImage
import lib.CopyText
import lib.Entry
import lib.Form
import lib.FormResults
import lib.GetEntries
import lib.OpenUrl
import lib.Plugin
import lib.PluginHandler
import lib.RunAction
import lib.ShowEntries
import lib.TextInput
import lib.getJarPath
import lib.getTextResult
import java.io.File
import kotlin.coroutines.CoroutineContext

suspend fun main() {
    val pluginHandler = PluginHandler("core-bookmarks")
    var bookmarks = getBookmarks()
    val sniffer = Sniffer()
    val faviconsFolder = File(System.getProperty("user.home"), ".config/mordomo-bookmarks/favicons")

    val jarPath = getJarPath()
    val iconsDir = File(jarPath, "icons")

    val plusIcon = File(iconsDir, "plus.svg").absolutePath
    val plusIconDarkMode = File(iconsDir, "plus-darkmode.svg").absolutePath

    val pencilIcon = File(iconsDir, "pencil.svg").absolutePath
    val pencilIconDarkMode = File(iconsDir, "pencil-darkmode.svg").absolutePath

    val trashIcon = File(iconsDir, "trash.svg").absolutePath
    val trashIconDarkMode = File(iconsDir, "trash-darkmode.svg").absolutePath

    pluginHandler.listen { message, _, darkMode ->
        when (message) {
            is GetEntries -> {
                if (message.searchText.isBlank()) {
                    val entries = listOf(
                        Entry(
                            image = if (darkMode) plusIconDarkMode else plusIcon,
                            title = "Add Bookmarks",
                            action = Form(
                                pluginId = "core-bookmarks",
                                title = "Add Bookmark",
                                buttonText = "Submit",
                                inputs = listOf(
                                    TextInput(
                                        id = "name",
                                        title = "Name",
                                        description = "The website name",
                                        value = ""
                                    ),
                                    TextInput(
                                        id = "url",
                                        title = "Url",
                                        description = "The website url",
                                        value = ""
                                    )
                                ),
                                customInfo = listOf("add")
                            )
                        ),
                        Entry(
                            image = if (darkMode) pencilIconDarkMode else pencilIcon,
                            title = "Edit Bookmarks",
                            action = ShowEntries(
                                entries = bookmarks.map { bookmark ->
                                    Entry(
                                        image = File(faviconsFolder, "${bookmark.id}.png").absolutePath,
                                        title = bookmark.name,
                                        action = Form(
                                            pluginId = "core-bookmarks",
                                            title = "Edit Bookmark",
                                            buttonText = "Submit",
                                            inputs = listOf(
                                                TextInput(
                                                    id = "name",
                                                    title = "Name",
                                                    description = "The website name",
                                                    value = bookmark.name
                                                ),
                                                TextInput(
                                                    id = "url",
                                                    title = "Url",
                                                    description = "The website url",
                                                    value = bookmark.url
                                                )
                                            ),
                                            customInfo = listOf("edit", bookmark.id.toString())
                                        ),
                                    )
                                }
                            )
                        ),
                        Entry(
                            image = if(darkMode) trashIconDarkMode else trashIcon,
                            title = "Delete Bookmarks",
                            action = ShowEntries(
                                entries = bookmarks.map { bookmark ->
                                    Entry(
                                        image = File(faviconsFolder, "${bookmark.id}.png").absolutePath,
                                        title = bookmark.name,
                                        action = Plugin(
                                            pluginId = "core-bookmarks",
                                            action = "delete",
                                            customInfo = listOf(bookmark.id.toString()),
                                            confirm = true
                                        )
                                    )
                                }
                            )
                        ),
                    )

                    pluginHandler.sendEntries(entries)
                    return@listen
                }

                val entries = bookmarks.filter { sniffer.matches(it.name, message.searchText) }.map { bookmark ->
                    Entry(
                        image = File(faviconsFolder, "${bookmark.id}.png").absolutePath,
                        title = bookmark.name,
                        description = bookmark.url,
                        action = OpenUrl(url = bookmark.url),
                    )
                }

                pluginHandler.sendEntries(entries)
                return@listen
            }

            is RunAction -> {
                when (message.actionId) {
                    "delete" -> {
                        val id = message.customInfo[0].toInt()
                        val newBookmarks = bookmarks.toMutableList().apply { removeIf { it.id == id } }

                        writeBookmarks(newBookmarks)
                        bookmarks = newBookmarks
                    }
                }
            }

            is FormResults -> {
                val results = message.results
                val formAction = message.customInfo[0]

                when (formAction) {
                    "add" -> {
                        val name = results.getTextResult("name")!!.value
                        val url = results.getTextResult("url")!!.value

                        val lastId = bookmarks.maxByOrNull { it.id }?.id ?: 0
                        val newId = lastId + 1

                        val newBookmarks = bookmarks.toMutableList().apply {
                            add(Bookmark(id = newId, name = name, url = url))
                        }

                        writeBookmarks(newBookmarks)
                        bookmarks = newBookmarks

                        CoroutineScope(Dispatchers.IO).launch {
                            downloadFavicon(newId, url)
                        }
                    }

                    "edit" -> {
                        val id = message.customInfo[1].toInt()
                        val name = results.getTextResult("name")!!.value
                        val url = results.getTextResult("url")!!.value

                        val newBookmarks = bookmarks.map { bookmark ->
                            if (bookmark.id == id) {
                                bookmark.copy(name = name, url = url)
                            } else {
                                bookmark
                            }
                        }

                        writeBookmarks(newBookmarks)
                        bookmarks = newBookmarks

                        CoroutineScope(Dispatchers.IO).launch {
                            downloadFavicon(id, url)
                        }
                    }
                }
            }
        }
    }
}
