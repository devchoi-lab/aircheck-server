package com.seriouschoi.aircheck.core.domain.exception

/** 법정동 검색어가 비었거나 너무 길 때. 조용히 빈 목록을 주지 않고 실패한다 */
class InvalidSearchQueryException(
    val query: String
) : InvalidRequestException("법정동 검색어가 올바르지 않습니다 (query='$query')")
