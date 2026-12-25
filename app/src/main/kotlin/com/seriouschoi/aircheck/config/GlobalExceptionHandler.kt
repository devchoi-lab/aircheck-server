package com.seriouschoi.aircheck.config

import com.seriouschoi.aircheck.core.domain.exception.DataNotFoundException
import com.seriouschoi.aircheck.core.domain.exception.InvalidRequestException
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

/**
 * 컨트롤러 밖으로 나온 예외를 HTTP 응답으로 바꾼다 (#219).
 *
 * 응답은 RFC 9457 형식인 [ProblemDetail] (`type`, `title`, `status`, `detail`, `instance`)이다.
 * - 스프링 MVC 예외(파라미터 누락, 없는 경로, 틀린 메서드 등)는 [ResponseEntityExceptionHandler]가
 *   맞는 상태 코드로 바꾼다. 여기서는 로그만 남긴다.
 * - 우리 예외와 그 밖의 예외는 아래 핸들러가 맡는다.
 * - 예외 메시지에는 좌표나 키 같은 내부 정보가 있을 수 있어, 응답에는 고정 문구만 쓰고 메시지는 로그에 남긴다.
 *
 * 필터에서 막힌 요청(App Check 등)은 컨트롤러에 오지 않아 여기를 거치지 않는다.
 */
@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {

    private val log = LoggerFactory.getLogger(javaClass)

    /** 스프링 MVC 예외 응답. 상태 코드와 본문은 스프링에 맡기고 로그만 남긴다 */
    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest
    ): ResponseEntity<Any>? {
        val uri = request.getDescription(false).removePrefix("uri=")
        if (statusCode.is5xxServerError) log.error("${statusCode.value()} on $uri", ex)
        else log.warn("${statusCode.value()} on $uri: ${ex.message}")

        // ResponseStatusException의 reason은 우리가 쓴 문구라 내부 정보가 있을 수 있어 응답에서 뺀다.
        // 스프링은 이 예외의 body를 null로 넘기고 예외 안의 ProblemDetail을 쓰므로 그쪽을 고친다.
        if (ex is ResponseStatusException) ex.body.detail = null
        return super.handleExceptionInternal(ex, body, headers, statusCode, request)
    }

    @ExceptionHandler(DataNotFoundException::class)
    fun handleDataNotFound(
        e: DataNotFoundException,
        request: HttpServletRequest
    ): ProblemDetail {
        val where = "${request.method} ${request.requestURI}"
        log.warn("${e.javaClass.simpleName} on $where: ${e.message}")
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "요청한 데이터를 찾을 수 없습니다.")
    }

    /** [InvalidRequestException]을 상속한 예외는 400으로 응답한다 */
    @ExceptionHandler(InvalidRequestException::class)
    fun handleInvalidRequest(
        e: InvalidRequestException,
        request: HttpServletRequest
    ): ProblemDetail {
        val where = "${request.method} ${request.requestURI}"
        log.warn("${e.javaClass.simpleName} on $where: ${e.message}")
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다.")
    }

    /** 위에서 처리하지 못한 예외. 예상 못 한 에러라 500으로 응답한다 */
    @ExceptionHandler(Exception::class)
    fun handleException(e: Exception, request: HttpServletRequest): ProblemDetail {
        log.error("Unhandled exception on ${request.method} ${request.requestURI}", e)
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."
        )
    }
}
