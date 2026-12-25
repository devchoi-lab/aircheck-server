package com.seriouschoi.aircheck.util.geo

import kotlin.math.cos
import kotlin.math.pow

/** [target]에 가장 가까운 항목. 비어 있으면 null */
fun <T> Iterable<T>.nearestTo(target: LatLng, latLngOf: (T) -> LatLng): T? {
    val distance = ApproxDistance(target)
    return minByOrNull { distance.of(latLngOf(it)) }
}

/** [target]에 가까운 순서로 정렬한 목록 */
fun <T> Iterable<T>.sortedByDistanceTo(target: LatLng, latLngOf: (T) -> LatLng): List<T> {
    val distance = ApproxDistance(target)
    return sortedBy { distance.of(latLngOf(it)) }
}

/**
 * 가까운 순서 비교용 거리의 제곱 (단위: 도). km가 아니라서 순서 비교에만 쓴다.
 *
 * 위도 1도는 어디서나 약 111km로 같지만, 경도 1도는 경도선이 극으로 모이기 때문에
 * 위도가 높을수록 짧아진다 (111km × cos(위도), 서울은 약 88km).
 * 도 단위 차이를 그대로 제곱해 더하면 경도 쪽이 실제보다 길게 계산되므로,
 * 경도 차이에 cos(위도)를 곱해 위도와 같은 척도로 맞춘다 (등장방형 근사).
 * 후보마다 삼각함수를 쓰지 않도록 cos은 기준 좌표에서 한 번만 계산한다.
 * 한국 안처럼 가까운 점끼리는 하버사인과 순서가 같고, km가 필요하면 [distanceKmTo]를 쓴다.
 */
private class ApproxDistance(private val target: LatLng) {
    private val cosLat = cos(Math.toRadians(target.lat))

    fun of(point: LatLng): Double =
        (point.lat - target.lat).pow(2) + ((point.lng - target.lng) * cosLat).pow(2)
}
