package com.seriouschoi.aircheck.core.domain

import com.seriouschoi.aircheck.core.domain.exception.InvalidSearchQueryException
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.usecase.SearchBjdUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SearchBjdUseCaseTest {

    @Test
    fun `query가 공백뿐이면, BjdPort를 부르지 않고 InvalidSearchQueryException으로 실패한다`() {
        val bjdPort = mockk<BjdPort>()
        every { bjdPort.search(any(), any()) } returns emptyList()

        val result = SearchBjdUseCase(bjdPort).execute("   ")

        verify(exactly = 0) { bjdPort.search(any(), any()) }
        assertTrue(
            result.exceptionOrNull() is InvalidSearchQueryException,
            "공백 검색어는 InvalidSearchQueryException으로 실패해야 하는데, ${result}를 리턴했습니다."
        )
    }
}
