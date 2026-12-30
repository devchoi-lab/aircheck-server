package com.seriouschoi.aircheck.core.domain

import com.seriouschoi.aircheck.core.domain.exception.BjdNotInferredException
import com.seriouschoi.aircheck.core.domain.exception.InvalidInferTextException
import com.seriouschoi.aircheck.core.domain.model.BjdArea
import com.seriouschoi.aircheck.core.domain.model.BjdInference
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.usecase.InferBjdUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 법정동 추론 API 계약 (#229). 추론 규칙 자체는 BjdInferrerTest가 본다 */
class InferBjdUseCaseTest {

    private val bjdPort = mockk<BjdPort>()
    private val useCase = InferBjdUseCase(bjdPort)

    @Test
    fun `앞의 글자부터 보고 처음 찾은 것을 주고, 빈 글자는 건너뛴다`() {
        every { bjdPort.infer("팀 회식") } returns null
        every { bjdPort.infer("역삼동") } returns INFERENCE

        val result = useCase.execute(listOf("", "팀 회식", "역삼동")).getOrThrow()

        assertEquals(INFERENCE, result)
        verify(exactly = 0) { bjdPort.infer("") }
    }

    @Test
    fun `어느 글자에서도 못 찾으면 BjdNotInferredException으로 실패한다`() {
        every { bjdPort.infer(any()) } returns null

        assertTrue(useCase.execute(listOf("팀 회식")).exceptionOrNull() is BjdNotInferredException)
    }

    @Test
    fun `글자가 없거나 많거나 길면 추론하지 않고 InvalidInferTextException으로 실패한다`() {
        val tooLong = "가".repeat(InferBjdUseCase.MAX_TEXT_LENGTH + 1)
        val requests = listOf(
            emptyList(),
            listOf(" "),
            List(InferBjdUseCase.MAX_TEXTS + 1) { "역삼동" },
            listOf(tooLong)
        )

        requests.forEach { texts ->
            assertTrue(useCase.execute(texts).exceptionOrNull() is InvalidInferTextException)
        }
        verify(exactly = 0) { bjdPort.infer(any()) }
    }

    private companion object {
        val INFERENCE = BjdInference(
            area = BjdArea(
                code = "1168010100", doName = "서울특별시", sigunguName = "강남구",
                dongName = "역삼동", lat = 37.49, lng = 127.03
            ),
            level = BjdInference.Level.DONG
        )
    }
}
