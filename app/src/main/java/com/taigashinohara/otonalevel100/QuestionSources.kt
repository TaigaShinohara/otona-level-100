package com.taigashinohara.otonalevel100

import java.time.LocalDate

data class QuestionReference(
    val title: String,
    val url: String?,
    val isSource: Boolean,
    val reviewedOn: LocalDate?,
    val priorityReview: Boolean,
) {
    val reviewDueOn: LocalDate? get() = reviewedOn?.plusMonths(if (priorityReview) 6L else 12L)
    fun needsReview(on: LocalDate): Boolean = reviewDueOn?.let { on >= it } ?: true
}

object QuestionSources {
    /** Documents checked against a question, or named explicitly in its original source field. */
    private val direct = mapOf(
        "manner3" to "https://www.pi.jtua.or.jp/aichi/wp-content/uploads/sites/4/2022/03/98083b5d99f66996637b6425e31ed777.pdf#page=4",
        "manner7" to "https://www.niwaka.com/ksm/radio/wedding/guest-manners/on-the-day/20/",
        "manner18" to "https://www.niwaka.com/ksm/radio/wedding/guest-speach/friends/10/",
        "manner20" to "https://www.koekisha.co.jp/chiebukuro/choumon/",
        "manner24" to "https://www.mistore.jp/gifts/choji/funeral_manner",
        "manner32" to "https://www.mistore.jp/moodmarkgift/?p=17980",
        "manner33" to "https://www.mistore.jp/moodmark/temiyage/",
        "manner58" to "https://www.sugita-ace.co.jp/column/2013/entry687.html",
        "kanji1" to "https://kotobank.jp/word/%E6%9C%88%E6%A5%B5-2063148",
        "kanji10" to "https://www.mlit.go.jp/common/001461086.pdf#page=7",
        "kanji31" to "https://kotobank.jp/word/%E9%80%B2%E6%8D%97-538441",
        "kanji49" to "https://kotobank.jp/word/%E8%A8%83%E5%A0%B1-620217",
        "sign37" to "https://www.npa.go.jp/bureau/traffic/anzen/poster/r4jitensya-helmet_leaflet.pdf#page=2",
        "digital3" to "https://www.ipa.go.jp/security/10threats/eid2eo0000005231-att/kaisetsu_2025_kojin.pdf#page=33",
        "safety6" to "https://www.mlit.go.jp/river/risk_communication/about_flood01.html",
        "proverb20" to "https://www.bunka.go.jp/seisaku/kokugo_nihongo/kokugo_shisaku/kotoba_shokudo/pdf/kotoba_1.pdf#page=4",
        "health7" to "https://ganjoho.jp/public/pre_scr/screening/stomach.html",
        "geo19" to "https://www.jreast.co.jp/kippu/03.html",
        "life2" to "https://www.caa.go.jp/policies/policy/local_cooperation/local_consumer_administration/meeting_001/2026/assets/local_cooperation_cms204_260430_14.pdf#page=22",
        "life18" to "https://www.tfd.metro.tokyo.lg.jp/content/000012117.pdf#page=17",
        "biz1" to "https://www.nagoya-cu.ac.jp/media/guidelines_04_mail_2023.pdf#page=4",
        "biz5" to "https://biz.moneyforward.com/invoice/basic/62545/",
        "num13" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shohi/6371.htm",
        "num15" to "https://www.sfkoutori.or.jp/ippansoudanjirei/%E5%BE%92%E6%AD%A9%E6%89%80%E8%A6%81%E6%99%82%E9%96%93%E3%81%AB%E3%81%A4%E3%81%84%E3%81%A6/",
        "econ1" to "https://www.nomura.co.jp/fin-wing/glossary/inflation/index.html",
        "econ2" to "https://www.boj.or.jp/about/education/oshiete/intl/g18.htm",
        "kata8" to "https://kotobank.jp/word/%E3%81%88%E3%81%B3%E3%81%A7%E3%82%93%E3%81%99-3145292",
        "keigo14" to "https://www.mext.go.jp/content/20260721-mxt_syogai01-000046290_2.pdf#page=129",
        "keigo53" to "https://jsite.mhlw.go.jp/kyoto-roudoukyoku/content/contents/002318258.pdf#page=11",
        "keigo55" to "https://www.post.japanpost.jp/enjoy/culture/howto/navi/mame_dear.html",
        "manner9" to "https://www.city.kudamatsu.lg.jp/kyuushoku/kosodate/gakkou/kyuushoku/documents/kyuushokudayorir402.pdf#page=2",
        "kanji22" to "https://kotobank.jp/word/%E4%B8%96%E8%AB%96%E8%AA%BF%E6%9F%BB-87952",
        "kanji33" to "https://kotobank.jp/word/%E6%BC%8F%E6%B4%A9-662475",
        "kanji34" to "https://kotobank.jp/word/%E6%8D%8F%E9%80%A0-576232",
        "kanji40" to "https://kotobank.jp/word/%E8%80%81%E8%88%97-522456",
        "sign44" to "https://www.npa.go.jp/koutsuu/menkyo20/leafret2.pdf#page=4",
        "society1" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/gensen/2502.htm",
        "society4" to "https://www.nta.go.jp/publication/pamph/koho/kurashi/html/02_1.htm",
        "society13" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/sozoku/4152.htm",
        "society19" to "https://www.boj.or.jp/note_tfjgs/note/outline/",
        "society26" to "https://www.hellowork.mhlw.go.jp/insurance/insurance_basicbenefit.html",
        "society27" to "https://www.hellowork.mhlw.go.jp/enterprise/laborlaw.html",
        "society30" to "https://myna.go.jp/html/moving_oss_procedure_list.html",
        "society33" to "https://www.no-trouble.caa.go.jp/what/doortodoorsales/index.html",
        "society34" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/sozoku/4158.htm",
        "society48" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/inshi/7105.htm",
        "society51" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/koyou_roudou/roudoukijun/roudouzikan/index.html",
        "food1" to "https://www.caa.go.jp/policies/policy/food_labeling/food_labeling_act/assets/food_labeling_cms201_260401_30.pdf#page=33",
        "food2" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/kenkou_iryou/shokuhin/syokuchu/01_00008.html",
        "food9" to "https://www.caa.go.jp/policies/policy/food_labeling/meeting_materials/assets/food_labeling_cms206_20231201_01.pdf#page=5",
        "food12" to "https://www.mhlw.go.jp/content/11135000/000708827.pdf#page=28",
        "food14" to "https://www.maff.go.jp/j/seisan/tokusan/cha/attach/pdf/tea_life-1.pdf#page=1",
        "law2" to "https://www.no-trouble.caa.go.jp/qa/advertising.html",
        "law8" to "https://www.mlit.go.jp/jutakukentiku/house/teishaku/111215-4.htm",
        "law13" to "https://www.check-roudou.mhlw.go.jp/qa/roudousya/kaiko/q4.html",
        "law14" to "https://www.post.japanpost.jp/question/75.html",
        "law16" to "https://www.caa.go.jp/policies/policy/representation/fair_labeling/stealth_marketing/",
        "law20" to "https://www.caa.go.jp/policies/policy/local_cooperation/local_consumer_administration/hotline/",
        "econ7" to "https://www.fsa.go.jp/policy/payoff/",
        "sci1" to "https://www.jma.go.jp/jma/kishou/know/faq/faq4.html",
        "sci14" to "https://www.jma.go.jp/jma/kishou/know/faq/faq27.html",
        "sci15" to "https://www.jma.go.jp/jma/kishou/know/bosai/kishojoho_senjoukousuitai.html",
        "health18" to "https://www.mhlw.go.jp/topics/bukyoku/iyaku/d_health/dl/2013_panf.pdf#page=4",
        "life5" to "https://www.nite.go.jp/data/000155484.pdf#page=4",
        "life11" to "https://www.env.go.jp/guide/info/ecojin/eye/20230301.html",
        "biz12" to "https://www.invoice-kohyo.nta.go.jp/about-toroku/",
        "biz15" to "https://www.nta.go.jp/law/joho-zeikaishaku/sonota/jirei/pdf/0024005-113_r603.pdf#page=34",
        "seijin4" to "https://www.moj.go.jp/MINJI/minji07_00238",
        "safety16" to "https://www.gov-online.go.jp/tokusyu/bousai/preparation.html",
        "sci17" to "https://www.jma.go.jp/jma/press/2604/30a/happyo_kijun_20260430_2.pdf",
        "sign16" to "https://www.npa.go.jp/bureau/traffic/insyu/info.html",
        "sign51" to "https://www.cgr.mlit.go.jp/okakoku/faq/road_detail_id_3.html",
        "society31" to "https://www.mofa.go.jp/Mofaj/toko/passport/pass_4.html",
        "society12" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shohi/6102.htm",
        "society20" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/1155.htm",
        "society24" to "https://www.nenkin.go.jp/service/jukyu/seido/roureinenkin/kuriage-kurisage/20140421-01.html",
        "health12" to "https://www.mhlw.go.jp/stf/newpage_38541.html",
        "biz17" to "https://www.jftc.go.jp/toriteki/toriteki_qa.html",
        "shinkoku2" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/1120.htm",
        "shinkoku3" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/1900.htm",
        "society9" to "https://www.hellowork.mhlw.go.jp/insurance/insurance_guide.html",
        "kanji52" to "https://kotobank.jp/word/%E6%83%9C%E6%95%97-547386",
        "sign32" to "https://www.npa.go.jp/bureau/traffic/20241113kyousoku.pdf#page=66",
        "sign40" to "https://www.hkd.mlit.go.jp/ks/douro_keikaku/qgmend0000002lj3.html",
        "oseibo1" to "https://business.mistore.jp/magazine/article/4566",
        "oseibo2" to "https://www.mistore.jp/miguide/manner/season/index02.html",
        "health1" to "https://www.mhlw.go.jp/content/12002000/001700435.pdf",
        "health2" to "https://www.mhlw.go.jp/bunya/iryou/kouhatu-iyaku/dl/02_120713.pdf",
        "health3" to "https://kakarikata.mhlw.go.jp/kakaritsuke/motou.html",
        "health5" to "https://kennet.mhlw.go.jp/information/information/policy/metabolic.html",
        "health9" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/0000187997.html",
        "health10" to "https://www.mhlw.go.jp/content/10800000/001243398.pdf",
        "health16" to "https://www.mhlw.go.jp/content/10904750/001222160.pdf",
        "safety14" to "https://www.fdma.go.jp/publication/hakusho/r5/report7/68438.html",
        "safety2" to "https://www.npa.go.jp/goiken_index.html",
        "safety3" to "https://www.fdma.go.jp/mission/enrichment/appropriate/appropriate007.html",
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
        "society10" to "https://www.city.yokohama.lg.jp/kurashi/koseki-zei-hoken/zeikin/y-shizei/kojin-shiminzei-kenminzei/kojin-shiminzei-shosai/kojin.html",
        "society23" to "https://www.nenkin.go.jp/service/jukyu/seido/roureinenkin/kuriage-kurisage/20140421-02.html",
        "society53" to "https://www.mhlw.go.jp/stf/newpage_21917.html",
        "law17" to "https://www.courts.go.jp/saiban/syurui/syurui_kazi/kazi_06_13/index.html",
        "biz16" to "https://www.jftc.go.jp/file/flpamph.pdf",
        "shinkoku4" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/2030.htm",
        "health6" to "https://www.jpnsh.jp/data/jsh2019_gen.pdf",
        "food3" to "https://www.mhlw.go.jp/content/11130500/000365043.pdf",
        "food8" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/kenkou_iryou/shokuhin/syokuchu/01_00006.html",
        "life3" to "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/kenkou_iryou/shokuhin/syokuchu/01_00008.html",
        "sign43" to "https://www.mlit.go.jp/road/sign/sign/douro/ichiran.pdf",
    ) + buildMap {
        fun source(url: String, vararg ids: String) = ids.forEach { put(it, url) }
        source("https://www.kikkoman.co.jp/homecook/basic/measure/tools.html",
            "num1", "num2", "num3", "num4")
        source("https://www.skr.mlit.go.jp/road/hyousiki/h_annai/roadsign/files/dourohyousikiichiran.pdf",
            "sign1", "sign6", "sign23")
        source("https://www.umk.co.jp/udoki/20210417.html",
            "manner4", "manner12", "manner54")
        source("https://www.bunka.go.jp/seisaku/kokugo_nihongo/kokugo_shisaku/hinto/pdf/94222601_03.pdf#page=2",
            "keigo2", "keigo13", "keigo60", "manner60")
        source("https://www.mistore.jp/miguide/manner/chouji/index01.html",
            "manner2", "manner25", "manner39", "manner43")
        source("https://www.gltjp.com/ja/article/item/10055/",
            "manner5", "manner49")
        source("https://www.mistore.jp/gifts/knowledge/goshugi",
            "manner15", "manner21", "manner22")
        source("https://www.maff.go.jp/j/heya/sodan/1911/01.html",
            "manner47", "manner51", "manner52")
        source("https://www.nenkin.go.jp/tokusetsu/tekiyokakudai_kojin.files/seidoannai_merit.pdf#page=1",
            "society8", "society50")
        source("https://www.nta.go.jp/taxes/shiraberu/taxanswer/hotei/7411.htm",
            "society44")
        source("https://www.nite.go.jp/data/000152838.pdf#page=3",
            "life4", "life8")
        source("https://www.caa.go.jp/policies/policy/representation/household_goods/guide/wash_02.html",
            "life9", "life17")
        source("https://www.ipa.go.jp/security/10threats/omgdg50000008fi8-att/setsumei_2026_kojin.pdf#page=7",
            "digital1", "digital2")
        source("https://www.npa.go.jp/bureau/cyber/countermeasures/phishing.html",
            "digital4", "digital5", "digital6")
    }

    private val namedDocuments = mapOf(
        "文化庁「敬語の指針」" to "https://www.bunka.go.jp/seisaku/bunkashingikai/sokai/sokai_6/pdf/keigo_tousin.pdf",
        "日本国憲法" to "https://laws.e-gov.go.jp/law/321CONSTITUTION",
        "道路交通法" to "https://laws.e-gov.go.jp/law/335AC0000000105",
        "道路交通法施行令" to "https://laws.e-gov.go.jp/law/335CO0000000270",
        "国民の祝日に関する法律" to "https://laws.e-gov.go.jp/law/323AC1000000178",
        "民法" to "https://laws.e-gov.go.jp/law/129AC0000000089",
        "計量法" to "https://laws.e-gov.go.jp/law/404AC0000000051",
        "消費者契約法" to "https://laws.e-gov.go.jp/law/412AC0000000061",
        "特定商取引法" to "https://laws.e-gov.go.jp/law/351AC0000000057",
        "借地借家法" to "https://laws.e-gov.go.jp/law/403AC0000000090",
        "労働基準法" to "https://laws.e-gov.go.jp/law/322AC0000000049",
    )

    /** Only topical resources here. No generic search or agency home pages. */
    private val referenceSites = mapOf(
        "東京電力パワーグリッド" to "https://pgservice1.tepco.co.jp/2024/06/04/earth-leakage-breaker/",
        "常用漢字表" to "https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/kanji/joyokanjisakuin/index.html",
        "常用漢字表・辞書類" to "https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/kanji/joyokanjisakuin/index.html",
        "警察庁" to "https://www.npa.go.jp/bureau/traffic/koutsuuannzennjyouhou.html",
        "警察庁 道路標識" to "https://www.npa.go.jp/bureau/traffic/koutsuuannzennjyouhou.html",
        "国税庁" to "https://www.nta.go.jp/taxes/shiraberu/taxanswer/index2.htm",
        "IPA（情報処理推進機構）" to "https://www.ipa.go.jp/security/",
        "国立天文台 暦計算室" to "https://eco.mtk.nao.ac.jp/koyomi/",
        "総務省・憲法" to "https://laws.e-gov.go.jp/law/321CONSTITUTION",
        "総務省・公職選挙法" to "https://www.soumu.go.jp/senkyo/",
        "外務省" to "https://www.mofa.go.jp/mofaj/toko/passport/",
    )

    // Dates record comparison of the scored answer with a specific passage.
    private data class Review(val title: String, val url: String, val date: LocalDate)

    private val reviews = buildMap<String, Review> {
        var date = LocalDate.of(2026, 12, 27)
        fun record(title: String, url: String, vararg ids: String) {
            for (id in ids) check(put(id, Review(title, url, date)) == null) { id }
        }
        fun traffic(page: Int, vararg ids: String) = record(
            "警察庁「交通の方法に関する教則」p.$page",
            "https://www.npa.go.jp/bureau/traffic/20261106kyousoku.pdf#page=$page", *ids
        )
        traffic(45, "sign33")
        traffic(46, "sign58")
        traffic(54, "sign30")
        traffic(57, "sign31", "sign53")
        traffic(58, "sign27", "sign28", "sign29")
        traffic(59, "sign26")
        traffic(72, "sign35", "sign56")
        traffic(75, "sign34")
        traffic(77, "sign59")
        traffic(97, "sign49")
        traffic(98, "sign48")
        traffic(100, "sign41")
        traffic(102, "sign42")
        traffic(103, "sign7", "sign22")
        traffic(109, "sign21")
        traffic(112, "sign50")
        traffic(114, "sign24", "sign25")
        traffic(124, "sign4")
        traffic(126, "sign47")
        traffic(127, "sign46")
        traffic(128, "sign45", "sign52")

        fun law(id: String, title: String, code: String, article: String) = record(
            "$title 第${article.replace("_", "条の")}${if ('_' in article) "" else "条"}",
            "https://laws.e-gov.go.jp/law/$code#Mp-At_$article", id
        )
        law("sign14", "道路交通法施行令", "335CO0000000270", "33_7")
        law("society3", "日本国憲法", "321CONSTITUTION", "45")
        law("society14", "公職選挙法", "325AC1000000100", "9")
        law("society15", "公職選挙法", "325AC1000000100", "10")
        law("society22", "高齢者の医療の確保に関する法律", "357AC0000000080", "50")
        law("society25", "介護保険法", "409AC0000000123", "9")
        law("society28", "育児・介護休業法", "403AC0000000076", "5")
        law("society41", "国民健康保険法", "333AC0000000192", "76")
        law("society46", "地方税法", "325AC0000000226", "359")
        law("society47", "地方税法", "325AC0000000226", "155")
        law("society52", "労働基準法", "322AC0000000049", "37")
        law("society54", "労働基準法", "322AC0000000049", "65")
        law("society55", "国民健康保険法", "333AC0000000192", "58")
        law("society56", "児童手当法", "346AC0000000073", "7")
        law("society57", "介護保険法", "409AC0000000123", "41")
        law("law12", "民法", "129AC0000000089", "968")
        law("digital10", "著作権法", "345AC0000000048", "63")
        record("日本年金機構「老齢年金」",
            "https://www.nenkin.go.jp/service/jukyu/seido/roureinenkin/jukyu-yoken/20150401-01.html", "society2")
        record("国税庁「ふるさと納税」",
            "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/1155.htm", "society6")
        record("日本年金機構「国民年金に加入するための手続き」",
            "https://www.nenkin.go.jp/service/kokunen/kanyu/20140710-04.html", "society21")
        record("国税庁「消費税および地方消費税の税率」",
            "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shohi/6303.htm", "society39")
        record("厚生労働省「生活保護制度」",
            "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/hukushi_kaigo/seikatsuhogo/seikatuhogo/index.html", "society58")
        record("厚生労働省「子ども医療電話相談事業」",
            "https://www.mhlw.go.jp/topics/2006/10/tp1010-3.html", "health4")
        record("気象庁「気温、湿度」",
            "https://www.jma.go.jp/jma/kishou/know/yougo_hp/kion.html", "sci2", "sci3", "sci4", "sci18")
        record("気象庁「台風の大きさと強さ」",
            "https://www.jma.go.jp/jma/kishou/know/typhoon/1-3.html", "sci8")
        record("気象庁「雨の強さと降り方」",
            "https://www.jma.go.jp/jma/kishou/know/yougo_hp/amehyo.html", "sci16")
        record("気象庁「時に関する用語」",
            "https://www.jma.go.jp/jma/kishou/know/yougo_hp/toki.html", "sci20")
        record("消費者庁「洗濯表示」",
            "https://www.caa.go.jp/policies/policy/representation/household_goods/guide/wash_02.html", "life1", "life6", "life14")
        record("総務省統計局「消費者物価指数」",
            "https://www.stat.go.jp/data/cpi/", "econ8")
        record("金融庁「NISAを知る」",
            "https://www.fsa.go.jp/policy/nisa2/know/index.html", "econ13")
        record("金融庁「資産形成の基本」",
            "https://www.fsa.go.jp/policy/nisa2/knowledge/basic/index.html", "econ20")

        // 必修を1問ずつ、答えの根拠になる一文と照合した日。
        date = LocalDate.of(2026, 12, 28)
        law("sign12", "道路交通法", "335AC0000000105", "33")
        law("law1", "民法", "129AC0000000089", "522")
        law("law3", "民法", "129AC0000000089", "622_2")
        law("law4", "民法", "129AC0000000089", "454")
        record("警察庁「交通の方法に関する教則」付表",
            "https://www.npa.go.jp/bureau/traffic/20261106kyousoku.pdf", "sign3", "sign5")
        record("SOMPOダイレクト「道路標識の種類と意味」",
            "https://www.sompo-direct.co.jp/otona/oshiete/car/road-sign.html", "sign60")
        record("マネーフォワード「年末調整と医療費控除」",
            "https://biz.moneyforward.com/payroll/basic/year-end-tax-adjustment-medical-deduction", "society40")
        record("国民生活センター「画面共有はしない」",
            "https://www.kokusen.go.jp/news/data/n-20251118_1.html", "digital13")
        record("文化庁「敬語の指針」",
            "https://www.bunka.go.jp/seisaku/bunkashingikai/sokai/sokai_6/pdf/keigo_tousin.pdf",
            "keigo1", "keigo3", "keigo4", "keigo7", "keigo9", "keigo18",
            "keigo19", "keigo23", "keigo51")
        record("文化庁「ねぎらいの言葉」",
            "https://www.bunka.go.jp/seisaku/kokugo_nihongo/kokugo_shisaku/hinto/pdf/94222601_03.pdf#page=2",
            "keigo2")
        record("文部科学省",
            "https://www.mext.go.jp/content/20260721-mxt_syogai01-000046290_2.pdf#page=129",
            "keigo14")
        record("楽天カード「ご自愛ください」の意味と使い方",
            "https://www.rakuten-card.co.jp/minna-money/topic/article_2304_00046/",
            "keigo15")
        record("京都労働局",
            "https://jsite.mhlw.go.jp/kyoto-roudoukyoku/content/contents/002318258.pdf#page=11",
            "keigo53")
        record("日本郵便",
            "https://www.post.japanpost.jp/enjoy/culture/howto/navi/mame_dear.html",
            "keigo55")
        record("三越伊勢丹",
            "https://www.mistore.jp/miguide/manner/chouji/index01.html",
            "manner2", "manner25")
        record("日本電信電話ユーザ協会「ビジネスマナーの基本」",
            "https://www.pi.jtua.or.jp/aichi/wp-content/uploads/sites/4/2022/03/98083b5d99f66996637b6425e31ed777.pdf#page=4",
            "manner3")
        record("結婚スタイルマガジン「結婚式の服装」",
            "https://www.niwaka.com/ksm/radio/wedding/guest-manners/on-the-day/20/",
            "manner7")
        record("テレビ宮崎「新社会人必見！マナー講座」",
            "https://www.umk.co.jp/udoki/20210417.html",
            "manner12", "manner54")
        record("三越伊勢丹「祝儀・不祝儀の正しいマナーガイド」",
            "https://www.mistore.jp/gifts/knowledge/goshugi",
            "manner15")
        record("結婚スタイルマガジン「結婚式祝辞」",
            "https://www.niwaka.com/ksm/radio/wedding/guest-speach/friends/10/",
            "manner18")
        record("公益社「弔問のマナー」",
            "https://www.koekisha.co.jp/chiebukuro/choumon/",
            "manner20")
        record("三越伊勢丹",
            "https://www.mistore.jp/gifts/knowledge/goshugi",
            "manner21", "manner22")
        record("三越伊勢丹「お通夜・お葬式のマナーガイド」",
            "https://www.mistore.jp/gifts/choji/funeral_manner",
            "manner24")
        record("三越伊勢丹「手土産のマナー」",
            "https://www.mistore.jp/moodmarkgift/?p=17980",
            "manner32")
        record("杉田エース「玄関で靴を脱ぐ時のマナー」",
            "https://www.sugita-ace.co.jp/column/2013/entry687.html",
            "manner58")
        record("コトバンク「月極」",
            "https://kotobank.jp/word/%E6%9C%88%E6%A5%B5-2063148",
            "kanji1")
        record("デジタル大辞泉「早急」",
            "https://kotobank.jp/word/%E6%97%A9%E6%80%A5-510980",
            "kanji3")
        record("デジタル大辞泉「相殺」",
            "https://kotobank.jp/word/%E7%9B%B8%E6%AE%BA-89348",
            "kanji5")
        record("国土交通省「押印等の趣旨や定義等」",
            "https://www.mlit.go.jp/common/001461086.pdf#page=7",
            "kanji10")
        record("コトバンク「進捗」",
            "https://kotobank.jp/word/%E9%80%B2%E6%8D%97-538441",
            "kanji31")
        record("コトバンク",
            "https://kotobank.jp/word/%E8%80%81%E8%88%97-522456",
            "kanji40")
        record("コトバンク「訃報」",
            "https://kotobank.jp/word/%E8%A8%83%E5%A0%B1-620217",
            "kanji49")
        record("警察庁「横断歩道は歩行者優先です」",
            "https://www.npa.go.jp/bureau/traffic/oudanhodou/info.html",
            "sign19")
        record("警察庁「自転車安全利用五則」",
            "https://www.npa.go.jp/bureau/traffic/anzen/poster/r4jitensya-helmet_leaflet.pdf#page=2",
            "sign37")
        record("警察庁「生活道路の法定速度」",
            "https://www.npa.go.jp/bureau/traffic/seikatsudouro/seikatsudoro.html",
            "sign55")
        record("国税庁",
            "https://www.nta.go.jp/taxes/shiraberu/taxanswer/gensen/2502.htm",
            "society1")
        record("国税庁",
            "https://www.nta.go.jp/publication/pamph/koho/kurashi/html/02_1.htm",
            "society4")
        record("国税庁「確定申告を忘れたとき」",
            "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/2024.htm",
            "society5")
        record("日本年金機構",
            "https://www.nenkin.go.jp/tokusetsu/tekiyokakudai_kojin.files/seidoannai_merit.pdf#page=1",
            "society8")
        record("厚生労働省・ハローワーク",
            "https://www.hellowork.mhlw.go.jp/insurance/insurance_guide.html",
            "society9")
        record("国税庁「給与所得の源泉徴収票」の書き方",
            "https://www.nta.go.jp/taxes/tetsuzuki/shinsei/annai/hotei/pdf/r08/kisai_chousho01.pdf",
            "society11")
        record("厚生労働省",
            "https://www.hellowork.mhlw.go.jp/enterprise/laborlaw.html",
            "society27")
        record("マイナポータル",
            "https://myna.go.jp/html/moving_oss_procedure_list.html",
            "society30")
        record("厚生労働省",
            "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/koyou_roudou/roudoukijun/roudouzikan/index.html",
            "society51")
        record("IPA「情報セキュリティ10大脅威2026 個人編ハンドブック」",
            "https://www.ipa.go.jp/security/10threats/omgdg50000008fi8-att/setsumei_2026_kojin.pdf#page=7",
            "digital1", "digital2")
        record("IPA「情報セキュリティ10大脅威」個人編",
            "https://www.ipa.go.jp/security/10threats/eid2eo0000005231-att/kaisetsu_2025_kojin.pdf#page=33",
            "digital3")
        record("警察庁「フィッシング対策」",
            "https://www.npa.go.jp/bureau/cyber/countermeasures/phishing.html",
            "digital5", "digital6")
        record("IPA「ワンクリック請求の手口と対処」",
            "https://www.ipa.go.jp/security/anshin/attention/2022/mgdayori20220706.html",
            "digital11")
        record("消防庁「119番緊急通報」",
            "https://www.fdma.go.jp/mission/enrichment/kyukyumusen_kinkyutuhou/119.html",
            "safety1")
        record("消防庁「救急安心センター事業」",
            "https://www.fdma.go.jp/mission/enrichment/appropriate/appropriate007.html",
            "safety3")
        record("国土交通省「水災害リスク」",
            "https://www.mlit.go.jp/river/risk_communication/about_flood01.html",
            "safety6")
        record("農林水産省「災害時のために、備えていますか？」",
            "https://www.maff.go.jp/j/syokuiku/plan/4_plan/togo/html/part8.html",
            "safety7")
        record("消防庁「防災に関する質問」",
            "https://www.fdma.go.jp/about/question/cat3/",
            "safety8")
        record("気象庁「津波から身を守るために」",
            "https://www.jma.go.jp/jma/kishou/know/jishin/tsunami_bosai/",
            "safety10")
        record("国土交通省「道路の冠水対策」",
            "https://www.mlit.go.jp/road/road_fr4_000208.html",
            "safety11")
        record("消防庁「応急手当WEB講習 AED」",
            "https://www.fdma.go.jp/relocation/kyukyukikaku/oukyu/05kobetsu/01/05_01_20.html",
            "safety13")
        record("防災庁「避難情報と居住者等がとるべき行動等」",
            "https://www.bousai.go.jp/oukyu/hinanjouhou/r3_hinanjouhou_guideline/pdf/hinan_guideline_3.pdf",
            "safety20")
        record("消費者庁「食品期限表示の設定のためのガイドライン」",
            "https://www.caa.go.jp/policies/policy/food_labeling/food_labeling_act/assets/food_labeling_cms201_260401_30.pdf#page=33",
            "food1")
        record("厚生労働省",
            "https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/kenkou_iryou/shokuhin/syokuchu/01_00008.html",
            "food2")
        record("全国焼肉協会「焼肉店向け衛生管理のための手引書」",
            "https://www.mhlw.go.jp/content/11135000/000708827.pdf#page=28",
            "food12")
        record("文化庁「役不足」",
            "https://www.bunka.go.jp/seisaku/kokugo_nihongo/kokugo_shisaku/kotoba_shokudo/pdf/kotoba_1.pdf#page=4",
            "proverb20")
        record("厚生労働省「お薬手帳について」",
            "https://www.mhlw.go.jp/content/12002000/001700435.pdf",
            "health1")
        record("国立がん研究センター「胃がん検診について」",
            "https://ganjoho.jp/public/pre_scr/screening/stomach.html",
            "health7")
        record("厚生労働省「熱中症が疑われる人を見かけたら」",
            "https://www.mhlw.go.jp/seisakunitsuite/bunya/kenkou_iryou/kenkou/nettyuu/nettyuu_taisaku/happen.html",
            "health8")
        record("厚生労働省「こころの相談の窓口について」",
            "https://www.mhlw.go.jp/kokoro/youth/consultation/window/index.html",
            "health17")
        record("厚生労働省・日本薬剤師会「薬の知識」",
            "https://www.mhlw.go.jp/topics/bukyoku/iyaku/d_health/dl/2013_panf.pdf#page=4",
            "health18")
        record("厚生労働省「紹介状なしの受診と特別の料金」",
            "https://www.mhlw.go.jp/content/12400000/000963828.pdf",
            "health20")
        record("JR東日本「きっぷの組合せ」",
            "https://www.jreast.co.jp/kippu/03.html",
            "geo19")
        record("国民生活センター「塩素系洗浄剤」",
            "https://www.caa.go.jp/policies/policy/local_cooperation/local_consumer_administration/meeting_001/2026/assets/local_cooperation_cms204_260430_14.pdf#page=22",
            "life2")
        record("NITE「配線器具の火災事故」",
            "https://www.nite.go.jp/data/000152838.pdf#page=3",
            "life8")
        record("環境省「リチウム蓄電池火災防止」",
            "https://www.env.go.jp/guide/info/ecojin/eye/20230301.html",
            "life11")
        record("東京消防庁「火災事例」",
            "https://www.tfd.metro.tokyo.lg.jp/content/000012117.pdf#page=17",
            "life18")
        record("国土交通省「原状回復ガイドラインの参考資料」",
            "https://www.mlit.go.jp/jutakukentiku/house/content/001611293.pdf",
            "life20")
        record("消費者庁「通信販売広告Q＆A」",
            "https://www.no-trouble.caa.go.jp/qa/advertising.html",
            "law2")
        record("消費者庁「一方的に送り付けられた商品」",
            "https://www.caa.go.jp/policies/policy/consumer_transaction/amendment/2021/notice/index.html",
            "law5")
        record("消費者庁",
            "https://www.caa.go.jp/policies/policy/local_cooperation/local_consumer_administration/hotline/",
            "law20")
        record("気象庁「天気予報・天気図について」",
            "https://www.jma.go.jp/jma/kishou/know/faq/faq4.html",
            "sci1")
        record("名古屋市立大学「システムガイド」",
            "https://www.nagoya-cu.ac.jp/media/guidelines_04_mail_2023.pdf#page=4",
            "biz1")
        record("ライフハッカー「ミスをしたときの報告」",
            "https://www.lifehacker.jp/article/2503-business-manners-newemployee-recovering-from-mistakes/",
            "biz4")
        record("マネーフォワード「注文書の支払条件」",
            "https://biz.moneyforward.com/invoice/basic/62545/",
            "biz5")
        record("国税庁「端数計算」",
            "https://www.nta.go.jp/taxes/shiraberu/taxanswer/shohi/6371.htm",
            "num13")
        record("首都圏不動産公正取引協議会「徒歩所要時間について」",
            "https://www.sfkoutori.or.jp/ippansoudanjirei/%E5%BE%92%E6%AD%A9%E6%89%80%E8%A6%81%E6%99%82%E9%96%93%E3%81%AB%E3%81%A4%E3%81%84%E3%81%A6/",
            "num15")
        record("野村證券「インフレ」",
            "https://www.nomura.co.jp/fin-wing/glossary/inflation/index.html",
            "econ1")
        record("日本銀行「円高、円安とは何ですか？」",
            "https://www.boj.or.jp/about/education/oshiete/intl/g18.htm",
            "econ2")
        record("金融庁「預金保険制度」",
            "https://www.fsa.go.jp/policy/payoff/",
            "econ7")
        record("コトバンク「エビデンス」",
            "https://kotobank.jp/word/%E3%81%88%E3%81%B3%E3%81%A7%E3%82%93%E3%81%99-3145292",
            "kata8")
    }

    internal val reviewedIds: Set<String> get() = reviews.keys

    private val priorityCategories = setOf(
        "社会・お金", "契約・法律", "標識・交通", "健康・医療", "防災・安全",
        "経済・ニュース", "デジタル・ネット", "生活の科学・天気", "食べ物・グルメ",
        "仕事・ビジネス", "暮らし・家事", "地理・旅",
    )

    fun referenceFor(question: Question): QuestionReference {
        val review = reviews[question.id]
        val document = review?.url ?: direct[question.id] ?: namedDocuments[question.source]
        return QuestionReference(
            title = review?.title ?: question.source,
            url = document ?: referenceSites[question.source],
            isSource = document != null,
            reviewedOn = review?.date,
            priorityReview = question.category in priorityCategories || question.id == "num13",
        )
    }
}
