package com.taigashinohara.otonalevel100

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotebookTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun countSetsAcrossModesWithoutChangingDailyHistory() {
        val store = ProgressStore(app)
        val s = ProgressStore.SavedSession(emptyList(),1,0,0,0,0,3,false,-1,true,results="0")
        fun finish(mode: Int, results: String) {
            store.saveSession(s.copy(counted=false))
            repeat(2) { store.saveSession(s.copy(mode=mode,results=results), completed=true) }
        }
        finish(0,"-")
        finish(3,"0")
        assertFalse(store.notebookFound)
        finish(2,"1")
        assertTrue(store.notebookFound)
        assertEquals(2,store.notebookSets)
        assertEquals(0,store.sessionsDone)
    }

    @Test fun migrationAndBookmarks() {
        val store = ProgressStore(app)
        store.sessionsDone = 2
        assertTrue(store.notebookFound)
        store.sessionsDone = 0
        store.levelFloor = 5
        assertTrue(store.notebookFound)
        val book = NotebookStore(app)
        book.read("secret")
        book.star("secret")
        val reopened = NotebookStore(app)
        assertEquals("secret", reopened.last)
        assertTrue("secret" in reopened.stars)
        assertTrue("secret" in reopened.seen)
    }

    private fun views(view: View): List<View> = listOf(view) + if (view is ViewGroup)
        (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()

    @Test fun messagesFollowFacts() {
        val book = NotebookStore(app)
        val q = Questions.all.first()
        assertEquals(Questions.categories, fields.map { it.genre })
        assertEquals(36, genrePages.size)
        assertEquals(50, scraps.size)
        assertEquals(25, conversations.size)
        assertEquals(25, doodles.size)
        fun has(id: String) = book.available(5).any { it.id == id }
        book.finish("11-", true)
        assertFalse(has("clean"))
        book.finish("000", true)
        assertTrue(has("again"))
        book.finish("11111", true)
        assertTrue(has("clean"))
        assertFalse(has("wrongtwice"))
        book.answer(q, false, ReviewLogic.State(1, 1, 0), 0, false, 10, 0, 1)
        assertTrue(has("wrongtwice"))
        book.answer(q, true, ReviewLogic.State(1, 1, 0), 1, false, 11, 1, 1)
        assertTrue(has("overcome"))
        assertTrue(book.genreTip(q.category,5)!!.startsWith("use-"))
        book.visited(1)
        book.visited(3)
        assertTrue(has("back"))
    }

    @Test fun discoverAndRead() {
        val host = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val book = NotebookStore(host)
        val dialog = NotebookScreen(host, book, 5)
        dialog.open()
        fun tap(title: String) {
            views(dialog.window!!.decorView).filterIsInstance<TextView>().first { it.text == title }.performClick()
        }
        tap("表紙をめくる")
        tap("次の頁")
        tap("しおりを挟む")
        tap("しおり")
        tap("このページを見つけた君へ")
        assertEquals("secret", book.last)
        tap("閉じる")
        assertFalse(dialog.isShowing)
    }
}
