package com.ketabjoo.app.api

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** تجزیه‌ی پاسخ‌های سامانه — با شکل واقعی JSONها (نمونه‌های `_recon`) */
class SamanplApiParsingTest {

    @Test
    fun gridRows_mapsResultRow_andStripsCreatorPrefix() {
        val data = JSONArray(
            """[{"resultType":"shahr","RecordNumber":3018923,"MaterialID":1,"Titles":" بینوایان ",
                "Creators":"اثر ویکتور هوگو","publishercname":" تهران:  امیرکبیر,  1349","translators":" مستعان حسینقلی"}]"""
        )

        val rows = SamanplApi.gridRows(data)

        assertEquals(1, rows.size)
        val row = rows[0]
        assertEquals(3018923L, row.recordNumber)
        assertEquals(1, row.materialId)
        assertEquals("بینوایان", row.title)
        assertEquals("ویکتور هوگو", row.creators)
        assertEquals("تهران:  امیرکبیر,  1349", row.publisher)
        assertEquals("مستعان حسینقلی", row.translators)
    }

    @Test
    fun gridRows_treatsJsonNullAsEmptyInsteadOfTheWordNull() {
        val data = JSONArray("""[{"RecordNumber":7,"MaterialID":1,"Titles":"کتاب","Creators":null,"publishercname":null,"translators":null}]""")

        val row = SamanplApi.gridRows(data).single()

        assertEquals("", row.creators)
        assertEquals("", row.publisher)
        assertEquals("", row.translators)
    }

    @Test
    fun gridRows_dropsTheNoDataSentinelRow() {
        val data = JSONArray("""[{"onvanAsli":"NoData","Titles":"","RecordNumber":0}]""")

        assertTrue(SamanplApi.gridRows(data).isEmpty())
    }

    @Test
    fun detailsRows_skipsFieldsThatAreJsonNull() {
        val o = JSONArray(
            """[{"Creator":"اثر ویکتور هوگو","Nasher":"امیرکبیر","MahalNashr":"تهران","Title":"بینوایان",
                "TitleE":null,"Translator":null,"shabak":"۹۶۴۰۰۰۴۱۸۹، ۹۷۸۹۶۴۰۰۰۴۱۹۷","Yaddasht":"یادداشت عنوان",
                "mozoe":"داستان‌های   فرانسه"}]"""
        ).getJSONObject(0)

        val rows = SamanplApi.detailsRows(o)
        val byLabel = rows.toMap()

        val labels = rows.map { it.first }
        assertTrue(!labels.contains("عنوان اصلی لاتین"))
        assertTrue(!labels.contains("مترجم"))
        assertEquals("تهران: امیرکبیر", byLabel["مشخصات نشر"])
        assertEquals("داستان‌های فرانسه", byLabel["موضوع"])
        assertEquals("اثر ویکتور هوگو", byLabel["پدیدآور"])
    }

    @Test
    fun copyOf_classifiesStatusWithMissingCodesTakingPrecedence() {
        fun copy(vaziat: Int, amanat: Boolean) = SamanplApi.copyOf(
            JSONObject("""{"VaziatNoskhe":$vaziat,"EjazeAmanat":$amanat,"SectionName":"پایگاه اصلی",
                "RadeAsliD":"۸۴۳","RadeFareiD":"۸","ShomareKaterD":"ب۸۵۹ه","ShomareNoskhe":1}""")
        )

        assertEquals("ok", copy(7, true).statusKind)
        assertEquals("ref", copy(7, false).statusKind)
        assertEquals("gone", copy(2, true).statusKind)
        assertEquals("gone", copy(23, false).statusKind)
        assertEquals("ref", copy(-1, false).statusKind)
    }

    @Test
    fun copyOf_readsShelfAndReservePermission() {
        fun copy(reserve: Boolean?, shelf: String?) = SamanplApi.copyOf(
            JSONObject("""{"VaziatNoskhe":7,"EjazeAmanat":true,"SectionName":"پایگاه اصلی","ShelfNumber":$shelf,"EjazeReserv":$reserve}""")
        )

        assertTrue(copy(true, "\"۳\"").reservable)
        assertEquals("۳", copy(true, "\"۳\"").shelf)
        assertTrue(!copy(null, null).reservable)   // JSON null هرگز true نیست
        assertEquals("", copy(null, null).shelf)
    }

    @Test
    fun detailsChips_keepsMaterialPublisherYearAndFirstIsbnOnly() {
        val o = JSONArray(
            """[{"matName":"کتاب","Nasher":"امیرکبیر","MahalNashr":"تهران","saleNashr":"۱۳۴۹",
                "shabak":"۹۶۴۰۰۰۴۱۸۹، ۹۷۸۹۶۴۰۰۰۴۱۹۷، ۹۷۸۹۶۴۰۰۰۴۲۰۳","TitleE":null}]"""
        ).getJSONObject(0)

        assertEquals(listOf("کتاب", "امیرکبیر", "۱۳۴۹", "شابک ۹۶۴۰۰۰۴۱۸۹"), SamanplApi.detailsChips(o))
        assertTrue(SamanplApi.detailsChips(JSONObject()).isEmpty())
    }

    @Test
    fun copyOf_joinsPrimaryAndSecondaryCallNumbers_andKeepsJsonNullEmpty() {
        val copy = SamanplApi.copyOf(
            JSONObject("""{"VaziatNoskhe":7,"EjazeAmanat":true,"SectionName":"پایگاه اصلی",
                "RadeAsliD":"۸۴۳","RadeFareiD":null,"Barcode":null,"ShomareJeldNoskhe":""}""")
        )

        assertEquals("۸۴۳", copy.rade)
        assertEquals("", copy.barcode)
        assertEquals("", copy.volume)
    }
}
