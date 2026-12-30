package com.seriouschoi.aircheck.core.domain.exception

/**
 * 법정동 추론 글자가 계약에 맞지 않을 때 (#229). 글자가 없거나, 너무 많거나, 너무 길다.
 * 일정 내용이 로그에 남지 않도록 메시지에 글자를 넣지 않는다.
 */
class InvalidInferTextException(reason: String) :
    InvalidRequestException("법정동 추론 글자가 올바르지 않습니다 ($reason)")
