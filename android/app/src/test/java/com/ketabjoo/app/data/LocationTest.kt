package com.ketabjoo.app.data

import com.ketabjoo.app.model.ALL
import com.ketabjoo.app.model.DropdownItem
import com.ketabjoo.app.model.Filters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** تشخیص مکان از اینترنت: نام استان → استانِ فهرست سامانه، و قانون خودکار / دستی */
class LocationTest {

    /** نام استان‌ها همان‌طور که در فهرست سامانه می‌آید (با پیشوند «استان») */
    private val provinceNames = listOf(
        "آذربایجان شرقی", "آذربایجان غربی", "اردبیل", "اصفهان", "البرز", "ایلام", "بوشهر", "تهران",
        "چهارمحال و بختیاری", "خراسان جنوبی", "خراسان رضوی", "خراسان شمالی", "خوزستان", "زنجان", "سمنان",
        "سیستان و بلوچستان", "فارس", "قزوین", "قم", "کردستان", "کرمان", "کرمانشاه", "کهگیلویه و بویراحمد",
        "گلستان", "گیلان", "لرستان", "مازندران", "مرکزی", "هرمزگان", "همدان", "یزد"
    )

    /** نام‌هایی که سرویس‌های تشخیص مکان معمولاً برمی‌گردانند */
    private val englishNames = listOf(
        "East Azerbaijan", "West Azerbaijan", "Ardabil", "Isfahan", "Alborz", "Ilam", "Bushehr", "Tehran",
        "Chahar Mahall and Bakhtiari", "South Khorasan", "Razavi Khorasan", "North Khorasan", "Khuzestan",
        "Zanjan", "Semnan", "Sistan and Baluchestan", "Fars", "Qazvin", "Qom", "Kurdistan", "Kerman",
        "Kermanshah", "Kohgiluyeh and Boyer-Ahmad", "Golestan", "Gilan", "Lorestan", "Mazandaran", "Markazi",
        "Hormozgan", "Hamadan", "Yazd"
    )

    private val ostans = listOf(DropdownItem(ALL, "همه استان ها"), DropdownItem("10033", "استان پایگاه تخصصی کتابخانه های عمومی")) +
        provinceNames.mapIndexed { i, name -> DropdownItem((10001 + i).toString(), "استان $name") }

    @Test
    fun everyProvince_isFoundFromTheNameTheServicesReturn() {
        assertEquals(31, englishNames.size)
        englishNames.zip(provinceNames).forEach { (english, persian) ->
            val found = findProvince(provinceByName("$english Province")!!, ostans)
            assertEquals("استان $persian", found?.name)
        }
    }

    @Test
    fun provinceName_survivesAlternateSpellingsAndDiacritics() {
        fun persian(name: String) = provinceByName(name)

        assertEquals("آذربایجان غربی", persian("Āz̄arbāyjān-e Gharbī"))
        assertEquals("چهارمحال و بختیاری", persian("Chahār Maḥāl va Bakhtīārī"))
        assertEquals("سیستان و بلوچستان", persian("Sistan & Baluchestan"))
        assertEquals("خراسان رضوی", persian("Khorasan"))
        assertEquals("قم", persian("Ostan-e Qom"))
        assertEquals("خوزستان", persian("Khoozestan Province"))
        assertEquals("کرمانشاه", persian("Kermanshah"))
        assertEquals("کرمانشاه", persian("کرمانشاه"))          // خودِ نام فارسی
        assertEquals("قم", persian("استان قم"))                 // با پیشوند سامانه
        assertEquals("کرمان", persian("استان كرمان"))           // ك عربی
        assertEquals("تهران", persian("  Province of  TEHRAN "))
        assertEquals("لرستان", persian("Lorestān"))
    }

    @Test
    fun provinceName_isNullWhenUnknown() {
        assertNull(provinceByName(""))
        assertNull(provinceByName("   "))
        assertNull(provinceByName(null))
        assertNull(provinceByName("Atlantis"))
        assertNull(provinceByName("پایگاه تخصصی کتابخانه های عمومی"))
    }

    @Test
    fun entriesThatAreNotProvinces_areNeverDetected() {
        assertNull(provinceByName("همه استان ها"))
        assertNull(provinceByName("پایگاه تخصصی کتابخانه های عمومی"))
        assertNull(provinceByName("نا مشخص"))
        assertEquals("10022", findProvince("کرمانشاه", ostans)?.id)
    }

    @Test
    fun provinceFromIp_refusesAnythingOutsideIran() {
        val abroad = IpPlace("US", "Tehran", "Tehran")
        assertNull(provinceFromIp(abroad))

        val iran = IpPlace("ir", "Qom Province", "Qom")
        assertEquals("قم", provinceFromIp(iran))

        // کشوری گزارش نشده: مانع تشخیص نیست
        assertEquals("قم", provinceFromIp(IpPlace("", "Qom Province", "Qom")))
        assertEquals("قم", provinceFromIp(IpPlace(null, "Qom Province", "Qom")))
    }

    @Test
    fun provinceFromIp_fallsBackToTheCityWhenTheRegionIsUnknown() {
        assertEquals("اصفهان", provinceFromIp(IpPlace("IR", "Some District", "Isfahan")))
        assertNull(provinceFromIp(IpPlace("IR", "Some District", "Nowhere")))
    }

    @Test
    fun ipWhoResponse_isParsed() {
        assertEquals(IpPlace("IR", "Qom Province", "Qom"), parseIpWho("""{"success":true,"country_code":"IR","region":"Qom Province","city":"Qom"}"""))
        assertNull(parseIpWho("""{"success":false,"message":"Too Many Requests"}"""))
        assertNull(parseIpWho("not json"))
        assertNull(parseIpWho(""))
    }

    @Test
    fun ipApiResponse_isParsed() {
        assertEquals(
            IpPlace("IR", "Tehran Province", "Tehran"),
            parseIpApi("""{"status":"success","countryCode":"IR","regionName":"Tehran Province","city":"Tehran"}""")
        )
        assertNull(parseIpApi("""{"status":"fail","message":"private range"}"""))
        assertNull(parseIpApi("<html>"))
    }

    @Test
    fun plan_neverTouchesAManualLocation() {
        val manual = LocationState(LocationMode.Manual)
        assertEquals(LocationPlan.Keep, planLocation(manual, "10031", Filters()))
        assertEquals(LocationPlan.Keep, planLocation(manual, null, Filters(ostan = "10002")))
    }

    @Test
    fun plan_keepsEverythingWhenNothingWasDetected() {
        val current = Filters(ostan = "10031")
        assertEquals(LocationPlan.Keep, planLocation(LocationState(), null, current))
    }

    @Test
    fun plan_switchesProvinceWhenTheUserTravelled() {
        val state = LocationState(confirmed = "10002")
        val plan = planLocation(state, detected = "10031", current = Filters(ostan = "10002", city = "11002", lang = "17"))

        assertEquals(LocationPlan.Apply("10031"), plan)
        // شهر و کتابخانه‌ی استان قبلی دیگر معنا ندارند؛ بقیه‌ی فیلترها دست‌نخورده می‌مانند
        val applied = Filters(ostan = "10002", city = "11002", lang = "17").copy(ostan = "10031", city = ALL, lib = ALL)
        assertEquals("17", applied.lang)
        assertEquals(ALL, applied.city)
    }

    @Test
    fun plan_asksUntilTheUserConfirms_andThenStaysQuiet() {
        val current = Filters(ostan = "10031")

        assertEquals(LocationPlan.Ask, planLocation(LocationState(), "10031", current))
        assertEquals(LocationPlan.Keep, planLocation(LocationState(confirmed = "10031"), "10031", current))
    }

    @Test
    fun aUserWhoChoseAPlaceInAnOlderVersion_startsInManualMode() {
        assertEquals(LocationState(), initialLocationState(null))
        assertEquals(LocationState(), initialLocationState(Filters()))
        assertEquals(LocationState(LocationMode.Manual), initialLocationState(Filters(ostan = "10031")))
        assertEquals(LocationState(LocationMode.Manual), initialLocationState(Filters(ostan = "10031", city = "11284")))
    }

    @Test
    fun location_roundTripsThroughJson() {
        val manual = LocationState(LocationMode.Manual, confirmed = "10031")
        assertEquals(manual, locationFromJson(manual.toJson().toString()))

        val auto = LocationState(confirmed = "10002")
        assertEquals(auto, locationFromJson(auto.toJson().toString()))
        assertEquals(LocationState(), locationFromJson(LocationState().toJson().toString()))
    }

    @Test
    fun locationJson_isTolerant() {
        assertNull(locationFromJson(null))
        assertNull(locationFromJson(""))
        assertNull(locationFromJson("{broken"))
        // حالت ناشناخته و مقدار تهیِ JSON هر دو به پیش‌فرض می‌روند
        assertEquals(LocationState(), locationFromJson("""{"mode":"whatever","confirmed":null}"""))
    }

    @Test
    fun chipLabel_isShort() {
        val provinces = listOf(DropdownItem(ALL, "همه استان ها"), DropdownItem("10031", "استان قم"))
        val cities = listOf(DropdownItem(ALL, "همه شهرها"), DropdownItem("11284", "قم"))
        assertEquals("کل کشور", scopeChipLabel(Filters(), provinces, cities))
        assertEquals("استان قم", scopeChipLabel(Filters(ostan = "10031"), provinces, cities))
        assertNotNull(scopeChipLabel(Filters(ostan = "10031"), provinces, cities))
    }

    @Test
    fun filtersWithAProvince_alwaysShowTheDot() {
        assertTrue(hasCustomFilters(Filters(ostan = "10031")))
        assertFalse(hasCustomFilters(Filters()))
    }
}
