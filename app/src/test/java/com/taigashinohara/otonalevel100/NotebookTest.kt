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
