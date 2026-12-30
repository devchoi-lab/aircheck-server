package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.exception.BjdNotInferredException
import com.seriouschoi.aircheck.core.domain.exception.InvalidInferTextException
import com.seriouschoi.aircheck.core.domain.model.BjdInference
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import jakarta.inject.Inject
import jakarta.inject.Named

/**
 * 글자로 법정동을 추론한다. 앱 이벤트 날씨가 일정의 장소를 정할 때 쓴다 (#229).
 *
 * - 추론 규칙은 서버에만 둔다. Android·iOS가 같은 규칙으로 같은 동을 얻는다
 * - 앱은 일정의 장소·내용·제목을 그 순서로 한 번에 보낸다. 앞의 글자에서 찾으면 뒤는 보지 않는다
 */
@Named
class InferBjdUseCase @Inject constructor(
    private val bjdPort: BjdPort
) {
    /**
     * [texts]를 앞에서부터 하나씩 추론해, 처음 찾은 것을 준다. 빈 글자는 건너뛴다.
     *
     * - 글자가 없거나(모두 빈 글자 포함), [MAX_TEXTS]개보다 많거나,
     *   [MAX_TEXT_LENGTH]자보다 긴 글자가 있으면 [InvalidInferTextException]으로 실패한다
     * - 어느 글자에서도 못 찾으면 [BjdNotInferredException]으로 실패한다
     */
    fun execute(texts: List<String>): Result<BjdInference> {
        if (texts.size > MAX_TEXTS) {
            return Result.failure(InvalidInferTextException("글자 ${texts.size}개, 최대 $MAX_TEXTS"))
        }
        if (texts.any { it.length > MAX_TEXT_LENGTH }) {
            return Result.failure(InvalidInferTextException("최대 ${MAX_TEXT_LENGTH}자"))
        }
        val candidates = texts.filter { it.isNotBlank() }
        if (candidates.isEmpty()) {
            return Result.failure(InvalidInferTextException("빈 글자뿐"))
        }
        val inference = candidates.firstNotNullOfOrNull { bjdPort.infer(it) }
            ?: return Result.failure(BjdNotInferredException())
        return Result.success(inference)
    }

    companion object {
        /** 장소·내용·제목 */
        const val MAX_TEXTS = 3

        /** 일정 내용이 길어도 이 정도면 충분하다. 앱이 넘는 부분을 잘라서 보낸다 */
        const val MAX_TEXT_LENGTH = 2000
    }
}
