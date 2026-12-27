package com.taigashinohara.otonalevel100

import java.time.LocalDate

/** 予告と結末を一緒に書き留める。翌日の成績や季節の切り替わりで話を変えない。 */
internal object ParkPost {
    fun write(day: Long, ticket: Question, results: String, level: Int, visits: Int,
              stamps: Int, used: Int): Pair<String, String> {
        val genre = ticket.category
        val event = Seasonal.activeOn(LocalDate.ofEpochDay(day + 1))?.first
        val story = when {
            level >= 100 -> "門の外に、誰かが手紙を置いたよ。" to
                "大人のきみへ。「$genre」の切符に、仲間たちの小さな寄せ書き。"
            '1' !in results -> "ひまわりが「$genre」の切符に描いたのは？" to
                "切符の裏に、小さな芽。ひまわり「きのう植えたんだ。一緒に育てよう」"
            stamps > 0 && visits % 3 == 1 -> "スタンプ台から、トン、トン。誰だろう？" to
                "ひまわりが星を数えていた。「昨日までに、もう${stamps}枚の切符に押せたね」"
            used > 0 && visits % 3 == 2 -> "園の外から絵はがきが${used}枚。差出人は？" to
                "差出人はきみ自身。暮らしで使えた場面が、絵はがきになって届いた。"
            event != null && visits % 4 == 2 -> "広場で「${event.name}」の飾りつけ。旗の裏には？" to
                "「${event.name}」の旗の裏に、仲間の字で「${genre}、今日も一緒に」。"
            level >= 71 -> "管理人が鍵束を何度も数えてる。足りないのは？" to
                "「$genre」の札をつけた鍵が、きみの切符に挟まっていた。"
            level >= 41 -> "管理人が「$genre」の切符に見張りをつけたよ。" to
                "見張りは居眠り中。ねぼすけの字で「今のうちだよ」。"
            '0' !in results && '-' !in results -> "全問正解。観覧車のてっぺんで何か光ったよ。" to
                "てっぺんの窓に「おめでとう」の灯り。管理人が慌てて消しに走った。"
            else -> {
                val writer = if (visits % 2 == 0) "ひまわり" else "メガネ"
                val place = listOf("木馬の鞍", "売店の棚", "観覧車の窓", "噴水の縁", "切符売り場")
                    .get(visits % 5)
                "${place}に「$genre」の封筒。誰からかな？" to
                    "封筒に${writer}の字。「きのう迷ったところ、今日は一緒にやってみよう」"
            }
        }
        return "明日の予告　${story.first}" to story.second
    }
}
