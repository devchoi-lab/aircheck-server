package com.seriouschoi.aircheck.util.geo

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NearestTest {

    private val seoul = LatLng(37.5665, 126.9780)

    // 서울에서 경도 0.9도는 약 79km, 위도 0.8도는 약 89km다.
    // 도 단위 차이로만 비교하면 북쪽(0.8)이 더 가깝게 나온다.
    private val east = LatLng(seoul.lat, seoul.lng + 0.9)
    private val north = LatLng(seoul.lat + 0.8, seoul.lng)

    @Test
    fun `nearestTo는 km로 더 가까운 좌표를 리턴한다`() {
        val nearest = listOf(north, east).nearestTo(seoul) { it }

        val km = "동쪽 ${seoul.distanceKmTo(east)}km, 북쪽 ${seoul.distanceKmTo(north)}km"
        assertEquals(east, nearest, km)
    }

    @Test
    fun `sortedByDistanceTo는 km로 가까운 순서로 리턴한다`() {
        val sorted = listOf(north, east).sortedByDistanceTo(seoul) { it }

        assertEquals(listOf(east, north), sorted)
    }

    @Test
    fun `distanceKmTo는 서울시청과 부산시청 사이를 약 325km로 리턴한다`() {
        val busan = LatLng(35.1796, 129.0756)

        val km = seoul.distanceKmTo(busan)

        assertTrue(km in 320.0..330.0, "서울-부산 거리가 ${km}km입니다.")
    }
}
