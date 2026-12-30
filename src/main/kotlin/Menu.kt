import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import java.io.File

const val FAVORITES = "Улюблене"
val DANGER = Color(0xFFE50914)

/** Вікно, верхній лівий кут якого стоїть у точці at відносно елемента: там, де курсор. */
@Composable
fun CursorMenu(at: IntOffset, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val place = remember(at) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
                IntOffset(
                    (anchorBounds.left + at.x).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                    (anchorBounds.top + at.y).coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
                )
        }
    }
    Popup(popupPositionProvider = place, onDismissRequest = close, properties = PopupProperties(focusable = true)) {
        Surface(shape = RoundedCornerShape(12.dp), shadowElevation = 8.dp, tonalElevation = 4.dp) {
            Column(Modifier.width(230.dp).heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp), content = content)
        }
    }
}

@Composable
fun MenuItem(text: String, color: Color = Color.Unspecified, action: () -> Unit) {
    Text(text, Modifier.fillMaxWidth().clickable(onClick = action).padding(horizontal = 16.dp, vertical = 10.dp), color = color)
}

/** Меню однієї або кількох пісень. */
@Composable
fun TrackMenu(at: IntOffset, tracks: List<Track>, screen: String, ask: (Pair<String, (String) -> Unit>) -> Unit, multi: Boolean = false, select: (() -> Unit)? = null, done: () -> Unit = {}, close: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    val ids = tracks.map { it.id }
    val userList = screen in Library.lists && screen != FAVORITES && screen !in Library.youtube
    val movable = tracks.all { it.own.isEmpty() }
    fun run(action: () -> Unit): () -> Unit = { close(); action(); done() }
    CursorMenu(at, close) {
        if (adding) {
            MenuItem("＋ Нова добірка", action = run { ask("Нова добірка" to { n -> if (n !in Library.youtube) Library.addTo(n, ids) }) })
            Library.lists.keys.filter { it != FAVORITES && it !in Library.youtube }.sorted().forEach { n ->
                MenuItem(n, action = run { Library.addTo(n, ids) })
            }
        } else {
            if (select != null) MenuItem("Обрати") { close(); select() }
            if (movable) MenuItem("Додати до  ›") { adding = true }
            val liked = ids.all { it in Library.lists[FAVORITES].orEmpty() }
            MenuItem(if (liked) "Прибрати з улюбленого" else "Улюблене", action = run { Library.favorite(ids, !liked) })
            val videos = tracks.filter { it.video }
            if (videos.isNotEmpty()) {
                val on = videos.all { it.asSong }
                MenuItem((if (on) "☑" else "☐") + " Пісня", action = run { videos.filter { it.asSong == on }.forEach(Library::toggleSong) })
            }
            if (userList) MenuItem("Прибрати з добірки", action = run { Library.setList(screen, Library.lists[screen].orEmpty() - ids.toSet()) })
            MenuItem("Скопіювати", action = run { copyFiles(tracks.map { File(it.file) }) })
            tracks.singleOrNull()?.takeIf { !multi }?.let { t -> MenuItem("Перейменувати", action = run { ask("Нова назва" to { n -> Library.rename(t.id, n) }) }) }
            MenuItem("Видалити", DANGER, run {
                if (Player.current?.id in ids) Player.stop()
                tracks.forEach(Library::delete)
            })
            if (multi) MenuItem("Скасувати вибір", action = run {})
        }
    }
}
