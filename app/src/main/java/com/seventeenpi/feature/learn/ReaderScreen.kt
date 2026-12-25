package com.seventeenpi.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.PillButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(kotlinx.coroutines.FlowPreview::class)
/** Distraction-free book page: continue where you stopped, highlight, notes, bookmark, complete, prev/next. */
@Composable
fun ReaderScreen(ui: LearnUi, vm: LearnViewModel, courseId: String, chapterId: String, nav: LearnNav, replace: (String) -> Unit) {
    val c = ui.course(courseId)
    val ch = c?.chapter(chapterId)
    if (ui.loading || c == null || ch == null) {
        Column(Modifier.fillMaxSize().background(Paper.Page)) {
            IconButton(onClick = nav.back, modifier = Modifier.statusBarsPadding()) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Paper.Ink) }
            Text(if (ui.loading) "Loading…" else "This chapter was not found.", color = Paper.Ink, modifier = Modifier.padding(16.dp))
        }
        return
    }
    val state = ui.chapterState(courseId, chapterId)
    // Restore position only once per chapter (state arrives from the database).
    val list = remember(chapterId) { mutableStateOf<androidx.compose.foundation.lazy.LazyListState?>(null) }
    if (list.value == null) list.value = androidx.compose.foundation.lazy.LazyListState(firstVisibleItemIndex = state?.position ?: 0)
    val listState = list.value!!
    val highlights = state?.highlights.orEmpty().split(',').mapNotNull { it.toIntOrNull() }.toSet()
    val done = state?.completedAt != null
    var showNotes by remember { mutableStateOf(false) }
    val index = c.chapters.indexOf(ch)
    val readPercent by remember(chapterId) { derivedStateOf {
        val total = listState.layoutInfo.totalItemsCount
        if (total <= 1) 0 else ((listState.firstVisibleItemIndex + listState.layoutInfo.visibleItemsInfo.size).coerceAtMost(total) * 100 / total)
    } }

    LaunchedEffect(chapterId) { vm.opened(courseId, chapterId) }
    // Save the reading position as the user scrolls (debounced) and when leaving.
    LaunchedEffect(chapterId) {
        snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().debounce(800).collect { vm.savePosition(courseId, chapterId, it) }
    }
    DisposableEffect(chapterId) { onDispose { vm.savePosition(courseId, chapterId, listState.firstVisibleItemIndex) } }
    // Reading time: one minute counted for every full minute this page is on screen.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(chapterId, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { delay(60_000); vm.addReadingMinute(c.title) } }
    }

    Column(Modifier.fillMaxSize().background(Paper.Page)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to course", tint = Paper.Ink) }
            Column(Modifier.weight(1f)) {
                Text(c.title, color = Paper.Muted, fontSize = 12.sp, maxLines = 1)
                Text("Chapter ${index + 1} of ${c.chapters.size}", color = Paper.Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = { showNotes = true }) { Icon(Icons.Rounded.EditNote, if (state?.note.isNullOrBlank()) "Add a note" else "Your note", tint = if (state?.note.isNullOrBlank()) Paper.Ink else c.accent()) }
            IconButton(onClick = { vm.setBookmarked(courseId, chapterId, state?.bookmarked != true) }) {
                Icon(if (state?.bookmarked == true) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (state?.bookmarked == true) "Remove bookmark" else "Bookmark chapter", tint = if (state?.bookmarked == true) Bright.Orange else Paper.Ink)
            }
        }
        ProgressBarLine(readPercent, c.accent(), Modifier.padding(horizontal = 16.dp), track = Color(0x14000000))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(ch.partName, color = c.accent(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(ch.title, color = Paper.Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 33.sp)
                Text("${ch.minutes} min read · long-press a paragraph to highlight it", color = Paper.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
            }
            itemsIndexed(ch.blocks) { i, b -> BookBlock(b, i in highlights, c.accent()) { vm.toggleHighlight(courseId, chapterId, i) } }
            item {
                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().background(c.accent().copy(alpha = 0.08f)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Finished reading?", color = Paper.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Take the ${ch.quiz.size}-question quiz to check what you learned" + (state?.bestQuiz?.let { " (your best: $it%)." } ?: "."), color = Paper.Muted)
                    PillButton("Take chapter quiz", c.accent(), icon = Icons.Rounded.Quiz) { nav.quiz(courseId, chapterId) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val prev = c.previous(chapterId); val next = c.next(chapterId)
            TextButton(onClick = { prev?.let { replace(it.id) } }, enabled = prev != null, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, null); Text("Previous", fontSize = 14.sp, maxLines = 1)
            }
            TextButton(onClick = { vm.setCompleted(courseId, chapterId, !done) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) Bright.Green else Paper.Muted)
                Text(if (done) " Done" else " Complete", color = if (done) Bright.Green else Paper.Ink, fontSize = 14.sp, maxLines = 1)
            }
            TextButton(onClick = {
                if (!done) vm.setCompleted(courseId, chapterId, true)
                if (next != null) replace(next.id) else nav.course(courseId)
            }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(if (next != null) "Next" else "Finish", fontSize = 14.sp, maxLines = 1); Icon(Icons.AutoMirrored.Rounded.NavigateNext, null) }
        }
    }

    if (showNotes) {
        var text by remember { mutableStateOf(state?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNotes = false },
            title = { Text("Notes — ${ch.title}") },
            text = { OutlinedTextField(text, { text = it.take(5000) }, Modifier.fillMaxWidth().height(220.dp), placeholder = { Text("Write what you want to remember…") }) },
            confirmButton = { TextButton(onClick = { vm.setNote(courseId, chapterId, text); showNotes = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showNotes = false }) { Text("Cancel") } },
        )
    }
}
