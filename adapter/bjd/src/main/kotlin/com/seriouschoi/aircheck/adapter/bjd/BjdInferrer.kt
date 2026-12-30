package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.core.domain.model.BjdInference

/**
 * 글자 → 법정동 추론 (#229). 앱 이벤트 날씨가 일정의 장소·내용·제목으로 동을 정할 때 쓴다.
 *
 * 규칙은 일부러 단순하게 둔다. 틀리면 앱에서 사용자가 직접 고른다(앱은 추론한 곳의 전체 이름을 보인다).
 * 특정 데이터 모양("역삼1동", "중앙동1가")에 맞춘 처리는 넣지 않는다.
 *
 * 1. 글자를 글자·숫자가 아닌 것(공백, 쉼표, 괄호 등)으로 끊어 토큰으로 만든다
 * 2. 토큰이 동 이름과 같으면 그 동 (DONG). 같은 이름의 동이 여럿이면 시군구·시도도 맞는 것
 * 3. 동이 없고 토큰이 시군구 이름으로 시작하면 그 시군구의 대표 동 (SIGUNGU).
 *    붙여 쓴 글자("부천중동", "강남역")도 잡는다. 오탐("고양이" → 고양시)은 받아들인다
 * 4. 시군구도 없고 토큰이 시도 이름으로 시작하면 그 시도의 대표 동 (SIDO). "서울역" → 서울
 *
 * 시군구·시도는 끝의 단위("구"·"시"·"특별시" 등)를 뗀 이름 하나와 비교한다("강남구" → "강남").
 * 앞부분 일치라 전체 이름("강남구청")도 뗀 이름으로 잡혀서 따로 보지 않는다. 떼고 두 글자보다
 * 짧으면 떼지 않는다("중구"를 "중"으로 보지 않는다). "수원시장안구"처럼 시 아래 구가 붙은 이름만
 * "수원"·"장안" 두 이름과 비교한다.
 *
 * 대표 동은 법정동 코드를 글자 순으로 놓았을 때 첫 동이다. 코드가 숫자라고 가정하지 않는다.
 * 파일 순서가 아니라 코드로 정해서 CSV를 다시 만들어도 같은 글자면 같은 동이 나온다.
 * 좌표가 없는 줄(시도·시군구 줄)은 날씨를 볼 수 없어서 넣지 않는다.
 */
internal object BjdInferrer {

    fun infer(text: String): Pair<BjdData, BjdInference.Level>? {
        val tokens = text.split(NON_WORD).filter { it.isNotEmpty() }.toSet()
        if (tokens.isEmpty()) return null

        val byDong = tokens.flatMap { dongsByName[it].orEmpty() }.sortedBy { it.bjd.code }
        if (byDong.isNotEmpty()) {
            return best(byDong, tokens).bjd to BjdInference.Level.DONG
        }

        val bySigungu = dongs.filter { dong -> dong.sigunguNames.any { tokens.anyStartsWith(it) } }
        if (bySigungu.isNotEmpty()) {
            return best(bySigungu, tokens).bjd to BjdInference.Level.SIGUNGU
        }

        val bySido = dongs.firstOrNull { tokens.anyStartsWith(it.sidoName) }
        return bySido?.let { it.bjd to BjdInference.Level.SIDO }
    }

    /**
     * 후보 중 다른 토큰과 가장 많이 맞는 것(시군구 2점, 시도 1점). 같으면 코드가 작은 것.
     * [candidates]는 코드 순이어야 한다 (maxBy는 같은 점수면 앞의 것을 준다)
     */
    private fun best(candidates: List<Dong>, tokens: Set<String>): Dong =
        candidates.maxBy { dong ->
            val sigungu = if (dong.sigunguNames.any { tokens.anyStartsWith(it) }) 2 else 0
            val sido = if (tokens.anyStartsWith(dong.sidoName)) 1 else 0
            sigungu + sido
        }

    /** 어느 토큰이 [name]으로 시작하는지 */
    private fun Set<String>.anyStartsWith(name: String): Boolean = any { it.startsWith(name) }

    /** 끝의 단위를 뗀 이름. 떼고 두 글자보다 짧으면 그대로 */
    private fun shortName(name: String, suffixes: List<String>): String =
        suffixes.firstOrNull { name.endsWith(it) }
            ?.let { name.removeSuffix(it) }
            ?.takeIf { it.length >= MIN_SHORT_NAME }
            ?: name

    /** 보통은 이름 하나. "수원시장안구"처럼 시 아래 구가 붙은 이름은 "수원"·"장안" 둘 */
    private fun sigunguNames(name: String): Set<String> {
        val parts = CITY_DISTRICT.matchEntire(name)?.groupValues?.drop(1) ?: listOf(name)
        return parts.map { shortName(it, SIGUNGU_SUFFIXES) }.toSet()
    }

    /** 좌표가 있는 읍면동 하나와 비교할 이름들. 추론마다 다시 만들지 않도록 한 번만 만든다 */
    private class Dong(
        val bjd: BjdData,
        val sidoName: String,
        val sigunguNames: Set<String>
    )

    /** 법정동 코드 글자 순 */
    private val dongs: List<Dong> by lazy {
        BjdCsvReader.read()
            .filter { it.dongGroup != null && it.latLng != null }
            .map { bjd ->
                Dong(
                    bjd = bjd,
                    sidoName = shortName(bjd.doGroup.name, SIDO_SUFFIXES),
                    sigunguNames = bjd.guGroup?.let { sigunguNames(it.name) }.orEmpty()
                )
            }
            .sortedBy { it.bjd.code }
    }

    private val dongsByName: Map<String, List<Dong>> by lazy {
        dongs.groupBy { checkNotNull(it.bjd.dongGroup).name }
    }

    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** 시 아래 구 ("수원시장안구", "고양시덕양구") */
    private val CITY_DISTRICT = Regex("^(.+?시)(.+?구)$")

    private const val MIN_SHORT_NAME = 2

    /** 긴 것부터 본다 ("특별자치시"를 "시"보다 먼저) */
    private val SIDO_SUFFIXES = listOf("특별자치시", "특별자치도", "특별시", "광역시", "도")
    private val SIGUNGU_SUFFIXES = listOf("시", "군", "구")
}
