package com.taigashinohara.otonalevel100

import java.time.LocalDate

/** 予告と結末を一緒に書き留める。翌日の成績や季節の切り替わりで話を変えない。 */
internal object ParkPost {
    /** 同じ予告を出さずに待つ、日課の回数。 */
    const val REST = 7

    class Story(val id: String, preview: String, val opening: String) {
        val preview = "明日の予告　$preview"
    }

    /** 今日の出来事に合う話を先に、残りは順番に。[recent] に残っている話は選ばない。 */
    fun write(day: Long, ticket: Question, results: String, level: Int, visits: Int,
              stamps: Int, used: Int, recent: List<String> = emptyList()): Story {
        val genre = ticket.category
        val event = Seasonal.activeOn(LocalDate.ofEpochDay(day + 1))?.first
        val today = listOfNotNull(
            Story("sprout", "ひまわりが「$genre」の切符に描いたのは？",
                "切符の裏に、小さな芽。ひまわり「きのう植えたんだ。一緒に育てよう」").takeIf { '1' !in results },
            Story("gate", "門の外に、誰かが手紙を置いたよ。",
                "大人のきみへ。「$genre」の切符に、仲間たちの小さな寄せ書き。").takeIf { level >= 100 },
            Story("stamp", "スタンプ台から、トン、トン。誰だろう？",
                "ひまわりが星を数えていた。「昨日までに、もう${stamps}枚の切符に押せたね」").takeIf { stamps > 0 },
            Story("postcard", "園の外から絵はがきが${used}枚。差出人は？",
                "差出人はきみ自身。暮らしで使えた場面が、絵はがきになって届いた。").takeIf { used > 0 },
            event?.let { Story("season", "広場で「${it.name}」の飾りつけ。旗の裏には？",
                "「${it.name}」の旗の裏に、仲間の字で「${genre}、今日も一緒に」。") },
            Story("keys", "管理人が鍵束を何度も数えてる。足りないのは？",
                "「$genre」の札をつけた鍵が、きみの切符に挟まっていた。").takeIf { level in 71..99 },
            Story("guard", "管理人が「$genre」の切符に見張りをつけたよ。",
                "見張りは居眠り中。ねぼすけの字で「今のうちだよ」。").takeIf { level in 41..99 },
            Story("perfect", "全問正解。観覧車のてっぺんで何か光ったよ。",
                "てっぺんの窓に「おめでとう」の灯り。管理人が慌てて消しに走った。")
                .takeIf { '0' !in results && '-' !in results },
        )
        val writer = if (visits % 2 == 0) "ひまわり" else "メガネ"
        val envelopes = listOf("木馬の鞍", "売店の棚", "観覧車の窓", "噴水の縁", "切符売り場").mapIndexed { i, place ->
            Story("envelope$i", "${place}に「$genre」の封筒。誰からかな？",
                "封筒に${writer}の字。「きのう迷ったところ、今日は一緒にやってみよう」")
                .takeIf { '0' in results || '-' in results }
        }.filterNotNull()
        val letters = ParkLetters.all.mapIndexed { i, (preview, opening) -> Story("letter$i", preview, opening) }
        // 特別な話が続きすぎないように、二回に一回は園のふだんの話を先に見る。
        val usual = (envelopes + letters).let { it.drop(visits % it.size) + it.take(visits % it.size) }
        val order = if (visits % 2 == 0 || today.firstOrNull()?.id == "sprout") today + usual else usual + today
        val rest = recent.takeLast(REST)
        return order.firstOrNull { it.id !in rest } ?: order.minBy { recent.lastIndexOf(it.id) }
    }
}
