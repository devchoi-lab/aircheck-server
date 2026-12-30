package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.core.domain.model.BjdArea
import com.seriouschoi.aircheck.core.domain.model.BjdInference
import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import org.springframework.stereotype.Component

/**
 * BjdPort 구현체 — BjdMatcher로 위경도를 법정동 대표 좌표로 정규화하고, 법정동을 검색한다.
 * 글자로 법정동을 추론하는 것은 BjdInferrer가 한다 (#229)
 */
@Component
class BjdMatcherAdapter : BjdPort {

    /**
     * 위경도 lat, lng를 받아서,
     * 법정동을 리턴한다.
     *
     * 가장 가까운 법정동이 [MAX_DISTANCE_KM]보다 멀면(한국 밖 좌표 등) 법정동을 찾지 못한 것으로 보고 null리턴.
     */
    override fun locate(lat: Double, lng: Double): BjdLocation? {
        val bjd = BjdMatcher.match(lat, lng, MAX_DISTANCE_KM) ?: return null
        val latLng = checkNotNull(bjd.latLng) { "매칭 결과에 좌표가 없음: ${bjd.code}" }
        return BjdLocation(
            name = (bjd.dongGroup ?: bjd.guGroup ?: bjd.doGroup).name,
            doCode = bjd.doGroup.code,
            sigunguCode = bjd.guGroup?.code ?: bjd.doGroup.code,
            lat = latLng.lat,
            lng = latLng.lng
        )
    }

    override fun search(query: String, limit: Int): List<BjdArea> =
        BjdMatcher.search(query, limit).map { it.toArea() }

    override fun infer(text: String): BjdInference? =
        BjdInferrer.infer(text)?.let { (bjd, level) ->
            BjdInference(area = bjd.toArea(), level = level)
        }

    /** 검색·추론 결과는 좌표가 있는 읍면동이라 시군구·읍면동·좌표가 모두 있다 */
    private fun BjdData.toArea(): BjdArea {
        val latLng = checkNotNull(latLng) { "검색·추론 결과에 좌표가 없음: $code" }
        return BjdArea(
            code = code,
            doName = doGroup.name,
            sigunguName = checkNotNull(guGroup) { "검색·추론 결과에 시군구가 없음: $code" }.name,
            dongName = checkNotNull(dongGroup) { "검색·추론 결과에 읍면동이 없음: $code" }.name,
            lat = latLng.lat,
            lng = latLng.lng
        )
    }

    private companion object {
        /**
         * 이 거리보다 법정동이 멀면 서비스 지역 밖으로 본다.
         * 한국 안 법정동의 99.9%는 이웃 법정동이 18km 안에 있고, 대마도(약 86km)와 평양(약 145km)은 걸러진다.
         */
        const val MAX_DISTANCE_KM = 50.0
    }
}
