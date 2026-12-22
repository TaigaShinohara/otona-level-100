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
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h720dp-xhdpi")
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

    private fun capture(dialog: NotebookScreen, name: String) {
        val root = dialog.window!!.decorView
        val w = dialog.context.resources.displayMetrics.widthPixels
        val h = dialog.context.resources.displayMetrics.heightPixels
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0,0,w,h)
        val bitmap = android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bitmap))
        val dir = java.io.File("build/outputs/ui-check").apply { mkdirs() }
        java.io.File(dir,"book-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
        }
    }

    @Test fun privateDraftsSurviveReopeningAndDeletionDoesNotTouchProgress() {
        val host = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val q = Questions.all.first()
        val progress = ProgressStore(host)
        progress.toggleUsed(q.id)
        val book = NotebookStore(host)
        var dialog = NotebookScreen(host, book, 16)
        fun tap(title: String) {
            views(dialog.window!!.decorView).filterIsInstance<TextView>().first { it.text == title }.performClick()
        }
        fun fields() = views(dialog.window!!.decorView).filterIsInstance<android.widget.EditText>()
        dialog.attach(q)
        fields().first().setText("旅人")
        fields().last().setText("電話で使えた")
        tap("青インク")
        dialog.dismiss()
        dialog = NotebookScreen(host, book, 16)
        dialog.attach(q)
        assertEquals("電話で使えた",fields().last().text.toString())
        tap("記録を保存")
        capture(dialog,"journal")
        val journal = JournalStore(host)
        val saved = journal.entries().single()
        assertEquals(Writer.M,saved.pen)
        assertEquals("旅人",saved.name)
        assertEquals(q.id,saved.question)
        assertEquals(16,saved.level)
        assertTrue(journal.entries(true).isEmpty())
        tap("編集する")
        fields().last().setText("変更後")
        tap("記録を保存")
        assertEquals("変更後",journal.entries().single().body)
        tap("記録を削除")
        tap("キャンセル")
        assertEquals(1,journal.entries().size)
        tap("記録を削除")
        tap("削除する")
        assertTrue(journal.entries().isEmpty())
        assertTrue(q.id in progress.usedIds())
        dialog.dismiss()
    }

    @Test fun discoverAndRead() {
        val host = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val book = NotebookStore(host)
        val dialog = NotebookScreen(host, book, 5)
        dialog.open()
        fun tap(title: String) {
            views(dialog.window!!.decorView).filterIsInstance<TextView>().first { it.text == title }.performClick()
        }
        capture(dialog,"cover")
        tap("表紙をめくる")
        tap("次の頁")
        capture(dialog,"secret")
        tap("しおりを挟む")
        tap("しおり")
        tap("このページを見つけた君へ")
        assertEquals("secret", book.last)
        tap("閉じる")
        assertFalse(dialog.isShowing)
    }
}
