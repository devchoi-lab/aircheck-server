package com.seriouschoi.aircheck.core.domain.port

import com.seriouschoi.aircheck.core.domain.model.BjdArea
import com.seriouschoi.aircheck.core.domain.model.BjdInference
import com.seriouschoi.aircheck.core.domain.model.BjdLocation

/**
 * 법정동(法定洞) Port (아웃바운드)
 *
 * 구현체: BjdMatcherAdapter
 */
interface BjdPort {
    /**
     * 입력 위경도를 가장 가까운 법정동 대표 좌표로 정규화한다.
     * 가까운 법정동이 없으면(한국 밖 좌표 등) null.
     */
    fun locate(lat: Double, lng: Double): BjdLocation?

    /**
     * 검색어가 들어 있는 읍면동을 찾는다. 시도·시군구 이름으로도 찾는다.
     *
     * 동 이름이 검색어와 같은 것, 검색어로 시작하는 것, 이름 어딘가에 들어 있는 것 순서다.
     * 결과는 [limit]개까지. 찾은 것이 없으면 빈 목록.
     */
    fun search(query: String, limit: Int): List<BjdArea>

    /**
     * 글자에서 법정동 하나를 추론한다 (#229). 찾지 못하면 null.
     *
     * 동 → 시군구 → 시도 순으로 맞는 것을 찾고, 시군구·시도까지만 맞으면 대표 동을 준다.
     * 대표 동은 그 시군구·시도에서 법정동 코드를 글자 순으로 놓았을 때 첫 동이다.
     * 같은 글자면 항상 같은 동이 나온다.
     */
    fun infer(text: String): BjdInference?
}
