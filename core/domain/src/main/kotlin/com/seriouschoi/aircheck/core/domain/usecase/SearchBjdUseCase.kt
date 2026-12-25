package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.exception.InvalidSearchQueryException
import com.seriouschoi.aircheck.core.domain.model.BjdArea
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import jakarta.inject.Inject
import jakarta.inject.Named

/**
 * 법정동 검색. 앱의 위치 추가 화면이 입력 중 자동완성에 쓴다 (#216).
 *
 * Android·iOS 앱이 같은 법정동 코드를 쓰도록, 법정동 데이터와 검색은 서버에만 둔다.
 */
@Named
class SearchBjdUseCase @Inject constructor(
    private val bjdPort: BjdPort
) {
    /**
     * 검색어 앞뒤 공백을 지우고 찾는다. 결과는 [MAX_RESULTS]개까지.
     *
     * 검색어가 비었거나 [MAX_QUERY_LENGTH]자보다 길면 [InvalidSearchQueryException]으로 실패한다.
     */
    fun execute(query: String): Result<List<BjdArea>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_QUERY_LENGTH) {
            return Result.failure(InvalidSearchQueryException(query))
        }
        return Result.success(bjdPort.search(trimmed, MAX_RESULTS))
    }

    companion object {
        /** 가장 긴 전체 이름(시도+시군구+읍면동)도 30자를 넘지 않는다 */
        const val MAX_QUERY_LENGTH = 30

        /** 자동완성 목록 한 화면 분량 */
        const val MAX_RESULTS = 20
    }
}
