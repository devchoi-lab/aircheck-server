package com.seriouschoi.aircheck.core.domain.exception

/**
 * 글자에서 법정동을 찾지 못했을 때 (#229). 앱은 현재 위치로 대신한다.
 * 일정 내용이 로그에 남지 않도록 메시지에 글자를 넣지 않는다.
 */
class BjdNotInferredException : DataNotFoundException("글자에서 법정동을 찾지 못했습니다")
