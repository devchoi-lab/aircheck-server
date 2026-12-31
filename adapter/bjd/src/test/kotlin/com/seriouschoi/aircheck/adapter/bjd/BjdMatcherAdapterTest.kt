package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.adapter.bjd.TestLocations.FOREIGN_LOCATIONS
import com.seriouschoi.aircheck.adapter.bjd.TestLocations.SEOUL_CITY_HALL_LAT
import com.seriouschoi.aircheck.adapter.bjd.TestLocations.SEOUL_CITY_HALL_LNG
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 실제 법정동 CSV로 확인한다. 법정동 매칭은 외부 시스템이 아닌 순수 계산이라 mock을 쓰지 않는다.
 * 대마도, 평양처럼 경계에 있는 좌표는 계약에 넣지 않는다 (임계값 구현에 묶이기 때문).
 */
class BjdMatcherAdapterTest {

    private val adapter = BjdMatcherAdapter()

    @Test
    fun `한국 안 좌표는, 해당 지역의 법정동을 리턴한다`() {
        val location = adapter.locate(SEOUL_CITY_HALL_LAT, SEOUL_CITY_HALL_LNG)

        assertNotNull(location, "서울시청 좌표에서 법정동을 찾지 못했습니다.")
        assertEquals(SEOUL_DO_CODE, location!!.doCode, "서울시청의 시도 코드가 서울이어야 합니다.")
    }

    @Test
    fun `한국에서 멀리 떨어진 좌표는, 법정동을 찾지 못하고 null을 리턴한다`() {
        val found = FOREIGN_LOCATIONS.filter { (_, p) -> adapter.locate(p.first, p.second) != null }.keys

        assertTrue(
            found.isEmpty(),
            "한국 밖 좌표인데 법정동을 찾았습니다: $found"
        )
    }

    @Test
    fun `search는 dongName이 query와 같은 읍면동을 먼저 리턴한다`() {
        // "역삼동"이 들어간 다른 이름보다 역삼동 자체가 먼저 나와야 한다
        val results = adapter.search("역삼동", 20)

        assertEquals("역삼동", results.firstOrNull()?.dongName, "첫 결과가 역삼동이 아닙니다: $results")
    }

    @Test
    fun `search는 sigunguName으로도 찾아서 그 시군구의 읍면동을 리턴한다`() {
        val results = adapter.search("강남구", 20)

        assertTrue(results.isNotEmpty(), "강남구로 찾은 읍면동이 없습니다.")
        assertTrue(
            results.all { it.sigunguName == "강남구" },
            "강남구가 아닌 읍면동이 섞여 있습니다: ${results.filter { it.sigunguName != "강남구" }}"
        )
    }

    @Test
    fun `search는 limit보다 많이 리턴하지 않는다`() {
        // "동"은 거의 모든 읍면동 이름에 들어 있다
        val results = adapter.search("동", 5)

        assertEquals(5, results.size, "limit 5인데 ${results.size}개를 리턴했습니다.")
    }

    private companion object {
        const val SEOUL_DO_CODE = 1100000000L
    }
}
