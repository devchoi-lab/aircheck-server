package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.core.domain.model.BjdInference

/**
 * 글자 → 법정동 추론 (#229). 앱 이벤트 날씨가 일정의 장소·내용·제목으로 동을 정할 때 쓴다.
 *
 * 1. 글자를 글자·숫자가 아닌 것(공백, 쉼표, 괄호 등)으로 끊어 토큰으로 만든다
 * 2. 토큰이 동 이름과 같으면 그 동 (DONG). "역삼1동"처럼 행정동 번호가 붙어도 "역삼동"으로 본다.
 *    "중앙동"은 "중앙동1가"처럼 뒤에 "N가"가 붙은 동도 후보로 본다 (부산 중구에는 "중앙동"이 없다).
 *    후보가 여럿이면 시군구·시도도 맞는 것, 그다음 이름이 그대로 같은 것, 그다음 코드가 작은 것
 * 3. 동이 없고 토큰이 시군구 이름과 맞으면 그 시군구의 대표 동 (SIGUNGU).
 *    "강남구"·"강남", "수원시장안구"의 "수원시"·"수원"·"장안구"·"장안"도 맞는 것으로 본다
 * 4. 시군구도 없고 토큰이 시도 이름과 맞으면 그 시도의 대표 동 (SIDO). "서울특별시"·"서울"
 *
 * 대표 동은 법정동 코드가 가장 작은 동이다. 파일 순서가 아니라 코드로 정해서 CSV를 다시 만들어도
 * 같은 글자면 같은 동이 나온다. 좌표가 없는 줄(시도·시군구 줄)은 날씨를 볼 수 없어서 넣지 않는다.
 *
 * 이름을 줄인 말은 끝의 "구"·"시"·"특별시" 같은 단위만 뗀다. 두 글자보다 짧아지면 떼지 않는다
 * ("중구"를 "중"으로 보지 않는다). "충남"처럼 앞 글자를 딴 줄임말은 아직 모른다.
 */
internal object BjdInferrer {

    fun infer(text: String): Pair<BjdData, BjdInference.Level>? {
        val tokens = text.split(NON_WORD).filter { it.isNotEmpty() }.toSet()
        if (tokens.isEmpty()) return null

        val dongNames = tokens.flatMap { dongNameVariants(it) }.toSet()
        val exact = dongNames.flatMap { dongsByName[it].orEmpty() }.toSet()
        val withGa = dongNames.flatMap { dongsByBaseName[it].orEmpty() }
        val byDong = (exact + withGa).sortedBy { it.code }
        if (byDong.isNotEmpty()) {
            return best(byDong, tokens) { it in exact }.bjd to BjdInference.Level.DONG
        }

        val bySigungu = dongs.filter { dong -> dong.sigunguAliases.any { it in tokens } }
        if (bySigungu.isNotEmpty()) {
            return best(bySigungu, tokens).bjd to BjdInference.Level.SIGUNGU
        }

        val bySido = dongs.firstOrNull { dong -> dong.sidoAliases.any { it in tokens } }
        return bySido?.let { it.bjd to BjdInference.Level.SIDO }
    }

    /**
     * 후보 중 다른 토큰(시군구 4점, 시도 2점)과 가장 많이 맞는 것. 같으면 [preferred](1점)인 것,
     * 그래도 같으면 코드가 작은 것. [candidates]는 코드 순이어야 한다 (maxBy는 같으면 앞의 것을 준다)
     */
    private fun best(
        candidates: List<Dong>,
        tokens: Set<String>,
        preferred: (Dong) -> Boolean = { false }
    ): Dong =
        candidates.maxBy { dong ->
            val sigungu = if (dong.sigunguAliases.any { it in tokens }) 4 else 0
            val sido = if (dong.sidoAliases.any { it in tokens }) 2 else 0
            val exact = if (preferred(dong)) 1 else 0
            sigungu + sido + exact
        }

    /** 토큰 그대로, 그리고 행정동 번호를 뗀 이름 ("역삼1동" → "역삼동") */
    private fun dongNameVariants(token: String): List<String> =
        listOfNotNull(token, ADMIN_DONG.matchEntire(token)?.let { "${it.groupValues[1]}동" })

    /** 이름과, 끝의 단위를 뗀 줄임말. 떼고 두 글자보다 짧으면 줄임말은 없다 */
    private fun withShortName(name: String, suffixes: List<String>): Set<String> {
        val short = suffixes.firstOrNull { name.endsWith(it) }
            ?.let { name.removeSuffix(it) }
            ?.takeIf { it.length >= MIN_SHORT_NAME }
        return setOfNotNull(name, short)
    }

    private fun sigunguAliases(name: String): Set<String> {
        // "수원시장안구"처럼 시 아래 구가 붙은 이름은 "수원시"와 "장안구"로도 본다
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

    /** "중앙동1가" → "중앙동"처럼 뒤의 "N가"를 뗀 이름으로 묶는다. "N가"가 없는 동은 넣지 않는다 */
    private val dongsByBaseName: Map<String, List<Dong>> by lazy {
        dongs.mapNotNull { dong ->
            val name = checkNotNull(dong.bjd.dongGroup).name
            GA_DONG.matchEntire(name)?.let { it.groupValues[1] to dong }
        }.groupBy({ it.first }, { it.second })
    }

    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** 행정동 번호가 붙은 동 이름 ("역삼1동", "신당5동") */
    private val ADMIN_DONG = Regex("^(.+?)\\d+동$")

    /** 시 아래 구 ("수원시장안구", "고양시덕양구") */
    private val CITY_DISTRICT = Regex("^(.+?시)(.+?구)$")

    /** 앞부분이 "동"으로 끝나고 뒤에 "N가"가 붙은 동 이름 ("중앙동1가"). "종로3가"는 아니다 */
    private val GA_DONG = Regex("^(.+동)\\d+가$")

    private const val MIN_SHORT_NAME = 2

    /** 긴 것부터 본다 ("특별자치시"를 "시"보다 먼저) */
    private val SIDO_SUFFIXES = listOf("특별자치시", "특별자치도", "특별시", "광역시", "도")
    private val SIGUNGU_SUFFIXES = listOf("시", "군", "구")
}
