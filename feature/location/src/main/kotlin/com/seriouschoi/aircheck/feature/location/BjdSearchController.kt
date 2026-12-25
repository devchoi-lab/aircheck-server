package com.seriouschoi.aircheck.feature.location

import com.seriouschoi.aircheck.core.domain.model.BjdArea
import com.seriouschoi.aircheck.core.domain.usecase.SearchBjdUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Location", description = "위치 API")
@RestController
@RequestMapping("/api/v1")
class BjdSearchController(
    private val searchBjdUseCase: SearchBjdUseCase
) {
    @Operation(
        summary = "법정동 검색",
        description = "검색어가 들어 있는 읍면동을 찾습니다. 위치 추가 화면의 입력 중 자동완성에 씁니다. " +
            "동 이름이 같은 것, 동 이름이 검색어로 시작하는 것, 시도·시군구를 포함한 이름에 " +
            "들어 있는 것 순서이며 최대 ${SearchBjdUseCase.MAX_RESULTS}개입니다."
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "검색 성공 (찾은 것이 없으면 빈 목록)",
                content = [Content(schema = Schema(implementation = BjdSearchResponse::class))]
            ),
            ApiResponse(
                responseCode = "400",
                description = "검색어가 비었거나 ${SearchBjdUseCase.MAX_QUERY_LENGTH}자보다 김"
            )
        ]
    )
    @GetMapping("/bjd/search")
    fun search(
        @Parameter(description = "검색어 (예: 역삼, 강남구)", example = "역삼")
        @RequestParam query: String
    ): ResponseEntity<BjdSearchResponse> =
        ResponseEntity.ok(BjdSearchResponse(searchBjdUseCase.execute(query).getOrThrow()))
}

/** 나중에 필드를 늘리기 쉽게 목록을 객체로 감싼다 */
data class BjdSearchResponse(
    val results: List<BjdArea>
)
