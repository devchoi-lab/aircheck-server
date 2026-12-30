package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.core.domain.model.BjdInference.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 글자 → 법정동 추론 계약 (#229). 실제 법정동 CSV로 확인한다 */
class BjdInferrerTest {

    private val adapter = BjdMatcherAdapter()

    @Test
    fun `동 이름이 있으면 그 동이고, 같은 이름의 동이 여럿이면 시군구가 맞는 동이다`() {
        val yeoksam = adapter.infer("강남 역삼동 스타벅스")
        val bucheon = adapter.infer("부천 중동 회의")

        assertEquals("역삼동" to Level.DONG, yeoksam?.let { it.area.dongName to it.level })
        assertEquals("중동", bucheon?.area?.dongName)
        assertTrue(bucheon?.area?.sigunguName?.startsWith("부천") == true, "$bucheon")
    }

    @Test
    fun `붙여 쓴 글자는 시군구 이름으로 시작하면 그 시군구의 대표 동이다`() {
        val inference = adapter.infer("부천중동")

        assertEquals(Level.SIGUNGU, inference?.level)
        assertEquals(BUCHEON_FIRST_DONG, inference?.area?.code)
    }

    @Test
    fun `시군구·시도까지만 맞으면 그 안에서 법정동 코드가 가장 작은 대표 동이다`() {
        val sigungu = adapter.infer("수원 출장")
        val sido = adapter.infer("서울(본사) 회의")

        assertEquals(Level.SIGUNGU, sigungu?.level)
        assertEquals(SUWON_FIRST_DONG, sigungu?.area?.code)
        assertEquals(Level.SIDO, sido?.level)
        assertEquals(SEOUL_FIRST_DONG, sido?.area?.code)
    }

    @Test
    fun `지역 이름이 없으면 null이다`() {
        assertNull(adapter.infer("팀 회식 7시"))
    }

    private companion object {
        /** 수원시 아래 동 중 코드가 가장 작은 동 (장안구 파장동) */
        val SUWON_FIRST_DONG: String = firstDongCode {
            it.guGroup?.name?.startsWith("수원시") == true
        }

        /** 부천시 아래 동 중 코드가 가장 작은 동 */
        val BUCHEON_FIRST_DONG: String = firstDongCode {
            it.guGroup?.name?.startsWith("부천시") == true
        }

        /** 서울 동 중 코드가 가장 작은 동 (종로구 청운동) */
        val SEOUL_FIRST_DONG: String = firstDongCode { it.doGroup.name == "서울특별시" }

        fun firstDongCode(filter: (BjdData) -> Boolean): String =
            BjdCsvReader.read()
                .filter { it.dongGroup != null && it.latLng != null && filter(it) }
                .minBy { it.code.toLong() }
                .code
    }
}
