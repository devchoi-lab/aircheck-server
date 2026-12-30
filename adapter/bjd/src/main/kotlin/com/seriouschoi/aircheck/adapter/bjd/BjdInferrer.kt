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
 * 이름은 끝의 단위("구"·"시"·"특별시" 등)를 뗀 것도 본다("강남구"·"강남"). 떼고 두 글자보다
 * 짧으면 떼지 않는다("중구"를 "중"으로 보지 않는다). "수원시장안구"처럼 시 아래 구가 붙은 이름은
 * "수원시"·"장안구"로도 본다.
 *
 * 대표 동은 법정동 코드가 가장 작은 동이다. 파일 순서가 아니라 코드로 정해서 CSV를 다시 만들어도
 * 같은 글자면 같은 동이 나온다. 좌표가 없는 줄(시도·시군구 줄)은 날씨를 볼 수 없어서 넣지 않는다.
 */
internal object BjdInferrer {

    fun infer(text: String): Pair<BjdData, BjdInference.Level>? {
        val tokens = text.split(NON_WORD).filter { it.isNotEmpty() }.toSet()
        if (tokens.isEmpty()) return null

        val byDong = tokens.flatMap { dongsByName[it].orEmpty() }.sortedBy { it.code }
        if (byDong.isNotEmpty()) {
            return best(byDong, tokens).bjd to BjdInference.Level.DONG
        }

        val bySigungu = dongs.filter { it.sigunguAliases.anyStarts(tokens) }
        if (bySigungu.isNotEmpty()) {
            return best(bySigungu, tokens).bjd to BjdInference.Level.SIGUNGU
        }

        val bySido = dongs.firstOrNull { it.sidoAliases.anyStarts(tokens) }
        return bySido?.let { it.bjd to BjdInference.Level.SIDO }
    }

    /**
     * 후보 중 다른 토큰과 가장 많이 맞는 것(시군구 2점, 시도 1점). 같으면 코드가 작은 것.
     * [candidates]는 코드 순이어야 한다 (maxBy는 같은 점수면 앞의 것을 준다)
     */
    private fun best(candidates: List<Dong>, tokens: Set<String>): Dong =
        candidates.maxBy { dong ->
            val sigungu = if (dong.sigunguAliases.anyStarts(tokens)) 2 else 0
            val sido = if (dong.sidoAliases.anyStarts(tokens)) 1 else 0
            sigungu + sido
        }

    /** 어느 토큰이 이 이름들 중 하나로 시작하는지 */
    private fun Set<String>.anyStarts(tokens: Set<String>): Boolean =
        any { name -> tokens.any { it.startsWith(name) } }

    /** 이름과, 끝의 단위를 뗀 이름. 떼고 두 글자보다 짧으면 뗀 이름은 없다 */
    private fun withShortName(name: String, suffixes: List<String>): Set<String> {
        val short = suffixes.firstOrNull { name.endsWith(it) }
            ?.let { name.removeSuffix(it) }
            ?.takeIf { it.length >= MIN_SHORT_NAME }
        return setOfNotNull(name, short)
    }

    private fun sigunguAliases(name: String): Set<String> {
        val parts = CITY_DISTRICT.matchEntire(name)?.groupValues?.drop(1).orEmpty()
        return (listOf(name) + parts).flatMap { withShortName(it, SIGUNGU_SUFFIXES) }.toSet()
    }

    /** 좌표가 있는 읍면동 하나와 비교할 이름들. 추론마다 다시 만들지 않도록 한 번만 만든다 */
    private class Dong(
        val bjd: BjdData,
        val code: Long,
        val sidoAliases: Set<String>,
        val sigunguAliases: Set<String>
    )

    /** 법정동 코드 순 */
    private val dongs: List<Dong> by lazy {
        BjdCsvReader.read()
            .filter { it.dongGroup != null && it.latLng != null }
            .map { bjd ->
                Dong(
                    bjd = bjd,
                    code = bjd.code.toLong(),
                    sidoAliases = withShortName(bjd.doGroup.name, SIDO_SUFFIXES),
                    sigunguAliases = bjd.guGroup?.let { sigunguAliases(it.name) }.orEmpty()
                )
            }
            .sortedBy { it.code }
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
