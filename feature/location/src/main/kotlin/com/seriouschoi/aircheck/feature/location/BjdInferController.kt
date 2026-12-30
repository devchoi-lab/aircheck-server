package com.seriouschoi.aircheck.feature.location

import com.seriouschoi.aircheck.core.domain.model.BjdInference
import com.seriouschoi.aircheck.core.domain.usecase.InferBjdUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 글자로 법정동 추론 (#229).
 *
 * 일정의 장소·내용·제목은 사용자 개인 정보라 주소(쿼리)에 넣지 않고 본문으로 받는다.
 * 주소는 서버·프록시 접근 로그에 남는다.
 */
@Tag(name = "Location", description = "위치 API")
@RestController
@RequestMapping("/api/v1")
class BjdInferController(
    private val inferBjdUseCase: InferBjdUseCase
) {
    @Operation(
        summary = "글자로 법정동 추론",
        description = "글자에서 법정동 하나를 추론합니다. 앱의 이벤트 날씨가 일정의 장소를 정할 때 씁니다. " +
            "texts를 앞에서부터 보고 처음 찾은 것을 줍니다 (장소, 내용, 제목 순으로 보냅니다). " +
            "동까지 맞으면 그 동, 시군구·시도까지만 맞으면 법정동 코드 글자 순으로 첫 대표 동이며 " +
            "level로 어디까지 맞았는지 알려 줍니다."
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "추론 성공",
                content = [Content(schema = Schema(implementation = BjdInference::class))]
            ),
            ApiResponse(
                responseCode = "400",
                description = "글자가 없거나 ${InferBjdUseCase.MAX_TEXTS}개보다 많거나 " +
                    "${InferBjdUseCase.MAX_TEXT_LENGTH}자보다 김"
            ),
            ApiResponse(responseCode = "404", description = "어느 글자에서도 법정동을 찾지 못함")
        ]
    )
    @PostMapping("/bjd/infer")
    fun infer(@RequestBody request: BjdInferRequest): ResponseEntity<BjdInference> =
        ResponseEntity.ok(inferBjdUseCase.execute(request.texts).getOrThrow())
}

/**
 * @param texts 추론할 글자. 앞의 것부터 본다 (예: ["서울 강남구 역삼동 스타벅스", "", "팀 회식"])
 */
data class BjdInferRequest(
    val texts: List<String>
)
