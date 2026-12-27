package com.taigashinohara.otonalevel100

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstSetTest {
    @Test
    fun 初回は選んだ場面を追う5問で保留後の3問も同じ順() {
        val routes = mapOf(
            Worry.MANNERS to listOf("keigo2", "keigo39", "manner17", "keigo14", "manner10"),
            Worry.PAPERS to listOf("society8", "society49", "society25", "society1", "society10"),
            Worry.UNSURE to listOf("society12", "food1", "health10", "life5", "manner9"),
        )
        for (worry in Worry.entries) {
            for (size in listOf(3, 5)) {
                val questions = requireNotNull(worry.firstSet(size))
                val ids = questions.map { it.id }
                assertEquals(routes.getValue(worry).take(size), ids)
                assertEquals(worry.trialId, ids.first())
                assertEquals(size, ids.distinct().size)
                assertTrue(ids.all { it in turns })
                assertTrue(questions.all { it.type == QType.QUIZ && it.choices.size == 4 })
                assertNull(worry.transition(ids, 0))
                for (index in 1 until size) {
                    assertTrue(!worry.transition(ids, index).isNullOrBlank())
                }
                assertNull(worry.transition(ids, size))
            }
        }
    }

    @Test
    fun 必修にはすべて別の場面で使う応用がある() {
        assertEquals(emptySet<String>(), MustKnow.ids - turns.keys)
        val prompts = MustKnow.ids.map { turns.getValue(it).prompt }
        assertEquals(prompts.size, prompts.distinct().size)
    }

    @Test
    fun 応用の元問とヒントと答えは揃っている() {
        for ((id, scene) in turns) {
            val q = requireNotNull(Questions.byId(id))
            assertTrue(id, scene.prompt != q.scene && scene.prompt != q.prompt)
            assertTrue(listOf(scene.prompt, scene.hint, scene.answer).all { it.isNotBlank() })
        }
    }

    @Test
    fun 旧版の保存順には同じ問題があっても語りを挟まない() {
        for (worry in Worry.entries) {
            val ids = requireNotNull(worry.firstSet(5)).map { it.id }
            val legacy = ids.take(3) + ids.takeLast(2).reversed()
            assertNull(worry.transition(legacy, 1))
            assertNull(worry.transition(legacy, 4))
        }
    }
}
