package com.taigashinohara.otonalevel100

/**
 * 途中セット復元時の整合処理（純粋関数）。
 *
 * アプリ更新で問題IDが削除・改名されると、保存済み項目の一部が
 * [Questions.byId] で見つからなくなる。項目だけを詰めると、位置対応の
 * results や index が別の問題を指してしまうため、同じ位置を一緒に詰める。
 */
object SessionRestore {
    /** 詰め直した結果。[keptPositions] は元の位置（昇順）。 */
    data class Compacted(
        val keptPositions: List<Int>,
        val index: Int,
        val results: String,
        val correct: Int,
        /** 現在の問題が消えたため、回答済み状態を引き継げない。 */
        val currentDropped: Boolean
    )

    /**
     * @param keep 元の位置 i の項目を残すなら true
     * @param itemCount 保存済み項目数
     * @param index 保存済みの現在位置（itemCount 以上なら完了済み）
     * @param results 保存済みの位置対応の結果文字列（'1' 正解 '0' 不正解 '-' スキップ '.' 未回答）
     * @param correct 保存済みの正解数
     */
    fun compact(
        keep: (Int) -> Boolean,
        itemCount: Int,
        index: Int,
        results: String,
        correct: Int
    ): Compacted {
        val kept = (0 until itemCount).filter(keep)
        val oldIndex = index.coerceAtLeast(0)
        // 現在位置より前に残った項目数 = 新しい位置。現在項目が消えていれば次の残存項目を指す。
        val newIndex = kept.count { it < oldIndex }
        val newResults = kept.map { results.getOrNull(it) ?: '.' }.toCharArray().concatToString()
        // 結果文字列が無い旧形式の保存は、正解数をそのまま使う。
        val newCorrect = if (results.isEmpty()) correct.coerceAtLeast(0) else newResults.count { it == '1' }
        val currentDropped = oldIndex < itemCount && !keep(oldIndex)
        return Compacted(kept, newIndex, newResults, newCorrect, currentDropped)
    }
}
