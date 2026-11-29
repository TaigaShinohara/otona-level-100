package com.taigashinohara.otonalevel100

data class QuestionReference(val title: String, val url: String, val isSource: Boolean)

object QuestionSources {
    /** Documents checked against a question, or named explicitly in its original source field. */
    private val direct = mapOf(
        "health1" to "https://www.mhlw.go.jp/content/12002000/001700435.pdf",
        "health2" to "https://www.mhlw.go.jp/content/11121000/001392834.pdf",
        "health3" to "https://kakarikata.mhlw.go.jp/kakaritsuke/motou.html",
        "health5" to "https://kennet.mhlw.go.jp/information/information/policy/metabolic.html",
        "health9" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/0000187997.html",
        "health10" to "https://www.mhlw.go.jp/content/10800000/001243398.pdf",
        "health16" to "https://www.mhlw.go.jp/content/10904750/001222160.pdf",
        "safety14" to "https://www.fdma.go.jp/publication/hakusho/r5/report7/68438.html",
        "safety2" to "https://www.npa.go.jp/goiken_index.html",
        "safety3" to "https://www.fdma.go.jp/mission/enrichment/appropriate/appropriate007.html",
        "health4" to "https://www.fdma.go.jp/mission/enrichment/appropriate/appropriate007.html",
        "safety4" to "https://www.bousai.go.jp/oukyu/hinanjouhou/r3_hinanjouhou_guideline/pdf/hinan_guideline_3.pdf",
        "safety5" to "https://www.bousai.go.jp/oukyu/hinanjouhou/r3_hinanjouhou_guideline/pdf/hinan_guideline_3.pdf",
        "safety7" to "https://www.maff.go.jp/j/syokuiku/plan/4_plan/togo/html/part8.html",
        "safety8" to "https://www.fdma.go.jp/about/question/cat3/",
        "safety9" to "https://www.fdma.go.jp/relocation/bousai_manual/occ/occurrence180.html",
        "safety10" to "https://www.jma.go.jp/jma/kishou/know/jishin/tsunami_bosai/",
        "safety11" to "https://www.mlit.go.jp/road/road_fr4_000208.html",
        "safety12" to "https://www.jma.go.jp/jma/kishou/know/toppuu/thunder4-3.html",
        "safety13" to "https://www.fdma.go.jp/relocation/kyukyukikaku/oukyu/05kobetsu/01/05_01_20.html",
        "safety15" to "https://www.fdma.go.jp/relocation/bousai_manual/pre/preparation121.html",
        "safety18" to "https://www.hkd.mlit.go.jp/as/tisui/ho928l0000000yxa-att/vktdfd000000l0n8.pdf",
        "safety19" to "https://www.bousai.go.jp/oukyu/hinanjouhou/r3_hinanjouhou_guideline",
        "safety20" to "https://www.bousai.go.jp/oukyu/hinanjouhou/r3_hinanjouhou_guideline/pdf/hinan_guideline_3.pdf",
        "sign36" to "https://www.npa.go.jp/bureau/traffic/20261106kyousoku.pdf",
        "sign39" to "https://www.npa.go.jp/policies/application/license_renewal/QA.html",
        "sign55" to "https://www.npa.go.jp/bureau/traffic/seikatsudouro/seikatsudoro.html",
        "manner45" to "https://www.ncc.go.jp/jp/ncce/d001/consultation/menkai/index.html",
        "kanji3" to "https://kotobank.jp/word/%E6%97%A9%E6%80%A5-510980",
        "kanji5" to "https://kotobank.jp/word/%E7%9B%B8%E6%AE%BA-89348",
        "kanji9" to "https://kotobank.jp/word/%E5%87%BA%E7%B4%8D-529013",
        "kanji41" to "https://laws.e-gov.go.jp/law/129AC0000000089#Mp-At_505",
        "kanji44" to "https://kotobank.jp/word/%E6%97%A9%E6%80%A5-510980",
        "kanji46" to "https://kotobank.jp/word/%E5%87%BA%E7%B4%8D-529013",
        "kanji6" to "https://kotobank.jp/word/%E5%AE%8C%E9%81%82-470326",
        "kanji53" to "https://kotobank.jp/word/%E5%AE%8C%E9%81%82-470326",
        "society5" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/2024.htm",
        "society43" to "https://www.e-tax.nta.go.jp/",
        "safety1" to "https://www.fdma.go.jp/mission/enrichment/kyukyumusen_kinkyutuhou/119.html",
        "health8" to "https://www.mhlw.go.jp/seisakunitsuite/bunya/kenkou_iryou/kenkou/nettyuu/nettyuu_taisaku/happen.html",
        "geo2" to "https://www.mlit.go.jp/river/toukei_chousa/kasen/jiten/nihon_kawa/0406_chikuma/0406_chikuma_00.html",
        "geo6" to "https://online.bunka.go.jp/special_content/hlinkD",
        "geo14" to "https://faq.jr-central.co.jp/a46db8eb-bb92-41b8-9530-10360f0102ba",
        "nen1" to "https://www.post.japanpost.jp/question/140.html",
        "shinkoku1" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/2024.htm",
        "society35" to "https://laws.e-gov.go.jp/law/129AC0000000089#Mp-At_1042",
        "seijin2" to "https://laws.e-gov.go.jp/law/129AC0000000089#Mp-At_4",
    )

    private val namedDocuments = mapOf(
        "文化庁「敬語の指針」" to "https://www.bunka.go.jp/seisaku/bunkashingikai/sokai/sokai_6/pdf/keigo_tousin.pdf",
        "日本国憲法" to "https://laws.e-gov.go.jp/law/321CONSTITUTION",
        "道路交通法" to "https://laws.e-gov.go.jp/law/335AC0000000105",
        "道路交通法施行令" to "https://laws.e-gov.go.jp/law/335CO0000000270",
        "国民の祝日に関する法律" to "https://laws.e-gov.go.jp/law/323AC1000000178",
    )

    /** A topic or agency link helps readers find the source without claiming item-level verification. */
    private val referenceSites = mapOf(
        "常用漢字表" to "https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/kanji/joyokanjisakuin/index.html",
        "常用漢字表・辞書類" to "https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/kanji/joyokanjisakuin/index.html",
        "警察庁" to "https://www.npa.go.jp/bureau/traffic/koutsuuannzennjyouhou.html",
        "警察庁 道路標識" to "https://www.npa.go.jp/bureau/traffic/koutsuuannzennjyouhou.html",
        "厚生労働省" to "https://www.mhlw.go.jp/",
        "総務省" to "https://www.soumu.go.jp/",
        "文化庁" to "https://www.bunka.go.jp/",
        "文化庁・国語辞典" to "https://www.bunka.go.jp/seisaku/kokugo_nihongo/kotobanojouhou/search.html",
        "国税庁" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/index2.htm",
        "消防庁" to "https://www.fdma.go.jp/",
        "総務省消防庁" to "https://www.fdma.go.jp/",
        "消費者庁" to "https://www.caa.go.jp/",
        "IPA（情報処理推進機構）" to "https://www.ipa.go.jp/security/",
        "内閣府（防災）" to "https://www.bousai.go.jp/",
        "農林水産省" to "https://www.maff.go.jp/",
        "国土地理院" to "https://www.gsi.go.jp/",
        "国土交通省" to "https://www.mlit.go.jp/",
        "日本年金機構" to "https://www.nenkin.go.jp/",
        "観光庁" to "https://www.mlit.go.jp/kankocho/",
        "気象庁" to "https://www.jma.go.jp/",
        "環境省" to "https://www.env.go.jp/",
        "国立国会図書館レファレンス" to "https://crd.ndl.go.jp/reference/",
        "国立天文台 暦計算室" to "https://eco.mtk.nao.ac.jp/koyomi/",
    )

    fun referenceFor(question: Question): QuestionReference {
        val document = direct[question.id] ?: namedDocuments[question.source]
        if (document != null) return QuestionReference(question.source, document, isSource = true)
        val site = referenceSites[question.source]
        if (site != null) return QuestionReference(question.source, site, isSource = false)
        return QuestionReference("国立国会図書館サーチ", "https://ndlsearch.ndl.go.jp/", isSource = false)
    }
}
